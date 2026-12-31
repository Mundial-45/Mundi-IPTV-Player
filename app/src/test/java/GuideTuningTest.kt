package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class GuideTuningTest {
 private fun channel(id:String)=LiveEpgChannel(id,"AR| 2M MONDE","AR","",false)
 @Test fun chosenGuideHidesTheChannelFromTheOthers(){
  val live=listOf(channel("1"),channel("2"))
  assertEquals(listOf("2"),feedChannels(live,mapOf("1" to "10"),"8").map{it.id})
  assertEquals(listOf("1","2"),feedChannels(live,mapOf("1" to "10"),"10").map{it.id})
 }
 @Test fun correctionsReadAsHoursOrMinutes(){
  assertEquals("−3 h",shiftText(-180))
  assertEquals("+30 min",shiftText(30))
  assertEquals("0 h",shiftText(0))
 }
}
