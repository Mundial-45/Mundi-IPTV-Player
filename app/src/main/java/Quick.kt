package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.*
import android.widget.*

val quickTitle get()=tr("Acciones rápidas|Quick actions|Actions rapides|إجراءات سريعة")
val diagnosticsTitle get()=tr("Diagnóstico|Diagnostics|Diagnostic|التشخيص")

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.wheel(){
 val p=player?:return
 val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen)
 val wheel=FrameLayout(this)
 dialog.setContentView(wheel)
 dialog.window?.setBackgroundDrawable(ColorDrawable(0x70000000))
 val metrics=resources.displayMetrics
 val radius=minOf(dp(148),metrics.widthPixels/2-dp(42),metrics.heightPixels/2-dp(32))
 val actions=listOf<Pair<String,()->Unit>>(
  "CH +" to {zap(1)}, "⚙" to {settings()}, "☰" to {controls()},
  "▦" to {timetable();Unit}, "CH −" to {zap(-1)}, "★" to {browse();select(2)},
  "↶" to {browse();select(3)}, "▤" to {browse()}, (if(isLive())"☷" else if(p.isPlaying)"Ⅱ" else "▶") to {if(isLive())livePanel() else if(p.isPlaying)p.pause() else p.play()})
 val labels=listOf("CH +",settingsTitle,w[32],w[7],"CH −",w[2],w[3],w[0],if(isLive())w[0] else remoteActions[9])
 actions.forEachIndexed{i,(symbol,run)->
  val angle=i*Math.PI/4
  val x=if(i==8)0 else (Math.sin(angle)*radius).toInt()
  val y=if(i==8)0 else (-Math.cos(angle)*radius).toInt()
  val b=tab(symbol){dialog.dismiss();run()}.apply{
   setPadding(0,0,0,0)
   contentDescription=labels[i]
   tooltipText=labels[i]
   textSize=18f
   translationX=x.toFloat()
   translationY=y.toFloat()
  }
  wheel.addView(b,FrameLayout.LayoutParams(minOf(dp(76),radius*2/3),dp(48),Gravity.CENTER))
 }
 dialog.show()
 wheel.getChildAt(8).requestFocus()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.diagnostics(){
 val p=player
 val report=buildList{
  add("Mundi "+packageManager.getPackageInfo(packageName,0).versionName)
  add("Android API "+android.os.Build.VERSION.SDK_INT+" · "+android.os.Build.SUPPORTED_ABIS.joinToString())
  val metrics=resources.displayMetrics
  add("${metrics.widthPixels} × ${metrics.heightPixels} · ${metrics.densityDpi} dpi")
  if(p!=null){
   p.videoFormat?.let{add("${it.sampleMimeType} · ${it.width} × ${it.height}")}
   add(readerNames[activeReader]+" · "+decoderName)
   p.audioFormat?.let{add("${it.sampleMimeType} · ${it.sampleRate} Hz · ${it.channelCount} ch")}
   p.videoDecoderCounters?.let{it.ensureUpdated();add("Video ▶ ${it.renderedOutputBufferCount} · ↓ ${it.droppedBufferCount}")}
   p.audioDecoderCounters?.let{it.ensureUpdated();add("Audio ▶ ${it.renderedOutputBufferCount}")}
   add("Buffer · ${p.totalBufferedDuration} ms")
   p.playerError?.let{add(it.errorCodeName)}
  }
  if(lastMpvAbi.isNotBlank())add(lastMpvAbi)
  if(lastVlcAbi.isNotBlank())add(lastVlcAbi)
  exitDetails().takeIf{it.isNotBlank()}?.let{add(it)}
  ErrorLog.read().takeIf{it.isNotBlank()}?.let{add("\n"+tr("Registro|Log|Journal|السجل")+"\n"+it)}
 }.joinToString("\n")
 android.app.AlertDialog.Builder(this).setTitle(diagnosticsTitle).setMessage(report).setPositiveButton("OK",null)
  .setNegativeButton(tr("Borrar registro|Clear log|Effacer le journal|مسح السجل")){_,_->ErrorLog.clear()}
  .setNeutralButton(android.R.string.copy){_,_->
   getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Mundi",report))
  }.show()
}
