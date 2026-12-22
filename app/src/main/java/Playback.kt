package com.mundi.iptvplayer

// Count consecutive stalled intervals, ignoring pauses, audio-only and suppressed playback.
class FrameWatch(private val bufferingTicks:Int=10) {
 private var lastFrames=-1
 private var stalled=0
 fun tick(active:Boolean,buffering:Boolean,video:Boolean,frames:Int):Boolean{
  if(!active || (!video && !buffering) || frames!=lastFrames)stalled=0 else stalled++
  lastFrames=frames
  return stalled>=if(buffering)bufferingTicks else 5
 }
}

fun hlsHint(link:String):Boolean {
 val path=link.substringBefore('?').lowercase()
 return path.endsWith(".m3u8") || link.contains("output=m3u8",true) || link.contains("format=m3u8",true)
}
