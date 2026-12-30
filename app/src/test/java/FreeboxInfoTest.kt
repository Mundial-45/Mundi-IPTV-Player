package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class FreeboxInfoTest{
 @Test fun namesFromFiles(){
  assertEquals(EpisodeName("Kurulus Osman",4,1),episodeName("Kurulus Osman - S04E01.mp4","x"))
  assertEquals(EpisodeName("Mi Serie",1,12),episodeName("Mi.Serie.1x12.mkv","x"))
  assertEquals(EpisodeName("Kurulus Osman",4,3),episodeName("S04E03.mp4","Kurulus Osman T04"))
  assertNull(episodeName("Pelicula 1920x1080.mp4","x"))
 }
}
