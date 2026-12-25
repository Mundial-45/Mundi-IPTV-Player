package com.mundi.iptvplayer

// Bit positions are persisted in SQLite and backups. Only append new entries.
val guideFeeds=listOf(
 "FR · Free EPG" to "https://free-epg.de/api/epg/fr.xml.gz",
 "ES · Free EPG" to "https://free-epg.de/api/epg/es.xml.gz",
 "FR · EPGShare01" to "https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz",
 "ES · EPGShare01" to "https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz",
 "ES · Open EPG" to "https://www.open-epg.com/files/spain.xml.gz",
 "FR · Open EPG" to "https://www.open-epg.com/files/france.xml.gz"
)
fun selectedFeeds(mask:Int)=guideFeeds.filterIndexed{i,_->mask and (1 shl i)!=0}.map{it.second}

/** Country of a public guide feed. Bit positions of guideFeeds stay unchanged. */
fun feedCountry(url:String):String?{
 guideFeeds.firstOrNull{it.second==url}?.first?.let{label->
  if(label.startsWith("ES"))return "es"
  if(label.startsWith("FR"))return "fr"
 }
 val path=url.lowercase()
 return when{
  "spain" in path || "/es.xml" in path || "_es" in path || path.endsWith("es.xml.gz") || "/es." in path->"es"
  "france" in path || "/fr.xml" in path || "_fr" in path || path.endsWith("fr.xml.gz") || "/fr." in path->"fr"
  else->null
 }
}

fun deriveGuide(link:String):String?{
 val uri=runCatching{java.net.URI(link)}.getOrNull()?:return null
 if(uri.scheme !in listOf("https","http") || uri.rawAuthority.isNullOrEmpty())return null
 val path=uri.rawPath
 val prefix=uri.scheme+"://"+uri.rawAuthority
 val query=uri.rawQuery.orEmpty().split('&')
 if(path.substringAfterLast('/') in listOf("get.php","player_api.php") && "catalog=vod" !in query){
  val account=query.filter{it.substringBefore('=') in listOf("username","password")}
  if(account.map{it.substringBefore('=')}.distinct().size==2)
   return prefix+path.substringBeforeLast('/')+"/xmltv.php?"+account.joinToString("&")
 }
 val segment=Regex("(?i)/m3u8?(?=/|$)")
 val xml=if(segment.containsMatchIn(path))segment.replaceFirst(path,"/xml")
  else path.replace(Regex("(?i)[.]m3u8?(?=([.]gz)?$)"),".xml")
 if(xml==path)return null
 return prefix+xml+uri.rawQuery?.let{"?"+it}.orEmpty()
}
