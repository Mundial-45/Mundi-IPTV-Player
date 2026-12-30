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
 }
}
