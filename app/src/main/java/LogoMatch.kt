package com.mundi.iptvplayer

import java.text.Normalizer

internal val logoNoise=setOf("sd","hd","fhd","uhd","raw","4k","8k","hevc","h264","h265","1080","1080p","720p","2160p","50fps","60fps","fps","vip","backup","hq","lq")
internal val logoCodes=mapOf("es" to "spain","esp" to "spain","uk" to "united-kingdom","gb" to "united-kingdom","us" to "united-states","usa" to "united-states",
 "fr" to "france","de" to "germany","it" to "italy","pt" to "portugal","nl" to "netherlands","be" to "belgium","pl" to "poland","tr" to "turkey",
 "ro" to "romania","ch" to "switzerland","at" to "austria","ca" to "canada","mx" to "mexico","br" to "brazil","gr" to "greece","ar" to "world-middle-east","ma" to "world-africa")

internal fun logoWords(text:String):List<String> =Normalizer.normalize(text,Normalizer.Form.NFKD)
 .replace(Regex("\\p{M}+"),"").lowercase().replace("+"," plus ").replace("&"," and ")
 .split(Regex("[^a-z0-9]+")).filter{it.isNotEmpty()}

/** Leading label such as "ES|", "ES-AV|" or "[UK]", plus the remaining title. */
internal fun splitChannelLabel(title:String):Pair<String?,String>{
 var code:String?=null
 var text=title
 Regex("^\\s*\\[?([^|:\\]]{1,12})[|:\\]]").find(text)?.let{label->
  val found=logoWords(label.groupValues[1]).firstOrNull{it in logoCodes}
  code=found
  // "ENF|", "DOC|" and similar category tags are not part of the name either.
  if(found!=null || label.value.trimEnd().endsWith("|"))text=text.substring(label.range.last+1)
 }
 return code to text
}

/** Finds a logo file in a country folder from a channel name and its folder. */
internal class LogoMatch(paths:Sequence<String>){
 // name key -> country folder -> shortest matching path
 private val index=HashMap<String,HashMap<String,String>>()
 init{
  for(path in paths){
   val country=path.substringBefore('/')
   var stem=path.substringAfterLast('/').substringBeforeLast('.')
   logoCodes.entries.firstOrNull{it.value==country}?.let{stem=stem.removeSuffix("-"+it.key)}
   stem=stem.replace(Regex("-(int|uk|us|mea|afr)$"),"")
   val key=key(logoWords(stem))
   if(key.isEmpty())continue
   val folders=index.getOrPut(key){HashMap()}
   val old=folders[country]
   if(old==null || path.length<old.length)folders[country]=path
  }
 }
 fun find(title:String,folder:String,home:String="es"):String?{
  val labeled=splitChannelLabel(title)
  var code=labeled.first
  val name=logoWords(labeled.second).toMutableList()
  if(code==null && name.size>1 && name.first() in logoCodes){code=name.removeAt(0)}
  else if(code==null && name.size>1 && name.last() in logoCodes){code=name.removeAt(name.lastIndex)}
  // Without a code in the name, the folder decides the country.
  var hint=code?:logoWords(folder).firstOrNull{it in logoCodes}
  var key=key(name)
  var folders=index[key]
  // Quality glued to the name: "DMAXHD", "DMAXRAW".
  if(folders==null){
   key=key.replace(Regex("(raw|fhd|uhd|hd|sd|4k)+$"),"")
   folders=index[key]
  }
  // Country glued to the name: "ESDMAX".
  if(folders==null)logoCodes.keys.firstOrNull{key.startsWith(it) && (hint==null || logoCodes[it]==logoCodes[hint]) && index[key.removePrefix(it)]?.containsKey(logoCodes[it])==true}?.let{
   hint=it
   folders=index[key.removePrefix(it)]
  }
  val found=folders?:return null
  // Same channel only filed under another country is better than no logo.
  hint?.let{return found[logoCodes.getValue(it)]?:found["international"]?:found[logoCodes[home]]?:found.values.minOrNull()}
  return found[logoCodes[home]]?:found["international"]?:found.values.singleOrNull()
 }
 private fun key(words:List<String>):String=words.filter{it !in logoNoise}.joinToString(" ")
  .replace("national geographic","nat geo").replace("natgeo","nat geo").replace(Regex("\\bjr\\b"),"junior").replace(" ","")
  .let{if(it=="la1" || it=="la2")"tve"+it.last() else if(it=="discovery")"discoverychannel" else it}
}

internal class SpainLogos(lines:Sequence<String>){
 private val ids=HashMap<String,String>()
 private val names=HashMap<String,String>()
 private val fallback:LogoMatch
 init{
  val files=linkedSetOf<String>()
  lines.forEach{line->
   val row=line.split('\t')
   val file=row[0]
   if(!file.endsWith(".webp") || '/' in file)return@forEach
   files.add("spain/$file")
   val id=row.getOrNull(1).orEmpty().lowercase()
   if(id.isNotBlank())ids.putIfAbsent(id,file)
   val label=row.getOrNull(2).orEmpty().removePrefix("ES - ")
   for(alias in listOf(label,file.removeSuffix(".webp"),id.removeSuffix(".es"))){
    val key=normalized(alias)
    if(key.isNotEmpty())names.putIfAbsent(key,file)
   }
  }
  fallback=LogoMatch(files.asSequence())
 }
 private fun normalized(s:String)=logoWords(s).filter{it !in logoNoise}.joinToString("")
 fun find(title:String,genre:String,epg:String):String?{
  val label=splitChannelLabel(title).second
  val name=label.replace(Regex("""(?i)^\s*(?:es|esp)\s*[-: ]\s*"""),"")
  if(isChannelSeparator(title))return null
  return names[normalized(name)]?:ids[epg.trim().lowercase()]?:fallback.find(title,genre)?.substringAfter('/')
 }
}
