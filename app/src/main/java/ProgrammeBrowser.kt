package com.mundi.iptvplayer

import android.app.AlertDialog
import android.view.Gravity
import android.widget.*
import kotlinx.coroutines.*

private val guideSectionsCache=LangCache{listOf(words[4],
 tr("Ver después|Watch later|À voir plus tard|المشاهدة لاحقًا"),
 tr("Seguimiento|Following|Suivi|المتابعة"),
 tr("Archivo reciente|Recently replayed|Replays récents|الإعادات الأخيرة"),
 tr("Próximos a caducar|Expiring soon|Expiration proche|قريب الانتهاء"),
 tr("Recordatorios|Reminders|Rappels|التذكيرات"))}
internal val guideSections get()=guideSectionsCache.get()

internal fun Main.guideTools(close:()->Unit){
 menu(w[7],guideSections){section->
  if(section==0)form(w[4],listOf(w[4])){if(it[0].isNotBlank())programmeResults(section,it[0],close)}
  else programmeResults(section,"",close)
 }
}

internal fun Main.programmeResults(section:Int,query:String,close:()->Unit){
 scope.launch{
  val now=guideTime()
  val days=archiveDays[opt("days")]
  val expiry="g.beginAt+86400000*(CASE WHEN s.archiveLimit>0 THEN s.archiveLimit ELSE $days END)"
  val join=when(section){
   1,3->"JOIN marks k ON k.src=m.src AND k.token=m.token AND k.stamp=g.beginAt-s.minuteShift*60000 AND k.title=g.title"
   2->"JOIN follows f ON f.title=g.title"
   5->"JOIN alerts a ON a.src=m.src AND a.token=m.token AND a.stamp=g.beginAt-s.minuteShift*60000 AND a.title=g.title"
   else->""
  }
  val filter=when(section){
   0->"(instr(lower(g.title),lower(?))>0 OR instr(lower(g.details),lower(?))>0)"
   1->"k.saved=1"
   2->"g.finish>$now"
   3->"k.seen>0"
   4->"g.finish<=$now AND s.archiveMode<>1 AND length(m.replay)>0 AND $expiry>$now AND $expiry<=$now+86400000"
   else->"a.due>"+System.currentTimeMillis()
  }
  val order=when(section){3->"k.seen DESC";4->expiry;else->"CASE WHEN g.finish>$now THEN 0 ELSE 1 END,abs(g.beginAt-$now)"}
  val args=if(section==0)arrayOf(query,query) else emptyArray()
  val events=withContext(Dispatchers.IO){
   db.rows("""SELECT m.id,m.title,m.genre,m.fav,m.src,m.epg,g.beginAt,g.finish,g.title,g.details
    FROM media m JOIN sources s ON s.id=m.src JOIN guide g ON m.src=g.src AND m.epg=g.epg $join
    WHERE m.movie=0 AND m.hidden=0 AND s.enabled=1 AND m.epg<>'' AND $filter ${limitSql()}
    ORDER BY $order LIMIT 150""",*args).map{Programme(it.take(6),it.drop(6))}
  }
  if(events.isEmpty())return@launch message(w[41])
  menu(guideSections[section],events.map{it.title+" · "+it.channel[1]+"\n"+programLabel(it)}){showProgramme(events[it],close=close)}
 }
}

internal fun Main.channelGuide(row:Row,close:()->Unit={}){
 scope.launch{
  val now=guideTime()
  val count=listOf(0,5,10,25,50,100)[opt("pastGuide")]
  val events=withContext(Dispatchers.IO){
   val sql="SELECT beginAt,finish,title,details FROM guide WHERE src=? AND epg=? AND epg<>'' AND "
   fun fetch(where:String)=db.rows(sql+where,row[4],row[5],now.toString())
   (fetch("finish<=? ORDER BY finish DESC LIMIT $count").asReversed()+
    fetch("finish>? ORDER BY beginAt LIMIT 300")).map{Programme(row,it)}
  }
  if(events.isEmpty())return@launch message(w[41])
  val active=events.indexOfFirst{it.end>now}.let{if(it<0)events.lastIndex else it}
  menu(row[1],events.map{
   val tuned=hasAutoTune(it.id,it.title)
   (if(now in it.begin until it.end)"▶ " else "")+(if(tuned)"⏱ " else "")+it.title+"\n"+programLabel(it)
  },active){
   showProgramme(events[it],close=close)
  }
 }
}

internal fun Main.showProgramme(p:Programme,virtual:Boolean=false,close:()->Unit={}){
 scope.launch{
  val now=guideTime()
  val info=withContext(Dispatchers.IO){db.eventInfo(p,now,archiveDays[opt("days")],limitSql())}?:return@launch message(w[41])
  val reminder=withContext(Dispatchers.IO){db.alertId(info.mark)}
  val sheet=box().apply{setPadding(dp(18),dp(10),dp(18),dp(12))}
  val dialog=AlertDialog.Builder(this@showProgramme).setTitle(p.title).setView(ScrollView(this@showProgramme).apply{addView(sheet)}).create()
  fun textLine(value:String){
   sheet.addView(TextView(this@showProgramme).apply{text=value;textSize=16f;setPadding(0,dp(5),0,dp(6))})
  }
  textLine(p.channel[1]+" · "+programLabel(p))
  if(now in p.begin until p.end)sheet.addView(ProgressBar(this@showProgramme,null,android.R.attr.progressBarStyleHorizontal).apply{
   progress=((now-p.begin)*100/(p.end-p.begin)).toInt()
  })
  if(p.details.isNotBlank())textLine(p.details)
  fun action(label:String,run:()->Unit){
   sheet.addView(button(label){dialog.dismiss();run()}.apply{gravity=Gravity.CENTER_VERTICAL or Gravity.START},-1,-2)
  }
  if(info.link!=null){
   val expiry=android.text.format.DateFormat.format("dd MMM HH:mm",info.expires+corrections[opt("shift")]*60000L)
   textLine(tr("Disponible hasta|Available until|Disponible jusqu’au|متاح حتى")+" "+expiry)
   if(info.position>0 && enabled("resume"))action("▶ "+w[42]+" · "+android.text.format.DateUtils.formatElapsedTime(info.position/1000)){
    close();play(p.id,info.link,resumeAt=info.position,mark=info.mark)
   }
   action("↺ "+tr("Desde el inicio|From start|Depuis le début|من البداية")){close();play(p.id,info.link,mark=info.mark)}
  }
  action("▶ "+w[0]){close();play(p.id)}
  fun change(block:()->Unit){scope.launch{withContext(Dispatchers.IO){block()};message("✓")}}
  if(virtual){dialog.show();return@launch}
  val tune=scheduledTune(info.mark)
  if(p.begin>now)action((if(tune==null)"▶ " else "− ")+if(tune==null)autoTuneTitle else autoTuneCancelTitle){
   toggleAutoTune(p.id,info.mark,autoTuneDue(p.begin,corrections[opt("shift")]*60000L))
  }
  if(p.begin>now)action((if(reminder==null)"＋ " else "− ")+guideSections[5]){
   toggleAlert(info.mark,p.begin+corrections[opt("shift")]*60000L,reminder)
  }
  action((if(info.saved)"− " else "＋ ")+guideSections[1]){
   change{db.changeMark(info.mark,"saved",if(info.saved)0 else 1)}
  }
  action((if(info.following)"− " else "＋ ")+guideSections[2]){
   change{db.exec(if(info.following)"DELETE FROM follows WHERE title=?" else "INSERT OR IGNORE INTO follows(title) VALUES(?)",p.title)}
  }
  dialog.show()
 }
}
