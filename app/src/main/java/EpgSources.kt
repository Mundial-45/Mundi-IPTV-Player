package com.mundi.iptvplayer

// Bit positions are persisted in SQLite and backups. Only append new entries.
val guideFeeds=listOf(
 "FR · Free EPG" to "https://free-epg.de/api/epg/fr.xml.gz",
 "ES · Free EPG" to "https://free-epg.de/api/epg/es.xml.gz",
 "FR · EPGShare01" to "https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz",
 "ES · EPGShare01" to "https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz",
 "ES · Open EPG" to "https://www.open-epg.com/files/spain.xml.gz",
 "FR · Open EPG" to "https://www.open-epg.com/files/france.xml.gz",
 "ES · dobleM" to "https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz",
 "FR · XMLTV FR" to "https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz",
 "AR · Arabic EPG" to "https://raw.githubusercontent.com/iimnm/arabic-epg/output/guide.xml.gz",
 "AR · EPGShare01" to "https://epgshare01.online/epgshare01/epg_ripper_AE1.xml.gz"
)
fun selectedFeeds(mask:Int)=guideFeeds.filterIndexed{i,_->mask and (1 shl i)!=0}.map{it.second}

const val epgAutoKey="auto"

// A guide without a known country can cover anything. A channel without one can be in any guide.
internal fun feedNeeded(country:String?,missing:List<String?>)=
 missing.any{country==null || it==null || it==country}
data class OrderedEpgFeed(val key:String,val url:String,val isPublicFeed:Boolean,val country:String?)

fun defaultEpgOrder()=listOf(epgAutoKey)+guideFeeds.indices.map{it.toString()}
fun encodeEpgOrder(keys:List<String>)=normalizeEpgOrder(keys.joinToString(",")).joinToString(",")

/** Keep the saved order, drop unknown or repeated tokens, and append any new feed keys. */
fun normalizeEpgOrder(raw:String):List<String>{
 val known=defaultEpgOrder().toSet()
 val seen=linkedSetOf<String>()
 for(token in raw.split(',')){
  val key=token.trim()
  if(key in known)seen.add(key)
 }
 for(key in defaultEpgOrder())seen.add(key)
 return seen.toList()
}

fun orderedEnabledEpgFeeds(autoEnabled:Boolean,mask:Int,rawOrder:String,automaticUrl:String?):List<OrderedEpgFeed>{
 val feeds=mutableListOf<OrderedEpgFeed>()
 for(key in normalizeEpgOrder(rawOrder)){
  if(key==epgAutoKey){
   if(autoEnabled && !automaticUrl.isNullOrBlank())feeds+=OrderedEpgFeed(key,automaticUrl,false,null)
  }else{
   val index=key.toIntOrNull()?:continue
   if(index in guideFeeds.indices && mask and (1 shl index)!=0){
    val url=guideFeeds[index].second
    feeds+=OrderedEpgFeed(key,url,true,feedCountry(url))
   }
  }
 }
 return feeds
}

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

/** XMLTV channel ids already loaded in this reload, compared without case. */
fun epgChannelKey(id:String)=id.trim().lowercase()

fun skipLoadedProgramme(channelId:String,loadedChannelIds:Set<String>)=
 skipLowerPriorityProgramme(channelId,loadedChannelIds)

fun skipLowerPriorityProgramme(channelId:String,loadedChannelIds:Set<String>,filledKeys:Set<String> = emptySet()):Boolean{
 val key=epgChannelKey(channelId)
 return key.isNotEmpty() && (key in loadedChannelIds || key in filledKeys)
}

/** Current and original playlist ids of live channels that already have programmes. */
internal fun filledEpgKeys(live:List<LiveEpgChannel>,filled:Set<String>,originalEpg:Map<String,String>):Set<String>{
 val keys=hashSetOf<String>()
 for(channel in live){
  if(channel.id !in filled)continue
  rememberLoadedChannels(keys,listOf(channel.epg,originalEpg[channel.id].orEmpty()))
 }
 return keys
}

internal fun rememberFilledEpgKeys(loadedChannelIds:MutableSet<String>,live:List<LiveEpgChannel>,filled:Set<String>,originalEpg:Map<String,String>){
 rememberLoadedChannels(loadedChannelIds,filledEpgKeys(live,filled,originalEpg))
}

fun rememberLoadedChannels(loadedChannelIds:MutableSet<String>,inserted:Iterable<String>){
 for(id in inserted){
  val key=epgChannelKey(id)
  if(key.isNotEmpty())loadedChannelIds.add(key)
 }
}

/**
 * First feed that provides programmes for a channel id wins.
 * Later feeds still contribute programmes for ids that had none yet.
 */
fun programmesWithoutOverlap(feeds:List<List<Pair<String,String>>>):List<Pair<String,String>>{
 val loaded=linkedSetOf<String>()
 val kept=mutableListOf<Pair<String,String>>()
 for(feed in feeds){
  val inserted=mutableListOf<String>()
  for(row in feed){
   if(skipLoadedProgramme(row.first,loaded))continue
   kept+=row
   inserted+=row.first
  }
  rememberLoadedChannels(loaded,inserted)
 }
 return kept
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

// Arabic EPG publishes the two Asharq channels three hours late (Riyadh time labelled as UTC).
// Checked on 31/12/2026 against the programme name shown on the picture.
internal fun feedCorrection(feed:String,channel:String):Long=
 if("iimnm/arabic-epg" in feed && (channel.startsWith("AsharqDiscovery.") || channel.startsWith("AsharqDocumentary.")))-3*3600000L else 0L
