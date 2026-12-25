package com.mundi.iptvplayer

import java.text.Normalizer

/** Finds a logo file of the tv-logo/tv-logos collection from a channel name and its folder. */
internal class LogoMatch(paths:Sequence<String>){
 // name key -> country folder -> shortest matching path
 private val index=HashMap<String,HashMap<String,String>>()
 init{
  for(path in paths){
   val country=path.substringBefore('/')
   var stem=path.substringAfterLast('/').substringBeforeLast('.')
   codes.entries.firstOrNull{it.value==country}?.let{stem=stem.removeSuffix("-"+it.key)}
   stem=stem.replace(Regex("-(int|uk|us|mea)$"),"")
   val key=key(words(stem))
   if(key.isEmpty())continue
   val folders=index.getOrPut(key){HashMap()}
   val old=folders[country]
   if(old==null || path.length<old.length)folders[country]=path
  }
 }
 fun find(title:String,folder:String,home:String="es"):String?{
  val name=words(title).toMutableList()
  var code:String?=null
  // Country written before the name ("ES| DMAX", "ES-DMAX", "ES: DMAX") or after it ("DMAX ES").
  if(name.size>1 && name.first() in codes){code=name.removeAt(0)}
  else if(name.size>1 && name.last() in codes){code=name.removeAt(name.lastIndex)}
  val key=key(name)
  val folders=index[key]?:return null
  val hint=code?:words(folder).firstOrNull{it in codes}
  if(hint!=null)return folders[codes.getValue(hint)]?:folders["international"]
  return folders[codes[home]]?:folders["international"]?:folders.values.singleOrNull()
 }
 private fun key(words:List<String>):String=words.filter{it !in noise}.joinToString(" ")
  .replace("national geographic","nat geo").replace("natgeo","nat geo").replace(" ","")
  .let{if(it=="la1" || it=="la2")"tve"+it.last() else it}
 private fun words(text:String):List<String> =Normalizer.normalize(text,Normalizer.Form.NFKD)
  .replace(Regex("\\p{M}+"),"").lowercase().replace("+"," plus ").replace("&"," and ")
  .split(Regex("[^a-z0-9]+")).filter{it.isNotEmpty()}
 private companion object{
  val noise=setOf("sd","hd","fhd","uhd","raw","4k","8k","hevc","h264","h265","1080","1080p","720p","2160p","50fps","60fps","fps","vip","backup","hq","lq")
  val codes=mapOf("es" to "spain","esp" to "spain","uk" to "united-kingdom","gb" to "united-kingdom","us" to "united-states","usa" to "united-states",
   "fr" to "france","de" to "germany","it" to "italy","pt" to "portugal","nl" to "netherlands","be" to "belgium","pl" to "poland","tr" to "turkey",
   "ro" to "romania","ch" to "switzerland","at" to "austria","ca" to "canada","mx" to "mexico","br" to "brazil","gr" to "greece","ar" to "world-middle-east")
 }
}
