package com.mundi.iptvplayer

import java.text.SimpleDateFormat
import java.util.*

internal const val DAY_MS=86_400_000L
internal fun guideDetails(desc:String,year:String,rating:String):String{
 val metadata=listOf(year,rating).filter(String::isNotBlank).joinToString(" · ")
 return listOf(metadata,desc).filter(String::isNotBlank).joinToString("\n\n")
}
internal fun replayRange(begin:Long,end:Long,now:Long,days:Int,offset:Long):Pair<Long,Long>?{
 if(begin>=end || begin>=now || days<=0 || now-begin>=days*DAY_MS)return null
 val stop=minOf(end,now)
 if(stop-begin<1000L)return null
 return (begin-offset) to (stop-offset)
}
internal data class Programme(val channel:Row,val data:Row){
 val begin=data[0].toLong()
 val end=data[1].toLong()
 val title=cleanEpg(data[2])
 val details=data[3].lines().joinToString("\n",transform=::cleanEpg)
 val id=channel[0]
}
internal fun Main.programLabel(p:Programme):String{
 val shift=corrections[opt("shift")]*60000L
 val clock=if(opt("clock")==0)"HH:mm" else "hh:mm a"
 val start=SimpleDateFormat("EEE dd MMM $clock",Locale.getDefault())
 val stop=SimpleDateFormat(clock,Locale.getDefault())
 return start.format(Date(p.begin+shift))+" – "+stop.format(Date(p.end+shift))+" · "+((p.end-p.begin)/60000)+" min"
}
data class Mark(val source:String,val token:String,val stamp:Long,val title:String){
 val args get()=arrayOf(source,token,stamp.toString(),title)
}
private const val markWhere="src=? AND token=? AND stamp=? AND title=?"
internal fun Library.changeMark(mark:Mark,field:String,value:Long){
 require(field in setOf("pos","seen","saved"))
 exec("INSERT OR IGNORE INTO marks(src,token,stamp,title) VALUES(?,?,?,?)",*mark.args)
 exec("UPDATE marks SET $field=? WHERE $markWhere",value,*mark.args)
}
internal data class EventInfo(val mark:Mark,val saved:Boolean,val position:Long,val following:Boolean,val link:String?,val expires:Long)
internal fun Library.eventInfo(p:Programme,now:Long,defaultDays:Int,guard:String):EventInfo?{
 val r=rows("""SELECT m.token,m.replay,s.minuteShift,s.archiveLimit,s.archiveMode FROM media m
  JOIN sources s ON m.src=s.id WHERE m.id=? AND m.src=? AND m.epg=? AND s.enabled=1 AND m.hidden=0 $guard""",
  p.id,p.channel[4],p.channel[5]).firstOrNull()?:return null
 val offset=r[2].toLong()*60000L
 val mark=Mark(p.channel[4],r[0],p.begin-offset,p.title)
 val state=rows("SELECT saved,pos FROM marks WHERE $markWhere",*mark.args).firstOrNull()
 val followed=rows("SELECT 1 FROM follows WHERE title=?",p.title).isNotEmpty()
 val days=r[3].toInt().takeIf{it>0}?:defaultDays
 val range=replayRange(p.begin,p.end,now,days,offset)
 val url=if(range==null || r[1].isBlank() || r[4]=="1")null else runCatching{
  replay(open(r[1]),range.first,range.second,now-offset)
 }.getOrNull()
 return EventInfo(mark,state?.get(0)=="1",state?.get(1)?.toLongOrNull()?:0L,followed,url,p.begin+days*DAY_MS)
}

internal fun timeSlots(start:Long,end:Long):List<Row>{
 val label=tr("Franja sin EPG|Time slot without EPG|Créneau sans guide|فترة بلا دليل")
 return (start until end step HALF_HOUR).take(48).map{
  listOf(it.toString(),minOf(end,it+HALF_HOUR).toString(),label,"")
 }
}
