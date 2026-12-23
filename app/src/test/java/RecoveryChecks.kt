package com.mundi.iptvplayer
import org.junit.Test
import org.junit.Assert.*
class RecoveryChecks {
 @Test fun budget(){
  assertEquals(2,retriesUsed(2,0,500_000))
  assertEquals(2,retriesUsed(2,1_000,20_000))
  assertEquals(0,retriesUsed(2,1_000,61_000))
 }
 @Test fun refresh(){
  val modes=listOf(Refresh(1,60f),Refresh(2,50f),Refresh(3,23.976f),Refresh(4,24f))
  assertEquals(2,refreshFor(25f,modes)?.id)
  assertEquals(1,refreshFor(59.94f,modes)?.id)
  assertEquals(3,refreshFor(23.976f,modes)?.id)
  assertNull(refreshFor(-1f,modes))
  assertNull(refreshFor(Float.NaN,modes))
  assertNull(refreshFor(25f,listOf(Refresh(1,60f))))
 }
 @Test fun edge(){
  val edge=LiveEdge()
  assertFalse(edge.rejoin(false,RESILIENT))
  assertFalse(edge.rejoin(true,0))
  repeat(3){assertTrue(edge.rejoin(true,RESILIENT))}
  assertFalse(edge.rejoin(true,RESILIENT))
 }
}

class BarChecks{
 @Test fun edges(){
  fun image(top:Int,bottom:Int)=IntArray(96*54){if(it/96 in top until 54-bottom)0xffffff else 0}
  assertEquals(6,blackRows(image(6,6),96,54))
  assertNull(blackRows(image(4,8),96,54))
  assertEquals(0,blackRows(image(0,0),96,54))
  assertNull(blackRows(IntArray(96*54),96,54))
 }
}
