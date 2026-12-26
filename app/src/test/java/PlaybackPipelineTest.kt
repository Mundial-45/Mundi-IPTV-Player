package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class PlaybackPipelineTest {
 @Test fun liveFreezeWatchFiresAfterSevenSecondsWithoutProgress(){
  val watch=FreezeWatch()
  assertFalse(watch.tick(0,true,false,10))
  assertFalse(watch.tick(6999,true,false,10))
  assertTrue(watch.tick(7000,true,false,10))
 }
 @Test fun liveFreezeWatchIgnoresPauseZapAndAdvance(){
  val watch=FreezeWatch()
  assertFalse(watch.tick(0,true,false,1))
  assertFalse(watch.tick(8000,true,true,1))
  assertFalse(watch.tick(9000,false,false,1))
  assertFalse(watch.tick(10000,true,false,2))
  assertFalse(watch.tick(16999,true,false,2))
  assertTrue(watch.tick(17000,true,false,2))
 }
 @Test fun frameWatchUsesSevenTicksWhenNotBuffering(){
  val watch=FrameWatch(20,7)
  assertFalse(watch.tick(true,false,true,4))
  repeat(6){assertFalse(watch.tick(true,false,true,4))}
  assertTrue(watch.tick(true,false,true,4))
  val buffering=FrameWatch(10,7)
  assertFalse(buffering.tick(true,true,true,4))
  repeat(9){assertFalse(buffering.tick(true,true,true,4))}
  assertTrue(buffering.tick(true,true,true,4))
 }
 @Test fun liveBuffersHoldEnoughForHdTs(){
  val fast=loadPlan(true,true,FAST,12,true)
  assertEquals(800,fast.bufferForPlaybackMs)
  assertEquals(2500,fast.bufferForPlaybackAfterRebufferMs)
  assertEquals(5000,fast.minBufferMs)
  assertEquals(12000,fast.maxBufferMs)
  assertEquals(12*1024*1024,fast.targetBufferBytes)
  val standard=loadPlan(true,false,0,0,false)
  assertEquals(1000,standard.bufferForPlaybackMs)
  assertEquals(16000,standard.maxBufferMs)
  assertEquals(20*1024*1024,standard.targetBufferBytes)
  assertEquals(12,liveBufferSeconds(0,true))
  assertEquals(16,liveBufferSeconds(0,false))
  assertEquals(20,liveBufferSeconds(20,true))
 }
 @Test fun vlcAndMpvPreferHardwareCopyAndSurfaceLoad(){
  assertEquals(12000,vlcCacheMs(0,true,true))
  assertTrue(vlcLiveOptions(12000,true,false,0).contains("--no-drop-late-frames"))
  assertTrue(vlcLiveOptions(12000,true,false,0).contains("--avcodec-hw=any"))
  assertTrue(vlcLiveOptions(12000,true,true,0).contains("--avcodec-hw=none"))
  assertEquals("mediacodec-copy,mediacodec",mpvHwdec(false,0))
  assertEquals("no",mpvHwdec(true,0))
  assertEquals("no",mpvHwdec(false,1))
  assertFalse(mpvCanLoad(false,false))
  assertFalse(mpvCanLoad(true,true))
  assertTrue(mpvCanLoad(true,false))
  assertEquals(16,mpvCacheSeconds(0,true,false))
 }
 @Test fun freezeTokenPrefersRenderedFrames(){
  assertEquals(42L,freezeProgressToken(42,9000))
  assertEquals(9000L,freezeProgressToken(-1,9000))
  assertEquals(188*8000,tsTimestampSearchBytes())
 }
}
