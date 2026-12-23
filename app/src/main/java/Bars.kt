package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import kotlinx.coroutines.*
import kotlin.math.*

// Measure only symmetrical letterboxing. Ignore fades, dark scenes and tiny borders.
internal fun blackRows(pixels:IntArray,width:Int,height:Int):Int?{
 fun lit(y:Int):Int{
  var count=0
  for(x in 0 until width){
   val color=pixels[y*width+x]
   if(maxOf(color shr 16 and 255,color shr 8 and 255,color and 255)>24)count++
  }
  return count
 }
 if((height/3 until 2*height/3).count{lit(it)>width/5}<height/8)return null
 val top=(0 until height).first{lit(it)>width/12}
 val bottom=(0 until height).first{lit(height-1-it)>width/12}
 if(abs(top-bottom)>1 || top>height/5)return null
 return min(top,bottom).takeIf{it>=2}?:0
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.measureBars(){
 barJob?.cancel()
 barZoom=1f
 pictureEffects()
 if(!enabled("autoCrop") || panel.visibility!=View.GONE)return
 val owner=player?:return
 val surface=video.videoSurfaceView as? SurfaceView?:return
 barJob=scope.launch{
  var last=-1
  repeat(6){
   delay(900)
   if(player!==owner || panel.visibility!=View.GONE)return@launch
   if(!surface.holder.surface.isValid || !owner.isPlaying)return@repeat
   val sample=Bitmap.createBitmap(96,54,Bitmap.Config.ARGB_8888)
   val result=CompletableDeferred<Int>()
   try{
    PixelCopy.request(surface,sample,{result.complete(it)},Handler(Looper.getMainLooper()))
   }catch(_:IllegalArgumentException){return@repeat}
   if(result.await()!=PixelCopy.SUCCESS)return@repeat
   val pixels=IntArray(96*54)
   sample.getPixels(pixels,0,96,0,0,96,54)
   sample.recycle()
   val rows=blackRows(pixels,96,54)?:return@repeat
   if(rows==last){
    barZoom=min(54f/(54-2*rows),1.35f)
    pictureEffects()
    return@launch
   }
   last=rows
  }
 }
}
