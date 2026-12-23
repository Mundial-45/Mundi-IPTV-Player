package com.mundi.iptvplayer

import android.media.AudioManager
import android.view.*
import kotlin.math.*

internal fun transportAction(action:Int)=action in listOf(9,11,12,21,22,39,44)
internal fun Main.isLive()=(alternative as? ReaderDialog)?.live?:(!movie && !inArchive)
internal fun tapChannel(fraction:Float)=when{
 fraction<.33f -> -1
 fraction>.67f -> 1
 else -> 0
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.bindGestures(surface:View,zoom:View,dialog:ReaderDialog?=null){
 val gestures=enabled("swipes")
 val pinch=enabled("pinch")
 val zones=enabled("zones")
 val doublePause=enabled("tap")
 if(!gestures && !pinch && !zones && !doublePause){
  surface.setOnTouchListener(null)
  return
 }
 val targetWindow=dialog?.window?:window
 val audio=getSystemService(AudioManager::class.java)
 val stream=AudioManager.STREAM_MUSIC
 var volume=0
 var brightness=0f
 var multi=false
 val scale=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
  override fun onScale(detector:ScaleGestureDetector):Boolean{
   val factor=(zoom.scaleX*detector.scaleFactor).coerceIn(1f,2.5f)
   zoom.scaleX=factor
   zoom.scaleY=factor
   return true
  }
 }).apply{isQuickScaleEnabled=false}
 val detector=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
  override fun onDown(e:MotionEvent):Boolean{
   volume=audio.getStreamVolume(stream)
   brightness=targetWindow.attributes.screenBrightness.takeIf{it>=0}?:.5f
   return true
  }
  override fun onScroll(start:MotionEvent?,e:MotionEvent,dx:Float,dy:Float):Boolean{
   if(start==null || !gestures || multi)return false
   val delta=start.y-e.y
   if(abs(delta)<abs(start.x-e.x))return false
   val ratio=delta/surface.height.coerceAtLeast(1)
   if(start.x<surface.width/2f){
    targetWindow.attributes=targetWindow.attributes.apply{screenBrightness=(brightness+ratio).coerceIn(.03f,1f)}
   }else if(!audio.isVolumeFixed){
    val max=audio.getStreamMaxVolume(stream)
    val next=(volume+ratio*max).roundToInt().coerceIn(0,max)
    if(audio.getStreamVolume(stream)!=next)runCatching{audio.setStreamVolume(stream,next,AudioManager.FLAG_SHOW_UI)}
   }
   return true
  }
  override fun onSingleTapConfirmed(e:MotionEvent):Boolean{
   if(!multi && surface.isShown)surface.performClick()
   return true
  }
  override fun onDoubleTap(e:MotionEvent):Boolean{
   if(!surface.isShown)return false
   val step=tapChannel(e.x/surface.width.coerceAtLeast(1))
   if(isLive() && zones && step!=0)zap(step,dialog?.engine?:activeReader)
   else if(!isLive() && doublePause){if(dialog!=null)dialog.perform(9) else runRemote(9)}
   else surface.performClick()
   return true
  }
  override fun onLongPress(e:MotionEvent){if(!multi && surface.isShown)surface.performLongClick()}
 })
 surface.setOnTouchListener{_,event->
  if(event.actionMasked==MotionEvent.ACTION_DOWN)multi=false
  if(event.pointerCount>1)multi=true
  if(pinch)scale.onTouchEvent(event)
  detector.onTouchEvent(event)
  true
 }
}
