package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LogoPlateTest {
 private val boxW=168
 private val boxH=90
 private val pad=6
 private fun fitted(srcW:Int,srcH:Int):IntArray{
  val rect=fitLogoRect(srcW,srcH,boxW,boxH,pad)
  val left=rect[0]
  val top=rect[1]
  val right=rect[2]
  val bottom=rect[3]
  val dstW=right-left
  val dstH=bottom-top
  assertEquals(4,rect.size)
  assertTrue(dstW>=1 && dstH>=1)
  assertTrue("left $left",left>=pad)
  assertTrue("top $top",top>=pad)
  assertTrue("right $right",right<=boxW-pad)
  assertTrue("bottom $bottom",bottom<=boxH-pad)
  val srcRatio=srcW.toFloat()/srcH.toFloat()
  val dstRatio=dstW.toFloat()/dstH.toFloat()
  assertTrue("aspect $srcW×$srcH -> $dstW×$dstH",abs(srcRatio-dstRatio)<=srcRatio*0.04f+0.02f)
  assertTrue(dstW<=boxW-pad*2)
  assertTrue(dstH<=boxH-pad*2)
  return rect
 }

 @Test fun wide400x80(){
  val rect=fitted(400,80)
  assertEquals(156,rect[2]-rect[0])
  assertTrue(rect[3]-rect[1]>=28)
 }

 @Test fun wide300x60(){
  val rect=fitted(300,60)
  assertEquals(156,rect[2]-rect[0])
  assertTrue(rect[3]-rect[1]>=28)
 }

 @Test fun sixteenNine(){
  val rect=fitted(320,180)
  assertEquals(78,rect[3]-rect[1])
  assertTrue(rect[2]-rect[0] in 136..140)
 }

 @Test fun square(){
  val rect=fitted(200,200)
  assertEquals(rect[2]-rect[0],rect[3]-rect[1])
  assertEquals(78,rect[3]-rect[1])
 }

 @Test fun tall(){
  val rect=fitted(100,200)
  assertEquals(78,rect[3]-rect[1])
  assertTrue(rect[2]-rect[0] in 38..40)
 }

 @Test fun returnsLeftTopRightBottom(){
  val rect=fitLogoRect(400,80,168,90,6)
  assertEquals(6,rect[0])
  assertEquals(29,rect[1])
  assertEquals(162,rect[2])
  assertEquals(60,rect[3])
 }
}
