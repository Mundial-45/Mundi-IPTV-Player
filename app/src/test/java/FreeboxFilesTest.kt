package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class FreeboxFilesTest {
 @Test fun pathsAndVideoNames(){
  assertEquals("/Disque dur",childPath("/","Disque dur"))
  assertEquals("/a/b.mkv",childPath("/a","b.mkv"))
  assertEquals("/",parentPath("/a"))
  assertEquals("/a",parentPath("/a/b"))
  assertTrue(isVideoName("Serie S01E02.MKV"))
  assertFalse(isVideoName("notas.txt"))
  assertFalse(isVideoName("mkv"))
  val found=subtitlesFor("Serie 01.mkv",listOf("Serie 01.srt","serie 01.es.srt","Serie 010.srt","Serie 02.srt","Serie 01.txt"))
  assertEquals(listOf("Serie 01.srt" to null,"serie 01.es.srt" to "es"),found)
 }
 @Test fun episodesKeepNumericOrder(){
  assertEquals(listOf("Serie E2.mp4","serie E10.mp4","Serie E100.mp4"),
   listOf("Serie E100.mp4","serie E10.mp4","Serie E2.mp4").sortedWith(naturalOrder))
 }
}
