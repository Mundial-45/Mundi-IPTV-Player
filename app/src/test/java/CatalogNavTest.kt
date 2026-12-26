package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class CatalogNavTest {
 @Test fun wrapAroundMovesLastToFirstAndFirstToLast(){
  assertEquals(0,wrapIndex(4,1,5))
  assertEquals(4,wrapIndex(0,-1,5))
  assertEquals(1,wrapIndex(0,1,5))
  assertEquals(3,wrapIndex(4,-1,5))
  assertEquals(0,wrapTarget(4,1,5))
  assertEquals(4,wrapTarget(0,-1,5))
  assertNull(wrapTarget(2,1,5))
  assertNull(wrapTarget(2,-1,5))
  assertNull(wrapTarget(0,1,1))
  assertEquals(0,wrapIndex(0,1,0))
 }
 @Test fun cardWidthHonoursPercentAndPortraitFloor(){
  assertEquals(40,cardWidthPercent(CARD_WIDTH_DEFAULT_INDEX))
  assertEquals(30,cardWidthPercent(0))
  assertEquals(100,cardWidthPercent(7))
  assertEquals(40,cardWidthPercent(99))
  assertEquals(400,catalogCardWidthPx(1000,40,false,220))
  assertEquals(700,catalogCardWidthPx(1000,40,true,700))
  assertEquals(1000,catalogCardWidthPx(1000,100,true,700))
  assertTrue(catalogCardWidthPx(800,40,true,220)>=220)
 }
 @Test fun categoriesStayFirstUntilOpened(){
  assertTrue(groupedCatalog(0,false,4))
  assertTrue(categoriesOnly(true,false))
  assertFalse(categoriesOnly(true,true))
  assertFalse(groupedCatalog(2,false,4))
  assertFalse(groupedCatalog(0,true,4))
 }
}

class LogoCacheTest {
 @Test fun persistentDirLivesUnderFilesAndThumbsStaySmall(){
  val files=createTempDirectory("files").toFile()
  val cache=createTempDirectory("cache").toFile()
  val persistent=persistentLogoDir(files)
  val legacy=legacyLogoDir(cache)
  assertEquals("logos",persistent.name)
  assertEquals(files,persistent.parentFile)
  assertEquals(cache,legacy.parentFile)
  assertArrayEquals(intArrayOf(96,48),logoThumbSize(400,200))
  assertArrayEquals(intArrayOf(48,96),logoThumbSize(100,200))
  assertArrayEquals(intArrayOf(40,40),logoThumbSize(40,40))
  assertTrue(logoThumbSize(512,512).all{it<=LOGO_THUMB_MAX})
  legacy.mkdirs()
  File(legacy,"abc").writeText("old")
  migrateLogoCache(legacy,persistent)
  assertTrue(File(persistent,"abc").isFile)
  assertFalse(legacy.exists())
 }
}

class AutoTuneTest {
 @Test fun encodesAndDetectsDueWindow(){
  val mark=Mark("1","tok",1_700_000_000_000L,"News")
  val tune=ScheduledTune("id-1","42",mark,1_700_000_100_000L)
  val decoded=decodeTune(encodeTune(tune))
  assertEquals(tune,decoded)
  assertTrue(tuneMatches(decoded!!,mark))
  assertEquals(1_700_000_060_000L,autoTuneDue(1_700_000_000_000L,60_000L))
  assertTrue(tuneIsDue(1000L,1000L))
  assertTrue(tuneIsDue(1000L,1500L))
  assertFalse(tuneIsDue(2000L,1000L))
  assertFalse(tuneIsDue(1000L,1000L+3_600_001L))
  assertNull(decodeTune("bad"))
 }
}

class PlayerBarTest {
 @Test fun keepsOnlyVlcStyleActions(){
  val full=playerBarLabels(false,false,"Audio","Pistas","Formato","★ Favoritos","Reproducir con Android","Reproducir con VLC","Lector interno")
  assertEquals(listOf("Audio","Pistas","Formato","★ Favoritos","Reproducir con Android","Reproducir con VLC","Lector interno","×"),full)
  val lite=playerBarLabels(true,false,"Audio","Tracks","Aspect","★ Favorites","Play with Android","Play with VLC","Internal player")
  assertFalse(lite.contains("Play with VLC"))
  assertTrue(lite.contains("Internal player"))
  val movie=playerBarLabels(false,true,"Audio","Pistas","Formato","★ Favoritos","Reproducir con Android","Reproducir con VLC","Lector interno")
  assertEquals("▶ / Ⅱ",movie.first())
  assertTrue(movie.contains("−10 s"))
  for(removed in playerMenuRemovedLabels)assertFalse(full.contains(removed))
 }
 @Test fun videoInfoOmitsUnknownFpsAndBitrate(){
  assertEquals("1280 × 720 · avc1.4D401F",videoInfoHeader(1280,720,-1f,"avc1.4D401F",-1))
  assertEquals("1280 × 720 · 50.0 fps · avc1.4D401F · 4500000 bps",videoInfoHeader(1280,720,50f,"avc1.4D401F",4_500_000))
  assertFalse(playerBarHasUnknownStats(videoInfoHeader(1280,720,-1f,"avc1.4D401F",-1)))
  assertEquals("—",videoInfoHeader(null,null,-1f,null,-1))
 }
}
