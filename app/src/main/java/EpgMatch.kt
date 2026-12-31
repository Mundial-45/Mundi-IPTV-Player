package com.mundi.iptvplayer

internal data class LiveEpgChannel(
 val id:String,
 val title:String,
 val genre:String,
 val epg:String,
 val customEpg:Boolean
)

internal data class XmltvGuideChannel(
 val id:String,
 val names:List<String> = emptyList()
)

internal data class EpgLink(
 val mediaId:String,
 val xmltvId:String,
 val overwrite:Boolean
)

private val countryNames=mapOf(
 "spain" to "es","espana" to "es","espanol" to "es","spanish" to "es",
 "france" to "fr","francais" to "fr","french" to "fr"
)
private val idSuffix=Regex("[._\\- ]+(es|fr|hd|fhd|sd|uhd|4k|8k|hevc|h264|h265|1080p?|720p|2160p)$")

internal fun idCountry(value:String):String?{
 val tail=value.trim().lowercase().substringAfterLast('.', missingDelimiterValue="")
  .substringAfterLast('-').substringAfterLast('_')
 return tail.takeIf{it=="es" || it=="fr"}
}

internal fun detectChannelCountry(title:String,genre:String,epg:String):String?{
 val labeled=splitChannelLabel(title)
 labeled.first?.let{return it}
 val name=logoWords(labeled.second)
 if(name.size>1 && name.first() in logoCodes)return name.first()
 if(name.size>1 && name.last() in logoCodes)return name.last()
 idCountry(epg)?.let{return it}
 logoWords(genre).firstOrNull{it in logoCodes}?.let{return it}
 logoWords(genre).firstOrNull{it in countryNames}?.let{return countryNames.getValue(it)}
 logoWords(title).firstOrNull{it in countryNames}?.let{return countryNames.getValue(it)}
 return null
}

internal fun normalizeTvgId(id:String):String{
 var text=id.trim().lowercase()
 while(true){
  val next=idSuffix.replace(text,"")
  if(next==text)break
  text=next
 }
 return text.replace(Regex("[.\\-_\\s]+"),"")
}

private val rtve24hKeys=setOf(
 "24h","24htve","tve24h","canal24h","canal24horas","24horastve","rtve24h","24hcanal"
)

// Ids written as "AsharqDiscovery.sa@SD" carry a Latin name, also when the display name is only in Arabic.
internal fun idNameKey(id:String)=if('@' in id)epgNameKey(id.substringBefore('@').substringBeforeLast('.')) else ""

// Some guides list a channel twice: plain, and as "en:" or "ar:" taken from the operator. Where checked
// against the picture, the second one was right and the plain one was not.
internal fun isLocalisedId(id:String)=id.startsWith("en:") || id.startsWith("ar:")
private fun bareName(name:String)=name.removePrefix("en: ").removePrefix("ar: ")

/** Programme ids to keep from a guide. In a guide with operator entries, only those are trusted. */
internal fun guideAllowedIds(live:List<LiveEpgChannel>,links:List<EpgLink>,xmltv:List<XmltvGuideChannel>):HashSet<String>{
 val ids=epgFilterIds(live,links)
 val localised=xmltv.any{isLocalisedId(it.id)}
 // An id the person typed by hand is always honoured.
 val chosen=live.filter{it.customEpg}.map{it.epg.trim()}.toSet()
 return ids.filter{!localised || isLocalisedId(it) || it in chosen}.map{it.lowercase()}.toHashSet()
}

internal fun xmltvNameKeys(entry:XmltvGuideChannel):Set<String>{
 val keys=linkedSetOf(epgNameKey(entry.id))
 for(name in entry.names)keys+=epgNameKey(bareName(name))
 keys+=idNameKey(entry.id)
 keys.remove("")
 return keys
}

internal fun idMatchAgreesWithTitle(entry:XmltvGuideChannel,title:String):Boolean{
 val titleKey=epgNameKey(title)
 if(titleKey.isEmpty())return true
 return titleKey in xmltvNameKeys(entry)
}

internal fun epgNameKey(text:String):String{
 val labeled=splitChannelLabel(text)
 val name=logoWords(labeled.second).toMutableList()
 if(name.size>1 && name.first() in logoCodes)name.removeAt(0)
 else if(name.size>1 && name.last() in logoCodes)name.removeAt(name.lastIndex)
 var key=name.filter{it !in logoNoise}.joinToString(" ")
  .replace("national geographic","nat geo").replace("natgeo","nat geo")
  .replace(Regex("\\bjr\\b"),"junior")
  .replace(" ","")
  .replace(Regex("(raw|fhd|uhd|hd|sd|4k)+$"),"")
 if(key.startsWith("mplus"))key="movistar"+key.removePrefix("mplus")
 if(key.startsWith("movistarplus"))key="movistar"+key.removePrefix("movistarplus")
 if(key=="tve1" || key=="la1")key="la1"
 if(key=="tve2" || key=="la2")key="la2"
 if(key=="discovery")key="discoverychannel"
 if(key in rtve24hKeys)key="24horas"
 if(key=="clantve")key="clan"
 if(key=="discoveryid" || key=="discoveryidx")key="investigationdiscovery"
 if(key=="royatv")key="roya"
 if(key=="abudhabinationalgeo" || key=="abudhabinatgeo" || key=="adnatgeo" || key=="adnationalgeo")key="natgeoabudhabi"
 // Lists write Planète with or without "+", and often keep the names from before 2022.
 if(key.startsWith("planeteplus"))key="planete"+key.removePrefix("planeteplus")
 when(key){
  "planeteci","planetecandi","planetecrimeinvestigation"->key="planetecrime"
  "planeteae","planeteaande","planeteactionandexperience"->key="planeteaventure"
 }
 return key
}

private fun targetCountry(xmltvId:String,feedCountry:String?)=idCountry(xmltvId)?:feedCountry

private fun countriesAgree(channelCountry:String?,xmltvId:String,feedCountry:String?):Boolean{
 // Arabic channels must not take the European version of a channel, listed in another language.
 if(channelCountry=="ar" && xmltvId.contains("Europe."))return false
 val target=targetCountry(xmltvId,feedCountry)?:return true
 if(channelCountry==null)return true
 return channelCountry==target
}

private fun pick(candidates:List<XmltvGuideChannel>,channelCountry:String?,feedCountry:String?):XmltvGuideChannel?{
 val allowed=candidates.filter{countriesAgree(channelCountry,it.id,feedCountry)}
 if(allowed.isEmpty())return null
 if(channelCountry!=null)allowed.firstOrNull{targetCountry(it.id,feedCountry)==channelCountry}?.let{return it}
 feedCountry?.let{feed->allowed.firstOrNull{targetCountry(it.id,feedCountry)==feed}?.let{return it}}
 return allowed.first()
}

/** Links live channels to XMLTV ids for one feed. customEpg rows keep their stored id. */
internal fun linkEpgChannels(
 live:List<LiveEpgChannel>,
 xmltv:List<XmltvGuideChannel>,
 feedCountry:String?,
 filled:Set<String> = emptySet()
):List<EpgLink>{
 if(xmltv.isEmpty())return emptyList()
 val byExact=HashMap<String,MutableList<XmltvGuideChannel>>()
 val byNorm=HashMap<String,MutableList<XmltvGuideChannel>>()
 val byName=HashMap<String,MutableList<XmltvGuideChannel>>()
 // English before Arabic; plain entries are left out when the guide has operator ones.
 val entries=xmltv.filter{isLocalisedId(it.id)}.sortedBy{it.id.startsWith("ar:")}.ifEmpty{xmltv}
 for(entry in entries){
  val id=entry.id.trim()
  if(id.isEmpty())continue
  byExact.getOrPut(id.lowercase()){mutableListOf()}.add(entry)
  val norm=normalizeTvgId(id)
  if(norm.isNotEmpty())byNorm.getOrPut(norm){mutableListOf()}.add(entry)
  val keys=linkedSetOf(epgNameKey(id),idNameKey(id))
  for(name in entry.names)keys+=epgNameKey(bareName(name))
  for(key in keys)if(key.isNotEmpty())byName.getOrPut(key){mutableListOf()}.add(entry)
 }
 val links=mutableListOf<EpgLink>()
 for(channel in live){
  if(channel.id in filled)continue
  val country=detectChannelCountry(channel.title,channel.genre,channel.epg)
  val current=channel.epg.trim()
  val match=when{
   current.isNotEmpty()->{
    val idMatch=pick(byExact[current.lowercase()].orEmpty(),country,feedCountry)
     ?:pick(byNorm[normalizeTvgId(current)].orEmpty(),country,feedCountry)
    val nameMatch=pick(byName[epgNameKey(channel.title)].orEmpty(),country,feedCountry)
    // A wrong provider tvg-id must not beat an exact title hit in the same feed.
    if(!channel.customEpg && idMatch!=null && nameMatch!=null && !idMatchAgreesWithTitle(idMatch,channel.title))nameMatch
    else idMatch ?: nameMatch
   }
   else->pick(byName[epgNameKey(channel.title)].orEmpty(),country,feedCountry)
  } ?: continue
  if(channel.customEpg){
   // Keep the user id. Still record an exact/normalized hit so programmes can be filtered in.
   if(current.isNotEmpty() && (match.id.equals(current,true) || normalizeTvgId(match.id)==normalizeTvgId(current)))
    links+=EpgLink(channel.id,match.id,false)
   continue
  }
  links+=EpgLink(channel.id,match.id,true)
 }
 return links
}

internal fun epgFilterIds(live:List<LiveEpgChannel>,links:List<EpgLink>):HashSet<String>{
 val ids=HashSet<String>()
 for(channel in live)channel.epg.trim().takeIf{it.isNotEmpty()}?.let(ids::add)
 for(link in links)ids.add(link.xmltvId)
 return ids
}
