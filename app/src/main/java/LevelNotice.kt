package com.mundi.iptvplayer

import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.*

internal class LevelNotice(private val host:Main, root:FrameLayout){
 private val label=TextView(host).apply{
  visibility=View.GONE
  setTextColor(Color.WHITE)
  typeface=Typeface.DEFAULT_BOLD
  textSize=17f
  setShadowLayer(host.dp(2).toFloat(),0f,1f,Color.BLACK)
  isFocusable=false
  isClickable=false
 }
 init{root.addView(label)}
 private val hide=Runnable{label.visibility=View.GONE}
 fun clear(){
  label.removeCallbacks(hide)
  hide.run()
 }
 fun show(db:Int)=with(host){
  val inset=dp(12)+dp(screenInsets[opt("inset")])
  val clock=if(clockView.isShown && opt("corner")==1)clockView.height else 0
  val quality=if(qualityView.isShown && opt("hudStyle") in listOf(2,3))qualityView.height else 0
  label.layoutParams=FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.LEFT).apply{
   setMargins(inset,inset+max(clock,quality),0,0)
  }
  label.text=(if(db>0)"↑  " else "↓  ")+tr("Audio|Audio|Audio|الصوت")+(if(db>0)"  +" else "  ")+db+" dB"
  label.visibility=View.VISIBLE
  label.removeCallbacks(hide)
  label.postDelayed(hide,1400L)
  Unit
 }
}

internal class GainNoticeGate{
 private var pending=0
 private var last=0
 private var next=0L
 fun read(scale:Double,now:Long):Int?{
  val db=if(scale>0)(20*log10(scale)).roundToInt() else 0
  if(abs(db)<2){pending=0;last=0;return null}
  val confirmed=pending*db>0
  pending=db
  if(!confirmed || now<next || abs(last-db)<3 && last!=0)return null
  next=now+8000
  last=db
  return db
 }
}
