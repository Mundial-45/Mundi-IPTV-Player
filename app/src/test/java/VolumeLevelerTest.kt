package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class VolumeLevelerTest {
 @Test fun noticeConfirmsAndThrottles(){
  val gate=GainNoticeGate()
  assertNull(gate.read(2.0,1000))
  assertEquals(6,gate.read(2.0,2000))
  assertNull(gate.read(2.0,3000))
  assertNull(gate.read(.5,4000))
  assertNull(gate.read(.5,5000))
  assertEquals(-6,gate.read(.5,10000))
  assertNull(gate.read(0.0,11000))
  assertNull(gate.read(1.0,12000))
 }
 @Test fun convergesAndLimits(){
  for(rate in listOf(44100,48000)){
   val level=VolumeLeveler(rate)
   fun run(x:Double,seconds:Int=3):Double{
    var y=0.0
    repeat(rate*seconds){y=x*level.scale(x,x,true,0)}
    return y
   }
   assertEquals(4100.0,run(1300.0),60.0)
   assertTrue(level.scale(-32768.0,200.0,true,12)*32768<=31001)
   // After the first seconds the correction is slow: a louder passage is not flattened at once.
   assertTrue(run(14000.0,1)>8000.0)
   assertEquals(4100.0,run(14000.0,30),60.0)
   assertEquals(20.0,run(20.0),1.0)
   assertEquals(0.0,run(0.0),0.0)
  }
 }
 @Test fun manualGain(){
  val level=VolumeLeveler(48000)
  assertEquals(1.0,level.scale(200.0,-100.0,false,0),0.0001)
  assertEquals(2.0,level.scale(200.0,-100.0,false,6),.01)
  assertEquals(.5,level.scale(200.0,-100.0,false,-6),.01)
 }
}
