package com.mundi.iptvplayer

import java.io.Reader
import java.net.URI
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class Entry(val title:String,val group:String,val epg:String,val url:String,val catchup:String="")
private val attribute=Regex("""([\w-]+)="([^"]*)"""")
fun playlist(reader:Reader,base:String,accept:(Entry)->Unit) {
 var title=""
 var attrs=emptyMap<String,String>()
 reader.buffered().forEachLine { raw ->
  val line=raw.trim().removePrefix("\uFEFF")
  when {
   line.startsWith("#EXT-X-") -> error("HLS")
   line.startsWith("#EXTINF:") -> {
    attrs=attribute.findAll(line).associate{it.groupValues[1] to it.groupValues[2]}
    title=line.substringAfter(',',"").trim()
   }
   line.isNotEmpty() && !line.startsWith('#') -> {
    val url=if("://" in line) line else URI(base).resolve(line).toString()
    if(url.substringBefore(':').lowercase() in listOf("https","http","rtsp","udp")) {
     accept(Entry(title.ifBlank{attrs["tvg-name"]?:"IPTV"},attrs["group-title"].orEmpty(),attrs["tvg-id"].orEmpty(),url,attrs["catchup-source"].orEmpty()))
    }
    title=""
    attrs=emptyMap()
   }
  }
 }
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
