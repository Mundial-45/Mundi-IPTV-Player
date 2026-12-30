package com.mundi.iptvplayer

import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private val redirectCodes=setOf(301,302,303,307,308)

private fun destination(base:URL,location:String?,status:Int):URL {
 val target=location?.trim().orEmpty()
 if(target.isEmpty() || target.any{it.isISOControl()} || '\\' in target)
  throw SourceError(Issue.REDIRECT,status)
 val next=try{
  if(target.startsWith("?")) URL(base,base.path+target)
  else URL(base,target)
 }catch(e:Exception){throw SourceError(Issue.REDIRECT,status)}
 if(next.protocol !in listOf("http","https") || next.host.isBlank() || next.userInfo!=null ||
    next.port !in -1..65535 || next.port==0) throw SourceError(Issue.REDIRECT,status)
 if(base.protocol=="https" && next.protocol!="https")throw SourceError(Issue.DOWNGRADE,status)
 return next
}

internal fun download(
 url:String,agent:String,referer:String,
 resolved:(String)->Unit={},
 attributes:Map<String,String> = emptyMap(),
 conditions:Map<String,String> = emptyMap(),
 headers:(String?,String?)->Unit={_,_->},
 connect:(URL)->HttpURLConnection={it.openConnection() as HttpURLConnection}
):InputStream{
 var current=URL(url)
 val visited=mutableSetOf<String>()
 var customHeaders=true
 for(hop in 0..5){
  visited.add(current.toExternalForm().substringBefore('#'))
  val connection=connect(current)
  var handedOff=false
  try{
   connection.instanceFollowRedirects=false
   connection.connectTimeout=12000
   connection.readTimeout=20000
   connection.setRequestProperty("User-Agent",if(customHeaders && agent.isNotBlank())agent else "Mundi-IPTV-Player/0.1 (Android)")
   if(customHeaders)attributes.forEach{(key,value)->connection.setRequestProperty(key,value)}
   if(customHeaders && referer.isNotBlank())connection.setRequestProperty("Referer",referer)
   conditions.forEach{(key,value)->connection.setRequestProperty(key,value)}
   val status=connection.responseCode
   if(status in redirectCodes){
    val next=destination(current,connection.getHeaderField("Location"),status)
    if(hop==5 || next.toExternalForm().substringBefore('#') in visited)throw SourceError(Issue.LOOP,status)
    val upgrade=current.protocol=="http" && next.protocol=="https" &&
      current.port in listOf(-1,80) && next.port in listOf(-1,443)
    if(!current.host.equals(next.host,true) || (!upgrade &&
       (current.protocol!=next.protocol || (current.port.takeIf{it>=0}?:current.defaultPort) != (next.port.takeIf{it>=0}?:next.defaultPort))))
     customHeaders=false
    current=next
    continue
   }
   if(status==206 || connection.getHeaderField("Content-Range")!=null)throw SourceError(Issue.PARTIAL)
   if(status !in 200..299)throw SourceError(Issue.HTTP,status)
   resolved(current.toExternalForm())
   headers(connection.getHeaderField("ETag"),connection.getHeaderField("Last-Modified"))
   val body=unpack(connection.inputStream)
   handedOff=true
   return object:FilterInputStream(body){
    override fun close(){try{super.close()}finally{connection.disconnect()}}
   }
  }finally{if(!handedOff)connection.disconnect()}
 }
 throw SourceError(Issue.LOOP)
}
