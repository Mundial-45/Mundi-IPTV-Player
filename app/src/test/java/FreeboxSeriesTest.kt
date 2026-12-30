package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class FreeboxSeriesTest{
 @Test fun progressKeepsNewestLast(){
  val map=FreeboxSeries.readProgress("10000\t/s/1.mp4\n-1\t/s/2.mp4\nbad")
  assertEquals(listOf("/s/1.mp4","/s/2.mp4"),map.keys.toList())
  assertEquals(map,FreeboxSeries.readProgress(FreeboxSeries.writeProgress(map)))
 }
 @Test fun resumeWinsOverIntro(){
  assertEquals(42000L,FreeboxSeries.startAt(42000,90))
  assertEquals(90000L,FreeboxSeries.startAt(FreeboxSeries.WATCHED,90))
  assertNull(FreeboxSeries.keep(1000,600000,0))
  assertEquals(FreeboxSeries.WATCHED,FreeboxSeries.keep(560000,600000,0))
 }
 @Test fun outroFiresOnce(){
  assertTrue(FreeboxSeries.reachedOutro(509000,510000,600000,90))
  assertFalse(FreeboxSeries.reachedOutro(511000,512000,600000,90))
  assertFalse(FreeboxSeries.reachedOutro(-1,590000,600000,90))
 }
 @Test fun timesAndResume(){
  assertEquals(90,FreeboxSeries.seconds("1:30"))
  assertEquals(45,FreeboxSeries.seconds(" 45 "))
  assertNull(FreeboxSeries.seconds("1:75"))
  assertNull(FreeboxSeries.seconds("abc"))
  val videos=listOf("/s/1","/s/2")
  assertEquals("/s/2",FreeboxSeries.resume(videos,"/s/1",true))
  assertEquals("/s/1",FreeboxSeries.resume(videos,"/s/1",false))
  assertNull(FreeboxSeries.resume(videos,"/x/1",false))
 }
 @Test fun markingKeepsTheLastPlayed(){
  val map=FreeboxSeries.readProgress("10000\t/s/2")
  val seen=FreeboxSeries.mark(map,listOf("/s/1","/s/2"),true)
  assertEquals(listOf("/s/1","/s/2"),seen.keys.toList())
  assertEquals(FreeboxSeries.WATCHED,seen["/s/2"])
  assertEquals(listOf("/s/1"),FreeboxSeries.mark(seen,listOf("/s/2"),false).keys.toList())
 }
 @Test fun introThatStartsLater(){
  val marks=SkipMarks(intro=200,from=110)
  assertEquals(0,marks.opening)
  assertTrue(FreeboxSeries.reachedIntro(109500,110500,marks))
  assertFalse(FreeboxSeries.reachedIntro(150000,151000,marks))
  assertEquals(marks,FreeboxSeries.readMarks(FreeboxSeries.writeMarks("","/a",marks),"/a"))
  assertEquals(SkipMarks(30,5),FreeboxSeries.readMarks("30\t5\t/a","/a"))
 }
 @Test fun marksPerFolder(){
  val text=FreeboxSeries.writeMarks(FreeboxSeries.writeMarks("","/a",SkipMarks(30,0)),"/b",SkipMarks(5,60))
  assertEquals(SkipMarks(30,0),FreeboxSeries.readMarks(text,"/a"))
  assertEquals(SkipMarks(5,60),FreeboxSeries.readMarks(text,"/b"))
 }
}
