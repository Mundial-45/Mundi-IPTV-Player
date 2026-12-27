package com.mundi.iptvplayer

private val arabicLetters=Regex("[^ء-ي]")
private val repeatSuffix=Regex("""\s+\(\d+\)$""")
private val feedVariant=Regex("""(?i)\s+(?:S[1-9]|720|1080)$""")
private val prefixTag=Regex("""(?i)^(?:([A-Z]{2,6})(?:-[A-Z0-9]+)?\s*[|:]|([A-Z]{2})\s*-)\s*""")
private val groupCode=Regex("""(?i)\b(FR|MA|AR|ES):""")
private fun arabicKey(s:String)=s.replace('إ','ا').replace('أ','ا').replace('آ','ا').replace('ى','ي').replace(arabicLetters,"")
private fun latinKey(s:String)=logoWords(s).filter{it !in logoNoise && it!="lq"}.joinToString("")

internal class Artwork(lines:Sequence<String>){
 private val channels=HashMap<String,String>()
 private val arabic=HashMap<String,String>()
 private val latin=HashMap<String,String>()
 init{
  for(line in lines){
   val (path,aliases)=line.split('\t',limit=2)
   for(alias in aliases.split('|')){
    if(!alias.startsWith("Q:"))channels[alias]=path
    else{
     val term=alias.drop(2)
     val key=arabicKey(term)
     if(key.isNotBlank())arabic[key]=path else latin[latinKey(term)]=path
    }
   }
  }
 }
 fun find(title:String,genre:String):String?{
  if(isChannelSeparator(title))return null
  val t=title.replace('┃','|').trim(' ','|').replace(repeatSuffix,"")
  val tag=prefixTag.find(t)
  val text=t.drop(tag?.value?.length?:0).replace(feedVariant,"")
  val language=tag?.groupValues?.drop(1)?.firstOrNull{it.isNotBlank()}?.uppercase()
  val region=language?.takeIf{it in listOf("ES","FR","MA","AR")}?:groupCode.find(genre)?.groupValues?.get(1)?.uppercase()?:"XX"
  val a=arabicKey(text)
  val l=latinKey(text)
  if(a.isNotEmpty()){
   val matches=arabic.filterKeys{a.contains(it)}.values.distinct()
   if(matches.size==1)return matches.single()
   if(matches.size>1 || l=="qurantv")return null
  }
  val reciter=l.removePrefix("qurantv").removeSuffix("quran")
  latin[reciter]?.let{return it}
  return channels["$region:$l"]
 }
}

// Retain every non-transparent pixel, including outlines and shadows.
internal fun visibleBounds(pixels:IntArray,w:Int,h:Int):IntArray?{
 var left=w
 var top=h
 var right=0
 var bottom=0
 for(y in 0 until h)for(x in 0 until w){
  if(pixels[y*w+x] ushr 24==0)continue
  left=minOf(left,x)
  right=maxOf(right,x+1)
  top=minOf(top,y)
  bottom=y+1
 }
 return if(left>=right)null else intArrayOf(left,top,right,bottom)
}
