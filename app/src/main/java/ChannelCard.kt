package com.mundi.iptvplayer

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*

internal class ChannelCard(private val host:Main):LinearLayout(host){
 private val logo=TextView(host).apply{gravity=Gravity.CENTER_VERTICAL}
 private fun label()=TextView(host).apply{
  maxLines=1
  ellipsize=android.text.TextUtils.TruncateAt.END
  setTextColor(Color.WHITE)
 }
 val name=label()
 val program=label().apply{setTextColor(0xffe1ebfa.toInt());tag="channel-program"}
 val bar=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{
  progressTintList=android.content.res.ColorStateList.valueOf(host.mint)
  tag="epg-progress"
  max=1000
 }
 init{
  gravity=Gravity.CENTER_VERTICAL
  orientation=HORIZONTAL
  setPadding(host.dp(9),0,host.dp(9),0)
  addView(logo,host.dp(64),-1)
  addView(LinearLayout(host).apply{
   orientation=VERTICAL
   gravity=Gravity.CENTER_VERTICAL
   addView(name,-1,-2)
   addView(program,-1,-2)
   addView(bar,-1,host.dp(6))
  },LayoutParams(0,-1,1f))
 }
 fun bind(id:String?,title:String,subtitle:String,progress:Int?,category:Boolean=false,pad:Int=host.dp(5)){
  logo.visibility=if(id!=null && host.opt("logos")!=0)View.VISIBLE else View.GONE
  host.logos.bind(logo,id)
  name.textSize=host.catalogFont(category)
  name.text=title.replace('\n',' ')
  name.paint.isFakeBoldText=host.enabled("bold")
  program.textSize=host.prefs.getInt("size",16)*.82f*host.catalogZoom
  program.text=subtitle
  program.visibility=if(subtitle.isBlank())View.GONE else View.VISIBLE
  bar.visibility=if(progress==null)View.GONE else View.VISIBLE
  bar.progress=progress?:0
  val lines=name.lineHeight+if(category)0 else program.lineHeight+host.dp(6)
  layoutParams=AbsListView.LayoutParams(-1,maxOf(host.dp(if(category)52 else 60),lines+2*pad+host.dp(6)))
 }
}
internal fun Main.catalogFont(category:Boolean)=catalogSizes[opt(if(category)"categoryText" else "channelText")]*catalogZoom
