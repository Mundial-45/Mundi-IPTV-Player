package com.mundi.iptvplayer
import org.junit.Test
import org.junit.Assert.*

class ArtworkTest{
 @Test fun lookup(){
  val art=java.io.File("build/generated/spainLogos/artwork.tsv").useLines{Artwork(it)}
  assertEquals("TV/IberaliaCaza.webp",art.find("ES- IBERALIA 100% CAZA FHD",""))
  assertEquals("TV/IberaliaPesca.webp",art.find("┃ES┃ IBERALIA PESCA HD",""))
  val photo="Recitadores/IslamSobhi.jpeg"
  assertEquals(photo,art.find("AR| اسلام صبحي",""))
  assertEquals(photo,art.find("┃AR┃ QURAN TV | إسلام صبحى",""))
  assertEquals(photo,art.find("Islam Sobhi Quran HD",""))
  assertNull(art.find("### اسلام صبحي",""))
  assertEquals("TV/TF1.fr.png",art.find("┃FR┃ TF1 FHD",""))
  assertEquals("TV/TF1.fr.png",art.find("FR - TF1 SD",""))
  assertNotNull(art.find("AR| RAAD ALKURDI QURAN",""))
 }
 @Test fun transparentEdges(){
  val pixels=IntArray(25)
  assertNull(visibleBounds(pixels,5,5))
  pixels[6]=0x01000000
  pixels[18]=-1
  assertArrayEquals(intArrayOf(1,1,4,4),visibleBounds(pixels,5,5))
 }
}
