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
  assertEquals(guideFeeds.map{it.second},selectedFeeds(1023))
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
  assertEquals(10,guideFeeds.size)
  assertEquals("AR · Arabic EPG",guideFeeds[8].first)
  assertEquals("AR · EPGShare01",guideFeeds[9].first)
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
 @Test fun normalizeEmptyOrderKeepsAutoThenBitOrder(){
  val expected=listOf("auto")+guideFeeds.indices.map{it.toString()}
  assertEquals(expected,normalizeEpgOrder(""))
  assertEquals(expected,normalizeEpgOrder("   "))
  assertEquals(expected,defaultEpgOrder())
 }
 @Test fun normalizeCustomOrderMovesAutoAndAppendsMissingFeeds(){
  assertEquals(listOf("6","3","7","auto","0","1","2","4","5","8","9"),normalizeEpgOrder("6,3,7,auto"))
  assertEquals(listOf("auto","6","3","0","1","2","4","5","7","8","9"),normalizeEpgOrder("auto,6,3"))
  assertEquals(listOf("6","auto","3","0","1","2","4","5","7","8","9"),normalizeEpgOrder("6,auto,3"))
 }
 @Test fun normalizeIgnoresUnknownAndDuplicateTokens(){
  assertEquals(listOf("auto","6","0","1","2","3","4","5","7","8","9"),normalizeEpgOrder("foo,auto,99,auto,6,6,bar"))
  assertEquals("6,3,7,auto,0,1,2,4,5,8,9",encodeEpgOrder(listOf("6","3","7","auto")))
 }
 @Test fun orderedEnabledFeedsFollowCustomPriority(){
  val autoUrl="https://provider.example/xmltv.php?username=a&password=b"
  val order="6,3,7,auto"
  val mask=(1 shl 6) or (1 shl 3) or (1 shl 7)
  val enabled=orderedEnabledEpgFeeds(true,mask,order,autoUrl)
  assertEquals(listOf("6","3","7","auto"),enabled.map{it.key})
  assertEquals(listOf(
   "https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz",
   "https://epgshare01.online/epgshare01/epg_ripper_ES1.xml.gz",
   "https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz",
   autoUrl
  ),enabled.map{it.url})
  assertEquals(listOf(true,true,true,false),enabled.map{it.isPublicFeed})
  assertEquals(listOf("es","es","fr",null),enabled.map{it.country})
  val withoutAuto=orderedEnabledEpgFeeds(false,mask,order,autoUrl)
  assertEquals(listOf("6","3","7"),withoutAuto.map{it.key})
  assertTrue(withoutAuto.none{it.url==autoUrl})
  assertTrue(orderedEnabledEpgFeeds(true,mask,order,null).none{it.key=="auto"})
 }
 @Test fun laterFeedsFillGapsWithoutOverwritingOrDuplicating(){
  val live=listOf(
   LiveEpgChannel("1","Mega","ESPAÑA","Mega.es",false),
   LiveEpgChannel("2","Telecinco","ESPAÑA","Telecinco.es",false),
   LiveEpgChannel("3","Antena 3","ESPAÑA","Antena3.es",false)
  )
  val original=live.associate{it.id to it.epg}
  val loaded=hashSetOf<String>()
  val first=listOf("Mega" to "19:45-20:40")
  val kept=mutableListOf<Pair<String,String>>()
  val filledAfterFirst=hashSetOf<String>()
  for(row in first){
   if(skipLowerPriorityProgramme(row.first,loaded,filledEpgKeys(live,filledAfterFirst,original)))continue
   kept+=row
  }
  rememberLoadedChannels(loaded,first.map{it.first})
  val linked=live.map{if(it.id=="1")it.copy(epg="Mega") else it}
  filledAfterFirst+="1"
  rememberFilledEpgKeys(loaded,linked,filledAfterFirst,original)
  val filledKeys=filledEpgKeys(linked,filledAfterFirst,original)
  assertTrue("mega" in filledKeys)
  assertTrue("mega.es" in filledKeys)
  val second=listOf("Mega.es" to "19:55-20:45","Telecinco.es" to "22:00-23:00")
  val insertedSecond=mutableListOf<String>()
  for(row in second){
   if(skipLowerPriorityProgramme(row.first,loaded,filledKeys))continue
   kept+=row
   insertedSecond+=row.first
  }
  rememberLoadedChannels(loaded,insertedSecond)
  val afterSecond=linked.map{if(it.id=="2")it.copy(epg="Telecinco.es") else it}
  val filledAfterSecond=filledAfterFirst+ "2"
  rememberFilledEpgKeys(loaded,afterSecond,filledAfterSecond,original)
  val autoKeys=filledEpgKeys(afterSecond,filledAfterSecond,original)
  val auto=listOf("Mega.es" to "20:00-21:00","Telecinco.es" to "22:10-23:10","Antena3.es" to "21:00-22:00")
  for(row in auto){
   if(skipLowerPriorityProgramme(row.first,loaded,autoKeys))continue
   kept+=row
  }
  assertEquals(listOf("Mega" to "19:45-20:40","Telecinco.es" to "22:00-23:00","Antena3.es" to "21:00-22:00"),kept)
  assertEquals(1,kept.count{it.first.equals("Mega",true) || it.first.equals("Mega.es",true)})
  assertEquals(1,kept.count{it.first.equals("Telecinco.es",true)})
 }
 @Test fun disabledAutoExcludesAutomaticUrl(){
  val autoUrl="https://provider.example/xmltv.php?username=demo&password=secret"
  val feeds=orderedEnabledEpgFeeds(false,1 shl 6,"6,auto",autoUrl)
  assertEquals(listOf("https://raw.githubusercontent.com/davidmuma/EPG_dobleM/master/guiatv.xml.gz"),feeds.map{it.url})
  assertFalse(feeds.any{it.key=="auto" || it.url==autoUrl})
 }
 @Test fun nextGuideOnlyForChannelsStillWithoutOne(){
  assertFalse(feedNeeded("es",emptyList()))
  assertFalse(feedNeeded(null,emptyList()))
  assertFalse(feedNeeded("es",listOf("fr","fr")))
  assertTrue(feedNeeded("es",listOf("fr","es")))
  assertTrue(feedNeeded("es",listOf(null)))
  assertTrue(feedNeeded(null,listOf("fr")))
 }
}
