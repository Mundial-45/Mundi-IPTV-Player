package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamFormatTest {
 @Test fun liveTsAddressesBecomeHls(){
  val portal=hlsForm("http://example.invalid:80/play/live.php?mac=00:00:00:00:00:00&stream=1&extension=ts")
  assertEquals("http://example.invalid:80/play/live.php?mac=00:00:00:00:00:00&stream=1&extension=m3u8",portal)
  assertTrue(hlsHint(portal))
  assertEquals("http://example.invalid/live/u/p/12.m3u8",hlsForm("http://example.invalid/live/u/p/12.ts"))
  assertEquals("http://example.invalid/u/p/12.m3u8?token=x",hlsForm("http://example.invalid/u/p/12.ts?token=x"))
  assertEquals("http://example.invalid/get?output=m3u8&a=1",hlsForm("http://example.invalid/get?output=ts&a=1"))
 }
 @Test fun otherAddressesStayAsTheyAre(){
  for(link in listOf("http://example.invalid/film.ts","http://example.invalid/a/b/c.mp4","udp://239.0.0.1:1234","http://example.invalid/x?extension=tsx"))
   assertEquals(link,hlsForm(link))
 }
}
