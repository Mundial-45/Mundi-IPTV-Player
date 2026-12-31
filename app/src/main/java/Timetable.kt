package com.mundi.iptvplayer

import android.app.AlertDialog
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

const val HALF_HOUR=1800000L
data class Segment(val left:Int,val width:Int)
fun segment(start:Long,stop:Long,from:Long,to:Long,width:Int):Segment?{
 if(stop<=start || to<=from || stop<=from || start>=to || width<1)return null
 val left=((maxOf(start,from)-from)*width/(to-from)).toInt()
 val right=((minOf(stop,to)-from)*width/(to-from)).toInt()
 return Segment(left,(right-left).coerceAtLeast(1))
}

fun Main.timetable():AlertDialog{
 val content=box()
 val bar=box(false)
 val heading=TextView(this).apply{
  setTextColor(mint)
  textSize=17f
  gravity=Gravity.CENTER
 }
 content.addView(heading)
 content.addView(bar)
 val table=box()
 val scroll=ScrollView(this).apply{addView(table)}
 content.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
 val dialog=AlertDialog.Builder(this).setView(content).create()
 var pageNumber=0
 var favorites=false
 var offset=0
 var loading:Job?=null
 var more=false
 val hours=guideHours[opt("window")]
 val shift=corrections[opt("shift")]*60000L
 val locale=Locale.getDefault()
 val time=SimpleDateFormat(if(opt("clock")==0)"HH:mm" else "hh:mm a",locale)
 val date=SimpleDateFormat("EEE dd MMM",locale)
 val nowLabel=tr("Ahora|Now|Maintenant|الآن")
 val params={weight:Float->LinearLayout.LayoutParams(0,-2,weight)}
 fun load(){
  loading?.cancel()
  table.removeAllViews()
  heading.text=w[40]
  more=false
  val start=(System.currentTimeMillis()/HALF_HOUR+offset)*HALF_HOUR-shift
  val end=start+hours*2*HALF_HOUR
  val favoriteFilter=if(favorites)"AND m.fav=1" else ""
  val order=sortOrder(opt("sort"))
  val where=limitSql()
  val skip=pageNumber*8
  loading=scope.launch{
   val lines=withContext(Dispatchers.IO){
    val channels=db.rows("""SELECT m.id,m.title,m.genre,m.fav,m.src,m.epg FROM media m JOIN sources s ON s.id=m.src
      WHERE s.enabled=1 AND m.hidden=0 AND m.movie=0 $favoriteFilter $where
      ORDER BY $order,m.id LIMIT 9 OFFSET $skip""")
    channels.map{row->
     row to if(row[5].isEmpty()) emptyList() else db.rows("""SELECT beginAt,finish,title,details FROM guide
      WHERE src=? AND epg=? AND finish>? AND beginAt<? ORDER BY beginAt LIMIT 80""",row[4],row[5],start.toString(),end.toString())
    }
   }
   more=lines.size>8
   heading.text=(if(favorites)"★ " else "")+date.format(Date(start+shift))+"   "+time.format(Date(start+shift))+" – "+time.format(Date(end+shift))+"    ·    "+(pageNumber+1)
   if(lines.isEmpty()){heading.text=w[41];return@launch}
   val width=scroll.width.coerceAtLeast(1)
   val nameWidth=(width*.26).toInt()
   val axis=width-nameWidth
   val header=box(false).apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
   header.addView(TextView(this@timetable).apply{text=w[10]},nameWidth,-2)
   repeat(hours*2){n->
    header.addView(TextView(this@timetable).apply{
     text=time.format(Date(start+shift+n*HALF_HOUR))
     textSize=11f
     maxLines=1
    },params(1f))
   }
   table.addView(header)
   for((row,provided) in lines.take(8)){
    val virtual=provided.isEmpty() && enabled("timeSlots")
    val events=if(virtual)timeSlots(start,end) else provided
    val line=box(false).apply{layoutDirection=View.LAYOUT_DIRECTION_LTR}
    val name=button(row[1]){dialog.dismiss();play(row[0])}.apply{
     setOnLongClickListener{channelGuide(row){dialog.dismiss()};true}
     maxLines=2
     gravity=Gravity.CENTER_VERTICAL or Gravity.START
    }
    logos.bind(name,logoId(row[0],row[1]))
    line.addView(name,nameWidth,dp(60))
    val zone=FrameLayout(this@timetable)
    line.addView(zone,axis,dp(60))
    if(events.isEmpty())zone.addView(TextView(this@timetable).apply{text="  —";gravity=Gravity.CENTER_VERTICAL})
    var last=start
    for(event in events){
     val begin=event[0].toLong()
     val finish=event[1].toLong()
     val part=segment(maxOf(begin,last),finish,start,end,axis)?:continue
     last=finish
     val title=timeMark()+time.format(Date(begin+shift))+" – "+time.format(Date(finish+shift))+"   "+event[2]
     val cell=button(if(virtual)time.format(Date(begin+shift)) else event[2]){
      showProgramme(Programme(row,event),virtual=virtual){dialog.dismiss()}
     }.apply{
      contentDescription=title
      setPadding(dp(3),0,dp(3),0)
      textSize=13f
      maxLines=2
      if(guideTime() in begin until finish)setTextColor(mint) else setTextColor(Color.WHITE)
     }
     zone.addView(cell,FrameLayout.LayoutParams(part.width,-1,Gravity.LEFT).apply{leftMargin=part.left})
    }
    table.addView(line)
   }
   scroll.scrollTo(0,0)
  }
 }
 fun control(label:String,action:()->Unit){
  bar.addView(button(label){action();load()}.apply{minimumWidth=0;minWidth=0;setPadding(0,0,0,0);textSize=12f},params(1f))
 }
 bar.addView(button("☰"){guideTools{dialog.dismiss()}}.apply{
  contentDescription=w[7]+" · "+w[4];minWidth=0;minimumWidth=0;setPadding(0,0,0,0)
 },params(1f))
 control("−24h"){offset-=48}
 control("‹"){offset-=hours*2}
 control(nowLabel){offset=0}
 control("›"){offset+=hours*2}
 control("+24h"){offset+=48}
 control("★"){favorites=!favorites;pageNumber=0}
 control("▲"){pageNumber=(pageNumber-1).coerceAtLeast(0)}
 control("▼"){if(more)pageNumber++}
 val existing=player
 val prior=video.layoutParams
 val preview=enabled("guidePreview") && existing!=null && !panel.isShown && resources.configuration.screenWidthDp>=700
 fun restoreVideo(){
  if(preview && player===existing && !panel.isShown)video.layoutParams=prior
 }
 dialog.setOnDismissListener{loading?.cancel();restoreVideo()}
 dialog.show()
 if(preview){
  val width=resources.displayMetrics.widthPixels
  video.layoutParams=FrameLayout.LayoutParams(width/3,-1,Gravity.END)
  dialog.window?.apply{
   setGravity(Gravity.START)
   setLayout(width-width/3,-1)
   setDimAmount(0f)
  }
 }else dialog.window?.setLayout(-1,-1)
 if(opt("guideOpacity")>0){
  dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
  content.setBackgroundColor(Color.argb(listOf(255,230,204,179)[opt("guideOpacity")],8,20,39))
  dialog.window?.setDimAmount(0f)
 }
 scroll.post{if(dialog.isShowing)load()}
 return dialog
}
