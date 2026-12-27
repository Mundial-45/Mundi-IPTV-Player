package com.mundi.iptvplayer

internal const val CHANNEL_SEPARATOR="###"
internal fun isChannelSeparator(title:String)=CHANNEL_SEPARATOR in title

internal fun logoId(id:String?,title:String?)=id?.takeUnless{isChannelSeparator(title.orEmpty())}

// This filter never deletes a row. Match quality variants in the same source and category.
internal fun channelFilters(preferHd:Boolean,hideDelayed:Boolean,hideEvents:Boolean,now:Long,protected:Boolean=false):String{
 val rules=mutableListOf<String>()
 if(preferHd){
  val prefix="substr(trim(m.title),1,length(trim(m.title))-2)"
  val alternatives=listOf("HD","FHD","UHD","4K","720p","1080p","2160p").joinToString(","){"$prefix||'$it'"}
  val lock=if(protected)" AND NOT EXISTS(SELECT 1 FROM locks l WHERE l.kind='item' AND l.value=h.token)" else ""
  rules+="""(upper(trim(m.title)) NOT LIKE '% SD' OR NOT EXISTS(
   SELECT 1 FROM media h WHERE h.src=m.src AND h.title COLLATE NOCASE IN ($alternatives)
    AND h.genre=m.genre AND h.hidden=0 AND h.movie=0 $lock))"""
 }
 if(hideDelayed){
  val name="upper(trim(m.title))"
  rules+="NOT ("+listOf("* +[0-9]","* +[0-9][0-9]","* +[0-9]H","* -[0-9]H","* (+[0-9])","* [+][0-9] HD","* UTC[+-][0-9]*","* GMT[+-][0-9]*").joinToString(" OR "){"$name GLOB '$it'"}+")"
 }
 if(hideEvents){
  val event="upper(m.genre||' '||m.title)"
  val matches=listOf("EVENT","ÉVÉNEMENT","Événement","EVENTO","حدث","أحداث").joinToString(" OR "){"$event LIKE '%$it%'"}
  rules+="""(NOT ($matches) OR EXISTS(SELECT 1 FROM guide g WHERE m.epg<>'' AND g.src=m.src
   AND g.epg=m.epg AND g.finish>$now AND trim(g.title)<>''))"""
 }
 return if(rules.isEmpty())"" else " AND (m.movie=1 OR ("+rules.joinToString(" AND ")+"))"
}
