package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgIdNameTest {
 @Test fun channelMatchesByIdWhenTheGuideNameIsArabic(){
  val links=linkEpgChannels(listOf(LiveEpgChannel("1","STC| ASHARQ DISCOVERY HD","AR: Docs","",false)),
   listOf(XmltvGuideChannel("AsharqDiscovery.sa@SD",listOf("الشرق ديسكفري"))),null)
  assertEquals(listOf("AsharqDiscovery.sa@SD"),links.map{it.xmltvId})
 }
}
