package com.mundi.iptvplayer

import org.junit.Test
import org.junit.Assert.*

class EpgSourcesTest {
 @Test fun paths(){
  assertEquals("https://m3u4u.com/xml/m3u%2Fabc?key=m3u+%26",deriveGuide("https://m3u4u.com/m3u/m3u%2Fabc?key=m3u+%26"))
  assertEquals("http://demo.invalid:80/list.xml.gz",deriveGuide("http://demo.invalid:80/list.M3U8.gz"))
  assertNull(deriveGuide("https://demo.invalid/list?key=m3u"))
  assertNull(deriveGuide("content://demo/list.m3u"))
  assertEquals("https://demo.invalid/xmltv.php?username=a&password=b%26",deriveGuide("https://demo.invalid/get.php?username=a&password=b%26&type=m3u_plus"))
 }
 @Test fun selection(){
  assertTrue(selectedFeeds(0).isEmpty())
  assertEquals(6,selectedFeeds(63).distinct().size)
  assertEquals(listOf("https://free-epg.de/api/epg/es.xml.gz","https://www.open-epg.com/files/france.xml.gz"),selectedFeeds(34))
 }
 @Test fun countries(){
  assertEquals("fr",feedCountry("https://free-epg.de/api/epg/fr.xml.gz"))
  assertEquals("es",feedCountry("https://free-epg.de/api/epg/es.xml.gz"))
  assertEquals("fr",feedCountry("https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz"))
  assertEquals("es",feedCountry("https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz"))
  assertEquals("es",feedCountry("https://www.open-epg.com/files/spain.xml.gz"))
  assertEquals("fr",feedCountry("https://www.open-epg.com/files/france.xml.gz"))
  assertEquals(6,guideFeeds.size)
  assertEquals("FR · Free EPG",guideFeeds[0].first)
  assertEquals("ES · Free EPG",guideFeeds[1].first)
  assertEquals("FR · Open EPG",guideFeeds[5].first)
 }
}
