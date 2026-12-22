package com.mundi.iptvplayer

import android.view.*
import android.widget.*
import android.content.pm.ActivityInfo
import android.graphics.Color
import java.net.NetworkInterface
import java.net.Inet4Address

private val country=Regex("""^\s*(?:\[[a-zA-Z]{2,3}]|[a-zA-Z]{2,3}\s*[:|])\s*""")
fun stripCountry(title:String)=title.replaceFirst(country,"").ifBlank{title}

fun zapIndex(ids:List<String>,active:Int,step:Int,wrap:Boolean,disabled:Map<String,Long>,now:Long):Int?{
 var i=if(active<0)0 else active+step
 repeat(ids.size){
  if(i !in ids.indices && !wrap)return null
  i=Math.floorMod(i,ids.size)
  if((disabled[ids[i]]?:0L)<=now)return i
  i+=step
 }
 return null
}

fun localAddress()=runCatching{
 NetworkInterface.getNetworkInterfaces().toList().filter{it.isUp && !it.isLoopback}
  .flatMap{it.inetAddresses.toList()}.firstOrNull{it is Inet4Address && it.isSiteLocalAddress}?.hostAddress
}.getOrNull().orEmpty()

val moduleKeys=mapOf(1 to "moduleLive",2 to "moduleFav",3 to "moduleGuide",4 to "moduleVod",8 to "moduleRecent",9 to "moduleResume")
fun Main.updateModules(){
 moduleKeys.forEach{(index,key)->tabs.getChildAt(index).visibility=if(enabled(key))View.VISIBLE else View.GONE}
}
fun Main.applySystem(){
 if(resources.configuration.smallestScreenWidthDp<600 && !packageManager.hasSystemFeature("android.software.leanback"))
  requestedOrientation=if(enabled("portrait"))ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
 window.decorView.systemUiVisibility=if(enabled("navBar"))View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else View.SYSTEM_UI_FLAG_VISIBLE
}
fun qualityName(height:Int)=when{
 height>=4320->"8K"
 height>=2160->"UHD"
 height>=1080->"FHD"
 height>=720->"HD"
 height>0->"SD"
 else->""
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.showQuality(){
 val fmt=player?.videoFormat
 if(panel.isShown || opt("quality")==0 || fmt==null || fmt.height<=0){
  qualityView.visibility=View.GONE
  return
 }
 val value=if(opt("quality")==1)qualityName(fmt.height) else "${fmt.width} × ${fmt.height}"
 if(qualityView.visibility==View.VISIBLE && qualityView.text==value)return
 qualityView.text=value
 qualityView.visibility=View.VISIBLE
 val gravity=listOf(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,Gravity.TOP or Gravity.CENTER_HORIZONTAL,Gravity.TOP or Gravity.START,Gravity.TOP or Gravity.END,Gravity.BOTTOM or Gravity.START,Gravity.BOTTOM or Gravity.END)
 qualityView.layoutParams=FrameLayout.LayoutParams(-2,-2,gravity[opt("hudStyle")]).apply{
  val m=dp(12)+dp(screenInsets[opt("inset")])
  setMargins(m,m,m,m)
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.videoAppearance(){
 video.setShowBuffering(if(enabled("hideBuffer"))androidx.media3.ui.PlayerView.SHOW_BUFFERING_NEVER else androidx.media3.ui.PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
 video.setKeepContentOnPlayerReset(!enabled("black"))
 val scale=listOf(1f,1.05f,1.1f,1.2f,1.25f,1.5f)[opt("scale")]
 video.videoSurfaceView?.apply{scaleX=scale;scaleY=scale}
 qualityView.visibility=View.GONE
 showQuality()
 if(enabled("tap")){
  val detector=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
   override fun onDown(e:MotionEvent)=true
   override fun onSingleTapConfirmed(e:MotionEvent):Boolean{video.performClick();return true}
   override fun onDoubleTap(e:MotionEvent):Boolean{
    player?.let{if(it.isPlaying)it.pause() else it.play()}
    return true
   }
   override fun onLongPress(e:MotionEvent){video.performLongClick()}
  })
  video.setOnTouchListener{_,event->detector.onTouchEvent(event)}
 }else video.setOnTouchListener(null)
}
