package com.mundi.iptvplayer

/** Seconds skipped at the start and end of every episode in one folder. */
internal data class SkipMarks(val intro:Int=0,val outro:Int=0,val from:Int=0){
 /** Seconds to skip right at the start; an intro that begins later is skipped when playback reaches it. */
 val opening get()=if(from==0)intro else 0
}

/** Where each episode was left. [WATCHED] marks a finished one; the newest entry is last. */
internal object FreeboxSeries{
 const val WATCHED=-1L
 /** "90" or "1:30" as seconds, up to 15 minutes. Empty means none. */
 fun seconds(text:String):Int?{
  val clean=text.trim()
  if(clean.isEmpty())return 0
  val parts=clean.split(':').map{it.toIntOrNull() ?: return null}
  val value=when{
   parts.size==1->parts[0]
   parts.size==2 && parts[1] in 0..59->parts[0]*60+parts[1]
   else->return null
  }
  return value.takeIf{it in 0..900}
 }

 /** The episode to continue with: the last one seen, or the next if it was finished. */
 fun resume(videos:List<String>,last:String,watched:Boolean):String?{
  val at=videos.indexOf(last)
  if(at<0)return null
  return if(watched)videos.getOrElse(at+1){last} else last
 }

 fun readProgress(text:String):LinkedHashMap<String,Long>{
  val map=LinkedHashMap<String,Long>()
  text.split('\n').forEach{line->
   val at=line.substringBefore('\t').toLongOrNull()
   val path=line.substringAfter('\t',"")
   if(at!=null && path.startsWith("/"))map[path]=at
  }
  return map
 }
 fun writeProgress(map:Map<String,Long>)=map.entries.toList().takeLast(1000).joinToString("\n"){"${it.value}\t${it.key}"}

 /** Marks episodes seen (or clears them) without changing which one was played last. */
 fun mark(map:Map<String,Long>,paths:List<String>,watched:Boolean):LinkedHashMap<String,Long>{
  val result=LinkedHashMap<String,Long>()
  if(watched){
   paths.filter{it !in map}.forEach{result[it]=WATCHED}
   map.forEach{(path,at)->result[path]=if(path in paths)WATCHED else at}
  }else map.forEach{(path,at)->if(path !in paths)result[path]=at}
  return result
 }

 /** The value to keep for a position, or null when too little was seen to matter. */
 fun keep(position:Long,duration:Long,outro:Int):Long?=when{
  position<5000->null
  duration>0 && duration-position<=maxOf(outro*1000L,60000L)->WATCHED
  else->position
 }

 /** Resume where it was left, otherwise start after the intro. */
 fun startAt(saved:Long?,intro:Int)=if(saved!=null && saved>0)saved else intro*1000L

 /** True on the tick where playback enters the final seconds, never twice and never on short videos. */
 fun reachedOutro(before:Long,position:Long,duration:Long,outro:Int):Boolean{
  val lead=outro*1000L
  return outro>0 && duration>=2*lead+10000 && before>=0 && duration-before>lead && duration-position<=lead
 }

 fun reachedIntro(before:Long,position:Long,marks:SkipMarks):Boolean{
  val start=marks.from*1000L
  return marks.from>0 && marks.intro>marks.from && before>=0 && before<start && position>=start && position<marks.intro*1000L
 }

 fun readMarks(text:String,folder:String):SkipMarks{
  val parts=text.split('\n').map{it.split('\t')}.firstOrNull{it.size in 3..4 && it[2]==folder} ?: return SkipMarks()
  return SkipMarks(parts[0].toIntOrNull() ?: 0,parts[1].toIntOrNull() ?: 0,parts.getOrNull(3)?.toIntOrNull() ?: 0)
 }
 fun writeMarks(text:String,folder:String,marks:SkipMarks)=
  (text.split('\n').filter{it.isNotBlank() && it.split('\t').getOrNull(2)!=folder}+"${marks.intro}\t${marks.outro}\t$folder\t${marks.from}").joinToString("\n")
}
