package com.mundi.iptvplayer

import android.graphics.Color
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.hidePlayerBar(){
 playerBar?.visibility=View.GONE
 playerBarVisible=false
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.controls(){
 val p=player ?: return message(w[41])
 val root=(video.parent as? FrameLayout)?:return
 if(playerBarVisible && playerBar?.isShown==true){
  hidePlayerBar()
  return
 }
 playerBar?.let{(it.parent as? ViewGroup)?.removeView(it)}
 val fmt=p.videoFormat
 val header=videoInfoHeader(fmt?.width,fmt?.height,fmt?.frameRate,fmt?.codecs,fmt?.bitrate)
 val sheet=box().apply{
  setBackgroundColor(0xbb071421.toInt())
  setPadding(dp(8),dp(6),dp(8),dp(8))
 }
 sheet.addView(TextView(this).apply{
  text=header
  setTextColor(mint)
  textSize=14f
  isFocusable=false
  setPadding(dp(8),dp(2),dp(8),dp(6))
 })
 val strip=box(false)
 val bar=HorizontalScrollView(this).apply{
  isHorizontalScrollBarEnabled=false
  isFocusable=false
  addView(strip)
 }
 fun pickTracks(audioOnly:Boolean=false){
  val tracks=p.currentTracks.groups.filter{!audioOnly || it.type==C.TRACK_TYPE_AUDIO}.flatMap{g->(0 until g.length).filter{g.isTrackSupported(it)}.map{g to it}}
  val prefix=if(audioOnly)listOf("Auto") else listOf("Auto","CC ×")
  menu(if(audioOnly)w[6] else w[34],prefix+tracks.map{(g,n)->val f=g.getTrackFormat(n);listOfNotNull(f.sampleMimeType,f.language,f.label,if(f.height>0)"${f.height}p" else null).joinToString(" ")}){k->
   val builder=p.trackSelectionParameters.buildUpon()
   if(k==0 && audioOnly)builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO).setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,false)
   else if(k==0)builder.clearOverrides().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false)
   else if(!audioOnly && k==1)builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true)
   else {
    val (g,n)=tracks[k-prefix.size]
    builder.setTrackTypeDisabled(g.type,false).setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup,n))
   }
   p.trackSelectionParameters=builder.build()
  }
 }
 fun togglePlayback(){if(p.isPlaying)p.pause() else p.play()}
 fun seek(delta:Long){p.seekTo((p.currentPosition+delta).coerceAtLeast(0))}
 val movieNow=movie || inArchive
 if(movieNow){
  strip.addView(tab("▶ / Ⅱ"){togglePlayback()})
  strip.addView(tab("−10 s"){seek(-seekSteps[opt("step")]*1000L)})
  strip.addView(tab("+10 s"){seek(seekSteps[opt("step")]*1000L)})
 }
 strip.addView(tab(w[6]){pickTracks(true)})
 strip.addView(tab(w[34]){pickTracks()})
 strip.addView(tab(w[36]){menu(w[36],listOf("Fit","Fill","Zoom")){video.resizeMode=listOf(0,3,4)[it]}})
 strip.addView(tab("★ "+w[2]){val id=current;work{db.exec("UPDATE media SET fav=1-fav WHERE id=?",id)}})
 strip.addView(tab(androidLabel){androidPlayback(current)})
 if(!BuildConfig.LITE)strip.addView(tab(vlcLabel){vlcPlayback(current)})
 if(!movieNow && activeDsp!=null)strip.addView(tab(levelTitle){levelMenu()})
 strip.addView(tab(equalizerTitle){audio()})
 strip.addView(tab(engineTitle){chooseEngine(current)})
 strip.addView(tab("×"){hidePlayerBar()})
 sheet.addView(bar,LinearLayout.LayoutParams(-1,-2))
 sheet.setOnKeyListener{_,code,event->
  if(code==KeyEvent.KEYCODE_BACK && event.action==KeyEvent.ACTION_UP){
   hidePlayerBar()
   true
  }else false
 }
 root.addView(sheet,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
 playerStrip=strip
 playerBar=sheet
 playerBarVisible=true
 strip.getChildAt(0)?.requestFocus()
}
