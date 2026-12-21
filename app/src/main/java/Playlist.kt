package com.mundi.iptvplayer

import java.io.Reader
import java.net.URI
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class Entry(val title:String,val group:String,val epg:String,val url:String)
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
     accept(Entry(title.ifBlank{attrs["tvg-name"]?:"IPTV"},attrs["group-title"].orEmpty(),attrs["tvg-id"].orEmpty(),url))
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
