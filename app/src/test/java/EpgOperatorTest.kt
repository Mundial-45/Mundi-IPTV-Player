package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgOperatorTest {
 private val guide=listOf(
  XmltvGuideChannel("Nat.Geo.Abu.Dhabi.HD.ae",listOf("Nat Geo Abu Dhabi HD")),
  XmltvGuideChannel("ar:.ناشيونال.ae",listOf("ar: ناشيونال")),
  XmltvGuideChannel("en:.National.Geographic.Abu.Dhabi.ae",listOf("en: National Geographic Abu Dhabi")))
 @Test fun operatorEntryReplacesThePlainOne(){
  val live=listOf(LiveEpgChannel("1","AR| ABU DHABI NATIONAL GEO HD","AR: Docs","Nat.Geo.Abu.Dhabi.HD.ae",false))
  val links=linkEpgChannels(live,guide,null)
  assertEquals(listOf("en:.National.Geographic.Abu.Dhabi.ae"),links.map{it.xmltvId})
  assertEquals(setOf("en:.national.geographic.abu.dhabi.ae"),guideAllowedIds(live,links,guide))
 }
}
