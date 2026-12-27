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

 @Test fun separatorsRemainInOrderWithoutLogos(){
  val titles=listOf("##### DOCUMENTALES FHD #####","ES| MEGA RAW","Docs ###","ES| M.DOCUMENTALES FHD")
  val rows=mutableListOf<Entry>()
  val m3u=titles.joinToString("\n",prefix="#EXTM3U\n"){ "#EXTINF:-1 tvg-logo=\"https://example.invalid/logo.png\",$it\nhttps://example.invalid/live" }
  playlist(m3u.reader(),"https://example.invalid/list"){rows.add(it)}
  assertEquals(titles,rows.map{it.title})
  assertEquals(listOf(null,"1",null,"3"),rows.mapIndexed{i,e->logoId(i.toString(),e.title)})
 }

 @Test fun mundiSpain(){
  val match=SpainLogos(sequenceOf("dmax.webp","LA1.webp","LA2.webp","Antena3.webp","AMCBreak.webp\tAMCBreak.es","DisneyJunior.webp","amcwestern.webp","natgeo.webp","NatGeoWild.webp"))
  for(title in listOf("ES| DMAX","ES-AV| DMAX","DMAXHD","ESDMAX"))
   assertEquals("dmax.webp",match.find(title,"Docs",""))
  assertEquals("LA1.webp",match.find("ES - La 1 HD","",""))
  assertEquals("LA2.webp",match.find("La 2","",""))
  assertEquals("Antena3.webp",match.find("ES| Antena 3 FHD","",""))
  assertEquals("AMCBreak.webp",match.find("Otro nombre","","AMCBreak.es"))
  assertEquals("DisneyJunior.webp",match.find("Disney Junior","",""))
  assertEquals("amcwestern.webp",match.find("ES| AMC WESTERN HD","Docs","AMC.es"))
  assertEquals("natgeo.webp",match.find("ES| NAT GEO FHD","Docs","NationalGeographic.es"))
  assertEquals("NatGeoWild.webp",match.find("ES| NAT GEO WILD HD","Docs",""))
  assertNull(match.find("##### DOCUMENTALES FHD #####","Docs","AMC.es"))
  assertEquals(true,isChannelSeparator("Nombre ### resto"))
  assertEquals(true,isChannelSeparator("Canal###"))
  assertEquals(false,isChannelSeparator("ES| M.DOCUMENTALES FHD"))
  assertEquals(false,isChannelSeparator("## Canal"))
  assertNull(match.find("Canal Inventado XYZ","",""))
 }
}
