package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class ReaderIndexTest {
 @Test fun originalReaderIndicesStayPut(){
  assertEquals("Media3 · ExoPlayer",readerNames[0])
  assertEquals("Android · MediaPlayer",readerNames[1])
  assertEquals("VLC · LibVLC",readerNames[2])
  assertEquals("Mundi Fast",readerNames[FAST])
  assertEquals("Mundi Classic",readerNames[CLASSIC])
  assertTrue(readerNames[ADAPTIVE].endsWith(" · Mundi"))
  assertEquals("Mundi Live+",readerNames[RESILIENT])
  assertEquals(0,0)
  assertEquals(3,FAST)
  assertEquals(4,CLASSIC)
  assertEquals(5,ADAPTIVE)
  assertEquals(6,RESILIENT)
 }
 @Test fun nextlibAndMpvAreAppended(){
  assertEquals(7,NEXTLIB)
  assertEquals(8,MPV)
  assertEquals("NextLib · FFmpeg",readerNames[NEXTLIB])
  assertEquals("MPV · libmpv",readerNames[MPV])
  assertEquals(9,TIVI)
  assertEquals(10,OTTN)
  assertEquals(11,EXTERNAL)
  assertEquals("TiVi",readerNames[TIVI])
  assertEquals("OttN",readerNames[OTTN])
  assertEquals(externalPlayerTitle,readerNames[EXTERNAL])
  assertEquals(12,readerNames.size)
  assertEquals(listOf(0,1,2,3,4,5,6,7,8,9,10,11),readerNames.indices.toList())
 }
 @Test fun liteHidesVlcAndMpvOnly(){
  assertTrue(liteHidesReader(2))
  assertTrue(liteHidesReader(MPV))
  assertFalse(liteHidesReader(NEXTLIB))
  assertFalse(liteHidesReader(TIVI))
  assertFalse(liteHidesReader(OTTN))
  assertFalse(liteHidesReader(EXTERNAL))
  assertFalse(liteHidesReader(0))
  assertFalse(liteHidesReader(1))
  if(BuildConfig.LITE){
   assertFalse(2 in readerIds)
   assertFalse(MPV in readerIds)
   assertTrue(NEXTLIB in readerIds)
   assertTrue(TIVI in readerIds)
   assertTrue(OTTN in readerIds)
   assertTrue(EXTERNAL in readerIds)
   assertEquals(0,resolveReader(MPV,-1,-1,0))
   assertEquals(0,resolveReader(2,-1,-1,0))
   assertEquals(NEXTLIB,resolveReader(NEXTLIB,-1,-1,0))
   assertEquals(TIVI,resolveReader(TIVI,-1,-1,0))
   assertEquals(OTTN,resolveReader(OTTN,-1,-1,0))
   assertEquals(EXTERNAL,resolveReader(EXTERNAL,-1,-1,0))
  }else{
   assertTrue(2 in readerIds)
   assertTrue(MPV in readerIds)
   assertTrue(NEXTLIB in readerIds)
   assertTrue(TIVI in readerIds)
   assertTrue(OTTN in readerIds)
   assertTrue(EXTERNAL in readerIds)
   assertEquals(MPV,resolveReader(MPV,-1,-1,0))
   assertEquals(NEXTLIB,resolveReader(NEXTLIB,-1,-1,0))
   assertEquals(TIVI,resolveReader(TIVI,-1,-1,0))
   assertEquals(OTTN,resolveReader(OTTN,-1,-1,0))
   assertEquals(EXTERNAL,resolveReader(EXTERNAL,-1,-1,0))
  }
 }
 @Test fun dialogAndMedia3ReadersStaySeparated(){
  assertTrue(dialogReader(1))
  assertTrue(dialogReader(2))
  assertTrue(dialogReader(MPV))
  assertFalse(dialogReader(NEXTLIB))
  assertFalse(dialogReader(TIVI))
  assertFalse(dialogReader(OTTN))
  assertFalse(dialogReader(EXTERNAL))
  assertFalse(dialogReader(0))
  assertTrue(media3Reader(NEXTLIB))
  assertTrue(media3Reader(TIVI))
  assertTrue(media3Reader(OTTN))
  assertTrue(media3Reader(0))
  assertTrue(media3Reader(FAST))
  assertFalse(media3Reader(MPV))
  assertFalse(media3Reader(2))
  assertFalse(media3Reader(EXTERNAL))
  assertTrue(externalReader(EXTERNAL))
  assertFalse(externalReader(TIVI))
 }
 @Test fun mpvHelpersKeepTclLimits(){
  assertEquals(12*1024*1024,mpvCacheBytes(true))
  assertEquals(20*1024*1024,mpvCacheBytes(false))
  assertEquals("Referer: https://example.invalid/",mpvHeaderFields("https://example.invalid/"))
  assertEquals("",mpvHeaderFields(""))
  assertEquals("",mpvHeaderFields("bad\nvalue"))
  assertTrue(mpvLiteNotice.isNotBlank())
 }
}
