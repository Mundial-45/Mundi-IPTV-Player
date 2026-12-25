package com.mundi.iptvplayer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class DspTest {
 private fun pcm(channels:Int,frames:Int,fill:(Int,Int)->Short= { _,_ -> 1000 }):ByteBuffer {
  val buf=ByteBuffer.allocate(frames*channels*2).order(ByteOrder.nativeOrder())
  repeat(frames){f->repeat(channels){c->buf.putShort(fill(f,c))}}
  buf.flip()
  return buf
 }
 private fun configured(channels:Int,tone:Tone=presets.first()):Dsp {
  val dsp=Dsp()
  dsp.tone=tone
  dsp.configure(AudioFormat(48000,channels,C.ENCODING_PCM_16BIT))
  dsp.flush()
  return dsp
 }
 @Test fun neutralStereoBypassesProcessor(){
  val dsp=Dsp()
  dsp.tone=presets.first()
  val output=dsp.configure(AudioFormat(48000,2,C.ENCODING_PCM_16BIT))
  assertEquals(AudioFormat.NOT_SET,output)
  assertFalse(dsp.isActive)
 }
 @Test fun processedStereoStaysActive(){
  val dsp=configured(2,presets[1])
  assertTrue(dsp.isActive)
  dsp.queueInput(pcm(2,8))
  val out=dsp.output
  assertEquals(8*4,out.remaining())
 }
 @Test fun monoAndSurroundDownmixWithoutOverflow(){
  for(channels in listOf(1,6,8)){
   val dsp=configured(channels,presets.first())
   assertTrue("channels $channels",dsp.isActive)
   dsp.queueInput(pcm(channels,4){_,c->(1000+c*10).toShort()})
   val out=dsp.output
   assertEquals("channels $channels",4*4,out.remaining())
  }
 }
 @Test fun sevenOneReadsEveryChannelWithoutIndexError(){
  val dsp=configured(8,presets[2])
  val input=pcm(8,3){frame,channel->((frame+1)*100+channel).toShort()}
  dsp.queueInput(input)
  assertEquals(0,input.remaining())
  assertEquals(3*4,dsp.output.remaining())
 }
 @Test fun partialFramesAreIgnored(){
  val dsp=configured(8,presets[1])
  val partial=ByteBuffer.allocate(10).order(ByteOrder.nativeOrder())
  repeat(5){partial.putShort(12)}
  partial.flip()
  dsp.queueInput(partial)
  assertFalse(dsp.output.hasRemaining())
  dsp.queueInput(pcm(8,2))
  assertEquals(8,dsp.output.remaining())
 }
 @Test fun independentInstancesDoNotShareTone(){
  val first=Dsp()
  val second=Dsp()
  first.tone=presets[1]
  assertEquals(presets.first(),second.tone)
  first.configure(AudioFormat(48000,2,C.ENCODING_PCM_16BIT))
  second.configure(AudioFormat(48000,2,C.ENCODING_PCM_16BIT))
  assertTrue(first.isActive)
  assertFalse(second.isActive)
 }
 @Test fun unusualSampleRatesDoNotThrow(){
  for(rate in listOf(-1,0,1,8000,96000,192000)){
   val voice=Voice(rate,presets[2])
   voice.frame(1200.0,-800.0)
   assertTrue(voice.l.toInt() in -32768..32767)
   assertTrue(voice.r.toInt() in -32768..32767)
  }
 }
}
