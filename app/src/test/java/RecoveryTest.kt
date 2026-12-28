package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class RecoveryTest {
 @Test fun instantTs(){
  assertTrue(tsStarved(true,100,1200,0))
  assertFalse(tsStarved(true,100,900,0))
  assertFalse(tsStarved(true,100,2500,1000))
  assertFalse(tsStarved(false,100,2500,0))
  assertEquals(0L,recoveryWait(NEXTLIB,true,2,0))
  assertEquals(500L,recoveryWait(NEXTLIB,true,2,1))
  assertEquals(4000L,recoveryWait(0,true,2,0))
 }
 @Test fun growingBuffer(){
  val w=BufferProgress(10000L)
  assertFalse(w.expired(0,true,0))
  assertFalse(w.expired(9000,true,500))
  assertFalse(w.expired(11000,true,500))
  assertTrue(w.expired(19000,true,500))
  assertFalse(w.expired(20000,false,0))
  assertFalse(w.expired(21000,true,0))
  assertFalse(w.expired(30000,true,500))
  assertFalse(w.expired(39000,true,900))
  assertTrue(w.expired(41000,true,1250))
 }
 @Test fun nextLibRecovery(){
  for(code in listOf("VIDEO","AUDIO","BUFFER","LIVE · EOF"))assertTrue(restartDefaultDecoder(NEXTLIB,true,code))
  assertFalse(restartDefaultDecoder(NEXTLIB,true,"DECODING_FAILED"))
  assertFalse(restartDefaultDecoder(NEXTLIB,false,"AUDIO"))
  assertFalse(restartDefaultDecoder(0,true,"VIDEO"))
  assertEquals("1920×1080",resolutionText(1920,1080))
  assertEquals("",resolutionText(0,720))
  assertEquals(NavPane.SIDEBAR,livePanelHorizontalTarget(NavPane.CATEGORIES,true,true,false))
 }
 @Test fun startupLimit(){
  val w=PositionWatch(200,5000,10000)
  assertFalse(w.expired(5199,false,false,0))
  assertTrue(w.expired(5200,false,false,0))
 }
 @Test fun pauseAndResume(){
  val w=PositionWatch(0,5000,10000)
  assertFalse(w.expired(1000,true,false,1200))
  assertFalse(w.expired(20000,true,true,1200))
  assertFalse(w.expired(29000,true,false,1200))
  assertFalse(w.expired(30000,true,false,1500))
  assertTrue(w.expired(40000,true,false,1500))
 }
 @Test fun liveFreezeThresholdIsSevenSeconds(){
  val w=PositionWatch(0,5000,LIVE_FREEZE_MS)
  assertFalse(w.expired(1000,true,false,1200))
  assertFalse(w.expired(7999,true,false,1200))
  assertTrue(w.expired(8000,true,false,1200))
 }
 @Test fun cappedDelay(){
  assertEquals(listOf(1000L,2000L,4000L,8000L,16000L,16000L),(0..5).map{retryDelay(it,0)})
  assertEquals(500L,retryDelay(7,1))
 }
}

class ControlsTest {
 @Test fun retrySettingPreservesPriorCounts(){
  assertEquals(listOf(0,1,2,3,5,8),(0..5).map{choice("retries",it)})
  for(n in 0..30)assertEquals(n,choice("retries",storedChoice("retries",n)))
  assertEquals(3,choice("retries",-1))
 }
 @Test fun liveKeys(){
  assertTrue(listOf(9,11,12,21,22,39,44).all(::transportAction))
  assertFalse(listOf(1,2,3,5,10,20,23).any(::transportAction))
  assertEquals(shortNames.indices.toSet(),heldKeys.toSet())
  assertEquals(listOf(-1,0,1),listOf(.1f,.5f,.9f).map(::tapChannel))
 }
}
