package com.mundi.iptvplayer

import android.graphics.Color
import android.view.*
import android.widget.*
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun errorCode(error:PlaybackException):String{
 val status=generateSequence<Throwable>(error){it.cause}.take(8)
  .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
 return if(status!=null)"HTTP $status" else error.errorCodeName.removePrefix("ERROR_CODE_")
}

internal fun failureTitle(code:String):String=when{
 code.contains("EOF")->tr("Fin de señal|Stream ended|Fin du flux|انتهى البث")
 code=="AUDIO"->tr("Audio detenido|Audio stalled|Audio interrompu|توقف الصوت")
 code=="STALL" || code=="VIDEO"->tr("Reproducción detenida|Playback stalled|Lecture bloquée|توقف التشغيل")
 code=="START" || code=="BUFFER" || "TIMEOUT" in code || "-110" in code->tr("Tiempo de espera agotado|Timed out|Délai dépassé|انتهت المهلة")
 "DECOD" in code || "FORMAT" in code || "-1010" in code->tr("Formato o decodificador|Format or decoder|Format ou décodeur|التنسيق أو فك الترميز")
 "NETWORK" in code || "-1004" in code->tr("Error de red|Network error|Erreur réseau|خطأ في الشبكة")
 code=="VLC"->tr("VLC no pudo reproducir la señal|VLC could not play the stream|Échec de lecture VLC|تعذر التشغيل عبر VLC")
 else->tr("Error de reproducción|Playback error|Erreur de lecture|خطأ في التشغيل")
}

internal fun Main.clearNotice(){
 notice?.let{(it.parent as? ViewGroup)?.removeView(it)}
 notice=null
 retryChannel=null
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.liveError(id:String,engine:Int,code:String,attempt:Int,limit:Int){
 ErrorLog.add("ERROR",logName,readerNames[engine],logKind,code,"intento $attempt/$limit")
 clearBanner()
 clearNotice()
 val reader=alternative as? ReaderDialog
 val parent=reader?.window?.findViewById<FrameLayout>(android.R.id.content)?:video.parent as FrameLayout
 if(reader==null){
  video.hideController()
  video.setShowBuffering(androidx.media3.ui.PlayerView.SHOW_BUFFERING_NEVER)
 }else reader.spinner?.visibility=View.GONE
 val retry=if(attempt<limit)tr("Reintentando|Retrying|Nouvelle tentative|إعادة المحاولة")+" "+(attempt+1)+"/"+limit
 else tr("Vuelve a elegir el canal|Select the channel again|Resélectionnez la chaîne|اختر القناة مجددًا")
 val label=failureTitle(code)
 val action={
  if(current==id){
   if(reader==null && player!=null)release()
   play(id,forcedEngine=engine)
  }
 }
 retryChannel=action
 if(readerBusy() || panel.isShown)return
 notice=TextView(this).apply{
  tag="live-error"
  text="$label  ·  $code\n$retry"
  textSize=13f
  setTextColor(Color.WHITE)
  setBackgroundColor(0x70081321.toInt())
  setPadding(dp(18),dp(10),dp(18),dp(10))
  accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
  isClickable=false
  isFocusable=false
  parent.addView(this,FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply{bottomMargin=dp(12)})
  postDelayed({
   if(notice===this){parent.removeView(this);notice=null}
  },3000)
 }
}
