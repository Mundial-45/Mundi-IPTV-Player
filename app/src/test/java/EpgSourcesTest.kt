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
  assertEquals(listOf("https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz"),selectedFeeds(1 shl 6))
  assertEquals(listOf("https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz"),selectedFeeds(1 shl 7))
  assertEquals(8,selectedFeeds(255).distinct().size)
  assertEquals(guideFeeds.map{it.second},selectedFeeds(255))
 }
 @Test fun countries(){
  assertEquals("fr",feedCountry("https://free-epg.de/api/epg/fr.xml.gz"))
  assertEquals("es",feedCountry("https://free-epg.de/api/epg/es.xml.gz"))
  assertEquals("fr",feedCountry("https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz"))
  assertEquals("es",feedCountry("https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz"))
  assertEquals("es",feedCountry("https://www.open-epg.com/files/spain.xml.gz"))
  assertEquals("fr",feedCountry("https://www.open-epg.com/files/france.xml.gz"))
  assertEquals("es",feedCountry("https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz"))
  assertEquals("fr",feedCountry("https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz"))
  assertEquals(8,guideFeeds.size)
  assertEquals("FR · Free EPG",guideFeeds[0].first)
  assertEquals("ES · Free EPG",guideFeeds[1].first)
  assertEquals("FR · EPGShare01",guideFeeds[2].first)
  assertEquals("ES · EPGShare01",guideFeeds[3].first)
  assertEquals("ES · Open EPG",guideFeeds[4].first)
  assertEquals("FR · Open EPG",guideFeeds[5].first)
  assertEquals("ES · dobleM",guideFeeds[6].first)
  assertEquals("FR · XMLTV FR",guideFeeds[7].first)
  assertEquals("https://free-epg.de/api/epg/fr.xml.gz",guideFeeds[0].second)
  assertEquals("https://free-epg.de/api/epg/es.xml.gz",guideFeeds[1].second)
  assertEquals("https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz",guideFeeds[2].second)
  assertEquals("https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz",guideFeeds[3].second)
  assertEquals("https://www.open-epg.com/files/spain.xml.gz",guideFeeds[4].second)
  assertEquals("https://www.open-epg.com/files/france.xml.gz",guideFeeds[5].second)
 }
 @Test fun overlappingProgrammesKeepFirstFeed(){
  val first=listOf(
   "Mega.es" to "19:45-20:40",
   "La1.es" to "21:00-22:00"
  )
  val second=listOf(
   "Mega.es" to "19:55-20:45",
   "Telecinco.es" to "22:00-23:00"
  )
  val kept=programmesWithoutOverlap(listOf(first,second))
  assertEquals(listOf("Mega.es" to "19:45-20:40","La1.es" to "21:00-22:00","Telecinco.es" to "22:00-23:00"),kept)
  assertEquals(1,kept.count{it.first.equals("Mega.es",true)})
  val loaded=hashSetOf<String>()
  rememberLoadedChannels(loaded,first.map{it.first})
  assertTrue(skipLoadedProgramme("mega.es",loaded))
  assertFalse(skipLoadedProgramme("Telecinco.es",loaded))
 }
}
