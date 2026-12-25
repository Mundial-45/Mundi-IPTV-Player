package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgMatchTest {
 private fun live(id:String,title:String,genre:String="",epg:String="",custom:Boolean=false)=
  LiveEpgChannel(id,title,genre,epg,custom)
 private fun xml(id:String,vararg names:String)=XmltvGuideChannel(id,names.toList())
 private fun linked(live:List<LiveEpgChannel>,xmltv:List<XmltvGuideChannel>,country:String?,filled:Set<String> = emptySet())=
  linkEpgChannels(live,xmltv,country,filled).associate{it.mediaId to it}

 @Test fun exactTvgIdIgnoresCaseAndSpaces(){
  val links=linked(
   listOf(live("1","La 1",epg="  la1.es ")),
   listOf(xml("La1.es","La 1")),
   "es"
  )
  assertEquals("La1.es",links.getValue("1").xmltvId)
  assertTrue(links.getValue("1").overwrite)
 }

 @Test fun normalizedTvgIdMatchesDots(){
  assertEquals("la1",normalizeTvgId("La1.es"))
  assertEquals("la1",normalizeTvgId("La.1.es"))
  val links=linked(
   listOf(live("1","Canal",epg="La1.es")),
   listOf(xml("La.1.es","La 1")),
   "es"
  )
  assertEquals("La.1.es",links.getValue("1").xmltvId)
 }

 @Test fun displayNameUsesPrefixesQualityAndAliases(){
  val xmltv=listOf(
   xml("La1.es","La 1","TVE 1"),
   xml("TF1.fr","TF1"),
   xml("MLaLiga.es","Movistar LaLiga")
  )
  val links=linked(
   listOf(
    live("1","ES| LA 1 FHD"),
    live("2","FR| TF1 4K"),
    live("3","M+ LaLiga")
   ),
   xmltv,
   null
  )
  assertEquals("La1.es",links.getValue("1").xmltvId)
  assertEquals("TF1.fr",links.getValue("2").xmltvId)
  assertEquals("MLaLiga.es",links.getValue("3").xmltvId)
 }

 @Test fun countryIsolationBlocksCrossLinks(){
  val es=listOf(
   xml("Eurosport1.es","Eurosport 1"),
   xml("NatGeo.es","National Geographic"),
   xml("Discovery.es","Discovery Channel")
  )
  val fr=listOf(
   xml("Eurosport1.fr","Eurosport 1"),
   xml("NatGeo.fr","National Geographic"),
   xml("Discovery.fr","Discovery Channel")
  )
  val spain=listOf(
   live("1","ES| Eurosport 1"),
   live("2","National Geographic","SPAIN"),
   live("3","Discovery Channel","ESPAÑA")
  )
  val french=listOf(
   live("4","FR| Eurosport 1"),
   live("5","National Geographic","FRANCE"),
   live("6","Discovery Channel","FRANÇAIS")
  )
  val esOnFr=linked(spain,fr,"fr")
  val frOnEs=linked(french,es,"es")
  assertTrue(esOnFr.isEmpty())
  assertTrue(frOnEs.isEmpty())
  val esOnEs=linked(spain,es,"es")
  val frOnFr=linked(french,fr,"fr")
  assertEquals("Eurosport1.es",esOnEs.getValue("1").xmltvId)
  assertEquals("NatGeo.es",esOnEs.getValue("2").xmltvId)
  assertEquals("Discovery.es",esOnEs.getValue("3").xmltvId)
  assertEquals("Eurosport1.fr",frOnFr.getValue("4").xmltvId)
  assertEquals("NatGeo.fr",frOnFr.getValue("5").xmltvId)
  assertEquals("Discovery.fr",frOnFr.getValue("6").xmltvId)
 }

 @Test fun unknownCountryFallsBackInFeedOrder(){
  val channel=listOf(live("1","Eurosport 1"))
  val first=linked(channel,listOf(xml("Eurosport1.fr","Eurosport 1")),"fr")
  assertEquals("Eurosport1.fr",first.getValue("1").xmltvId)
  val filled=setOf("1")
  val second=linked(channel,listOf(xml("Eurosport1.es","Eurosport 1")),"es",filled)
  assertTrue(second.isEmpty())
 }

 @Test fun secondFeedSameCountryFillsOnlyUnmatched(){
  val channels=listOf(live("1","La 1","ESPAÑA"),live("2","Telecinco","ESPAÑA"))
  val first=linked(channels,listOf(xml("La1.es","La 1")),"es")
  assertEquals("La1.es",first.getValue("1").xmltvId)
  assertNull(first["2"])
  val second=linked(
   channels.map{if(it.id=="1")it.copy(epg="La1.es") else it},
   listOf(xml("La1.es","La 1"),xml("Telecinco.es","Telecinco")),
   "es",
   setOf("1")
  )
  assertNull(second["1"])
  assertEquals("Telecinco.es",second.getValue("2").xmltvId)
 }

 @Test fun customEpgIsNeverOverwritten(){
  val links=linkEpgChannels(
   listOf(live("1","ES| LA 1 FHD",epg="manual.id",custom=true)),
   listOf(xml("La1.es","La 1"),xml("manual.id","Manual")),
   "es"
  )
  assertEquals(1,links.size)
  assertEquals("manual.id",links.single().xmltvId)
  assertFalse(links.single().overwrite)
  val missed=linkEpgChannels(
   listOf(live("2","ES| LA 1 FHD",epg="kept.id",custom=true)),
   listOf(xml("La1.es","La 1")),
   "es"
  )
  assertTrue(missed.isEmpty())
 }

 @Test fun tvgIdSuffixDetectsCountry(){
  assertEquals("es",detectChannelCountry("Eurosport 1","Docs","Eurosport1.es"))
  assertEquals("fr",detectChannelCountry("Eurosport 1","Docs","Eurosport1.fr"))
  assertEquals("es",detectChannelCountry("Eurosport 1","SPAIN",""))
  assertEquals("fr",detectChannelCountry("FR: TF1","",""))
 }

 @Test fun rtve24hKeysStayDistinctFromFrance24(){
  assertEquals("24horas",epgNameKey("ES| 24H TVE FHD"))
  assertEquals("24horas",epgNameKey("24 Horas"))
  assertEquals("24horas",epgNameKey("24H TVE"))
  assertEquals("24horas",epgNameKey("TVE 24H"))
  assertEquals("24horas",epgNameKey("Canal 24H"))
  assertEquals("24horas",epgNameKey("Canal 24 Horas"))
  assertEquals("24horas",epgNameKey("RTVE 24H"))
  assertEquals("france24",epgNameKey("France 24"))
  assertEquals("france24",epgNameKey("FR| FRANCE 24 FHD"))
  assertEquals("clan",epgNameKey("Clan TVE"))
  assertEquals("clan",epgNameKey("Clan"))
  assertEquals("la1",epgNameKey("La 1"))
  assertEquals("la1",epgNameKey("TVE 1"))
  assertEquals("la1",epgNameKey("TVE1"))
  assertEquals("la2",epgNameKey("La 2"))
  assertEquals("la2",epgNameKey("TVE 2"))
  assertEquals("la2",epgNameKey("TVE2"))
 }

 @Test fun twentyFourHourTveMatchesDobleM24HorasNotClan(){
  val xmltv=listOf(
   xml("24 Horas","24 Horas","24H"),
   xml("Clan","Clan","Clan TVE","Cine Clan TVE"),
   xml("La1","La 1","TVE 1"),
   xml("La2","La 2","TVE 2")
  )
  val links=linked(
   listOf(
    live("1","ES| 24H TVE FHD"),
    live("2","Clan TVE","ESPAÑA"),
    live("3","La 1","ESPAÑA"),
    live("4","TVE 1","ESPAÑA"),
    live("5","La 2","ESPAÑA"),
    live("6","TVE 2","ESPAÑA")
   ),
   xmltv,
   "es"
  )
  assertEquals("24 Horas",links.getValue("1").xmltvId)
  assertEquals("Clan",links.getValue("2").xmltvId)
  assertEquals("La1",links.getValue("3").xmltvId)
  assertEquals("La1",links.getValue("4").xmltvId)
  assertEquals("La2",links.getValue("5").xmltvId)
  assertEquals("La2",links.getValue("6").xmltvId)
 }

 @Test fun wrongProviderTvgIdYieldsToExactTitleUnlessCustom(){
  val xmltv=listOf(
   xml("24 Horas","24 Horas"),
   xml("Clan","Clan","Clan TVE")
  )
  val auto=linked(
   listOf(live("1","ES| 24H TVE FHD",epg="Clan.es")),
   xmltv,
   "es"
  )
  assertEquals("24 Horas",auto.getValue("1").xmltvId)
  assertTrue(auto.getValue("1").overwrite)
  val clanId=linked(
   listOf(live("2","ES| 24H TVE FHD",epg="Clan")),
   xmltv,
   "es"
  )
  assertEquals("24 Horas",clanId.getValue("2").xmltvId)
  val custom=linkEpgChannels(
   listOf(live("3","ES| 24H TVE FHD",epg="Clan",custom=true)),
   xmltv,
   "es"
  )
  assertEquals(1,custom.size)
  assertEquals("Clan",custom.single().xmltvId)
  assertFalse(custom.single().overwrite)
  val kept=linkEpgChannels(
   listOf(live("4","ES| 24H TVE FHD",epg="Clan.es",custom=true)),
   xmltv,
   "es"
  )
  assertEquals(1,kept.size)
  assertEquals("Clan",kept.single().xmltvId)
  assertFalse(kept.single().overwrite)
 }

 @Test fun unknownTvgIdStillWinsWhenTitleHasNoNameMatch(){
  val links=linked(
   listOf(live("1","Canal Raro XYZ",epg="Odd.Id.es")),
   listOf(xml("Odd.Id.es","Nombre interno")),
   "es"
  )
  assertEquals("Odd.Id.es",links.getValue("1").xmltvId)
 }

 @Test fun france24AndRtveStayInTheirCountryFeeds(){
  val es=listOf(
   xml("24 Horas","24 Horas"),
   xml("Clan","Clan TVE"),
   xml("La1","La 1")
  )
  val fr=listOf(
   xml("France24.fr","France 24"),
   xml("TF1.fr","TF1")
  )
  val spain=listOf(
   live("1","ES| 24H TVE FHD"),
   live("2","France 24","ESPAÑA")
  )
  val french=listOf(
   live("3","FR| FRANCE 24 FHD"),
   live("4","24H TVE","FRANCE")
  )
  val esOnEs=linked(spain,es,"es")
  assertEquals("24 Horas",esOnEs.getValue("1").xmltvId)
  assertNull(esOnEs["2"])
  val frOnFr=linked(french,fr,"fr")
  assertEquals("France24.fr",frOnFr.getValue("3").xmltvId)
  assertNull(frOnFr["4"])
  assertTrue(linked(spain,fr,"fr").isEmpty())
  assertTrue(linked(french,es,"es").isEmpty())
 }

 @Test fun amcWesternMatchesDobleMName(){
  assertEquals("amcwestern",epgNameKey("ES| AMC WESTERN FHD"))
  assertEquals("amcwestern",epgNameKey("AMC Western"))
  val links=linked(
   listOf(live("1","ES| AMC WESTERN FHD")),
   listOf(xml("AMC Western","AMC Western")),
   "es"
  )
  assertEquals("AMC Western",links.getValue("1").xmltvId)
  assertTrue(shouldStoreGuideLogo(null,"https://raw.githubusercontent.com/davidmuma/picons_dobleM/master/icon/AMC%20Western.png"))
  assertTrue(shouldStoreGuideLogo("","https://raw.githubusercontent.com/davidmuma/picons_dobleM/master/icon/AMC%20Western.png"))
  assertFalse(shouldStoreGuideLogo("https://example.invalid/old.png","https://raw.githubusercontent.com/davidmuma/picons_dobleM/master/icon/AMC%20Western.png"))
 }
}
