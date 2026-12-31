package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class PictureCheckTest {
 @Test fun soundWithoutPictureIsRepairedTwiceAtMost(){
  assertEquals(0,pictureRepair(true,true,false,true,1,0))
  assertEquals(1,pictureRepair(true,true,false,true,2,0))
  assertEquals(1,pictureRepair(true,true,true,false,2,0))
  assertEquals(2,pictureRepair(true,true,false,true,2,1))
  assertEquals(0,pictureRepair(true,true,false,true,2,2))
 }
 @Test fun radioPausedAndHealthyPlaybackAreLeftAlone(){
  assertEquals(0,pictureRepair(true,false,false,true,5,0))
  assertEquals(0,pictureRepair(false,true,false,true,5,0))
  assertEquals(0,pictureRepair(true,true,true,true,5,0))
 }
}
