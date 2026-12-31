package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgCorrectionTest {
 private val arabic="https://raw.githubusercontent.com/iimnm/arabic-epg/output/guide.xml.gz"
 @Test fun onlyTheLateChannelsOfThatFeedMove(){
  assertEquals(-10800000L,feedCorrection(arabic,"AsharqDiscovery.sa@SD"))
  assertEquals(-10800000L,feedCorrection(arabic,"AsharqDocumentary.sa@SD"))
  assertEquals(0L,feedCorrection(arabic,"AsharqNews.sa@SD"))
  assertEquals(0L,feedCorrection("https://example.org/guide.xml","AsharqDiscovery.sa@SD"))
 }
}
