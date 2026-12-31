package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgIdNameTest {
 @Test fun arabicChannelSkipsTheEuropeanVersion(){
  val links=linkEpgChannels(listOf(LiveEpgChannel("1","OSN| DISCOVERY ID FHD","AR: Docs","",false)),
   listOf(XmltvGuideChannel("InvestigationDiscoveryEurope.us@SD",listOf("Discovery ID")),
    XmltvGuideChannel("InvestigationDiscovery.uk@SD",listOf("Discovery IDX HD"))),null)
  assertEquals(listOf("InvestigationDiscovery.uk@SD"),links.map{it.xmltvId})
 }
 @Test fun channelMatchesByIdWhenTheGuideNameIsArabic(){
  val links=linkEpgChannels(listOf(LiveEpgChannel("1","STC| ASHARQ DISCOVERY HD","AR: Docs","",false)),
   listOf(XmltvGuideChannel("AsharqDiscovery.sa@SD",listOf("الشرق ديسكفري"))),null)
  assertEquals(listOf("AsharqDiscovery.sa@SD"),links.map{it.xmltvId})
 }
}
