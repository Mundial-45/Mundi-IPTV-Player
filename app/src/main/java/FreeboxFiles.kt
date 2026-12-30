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
internal fun isImageName(name:String)=name.substringAfterLast('.',"").lowercase() in setOf("jpg","jpeg","png","webp")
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

/** The Freebox drops new sessions when too many are open, so the app never holds more than [limit]. */
internal class SessionLimit(private val limit:Int){
 private val free=java.util.concurrent.Semaphore(limit,true)
 private val held=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Any,Boolean>())

 fun enter(session:Any,patience:Long=20000){
  if(!free.tryAcquire(patience,java.util.concurrent.TimeUnit.MILLISECONDS))throw IOException("FTP busy")
  synchronized(held){held.add(session)}
 }
 /** Safe to call twice for the same session. */
 fun leave(session:Any){if(synchronized(held){held.remove(session)})free.release()}

 /** Waits, at most [patience], until every session has said goodbye. */
 fun drain(patience:Long):Boolean{
  if(!free.tryAcquire(limit,patience,java.util.concurrent.TimeUnit.MILLISECONDS))return false
  free.release(limit)
  return true
 }
}
internal val ftpSessions=SessionLimit(3)

internal fun ftpConnect(account:FtpAccount):FTPClient{
 val client=FTPClient()
 client.controlEncoding="UTF-8"
 client.connectTimeout=10000
 client.defaultTimeout=15000
 client.setDataTimeout(java.time.Duration.ofSeconds(20))
 ftpSessions.enter(client)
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
 ftpSessions.leave(client)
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
   .filter{it.folder || isVideoName(it.name) || isImageName(it.name)}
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

 @Synchronized fun take():FTPClient? =idle.removeLastOrNull()
 fun connect()=ftpConnect(account)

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

/** Bytes of one remote file from an offset. Closing hands the connection back without waiting. */
internal fun FtpPool.stream(path:String,offset:Long):InputStream{
 fun start(ftp:FTPClient):InputStream{
  ftp.restartOffset=offset
  val input=ftp.retrieveFileStream(path) ?: throw IOException("FTP file")
  return object:java.io.FilterInputStream(input){
   private var open=true
   override fun close(){
    if(!open)return
    open=false
    // Closing the data socket first stops a transfer that was not read to the end.
    runCatching{input.close()}
    recycle(ftp,true)
   }
  }
 }
 // A kept connection may have expired: fall back to a new one.
 take()?.let{kept->
  runCatching{start(kept)}.onSuccess{return it}
  ftpClose(kept)
 }
 val fresh=connect()
 return try{start(fresh)}catch(e:Exception){ftpClose(fresh);throw e}
}

internal fun FtpPool.size(path:String):Long?{
 fun ask(ftp:FTPClient):Long?{
  val answer=if(ftp.sendCommand("SIZE",path)==213)ftp.replyString.trim().substringAfter(' ').trim().toLongOrNull() else null
  give(ftp)
  return answer
 }
 take()?.let{kept->
  runCatching{ask(kept)}.onSuccess{return it}
  ftpClose(kept)
 }
 val fresh=connect()
 return try{ask(fresh)}catch(e:Exception){ftpClose(fresh);throw e}
}

/** The read-ahead of the episode being watched and of the one that follows. */
internal class EpisodeCache(private val pool:FtpPool,private val dir:java.io.File){
 private val open=LinkedHashMap<String,ReadAhead>()
 private var count=0
 private var closed=false

 private var room=16L shl 20

 fun of(path:String):ReadAhead=get(path).also{it.claim(room)}

 /** Downloaded and waiting bytes of [path]. */
 @Synchronized fun meter(path:String)=open[path]?.let{it.fetched to it.buffered()}

 /** Leaves the whole connection to [path]. */
 @Synchronized fun focus(path:String){open.forEach{(other,file)->if(other!=path)file.rest()}}

 /** Gets the next episode ready, unless it is already there. */
 fun warm(path:String){
  val file=synchronized(this){if(closed || path in open)null else get(path)}
  file?.prime()
 }

 @Synchronized private fun get(path:String):ReadAhead{
  if(closed)throw IOException("FTP closed")
  open.remove(path)?.let{open[path]=it;return it}
  while(open.size>=2)open.remove(open.keys.first())?.close()
  dir.mkdirs()
  room=(dir.usableSpace/5).coerceIn(16L shl 20,300L shl 20)
  return ReadAhead(java.io.File(dir,(count++).toString()),pool.size(path) ?: Long.MAX_VALUE,room,{pool.stream(path,it)})
   .also{open[path]=it}
 }

 @Synchronized fun close(){
  closed=true
  open.values.forEach{it.close()}
  open.clear()
  dir.deleteRecursively()
  pool.close()
 }
}

/** Media3 source that plays from the read-ahead on disk. */
internal class AheadDataSource(private val cache:EpisodeCache):BaseDataSource(true){
 private var file:ReadAhead?=null
 private var uri:Uri?=null
 private var position=0L
 private var left=C.LENGTH_UNSET.toLong()

 override fun open(dataSpec:DataSpec):Long{
  uri=dataSpec.uri
  transferInitializing(dataSpec)
  val ready=cache.of(dataSpec.uri.path ?: throw IOException("FTP path"))
  file=ready
  position=dataSpec.position
  val size=ready.length()
  left=when{
   dataSpec.length!=C.LENGTH_UNSET.toLong()->dataSpec.length
   size!=Long.MAX_VALUE->(size-position).coerceAtLeast(0)
   else->C.LENGTH_UNSET.toLong()
  }
  transferStarted(dataSpec)
  return left
 }

 override fun read(buffer:ByteArray,offset:Int,length:Int):Int{
  if(length==0)return 0
  if(left==0L)return C.RESULT_END_OF_INPUT
  val wanted=if(left==C.LENGTH_UNSET.toLong())length else minOf(left,length.toLong()).toInt()
  val count=file!!.read(position,buffer,offset,wanted)
  if(count<0)return C.RESULT_END_OF_INPUT
  position+=count
  if(left!=C.LENGTH_UNSET.toLong())left-=count
  bytesTransferred(count)
  return count
 }

 override fun getUri()=uri

 override fun close(){
  uri=null
  if(file!=null){file=null;transferEnded()}
 }

 class Factory(private val cache:EpisodeCache):DataSource.Factory{
  override fun createDataSource()=AheadDataSource(cache)
 }
}
