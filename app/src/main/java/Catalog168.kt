package com.mundi.iptvplayer

import java.text.Normalizer

private val countryToken=Regex("""(?i)(?<![\p{L}\d])(ESP|ES|SP|FR|AR|MA)(?![\p{L}\d])""")
private val label=Regex("""(?i)^\s*[\[|]?\s*([a-z]{2,6})(?:-[a-z0-9]+)?\s*(?:\||:|\]|-)\s*""")
private val bareCountry=Regex("""(?i)^(ESP|ES|SP|FR|AR|MA)\s+""")
private val accents=Regex("""\p{M}+""")
private val delimiters=Regex("""[^\p{L}\d]+""")
private val variants=Regex("""(?i)\s+(?:S[1-9]|720|1080|\(\d+\))$""")
private val flags=mapOf("🇪🇸" to "ES","🇫🇷" to "FR","🇲🇦" to "MA")
private fun country(code:String?)=when(val value=code?.uppercase()){
 "ES","SP","ESP"->"ES"
 "MA","FR","AR"->value
 else->null
}
private fun logoKey168(s:String):String=Normalizer.normalize(s,Normalizer.Form.NFKD)
 .replace(accents,"").lowercase().replace("+"," plus ").replace("&"," and ")
 .replace('ى','ي').replace("ـ","").split(delimiters)
 .filter{it !in logoNoise}.joinToString("")

internal class Catalog168(lines:Sequence<String>){
 private val byName=HashMap<String,String>()
 private val unique=HashMap<String,String>()
 init{
  for(line in lines){
   val (file,path)=line.split('\t')
   val stem=file.removeSuffix(".webp")
   val region=country(stem.substringAfterLast('-'))?:continue
   val key=logoKey168(stem.substringBeforeLast('-'))
   if(key.isEmpty())continue
   byName.putIfAbsent("$region:$key",path)
   val old=unique.putIfAbsent(key,path)
   if(old!=null && old!=path)unique[key]=""
  }
 }
 fun find(title:String,genre:String,epg:String=""):String?{
  if(isChannelSeparator(title) || title.contains("##"))return null
  var t=title.replace('┃','|').replace('│','|').trim().trim('|').trim()
  val flag=flags.keys.firstOrNull{t.startsWith(it)}
  if(flag!=null)t=t.removePrefix(flag).trim()
  val tag=label.find(t)?:bareCountry.find(t)
  val code=tag?.groupValues?.get(1)
  if(tag!=null && (country(code)!=null || tag.value.contains('|') || tag.value.contains(':')))t=t.drop(tag.value.length)
  val region=country(code)?:flags[flag]?:country(countryToken.find(genre)?.value)
   ?:flags.entries.firstOrNull{genre.contains(it.key)}?.value
  fun lookup(key:String):String?{
   if(key.isBlank())return null
   if(region==null)return unique[key]?.takeIf{it.isNotBlank()}
   byName["$region:$key"]?.let{return it}
   val alias=when(region){
    "ES"->when(key){
     "24h","24horas","canal24horas","tve24h"->"24htve"
     "break"->"amcbreak"
     "western"->"amcwestern"
     "crime"->"amccrime"
     "nationalgeo"->"natgeo"
     else->null
    }
    "FR"->when(key){"natgeo","nationalgeographic"->"nationalgeo";"discovery"->"discoverychannel";else->null}
    "AR"->when(key){"saudichquran","alquranalkareem"->"saudiquran";else->null}
    else->null
   }
   return alias?.let{byName["$region:$it"]}
  }
  val name=t.trim()
  lookup(logoKey168(name))?.let{return it}
  lookup(logoKey168(name.replace(variants,"")).replace(Regex("(fhd|uhd|hd|sd|raw)$"),""))?.let{return it}
  val suffix=country(epg.substringAfterLast('.',""))
  if(suffix!=null && region!=null && suffix!=region)return null
  val id=logoKey168(epg.substringBeforeLast('.'))
  return if(region==null && suffix!=null)byName["$suffix:$id"] else lookup(id)
 }
}