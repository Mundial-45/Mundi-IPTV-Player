package com.mundi.iptvplayer
import org.junit.Test
import org.junit.Assert.*

class ProgrammeTest{
 @Test fun replayWindow(){
  assertNull(replayRange(0,1000,DAY_MS,1,0))
  assertNull(replayRange(9000,12000,5000,3,0))
  assertNull(replayRange(9000,8000,20000,3,0))
  assertEquals(2000L to 5000L,replayRange(3000,8000,6000,3,1000))
  assertEquals(3000L to 8000L,replayRange(3000,8000,10000,1,0))
 }
 @Test fun metadata(){
  assertEquals("2024 · 12+\n\nDemo",guideDetails("Demo","2024","12+"))
  assertEquals("Demo",guideDetails("Demo","",""))
 }
 @Test fun emptyTimeline(){
  assertEquals(4,timeSlots(0,HALF_HOUR*4).size)
  assertTrue(timeSlots(0,0).isEmpty())
  assertEquals("1000",timeSlots(0,1000).single()[1])
 }
}
