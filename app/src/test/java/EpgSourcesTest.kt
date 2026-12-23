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
}
