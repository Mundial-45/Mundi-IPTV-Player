package com.mundi.iptvplayer

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.channelBanner(parent:FrameLayout,id:String){
 if(notice!=null)return
 clearBanner()
 bannerJob=scope.launch{
  val now=guideTime()
  val data=withContext(Dispatchers.IO){
   val row=db.rows("SELECT title,src,epg FROM media WHERE id=? AND movie=0",id).firstOrNull()?:return@withContext null
   Triple(row[0],db.liveSchedule(row[1],row[2],now),db.guideNote(row[1],row[2]))
  }?:return@launch
  if(current!=id || !parent.isShown || liveWindow?.isShowing==true || (alternative as? ReaderDialog)?.toolbarVisible?.invoke()==true)return@launch
  val shift=corrections[opt("shift")]*60000L
  val fmt=SimpleDateFormat(if(opt("clock")==0)"HH:mm" else "hh:mm a",Locale.getDefault())
  fun stamp(value:String)=fmt.format(Date(value.toLong()+shift))
  val style=opt("bannerType")
  val sheet=box().apply{
   tag="channel-banner"
   background=GradientDrawable().apply{setColor(0xd9111b2c.toInt());cornerRadius=dp(10).toFloat()}
   setPadding(dp(16),dp(8),dp(16),dp(9))
  }
  fun line(value:String,size:Int,color:Int)=TextView(this@channelBanner).apply{
   text=value
   textSize=size*when(style){1,4->.85f;2->1.25f;else->1f}
   setTextColor(color)
   maxLines=1
   ellipsize=android.text.TextUtils.TruncateAt.END
  }
  val header=box(false).apply{gravity=Gravity.CENTER_VERTICAL}
  val channelName=line(data.first,18,mint).apply{setTypeface(typeface,android.graphics.Typeface.BOLD)}
  logos.bind(channelName,logoId(id,data.first))
  header.addView(channelName,LinearLayout.LayoutParams(0,-2,1f))
  header.addView(line(fmt.format(Date()),16,Color.WHITE))
  sheet.addView(header)
  fun event(r:Row?)=if(r==null)tr("Sin programación|No guide data|Programme indisponible|لا توجد بيانات") else timeMark()+stamp(r[0])+" – "+stamp(r[1])+"    "+r[2]
  val currentShow=data.second.now
  val currentText=event(currentShow)
  val resolutionJob=launch{
   var last:String?=null
   while(current==id && isActive){
    val size=videoResolution()
    if(size!=last){
     last=size
     val label=android.text.SpannableStringBuilder(data.first)
     if(size.isNotEmpty()){
      val start=label.length
      label.append("  ").append(size)
      label.setSpan(android.text.style.RelativeSizeSpan(.72f),start,label.length,33)
      label.setSpan(android.text.style.ForegroundColorSpan(0xffc7d7ec.toInt()),start,label.length,33)
     }
     if(style==3)label.append("   ·   ").append(currentText)
     channelName.text=label
    }
    delay(500)
   }
  }
  if(style!=3)sheet.addView(line(currentText,16,Color.WHITE).apply{if(style==2)maxLines=2})
  if(style==2 && !currentShow?.get(3).isNullOrBlank())sheet.addView(line(currentShow!![3],13,Color.LTGRAY).apply{maxLines=2})
  if(currentShow!=null){
   val begin=currentShow[0].toLong()
   sheet.addView(ProgressBar(this@channelBanner,null,android.R.attr.progressBarStyleHorizontal).apply{
    progressTintList=android.content.res.ColorStateList.valueOf(mint)
    progress=((now-begin)*100/(currentShow[1].toLong()-begin).coerceAtLeast(1)).toInt()
   },-1,dp(8))
  }
  if(style !in listOf(1,3,4))data.second.next.firstOrNull()?.let{sheet.addView(line(event(it),14,0xffc7d7ec.toInt()))}
  if(style!=3 && currentShow!=null && data.third.isNotEmpty())sheet.addView(line(data.third,10,0xff8fa3bf.toInt()).apply{gravity=Gravity.END},-1,-2)
  if(style==5){
   sheet.setBackgroundColor(0xe7081321.toInt())
   header.setBackgroundColor(0xff183655.toInt())
   header.setPadding(dp(8),dp(4),dp(8),dp(4))
  }
  if(style==6){
   sheet.removeView(header)
   header.setBackgroundColor(0xd9111b2c.toInt())
   header.setPadding(dp(16),dp(8),dp(16),dp(8))
   parent.addView(header,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
   bannerHeader=header
  }
  val width=if(style==4)minOf(dp(360),parent.width.coerceAtLeast(dp(160))-dp(20)) else -1
  parent.addView(sheet,FrameLayout.LayoutParams(width,-2,Gravity.BOTTOM or Gravity.START).apply{
   if(style!=5)setMargins(dp(10),0,dp(10),dp(12))
  })
  bannerView=sheet
  try{delay(bannerSeconds[opt("bannerTime")]*1000L)}finally{
   resolutionJob.cancel()
   parent.removeView(sheet)
   if(style==6)parent.removeView(header)
   if(bannerView===sheet){bannerView=null;bannerHeader=null}
  }
 }
}
