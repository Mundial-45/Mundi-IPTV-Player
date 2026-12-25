package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogoMatchTest {
 private val catalog=LogoMatch(sequenceOf(
  "spain/dmax-es.png",
  "spain/discovery-channel-es.png",
  "spain/disney-jr-es.png",
  "spain/national-geographic-es.png",
  "united-kingdom/discovery-channel-uk.png",
  "france/dmax-fr.png",
  "germany/dmax-de.png",
  "world-africa/africa-magic-epic-afr.png",
  "international/cnn-international-int.png"
 ))

 @Test fun leadingCountryPipe(){
  assertEquals("spain/dmax-es.png",catalog.find("ES| DMAX","Documentales"))
 }

 @Test fun leadingCountryVariantPipe(){
  assertEquals("spain/dmax-es.png",catalog.find("ES-AV| DMAX HD","FR| Docs"))
 }

 @Test fun bracketCountry(){
  assertEquals("united-kingdom/discovery-channel-uk.png",catalog.find("[UK] Discovery Channel","Docs"))
 }

 @Test fun categoryTagsAreIgnored(){
  assertEquals("spain/discovery-channel-es.png",catalog.find("ENF| DISCOVERY CHANNEL HD","FR| Docs"))
  assertEquals("spain/national-geographic-es.png",catalog.find("DOC| NATIONAL GEOGRAPHIC","FR| Docs"))
 }

 @Test fun gluedQuality(){
  assertEquals("spain/dmax-es.png",catalog.find("DMAXHD","ES| Docs"))
  assertEquals("spain/dmax-es.png",catalog.find("DMAXRAW","ES| Docs"))
 }

 @Test fun gluedCountry(){
  assertEquals("spain/dmax-es.png",catalog.find("ESDMAX","Documentales"))
 }

 @Test fun juniorAlias(){
  assertEquals("spain/disney-jr-es.png",catalog.find("Disney Junior","ES| Kids"))
  assertEquals("spain/disney-jr-es.png",catalog.find("Disney Jr","ES| Kids"))
 }

 @Test fun discoveryAlias(){
  assertEquals("spain/discovery-channel-es.png",catalog.find("Discovery","ES| Docs"))
  assertEquals("spain/discovery-channel-es.png",catalog.find("FR| DISCOVERY CHANNEL HD","FR| Docs"))
 }

 @Test fun moroccoUsesWorldAfrica(){
  assertEquals("world-africa/africa-magic-epic-afr.png",catalog.find("MA| Africa Magic Epic","Afrique"))
 }

 @Test fun crossCountryFallback(){
  val spainOnly=LogoMatch(sequenceOf("spain/dmax-es.png"))
  assertEquals("spain/dmax-es.png",spainOnly.find("FR| DMAX","France"))
  assertEquals("spain/dmax-es.png",spainOnly.find("DMAX","FR| Docs"))
 }

 @Test fun unknownChannel(){
  assertNull(catalog.find("Canal Inventado XYZ","ES| Docs"))
 }

 @Test fun pinnedCollection(){
  val file=listOf(java.io.File("src/main/assets/tv-logos.txt"),java.io.File("app/src/main/assets/tv-logos.txt")).first{it.isFile}
  val match=LogoMatch(file.readLines().asSequence())
  assertEquals("spain/dmax-es.png",match.find("ES| DMAX","Docs"))
  assertEquals("spain/dmax-es.png",match.find("ES-AV| DMAX","Docs"))
  assertEquals("united-kingdom/discovery-channel-uk.png",match.find("[UK] Discovery","Docs"))
  assertEquals("spain/discovery-channel-es.png",match.find("ENF| Discovery Channel HD","FR| Docs"))
  assertEquals("spain/dmax-es.png",match.find("DMAXHD","ES| Docs"))
  assertEquals("spain/dmax-es.png",match.find("ESDMAX","Docs"))
  assertEquals("spain/disney-jr-es.png",match.find("Disney Junior","ES| Kids"))
  assertEquals("spain/discovery-channel-es.png",match.find("Discovery","ES| Docs"))
  assertEquals("world-africa/africa-magic-epic-afr.png",match.find("MA| Africa Magic Epic","Afrique"))
 }
}
