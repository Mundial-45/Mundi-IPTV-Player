package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class FreeboxFilesTest {
 @Test fun sessionsAreLimited(){
  val limit=SessionLimit(2)
  val one=Any()
  limit.enter(one)
  limit.enter(Any())
  assertTrue(runCatching{limit.enter(Any(),10)}.isFailure)
  limit.leave(one)
  limit.leave(one)
  limit.enter(Any(),10)
  assertTrue(runCatching{limit.enter(Any(),10)}.isFailure)
  assertFalse(limit.drain(10))
 }

 @Test fun pathsAndVideoNames(){
  assertEquals("/Disque dur",childPath("/","Disque dur"))
  assertEquals("/a/b.mkv",childPath("/a","b.mkv"))
  assertEquals("/",parentPath("/a"))
  assertEquals("/a",parentPath("/a/b"))
  assertTrue(isVideoName("Serie S01E02.MKV"))
  assertFalse(isVideoName("notas.txt"))
  assertFalse(isVideoName("mkv"))
 }
 @Test fun episodesKeepNumericOrder(){
  assertEquals(listOf("Serie E2.mp4","serie E10.mp4","Serie E100.mp4"),
   listOf("Serie E100.mp4","serie E10.mp4","Serie E2.mp4").sortedWith(naturalOrder))
 }
}
