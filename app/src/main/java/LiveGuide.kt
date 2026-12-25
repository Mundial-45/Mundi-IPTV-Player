package com.mundi.iptvplayer

import android.graphics.Color
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

data class LiveSchedule(val now:Row?,val next:List<Row>)

fun Library.liveSchedule(src:String,epg:String,now:Long,count:Int=4):LiveSchedule{
 if(epg.isBlank())return LiveSchedule(null,emptyList())
 val at=now.toString()
 val current=rows("""SELECT beginAt,finish,title,details FROM guide
  WHERE src=? AND epg=? AND finish>? AND beginAt<=? ORDER BY beginAt DESC LIMIT 1""",src,epg,at,at).firstOrNull()
 val next=rows("""SELECT beginAt,finish,title FROM guide
  WHERE src=? AND epg=? AND finish>? AND beginAt>? ORDER BY beginAt LIMIT ${count.coerceIn(1,8)}""",src,epg,at,at)
 return LiveSchedule(current,next)
}

class LiveGuide(private val host:Main,compact:Boolean=false){
 private val narrow=compact || host.resources.configuration.screenWidthDp<550
 private val short=host.resources.configuration.screenHeightDp<=540
 private val scale=if(short).80f else if(narrow).81f else 1f
 private val lines=if(short)3 else if(narrow)6 else 4
 private val body=host.box()
 val view=ScrollView(host).apply{
  isFillViewport=true
  setBackgroundColor(Color.rgb(13,24,40))
  val pad=host.dp(if(short)6 else if(narrow)10 else 22)
  setPadding(pad,pad,pad,pad)
  addView(body)
 }
 private fun label(size:Int,color:Int=Color.WHITE,weight:Boolean=false)=TextView(host).apply{
  textSize=size*scale
  setTextColor(color)
  if(weight)setTypeface(typeface,android.graphics.Typeface.BOLD)
  includeFontPadding=false
  setPadding(0,host.dp(if(short)2 else 3),0,host.dp(if(short)2 else 4))
  body.addView(this,LinearLayout.LayoutParams(-1,-2))
 }
 private val soft=Color.rgb(178,198,219)
 private val station=label(17,host.mint,true).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
 private val time=label(15,soft)
 private val title=label(24,Color.WHITE,true).apply{tag="epg-now"}
 private val progress=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{
  max=1000
  progressTintList=android.content.res.ColorStateList.valueOf(host.mint)
  body.addView(this,LinearLayout.LayoutParams(-1,host.dp(12)))
 }
 private val description=label(16,soft).apply{
  tag="epg-description"
  setLineSpacing(0f,1.1f)
  maxLines=lines
  ellipsize=android.text.TextUtils.TruncateAt.END
  setOnClickListener{maxLines=if(maxLines>lines)lines else Int.MAX_VALUE}
 }
 private val heading=label(15,host.mint,true).apply{
  text=tr("A continuación|Up next|À suivre|التالي")
  setPadding(0,host.dp(if(short)6 else 14),0,host.dp(6))
 }
 private val upcoming=List(8){i->
  val stacked=narrow && !short
  val row=host.box(stacked).apply{
   tag="epg-next-$i"
   setPadding(host.dp(9),host.dp(if(short)3 else 7),host.dp(9),host.dp(if(short)3 else 7))
   setBackgroundColor(if(i%2==0)0xff192e46.toInt() else 0xff14263b.toInt())
   body.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=host.dp(2)})
  }
  val stamp=TextView(host).apply{textSize=15*scale;setTextColor(host.mint)}
  val name=TextView(host).apply{textSize=16*scale;setTextColor(Color.WHITE);maxLines=if(short)2 else 3;ellipsize=android.text.TextUtils.TruncateAt.END;setOnClickListener{maxLines=if(maxLines>3)if(short)2 else 3 else Int.MAX_VALUE}}
  row.addView(stamp,if(stacked)-1 else host.dp(if(short && host.opt("clock")==0)94 else 140),-2)
  row.addView(name,if(stacked)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))
  Triple(row,stamp,name)
 }
 private var job:Job?=null
 private val missing=tr("Sin programación|No guide data|Programme indisponible|لا توجد بيانات")
 fun close(){job?.cancel()}
 fun show(entry:Row?){
  close()
  station.text=entry?.get(1)?:host.w[7]
  host.logos.bind(station,entry?.getOrNull(0))
  time.text=""
  title.text=if(entry==null)missing else "…"
  description.text=""
  description.maxLines=lines
  progress.visibility=View.GONE
  heading.visibility=View.GONE
  upcoming.forEach{it.first.visibility=View.GONE}
  view.scrollTo(0,0)
  if(entry==null)return
  job=host.scope.launch{
   delay(75)
   while(isActive){
    val now=host.guideTime()
    val schedule=withContext(Dispatchers.IO){host.db.liveSchedule(entry[4],entry[5],now,host.opt("nextGuide")+1)}
    val shift=corrections[host.opt("shift")]*60000L
    val fmt=SimpleDateFormat(if(host.opt("clock")==0)"HH:mm" else "hh:mm a",Locale.getDefault())
    fun clock(value:String)=fmt.format(Date(value.toLong()+shift))
    val current=schedule.now
    time.text=if(current==null)"" else tr("Ahora|Now|En cours|الآن")+"   "+clock(current[0])+" – "+clock(current[1])
    title.text=current?.get(2)?:missing
    description.text=current?.get(3).orEmpty()
    progress.visibility=if(current==null)View.GONE else View.VISIBLE
    if(current!=null)progress.progress=((now-current[0].toLong())*1000/(current[1].toLong()-current[0].toLong()).coerceAtLeast(1)).toInt().coerceIn(0,1000)
    heading.visibility=if(schedule.next.isEmpty())View.GONE else View.VISIBLE
    upcoming.forEachIndexed{i,(row,stamp,name)->
     val event=schedule.next.getOrNull(i)
     row.visibility=if(event==null)View.GONE else View.VISIBLE
     if(event!=null){stamp.text=clock(event[0])+" – "+clock(event[1]);name.text=event[2]}
    }
    val boundary=listOfNotNull(current?.get(1)?.toLong(),schedule.next.firstOrNull()?.get(0)?.toLong()).minOrNull()
    delay(((boundary?:now+30000)-now).coerceIn(1000L,30000L))
   }
  }
 }
}
