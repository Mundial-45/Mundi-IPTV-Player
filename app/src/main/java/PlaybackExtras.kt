package com.mundi.iptvplayer

import android.app.AlertDialog
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume

internal suspend fun Main.resumePoint(saved:Long):Long{
 if(saved<=0 || !enabled("resume"))return 0L
 if(!enabled("askResume"))return saved
 return suspendCancellableCoroutine{c->
  val dialog=AlertDialog.Builder(this).setTitle(w[42]+" · "+android.text.format.DateUtils.formatElapsedTime(saved/1000))
   .setPositiveButton(w[42]){_,_->if(c.isActive)c.resume(saved)}
   .setNegativeButton(remoteActions[44]){_,_->if(c.isActive)c.resume(0L)}
   .setOnCancelListener{c.cancel()}.show()
  c.invokeOnCancellation{window.decorView.post{dialog.dismiss()}}
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.previewOnFocus(index:Int){
 previewJob?.cancel()
 if(!enabled("focusPreview") || !enabled("preview") || !panel.isShown || mode!=0 || !list.hasFocus())return
 val id=items.getOrNull(index)?.get(0)?:return
 if(id==current && player!=null)return
 previewJob=scope.launch{
  delay(850)
  if(panel.isShown && hasWindowFocus() && list.hasFocus() && mode==0 && items.getOrNull(list.selectedItemPosition)?.get(0)==id){
   val engine=listOf(0,FAST,CLASSIC,RESILIENT)[opt("previewReader")]
   play(id,forcedEngine=engine,previewOnly=true)
  }
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.pictureEffects(){
 val target=video.videoSurfaceView?:return
 val height=target.height
 val width=target.width
 if(height==0 || width==0)return
 val scale=listOf(1f,1.05f,1.1f,1.2f,1.25f,1.5f)[opt("scale")]
 val crop=listOf(0,1,2,4,8,16)[opt("cropLines")]
 val lines=player?.videoSize?.height?.takeIf{it>2*crop}?:height.coerceAtLeast(2*crop+1)
 val ratio=if(enabled("forceWide"))16f*height/(9f*width) else 1f
 target.scaleX=scale*barZoom*ratio
 target.scaleY=scale*barZoom*lines/(lines-2*crop)
 val layer=video.overlayFrameLayout?:return
 val grain=opt("grain")
 if(grain==0){layer.background=null;layer.tag=null;return}
 if(layer.tag==grain)return
 val bitmap=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
 val noise=java.util.Random(27)
 for(y in 0..95)for(x in 0..95){
  val c=noise.nextInt(256)
  bitmap.setPixel(x,y,Color.argb(grain*12,c,c,c))
 }
 layer.background=BitmapDrawable(resources,bitmap).apply{setTileModeXY(Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)}
 layer.tag=grain
}
