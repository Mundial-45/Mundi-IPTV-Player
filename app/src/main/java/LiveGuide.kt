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
  WHERE src=? AND epg=? AND finish>? AND beginAt>? ORDER BY beginAt LIMIT ${count.coerceIn(1,LIVE_UPCOMING_MAX)}""",src,epg,at,at)
 fun clean(row:Row)=row.mapIndexed{i,s->when(i){
  2->cleanEpg(s)
  3->s.lines().joinToString("\n",transform=::cleanEpg)
  else->s
 }}
 return LiveSchedule(current?.let(::clean),next.map(::clean))
}

fun Library.channelProgrammes(src:String,epg:String,now:Long,limit:Int=40):List<Row>{
 if(epg.isBlank())return emptyList()
 return rows("""SELECT beginAt,finish,title,details FROM guide
  WHERE src=? AND epg=? AND finish>? ORDER BY beginAt LIMIT ${limit.coerceIn(1,80)}""",src,epg,now.toString())
}

class LiveGuide(private val host:Main,compact:Boolean=false){
 private val narrow=compact || host.resources.configuration.screenWidthDp<550
 private val short=host.resources.configuration.screenHeightDp<=540
 private val scale=if(short).80f else if(narrow).81f else 1f
 private val lines=if(short)3 else if(narrow)6 else 4
 private val body=host.box()
 private val programmes=ListView(host).apply{
  dividerHeight=host.dp(1)
  tag="epg-programmes"
  visibility=View.GONE
  bindFocusVisibility()
 }
 private val scroller=ScrollView(host).apply{
  isFillViewport=true
  blockDpadFocus()
  addView(body,FrameLayout.LayoutParams(-1,-1))
 }
 val view=FrameLayout(host).apply{
  blockDpadFocus()
  setBackgroundColor(Color.rgb(13,24,40))
  val pad=host.dp(if(short)6 else if(narrow)10 else 22)
  setPadding(pad,pad,pad,pad)
  addView(scroller,FrameLayout.LayoutParams(-1,-1))
  addView(programmes,FrameLayout.LayoutParams(-1,-1))
 }
 private fun label(size:Int,color:Int=Color.WHITE,weight:Boolean=false)=TextView(host).apply{
  textSize=size*scale
  setTextColor(color)
  if(weight)setTypeface(typeface,android.graphics.Typeface.BOLD)
  includeFontPadding=false
  isFocusable=false
  setPadding(0,host.dp(if(short)2 else 3),0,host.dp(if(short)2 else 4))
  body.addView(this,LinearLayout.LayoutParams(-1,-2))
 }
 private val soft=Color.rgb(178,198,219)
 private val station=label(17,host.mint,true).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
 private val time=label(15,soft)
 private val title=label(24,Color.WHITE,true).apply{tag="epg-now"}
 private val progress=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{
  max=1000
  isFocusable=false
  progressTintList=android.content.res.ColorStateList.valueOf(host.mint)
  body.addView(this,LinearLayout.LayoutParams(-1,host.dp(12)).apply{
   marginStart=host.dp(4)
   marginEnd=host.dp(4)
  })
 }
 private val description=label(16,soft).apply{
  tag="epg-description"
  setLineSpacing(0f,1.1f)
  maxLines=lines
  ellipsize=android.text.TextUtils.TruncateAt.END
  keepClicksWithoutDpadFocus()
  setOnClickListener{maxLines=if(maxLines>lines)lines else Int.MAX_VALUE}
 }
 private val spacer=View(host).apply{
  isFocusable=false
  importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  body.addView(this,LinearLayout.LayoutParams(-1,0,1f))
 }
 private val upcomingBlock=host.box().apply{
  tag="epg-up-next"
  isFocusable=false
  body.addView(this,LinearLayout.LayoutParams(-1,-2))
 }
 private val heading=TextView(host).apply{
  text=tr("A continuación|Up next|À suivre|التالي")
  textSize=14*scale
  setTextColor(host.mint)
  setTypeface(typeface,android.graphics.Typeface.BOLD)
  includeFontPadding=false
  isFocusable=false
  setPadding(0,host.dp(compactUpcomingHeadingPadDp(short)),0,host.dp(3))
  upcomingBlock.addView(this,LinearLayout.LayoutParams(-1,-2))
 }
 private val upcoming=List(LIVE_UPCOMING_MAX){i->
  val stacked=narrow && !short
  val row=host.box(stacked).apply{
   tag="epg-next-$i"
   isFocusable=false
   setPadding(host.dp(8),host.dp(compactUpcomingPadDp(short)),host.dp(8),host.dp(compactUpcomingPadDp(short)))
   setBackgroundColor(if(i%2==0)0xff192e46.toInt() else 0xff14263b.toInt())
   upcomingBlock.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=host.dp(compactUpcomingGapDp())})
  }
  val stamp=TextView(host).apply{textSize=13*scale;setTextColor(host.mint);isFocusable=false;maxLines=1;includeFontPadding=false}
  val name=TextView(host).apply{
   textSize=14*scale
   setTextColor(Color.WHITE)
   maxLines=compactUpcomingTitleLines()
   ellipsize=android.text.TextUtils.TruncateAt.END
   includeFontPadding=false
   keepClicksWithoutDpadFocus()
   setOnClickListener{maxLines=if(maxLines>compactUpcomingTitleLines())compactUpcomingTitleLines() else 2}
  }
  row.addView(stamp,if(stacked)-1 else host.dp(if(short && host.opt("clock")==0)88 else 128),-2)
  row.addView(name,if(stacked)LinearLayout.LayoutParams(-1,-2) else LinearLayout.LayoutParams(0,-2,1f))
  Triple(row,stamp,name)
 }
 private var job:Job?=null
 private var listing=false
 private var currentEntry:Row?=null
 private var events=emptyList<Programme>()
 private val missing=tr("Sin programación|No guide data|Programme indisponible|لا توجد بيانات")
 fun close(){job?.cancel();leaveList()}
 fun listHasFocus()=listing && (programmes.hasFocus() || programmes.findFocus()!=null)
 fun leaveList(){
  listing=false
  programmes.visibility=View.GONE
  scroller.visibility=View.VISIBLE
  view.blockDpadFocus()
 }
 fun enterList():Boolean{
  val entry=currentEntry?:return false
  listing=true
  view.allowChildFocusOnly()
  scroller.visibility=View.GONE
  programmes.visibility=View.VISIBLE
  bindProgrammes(entry)
  programmes.requestFocus()
  programmes.markFocusVisible()
  return true
 }
 private fun bindProgrammes(entry:Row){
  host.scope.launch{
   val now=host.guideTime()
   events=withContext(Dispatchers.IO){
    host.db.channelProgrammes(entry[4],entry[5],now).map{Programme(entry,it)}
   }
   if(!listing)return@launch
   val active=events.indexOfFirst{now in it.begin until it.end}.coerceAtLeast(0)
   programmes.adapter=object:ArrayAdapter<Programme>(host,android.R.layout.simple_list_item_1,events){
    override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
     val item=events[i]
     val tuned=host.hasAutoTune(item.id,item.title)
     return ((recycled as? TextView)?:TextView(host)).apply{
      val live=if(now in item.begin until item.end)"▶ " else ""
      val badge=if(tuned)"⏱ " else ""
      text=live+badge+item.title+"\n"+host.programLabel(item)
      textSize=14*scale
      setTextColor(Color.WHITE)
      minHeight=host.dp(48)
      setPadding(host.dp(10),host.dp(8),host.dp(8),host.dp(8))
      host.paintCell(this,now in item.begin until item.end)
      isActivated=programmes.hasFocus()
     }
    }
   }
   programmes.setSelection(active)
   programmes.setOnItemClickListener{_,_,i,_->
    events.getOrNull(i)?.let{host.showProgramme(it)}
   }
   programmes.markFocusVisible()
  }
 }
 fun show(entry:Row?){
  if(listing && entry?.firstOrNull()==currentEntry?.firstOrNull()){
   currentEntry=entry
   return
  }
  close()
  currentEntry=entry
  station.text=entry?.get(1)?:host.w[7]
  host.logos.bind(station,logoId(entry?.getOrNull(0),entry?.getOrNull(1)))
  time.text=""
  title.text=if(entry==null)missing else "…"
  description.text=""
  description.maxLines=lines
  progress.visibility=View.GONE
  heading.visibility=View.GONE
  upcoming.forEach{it.first.visibility=View.GONE}
  upcomingBlock.visibility=View.GONE
  spacer.visibility=View.VISIBLE
  scroller.scrollTo(0,0)
  if(entry==null)return
  job=host.scope.launch{
   delay(75)
   while(isActive){
    val now=host.guideTime()
    val schedule=withContext(Dispatchers.IO){host.db.liveSchedule(entry[4],entry[5],now,upcomingGuideLimit(host.opt("nextGuide")))}
    val shift=corrections[host.opt("shift")]*60000L
    val fmt=SimpleDateFormat(if(host.opt("clock")==0)"HH:mm" else "hh:mm a",Locale.getDefault())
    fun clock(value:String)=fmt.format(Date(value.toLong()+shift))
    val current=schedule.now
    time.text=if(current==null)"" else tr("Ahora|Now|En cours|الآن")+"   "+clock(current[0])+" – "+clock(current[1])
    title.text=current?.get(2)?:missing
    description.text=current?.get(3).orEmpty()
    progress.visibility=if(current==null)View.GONE else View.VISIBLE
    if(current!=null)progress.progress=((now-current[0].toLong())*1000/(current[1].toLong()-current[0].toLong()).coerceAtLeast(1)).toInt().coerceIn(0,1000)
    val hasNext=schedule.next.isNotEmpty()
    heading.visibility=if(hasNext)View.VISIBLE else View.GONE
    upcomingBlock.visibility=if(hasNext)View.VISIBLE else View.GONE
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
