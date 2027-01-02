@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

// Sound settings.
internal fun Main.tone(i:Int)=if(i<7)presets[i] else Tone(List(10){prefs.getInt("eq$it",0)},prefs.getInt("ratio",2).toDouble(),prefs.getInt("balance",0))
internal fun Main.audio(){
 if(player!=null && cleanAudio){
  message(tr("Efectos omitidos en modo compatible|Effects bypassed in compatibility mode|Effets désactivés en mode compatible|التأثيرات معطلة في وضع التوافق"))
  return
 }
 menu("PCM · "+w[6],listOf("Normal")+w.subList(24,31)){i->
  fun applyTone(){
   val next=tone(i)
   val dsp=activeDsp
   val wasNeutral=(dsp?.tone ?: presets.first())==presets.first()
   dsp?.tone=next
   val id=current
   if(id.isEmpty())prefs.edit().putInt("tone",i).apply()
   else scope.launch(Dispatchers.IO){db.exec("UPDATE media SET tone=? WHERE id=?",i,id)}
   if((activeReader==TIVI || activeReader==OTTN) && player!=null && wasNeutral!=(next==presets.first())){
    val id=current
    if(id.isNotEmpty())play(id,forcedEngine=activeReader)
   }else if(dsp!=null && player!=null && !cleanAudio && wasNeutral!=(next==presets.first())) reconfigureDsp()
  }
  if(i!=7)applyTone() else {
   val b=box()
   val sliders=(0..11).map{n->
    val key=when(n){10->"balance";11->"ratio";else->"eq$n"}
    val offset=when(n){10->100;11->-1;else->12}
    val t=TextView(this)
    b.addView(t)
    val name=when(n){10->w[31];11->"DRC";else->"${(31.25*(1 shl n)).toInt()} Hz"}
    val bar=SeekBar(this).apply{
     max=if(n==11)7 else 2*offset
     isFocusable=true
     progress=prefs.getInt(key,if(n==11)2 else 0)+offset
     t.text="$name    ${progress-offset}"
     setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
      override fun onProgressChanged(s:SeekBar,p:Int,user:Boolean){t.text="$name    ${p-offset}"}
      override fun onStartTrackingTouch(s:SeekBar){}
      override fun onStopTrackingTouch(s:SeekBar){}
     })
     b.addView(this)
    }
    val save = {edit:SharedPreferences.Editor->edit.putInt(key,bar.progress-offset)}
    save
   }
   AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(b)}).setPositiveButton(w[21]){_,_->
    val edit=prefs.edit()
    sliders.forEach{it(edit)}
    edit.apply()
    applyTone()
   }.show()
  }
 }
}
