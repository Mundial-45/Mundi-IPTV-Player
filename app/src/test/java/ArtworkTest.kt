package com.mundi.iptvplayer
import org.junit.Test
import org.junit.Assert.*

class ArtworkTest{
 @Test fun transparentEdges(){
  val pixels=IntArray(25)
  assertNull(visibleBounds(pixels,5,5))
  pixels[6]=0x01000000
  pixels[18]=-1
  assertArrayEquals(intArrayOf(1,1,4,4),visibleBounds(pixels,5,5))
 }
}
