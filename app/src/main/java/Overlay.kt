package com.mundi.iptvplayer

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.media3.ui.CaptionStyleCompat

fun clockPattern(twelve:Boolean,seconds:Boolean):String =
 (if(twelve)"hh:mm" else "HH:mm")+(if(seconds)":ss" else "")+(if(twelve)" a" else "")

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.overlay(){
 showQuality()
 val corner=opt("corner")
 val inset=dp(screenInsets[opt("inset")])
 panel.setPadding(dp(12)+inset,dp(10)+inset,dp(12)+inset,dp(10)+inset)
 clockView.visibility=if(corner!=0 && panel.visibility==View.GONE && player!=null)View.VISIBLE else View.GONE
 if(corner!=0){
  val horizontal=if(corner%2==1)Gravity.LEFT else Gravity.RIGHT
  val vertical=if(corner<=2)Gravity.TOP else Gravity.BOTTOM
  clockView.layoutParams=FrameLayout.LayoutParams(-2,-2,horizontal or vertical).apply{
   val m=inset+dp(12)
   setMargins(m,m,m,m)
  }
  val pattern=clockPattern(opt("clock")==1,enabled("seconds"))+clockDates()
  clockView.format12Hour=pattern
  clockView.format24Hour=pattern
  clockView.textSize=sizes[opt("clockSize")].toFloat()
 }
 video.subtitleView?.apply{
  val style=opt("ccStyle")
  setApplyEmbeddedStyles(style==0)
  setApplyEmbeddedFontSizes(opt("ccSize")==0 && style==0)
  if(opt("ccSize")==0)setFractionalTextSize(.0533f)
  else setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,sizes[opt("ccSize")-1].toFloat())
  val color=when(style){2->Color.YELLOW;3->Color.CYAN;else->Color.WHITE}
  setStyle(if(style==0)CaptionStyleCompat.DEFAULT else CaptionStyleCompat(color,
   if(style==4)Color.BLACK else Color.TRANSPARENT,Color.TRANSPARENT,CaptionStyleCompat.EDGE_TYPE_OUTLINE,Color.BLACK,null))
  setBottomPaddingFraction(ccMargins[opt("ccMargin")]/100f)
 }
 player?.volume=if(muted || (panel.visibility==View.VISIBLE && !enabled("previewSound")))0f else volumePercent/100f
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.playerAction(action:Int){
 val p=player?:return message(w[41])
 when(action){
  13->muted=!muted
  14,15->{
   muted=false
   volumePercent=(volumePercent+volumeSteps[opt("volumeStep")]*(if(action==14)1 else -1)).coerceIn(0,100)
   message("$volumePercent %")
  }
  16->{p.seekToDefaultPosition();p.play()}
  17->runCatching{full();video.hideController();check(enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().build()))}.onFailure{message(w[22])}
  18->timetable()
 }
 overlay()
}
