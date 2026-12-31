package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgPlaneteTest {
 @Test fun oldAndNewPlaneteNamesMatch(){
  assertEquals(epgNameKey("Planète+ Crime"),epgNameKey("FR| PLANETE CI HD"))
  assertEquals(epgNameKey("Planète+ Crime"),epgNameKey("PLANETE+ CI"))
  assertEquals(epgNameKey("Planète+ Aventure"),epgNameKey("FR| PLANETE A&E"))
  assertEquals(epgNameKey("Planète+"),epgNameKey("PLANETE HD"))
 }
}
