package com.mundi.iptvplayer

import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class LivePlaybackTest {
 @Test fun quickTuneOnlyChangesNextLibLiveStartup(){
  for(low in listOf(true,false)){
   val normal=loadPlan(true,false,NEXTLIB,12,low)
   assertEquals(1000,normal.bufferForPlaybackMs)
   assertEquals(normal.copy(bufferForPlaybackMs=350),loadPlan(true,false,NEXTLIB,12,low,true))
   assertEquals(900,loadPlan(false,false,NEXTLIB,12,low,true).bufferForPlaybackMs)
   assertEquals(1000,loadPlan(true,false,CLASSIC,12,low,true).bufferForPlaybackMs)
  }
 }
 private fun key(
  engine:Int=FAST,
  clean:Boolean=false,
  live:Boolean=true,
  movie:Boolean=false,
  archive:Boolean=false
 )=PlayerReuseKey(engine,clean,false,false,false,true,0,0,1,movie,false,live,archive)

 @Test fun reuseOnlyWarmLiveSessions(){
  val active=key()
  assertFalse(canReuseLivePlayer(active,key(),0,true,false))
  assertFalse(canReuseLivePlayer(active,key(),1,true,false))
  assertFalse(canReuseLivePlayer(active,key(engine=CLASSIC),0,true,false))
  assertFalse(canReuseLivePlayer(active,key(clean=true),0,true,false))
  assertFalse(canReuseLivePlayer(active,key(live=false,movie=true),0,true,false))
  assertFalse(canReuseLivePlayer(active,key(archive=true,live=false),0,true,false))
  assertFalse(canReuseLivePlayer(null,key(),0,true,false))
  assertFalse(canReuseLivePlayer(active,key(),0,false,false))
  assertFalse(canReuseLivePlayer(active,key(),0,true,true))
 }
 @Test fun liveLoadPlanKeepsTclBuffersSmall(){
  val fast=loadPlan(true,true,FAST,8,true)
  assertEquals(800,fast.bufferForPlaybackMs)
  assertEquals(2500,fast.bufferForPlaybackAfterRebufferMs)
  assertEquals(5000,fast.minBufferMs)
  assertEquals(12000,fast.maxBufferMs)
  assertEquals(12*1024*1024,fast.targetBufferBytes)
  assertTrue(fast.live)
  val standard=loadPlan(true,false,0,12,false)
  assertEquals(1000,standard.bufferForPlaybackMs)
  assertEquals(2500,standard.bufferForPlaybackAfterRebufferMs)
  assertEquals(5000,standard.minBufferMs)
  assertEquals(16000,standard.maxBufferMs)
  assertEquals(20*1024*1024,standard.targetBufferBytes)
  val vod=loadPlan(false,false,0,12,false)
  assertEquals(3000,vod.minBufferMs)
  assertEquals(900,vod.bufferForPlaybackMs)
  assertFalse(vod.live)
 }
 @Test fun tsFlagsAndHlsFallbackStaySafe(){
  val flags=tsExtractorFlags()
  assertTrue(flags and DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS != 0)
  assertTrue(flags and DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES != 0)
  assertTrue(flags and DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS != 0)
  assertTrue(tsHint("https://example.invalid/live/1.ts"))
  assertTrue(tsHint("http://example.invalid/ch.MTS?token=1"))
  assertFalse(tsHint("https://example.invalid/live/1.m3u8"))
  assertFalse(allowHlsContainerFallback("https://example.invalid/live/1.ts",false,false))
  assertFalse(allowHlsContainerFallback("https://example.invalid/live/1.m3u8",false,true))
  assertTrue(allowHlsContainerFallback("https://example.invalid/live/1",false,false))
  assertFalse(allowHlsContainerFallback("https://example.invalid/live/1",true,false))
  assertTrue(decoderOrSinkFailure(4001))
  assertTrue(decoderOrSinkFailure(4005))
  assertTrue(decoderOrSinkFailure(5001))
  assertTrue(decoderOrSinkFailure(5002))
  assertFalse(decoderOrSinkFailure(2001))
 }
}
