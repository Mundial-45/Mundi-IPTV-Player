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
}
