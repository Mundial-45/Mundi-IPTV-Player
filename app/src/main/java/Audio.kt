package com.mundi.iptvplayer

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class NextRender(context:Context,val dsp:Dsp):io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory(context) {
 override fun buildAudioSink(context:Context,enableFloatOutput:Boolean,enableAudioTrackPlaybackParams:Boolean)=
  DefaultAudioSink.Builder(context)
   .setEnableFloatOutput(enableFloatOutput)
   .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
   .setAudioProcessors(arrayOf(dsp))
   .build()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class TiviRender(context:Context,val dsp:Dsp?=null):io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory(context) {
 override fun buildAudioSink(context:Context,enableFloatOutput:Boolean,enableAudioTrackPlaybackParams:Boolean)=
  if(dsp==null) super.buildAudioSink(context,enableFloatOutput,enableAudioTrackPlaybackParams)
  else DefaultAudioSink.Builder(context)
   .setEnableFloatOutput(enableFloatOutput)
   .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
   .setAudioProcessors(arrayOf(dsp))
   .build()
 override fun buildVideoRenderers(
  context:Context,
  extensionRendererMode:Int,
  mediaCodecSelector:androidx.media3.exoplayer.mediacodec.MediaCodecSelector,
  enableDecoderFallback:Boolean,
  eventHandler:android.os.Handler,
  eventListener:androidx.media3.exoplayer.video.VideoRendererEventListener,
  allowedVideoJoiningTimeMs:Long,
  out:ArrayList<androidx.media3.exoplayer.Renderer>
 ){
  super.buildVideoRenderers(
   context,
   EXTENSION_RENDERER_MODE_OFF,
   mediaCodecSelector,
   enableDecoderFallback,
   eventHandler,
   eventListener,
   allowedVideoJoiningTimeMs,
   out
  )
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Dsp:BaseAudioProcessor() {
 @Volatile var tone=presets.first()
 private var voice:Voice?=null
 override fun onConfigure(input:AudioFormat):AudioFormat {
  if(input.encoding!=C.ENCODING_PCM_16BIT || input.channelCount !in listOf(1,2,6,8))
   return AudioFormat.NOT_SET
  if(input.channelCount==2 && tone==presets.first())
   return AudioFormat.NOT_SET
  return AudioFormat(input.sampleRate,2,input.encoding)
 }
 override fun onFlush(){voice=null}
 override fun queueInput(input:ByteBuffer) {
  val n=inputAudioFormat.channelCount
  if(n<=0)return
  val t=tone
  if(n==2 && t==presets.first()) {
   val remaining=input.remaining()
   if(remaining<=0)return
   replaceOutputBuffer(remaining).put(input).flip()
   return
  }
  val frames=input.remaining()/(2*n)
  if(frames<=0)return
  val fx=voice?.takeIf{it.tone==t} ?: Voice(inputAudioFormat.sampleRate,t).also{voice=it}
  val out=replaceOutputBuffer(frames*4)
  repeat(frames) {
   var l=input.short.toDouble()
   var r=if(n==1) l else input.short.toDouble()
   if(n>=6) {
    val center=input.short*(if(t.ratio>2) 1.2 else .707)
    val bass=input.short*.2
    val bl=input.short.toDouble()
    val br=input.short.toDouble()
    val sl=if(n==8) input.short.toDouble() else 0.0
    val sr=if(n==8) input.short.toDouble() else 0.0
    l=(l+center+bass+bl*.6+sl*.4)*.45
    r=(r+center+bass+br*.6+sr*.4)*.45
   }
   fx.frame(l,r)
   out.putShort(fx.l).putShort(fx.r)
  }
  out.flip()
 }
}
