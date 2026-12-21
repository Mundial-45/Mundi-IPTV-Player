package com.mundi.iptvplayer

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Render(context:Context,val dsp:Dsp):DefaultRenderersFactory(context) {
 override fun buildAudioSink(context:Context,enableFloatOutput:Boolean,enableAudioTrackPlaybackParams:Boolean)=
  DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(dsp)).build()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Dsp:BaseAudioProcessor() {
 @Volatile var tone=presets.first()
 private var voice:Voice?=null
 override fun onConfigure(input:AudioFormat):AudioFormat =
  if(input.encoding==C.ENCODING_PCM_16BIT && input.channelCount in listOf(1,2,6,8))
   AudioFormat(input.sampleRate,2,input.encoding) else AudioFormat.NOT_SET
 override fun onFlush(){voice=null}
 override fun queueInput(input:ByteBuffer) {
  val n=inputAudioFormat.channelCount
  val t=tone
  if(n==2 && t==presets.first()) {
   replaceOutputBuffer(input.remaining()).put(input).flip()
   return
  }
  val fx=voice?.takeIf{it.tone==t} ?: Voice(inputAudioFormat.sampleRate,t).also{voice=it}
  val out=replaceOutputBuffer(input.remaining()/n*2)
  while(input.remaining()>=2*n) {
   var l=input.short.toDouble()
   var r=if(n==1) l else input.short.toDouble()
   if(n>=6) {
    val center=input.short*(if(t.ratio>2) 1.2 else .707)
    val bass=input.short*.2
    l=(l+center+bass+input.short*.6+(if(n==8) input.getShort(input.position()+2)*.4 else 0.0))*.45
    r=(r+center+bass+input.short*.6+(if(n==8) input.getShort(input.position()+2)*.4 else 0.0))*.45
    if(n==8) input.position(input.position()+4)
   }
   fx.frame(l,r)
   out.putShort(fx.l).putShort(fx.r)
  }
  out.flip()
 }
}
