package com.mundi.iptvplayer
import org.junit.Assert.*
import org.junit.Test

class Catalog168Test{
 @Test fun lookup(){
  val file=java.io.File("build/generated/spainLogos/names.tsv")
  val art=if(file.exists())file.useLines{Catalog168(it)} else Catalog168(sequenceOf(
   "mega-es.webp\t1","amc-break-es.webp\t2","24h-tve-es.webp\t3","national-geo-fr.webp\t4",
   "sheikh-maher-ar.webp\t5","mecca-ar.webp\t6","makkah-tv-ar.webp\t6",
   "sheikh-sudais-ar.webp\t7","al-sudais-quran-ar.webp\t7"))
  fun same(expected:String,name:String,category:String=""){
   val path=art.find(expected,"")
   assertNotNull(expected,path)
   assertEquals(name,path,art.find(name,category))
  }
  same("ES| MEGA","PRIME| MEGA ᴿᴬᵂ","🇪🇸ES: Docs.")
  same("ES| MEGA","SP| MEGA HD","FR: Docs.")
  same("ES| AMC BREAK","Break","SP - Docs")
  same("ES| 24H TVE","24h","ES: Noticias")
  same("FR| NATIONAL GEO","NAT GEO HD","FR: Docs")
  same("AR| SHEIKH MAHER","SHEIKH MAHER","AR: Islam")
  assertNotNull(art.find("AR| MECCA",""))
  assertNotNull(art.find("AR| MAKKAH TV",""))
  same("AR| SHEIKH SUDAIS","AR| AL SUDAIS QURAN")
  assertNull(art.find("### MEGA ###","ES: Docs"))
  assertNull(art.find("FR| MEGA","ES: Docs"))
 }
}
