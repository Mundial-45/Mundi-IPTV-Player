package com.mundi.iptvplayer

import org.junit.Test
import org.junit.Assert.*

class SourceUpdatesTest{
 @Test fun timing(){
  assertEquals(24,intervalHours(0,24))
  assertEquals(0,intervalHours(1,24))
  assertEquals(1,intervalHours(2,0))
  assertNull(waitForFeed(0,0,500))
  assertEquals(0L,waitForFeed(12,0,500))
  assertEquals(0L,waitForFeed(12,501,500))
  assertEquals(1L,waitForFeed(1,100,3600099))
  assertEquals(0L,waitForFeed(1,100,3600100))
 }
 @Test fun feeds(){
  assertEquals(Feed.LIBRARY,feedFor("https://example.invalid/player_api.php?username=test&catalog=vod"))
  assertEquals(Feed.CHANNELS,feedFor("https://example.invalid/list?a=1&catalog=vod"))
  assertEquals(Feed.CHANNELS,feedFor("content://local/file"))
 }
}

class LogoFileTest{
 @Test fun exactStem(){
  assertEquals("sport.hd",logoStem("Sport.HD.PNG"))
  assertEquals("télé",logoStem("TÉLÉ.webp"))
  assertNull(logoStem("a.png.txt"))
  assertNull(logoStem(".jpg"))
 }
}

class ChannelRuleTest{
 @Test fun preserveDefault(){
  assertEquals("",channelFilters(false,false,false,0))
  assertFalse(Shelf("1","TV","A",1).matches("2","TV"))
  assertTrue(Shelf("0","TV","",2).matches("2","TV "))
  assertEquals(1,Shelf("0","TV","",2).args.size)
 }
}
