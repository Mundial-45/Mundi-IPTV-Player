package com.mundi.iptvplayer

import kotlin.math.abs
import kotlin.math.roundToInt

fun retriesUsed(attempt:Int,readyAt:Long,now:Long,stableMs:Long=60_000L):Int=
 if(readyAt>0 && now-readyAt>=stableMs)0 else attempt

data class Refresh(val id:Int,val hz:Float)
fun refreshFor(fps:Float,modes:List<Refresh>):Refresh?{
 if(!fps.isFinite() || fps<1f)return null
 fun error(m:Refresh)=abs(m.hz-fps*(m.hz/fps).roundToInt().coerceAtLeast(1))
 return modes.filter{it.hz.isFinite() && it.hz>0 && error(it)<=0.1f}
  .minWithOrNull(compareBy<Refresh>{error(it)}.thenBy{it.hz})
}

internal class LiveEdge{
 private var jumps=0
 fun rejoin(live:Boolean,reader:Int):Boolean{
  if(!live || reader!=RESILIENT || jumps>=3)return false
  jumps++
  return true
 }
}

internal fun Main.matchRefresh(fps:Float){
 if(!enabled("frameRate"))return
 @Suppress("DEPRECATION") val screen=windowManager.defaultDisplay
 val now=screen.mode
 val height=listOf(0,720,1080,2160)[opt("screenMode")]
 val preferred=screen.supportedModes.filter{
  height>0 && it.physicalHeight==height && it.physicalWidth*9==height*16
 }.map{Refresh(it.modeId,it.refreshRate)}
 val modes=screen.supportedModes.filter{
  it.physicalWidth==now.physicalWidth && it.physicalHeight==now.physicalHeight
 }.map{Refresh(it.modeId,it.refreshRate)}
 val target=refreshFor(fps,preferred)?:refreshFor(fps,modes)?:return
 if(window.attributes.preferredDisplayModeId!=target.id)
  window.attributes=window.attributes.apply{preferredDisplayModeId=target.id}
}
internal fun Main.restoreDisplay(){
 if(window.attributes.preferredDisplayModeId!=0)window.attributes=window.attributes.apply{preferredDisplayModeId=0}
}
