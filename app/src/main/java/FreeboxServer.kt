package com.mundi.iptvplayer

import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/** First and last byte asked for by a "Range" header, the whole file without one, or null if outside it. */
internal fun byteRange(header:String?,size:Long):Pair<Long,Long>?{
 if(header==null)return 0L to size-1
 val value=header.trim().removePrefix("bytes=").substringBefore(',')
 val first=value.substringBefore('-').trim().toLongOrNull()
 val last=value.substringAfter('-',"").trim().toLongOrNull()
 val range=when{
  first!=null->first to minOf(last ?: size-1,size-1)
  last!=null->(size-last).coerceAtLeast(0) to size-1
  else->return null
 }
 return range.takeIf{it.first in 0..it.second}
}

/**
 * Hands Freebox videos to another player on this same device. It listens on the loopback address only and
 * each address carries a random key, so the player never sees the Freebox password.
 */
internal class FreeboxServer(private val open:(String)->ReadAhead):Closeable{
 private val socket=ServerSocket(0,8,InetAddress.getByName("127.0.0.1"))
 private val key=java.security.SecureRandom().let{random->ByteArray(16).also{random.nextBytes(it)}}.joinToString(""){"%02x".format(it)}
 private val files=ArrayList<String>()

 init{
  Thread{
   while(!socket.isClosed){
    val client=try{socket.accept()}catch(e:Exception){break}
    Thread{runCatching{client.use{answer(it)}}}.apply{isDaemon=true}.start()
   }
  }.apply{isDaemon=true}.start()
 }

 @Synchronized fun address(path:String):String{
  if(path !in files)files.add(path)
  val name=java.net.URLEncoder.encode(path.substringAfterLast('/'),"UTF-8").replace("+","%20")
  return "http://127.0.0.1:${socket.localPort}/$key/${files.indexOf(path)}/$name"
 }

 @Synchronized private fun file(index:Int)=files.getOrNull(index)

 private fun answer(client:Socket){
  client.soTimeout=30000
  val input=BufferedReader(InputStreamReader(client.getInputStream(),Charsets.ISO_8859_1))
  val request=input.readLine()?.split(' ') ?: return
  var range:String?=null
  while(true){
   val line=input.readLine()
   if(line.isNullOrEmpty())break
   if(line.startsWith("Range:",true))range=line.substringAfter(':').trim()
  }
  val output=client.getOutputStream()
  fun head(status:String,extra:String)=output.write("HTTP/1.1 $status\r\n${extra}Connection: close\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
  val parts=request.getOrNull(1).orEmpty().split('/')
  val path=if(parts.size>=3 && parts[1]==key)parts[2].toIntOrNull()?.let(::file) else null
  if(path==null){head("404 Not Found","Content-Length: 0\r\n");return}
  val video=open(path)
  val size=video.length()
  val wanted=byteRange(range,size)
  if(wanted==null){head("416 Range Not Satisfiable","Content-Range: bytes */$size\r\nContent-Length: 0\r\n");return}
  val type=when(path.substringAfterLast('.').lowercase()){"mp4","m4v"->"video/mp4";"mkv"->"video/x-matroska";"avi"->"video/x-msvideo";"ts"->"video/mp2t";else->"video/*"}
  val common="Content-Type: $type\r\nAccept-Ranges: bytes\r\nContent-Length: ${wanted.second-wanted.first+1}\r\n"
  if(range==null)head("200 OK",common) else head("206 Partial Content",common+"Content-Range: bytes ${wanted.first}-${wanted.second}/$size\r\n")
  if(request[0]=="HEAD")return
  val chunk=ByteArray(65536)
  var at=wanted.first
  while(at<=wanted.second){
   val count=video.read(at,chunk,0,minOf(chunk.size.toLong(),wanted.second-at+1).toInt())
   if(count<0)break
   output.write(chunk,0,count)
   at+=count
  }
  output.flush()
 }

 override fun close(){runCatching{socket.close()}}
}
