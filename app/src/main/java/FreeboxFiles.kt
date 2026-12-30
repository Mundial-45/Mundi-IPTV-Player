package com.mundi.iptvplayer

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import java.io.IOException
import java.io.InputStream

internal data class FtpAccount(val host:String,val port:Int,val user:String,val password:String)
internal data class FtpEntry(val name:String,val folder:Boolean,val size:Long)

private val videoTypes=setOf("mp4","mkv","avi","mov","m4v","webm","ts","m2ts","mpg","mpeg","flv")
internal fun isVideoName(name:String)=name.substringAfterLast('.',"").lowercase() in videoTypes
internal fun childPath(folder:String,name:String)=folder.trimEnd('/')+"/"+name
internal fun parentPath(folder:String)=folder.trimEnd('/').substringBeforeLast('/',"").ifEmpty{"/"}

/** Compares names so that episode 2 comes before episode 10. */
internal val naturalOrder=Comparator<String>{a,b->
 val part=Regex("""\d+|\D+""")
 val left=part.findAll(a.lowercase()).map{it.value}.toList()
 val right=part.findAll(b.lowercase()).map{it.value}.toList()
 var result=0
 var i=0
 while(result==0 && i<minOf(left.size,right.size)){
  val x=left[i]
  val y=right[i]
  result=if(x[0].isDigit() && y[0].isDigit())x.toBigInteger().compareTo(y.toBigInteger()) else x.compareTo(y)
  i++
 }
 if(result!=0)result else left.size-right.size
}

internal fun ftpConnect(account:FtpAccount):FTPClient{
 val client=FTPClient()
 client.controlEncoding="UTF-8"
 client.connectTimeout=10000
 client.defaultTimeout=15000
 client.setDataTimeout(java.time.Duration.ofSeconds(20))
 try{
  client.connect(account.host,account.port)
  client.soTimeout=20000
  if(!client.login(account.user,account.password))throw IOException("FTP login")
  client.enterLocalPassiveMode()
  if(!client.setFileType(FTP.BINARY_FILE_TYPE))throw IOException("FTP binary")
  return client
 }catch(e:Exception){ftpClose(client);throw e}
}

// QUIT frees the session on the server; dropping the socket alone can leave it counted.
internal fun ftpClose(client:FTPClient){
 runCatching{if(client.isConnected){client.soTimeout=2000;client.logout()}}
 runCatching{client.disconnect()}
}

/** One control connection for browsing, reused from folder to folder. */
internal class FtpBrowser(private val account:FtpAccount){
 private var client:FTPClient?=null

 @Synchronized fun list(folder:String):List<FtpEntry>{
  // The server may have dropped an idle session: try it, then open a fresh one.
  client?.let{open->
   runCatching{read(open,folder)}.onSuccess{return it}
   close()
  }
  val fresh=ftpConnect(account).also{client=it}
  return try{read(fresh,folder)}catch(e:Exception){close();throw e}
 }

 private fun read(ftp:FTPClient,folder:String):List<FtpEntry>{
  if(!ftp.changeWorkingDirectory(folder))throw IOException("FTP folder")
  val files=ftp.listFiles()
  if(!org.apache.commons.net.ftp.FTPReply.isPositiveCompletion(ftp.replyCode))throw IOException("FTP list")
  return files.filter{it!=null && it.name!="." && it.name!=".." && !it.name.startsWith(".")}
   .map{FtpEntry(it.name,it.isDirectory,it.size)}
   .filter{it.folder || isVideoName(it.name)}
   .sortedWith(compareBy<FtpEntry>{!it.folder}.thenBy(naturalOrder){it.name})
 }

 @Synchronized fun close(){
  client?.let(::ftpClose)
  client=null
 }
}

/** Logged-in connections kept ready, so a jump or the next episode does not wait for a sign in. */
internal class FtpPool(private val account:FtpAccount){
 private val idle=ArrayDeque<FTPClient>()
 private var closed=false
 private var warming=false

 fun take():FTPClient?{
  val client=synchronized(this){idle.removeLastOrNull()}
  warm()
  return client
 }
 fun connect()=ftpConnect(account)

 /** Signs in a spare in the background. */
 private fun warm(){
  synchronized(this){if(closed || warming || idle.isNotEmpty())return;warming=true}
  Thread{
   runCatching{give(connect())}
   synchronized(this){warming=false}
  }.start()
 }

 fun give(client:FTPClient){
  val kept=synchronized(this){if(!closed && idle.size<2)idle.add(client) else false}
  if(!kept)ftpClose(client)
 }

 /** Tidies a used connection without making the next transfer wait for it. */
 fun recycle(client:FTPClient,transferring:Boolean){
  Thread{if(transferring && ftpSettle(client))give(client) else ftpClose(client)}.start()
 }

 fun close(){
  val old=synchronized(this){closed=true;idle.toList().also{idle.clear()}}
  old.forEach(::ftpClose)
 }
}

/** Stops the current transfer and leaves the control connection ready for the next command. */
private fun ftpSettle(client:FTPClient):Boolean=runCatching{
 client.soTimeout=5000
 client.completePendingCommand()
 // A cut transfer can answer twice: read until the reply to NOOP arrives.
 var code=client.sendCommand("NOOP")
 var extra=0
 while(code!=200 && extra++<2)code=client.getReply()
 client.soTimeout=20000
 code==200
}.getOrDefault(false)

/** Media3 source over FTP. Seeking starts a new transfer at the requested byte. */
internal class FtpDataSource(private val pool:FtpPool):BaseDataSource(true){
 private var client:FTPClient?=null
 private var input:InputStream?=null
 private var uri:Uri?=null
 private var left=C.LENGTH_UNSET.toLong()
 private var started=false

 override fun open(dataSpec:DataSpec):Long{
  uri=dataSpec.uri
  transferInitializing(dataSpec)
  val path=dataSpec.uri.path ?: throw IOException("FTP path")
  var size:Long?=null
  fun start(ftp:FTPClient):InputStream{
   size=if(ftp.sendCommand("SIZE",path)==213)ftp.replyString.trim().substringAfter(' ').trim().toLongOrNull() else null
   ftp.restartOffset=dataSpec.position
   return ftp.retrieveFileStream(path) ?: throw IOException("FTP file")
  }
  // A kept connection may have expired: fall back to a new one.
  pool.take()?.let{kept->
   runCatching{start(kept)}.onSuccess{client=kept;input=it}.onFailure{ftpClose(kept)}
  }
  if(input==null){
   val fresh=pool.connect().also{client=it}
   input=start(fresh)
  }
  left=when{
   dataSpec.length!=C.LENGTH_UNSET.toLong()->dataSpec.length
   else->size?.let{(it-dataSpec.position).coerceAtLeast(0)} ?: C.LENGTH_UNSET.toLong()
  }
  started=true
  transferStarted(dataSpec)
  return left
 }

 override fun read(buffer:ByteArray,offset:Int,length:Int):Int{
  if(length==0)return 0
  if(left==0L)return C.RESULT_END_OF_INPUT
  val wanted=if(left==C.LENGTH_UNSET.toLong())length else minOf(left,length.toLong()).toInt()
  val count=input!!.read(buffer,offset,wanted)
  if(count<0){
   if(left!=C.LENGTH_UNSET.toLong())throw IOException("FTP transfer cut")
   return C.RESULT_END_OF_INPUT
  }
  if(left!=C.LENGTH_UNSET.toLong())left-=count
  bytesTransferred(count)
  return count
 }

 override fun getUri()=uri

 override fun close(){
  uri=null
  val ftp=client
  val stream=input
  client=null
  input=null
  // Closing the data socket first stops a transfer that was not read to the end.
  runCatching{stream?.close()}
  if(ftp!=null)pool.recycle(ftp,stream!=null)
  if(started){started=false;transferEnded()}
 }

 class Factory(private val pool:FtpPool):DataSource.Factory{
  override fun createDataSource()=FtpDataSource(pool)
 }
}
