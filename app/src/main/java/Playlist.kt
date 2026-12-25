package com.mundi.iptvplayer

import java.io.Reader
import java.net.URI
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class Entry(val title:String,val group:String,val epg:String,val url:String,val catchup:String="",val logo:String="")
private val attribute=Regex("""([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")
private fun separator(line:String):Int{
 var quote:Char?=null
 line.forEachIndexed{i,c->
  if(quote==null && c==',')return i
  if(quote==c)quote=null else if(quote==null && (c=='"' || c=='\''))quote=c
 }
 return line.length
}
fun playlist(reader:Reader,base:String,accept:(Entry)->Unit) {
 var title=""
 var group=""
 var listed=false
 var found=false
 var hls=false
 var attrs=emptyMap<String,String>()
 reader.useLines { lines -> for(raw in lines){
  val line=raw.trim().removePrefix("\uFEFF")
  when {
   line.isBlank()->Unit
   !found && line.startsWith("<")->throw SourceError(Issue.HTML)
   !found && (line.startsWith("{") || line.startsWith("["))->throw SourceError(Issue.JSON)
   line.startsWith("#EXT-X-",true) -> {
    if(!base.startsWith("http",true))throw SourceError(Issue.LOCAL_HLS)
    if(found)throw SourceError(Issue.FORMAT)
    hls=true
   }
   line.startsWith("#EXTGRP:",true)->group=line.substringAfter(':').trim()
   line.startsWith("#EXTINF:",true) -> {
    listed=true
    val pos=separator(line)
    attrs=attribute.findAll(line.take(pos)).associate{it.groupValues[1].lowercase() to it.groupValues.drop(2).firstOrNull{v->v.isNotEmpty()}.orEmpty().trim()}
    title=line.drop(pos).drop(1).trim()
   }
   line.isNotEmpty() && !line.startsWith('#') -> {
    if(hls){
     accept(Entry("HLS","","",base))
     return
    }
    val rawUrl=line.replace(" ","%20")
    val url=when{
     "://" in rawUrl->rawUrl
     listed && base.startsWith("http",true)->runCatching{URI(base).resolve(rawUrl).toString()}.getOrNull()
     else->null
    }
    listed=false
    if(url!=null && !url.any{it.isISOControl()} && url.substringBefore(':').lowercase() in listOf("https","http","rtsp","rtmp","udp")) {
     found=true
     accept(Entry(title.ifBlank{attrs["tvg-name"]?:"IPTV"},attrs["group-title"].orEmpty().ifBlank{group},attrs["tvg-id"].orEmpty(),url,attrs["catchup-source"].orEmpty(),logoUrl(attrs["tvg-logo"].orEmpty(),base)))
    }
    title=""
    group=""
    attrs=emptyMap()
   }
  }
 }}
 if(listed && !hls)throw SourceError(Issue.PARTIAL)
}
private val format=DateTimeFormatter.ofPattern("yyyyMMddHHmmss xx")
fun millis(s:String)=OffsetDateTime.parse(if(s.length==14) "$s +0000" else s,format).toInstant().toEpochMilli()
fun vod(url:String)=url.substringBefore('?').substringAfterLast('.').lowercase() in listOf("mp4","mkv","avi","webm","m4v") || "/movie/" in url || "/series/" in url

fun replay(template:String,begin:Long,end:Long,now:Long):String {
 require(begin<end && end<=now)
 require(template.startsWith("https://") || template.startsWith("http://"))
 val start=(begin/1000).toString()
 val stop=(end/1000).toString()
 return template.replace("{utc}",start).replace("{start}",start)
  .replace("{utcend}",stop).replace("{end}",stop)
  .replace("{duration}",((end-begin)/1000).toString())
  .replace("{lutc}",(now/1000).toString())
}

// Lists often carry addresses that java.net.URI rejects (spaces, "|", "_" in host names).
internal fun logoUrl(value:String,base:String):String{
 if(value.isBlank() || value.length>4096)return ""
 return runCatching{
  val clean=value.trim().replace(Regex("[ <>\"{}|\\\\^`]")){"%%%02X".format(it.value[0].code)}
  val url=if("://" in clean.substringBefore('?'))java.net.URL(clean) else java.net.URL(java.net.URL(base),clean)
  url.takeIf{(it.protocol=="http" || it.protocol=="https") && it.host.isNotBlank() && it.userInfo==null}?.toString().orEmpty()
 }.getOrDefault("")
}
