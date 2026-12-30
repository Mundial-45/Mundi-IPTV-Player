package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class M3uExportTest{
 @Test fun linkedEntryCanBeReadBack(){
  val text="#EXTM3U\n"+m3uEntry("Uno, \"HD\"","Cine \"x\"","uno.es","http://img.test/a.png","http://tv.test/u/p/1.ts")
  val read=mutableListOf<Entry>()
  playlist(text.reader(),"http://tv.test/list.m3u"){read.add(it)}
  assertEquals("Uno, \"HD\"",read.single().title)
  assertEquals("Cine 'x'",read.single().group)
  assertEquals("http://img.test/a.png",read.single().logo)
 }
 @Test fun plainEntryHasNoLink(){
  val text=m3uEntry("Uno","","","",null,"ninguno")
  assertEquals(1,text.trim().lines().size)
  assertTrue("mundi-logo=\"ninguno\"" in text)
 }
 @Test fun sharedLogoHidesTheProvider(){
  val hidden=setOf("tv.test")
  assertEquals("oculto",shareableLogo("http://TV.test/user/pass/a.png",hidden))
  assertEquals("http://img.test/a.png",shareableLogo("http://me:secret@img.test/a.png?token=1",hidden))
  assertEquals("",shareableLogo("",hidden))
 }
}
