package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class ZapLifecycleTest {
 @Test fun backStopsLiveByDefault(){
  assertTrue(stopOnBack(0,true,true))
  assertTrue(stopOnBack(0,true,false))
  assertFalse(stopOnBack(0,false,true))
  assertTrue(stopOnBack(1,false,true))
  assertFalse(stopOnBack(2,true,true))
  assertFalse(stopOnBack(3,true,true))
  assertTrue(stopOnBack(3,true,false))
 }
 @Test fun onlyHealthyNextLibZapsKeepTheOutput(){
  assertTrue(keepNextLibOutput(NEXTLIB,NEXTLIB,true,true,true,0,0,true))
  assertFalse(keepNextLibOutput(FAST,NEXTLIB,true,true,true,0,0,true))
  assertFalse(keepNextLibOutput(NEXTLIB,NEXTLIB,true,true,true,1,0,true))
  assertFalse(keepNextLibOutput(NEXTLIB,NEXTLIB,true,true,true,0,1,true))
  assertFalse(keepNextLibOutput(NEXTLIB,NEXTLIB,true,true,true,0,0,false))
  assertFalse(keepNextLibOutput(NEXTLIB,NEXTLIB,true,false,true,0,0,true))
  assertFalse(keepNextLibOutput(NEXTLIB,NEXTLIB,true,true,false,0,0,true))
 }
 @Test fun liveZapNeverReusesPreviousPlayer(){
  val key=PlayerReuseKey(FAST,false,false,false,false,true,0,0,1,false,false,true,false)
  assertFalse(canReuseLivePlayer(key,key,0,true,false))
  assertTrue(zapMustReleasePrevious(true,true,false,false))
  assertTrue(zapMustReleasePrevious(true,false,true,false))
  assertTrue(zapMustReleasePrevious(true,false,false,true))
  assertFalse(zapMustReleasePrevious(false,true,false,false))
 }
 @Test fun staleCallbacksCannotOverrideNewerZap(){
  val session=ZapSession()
  val first=session.next()
  assertTrue(session.accepts(first))
  val second=session.next()
  assertFalse(session.accepts(first))
  assertTrue(session.accepts(second))
  assertFalse(session.accepts(second,true))
  assertFalse(playbackSessionActive(0,second))
  assertFalse(playbackSessionActive(first,second))
 }
 @Test fun surfaceResetAndFirstFrameWatchdog(){
  assertTrue(surfaceResetNeeded(true,false,false,false))
  assertTrue(surfaceResetNeeded(false,true,false,false))
  assertTrue(surfaceResetNeeded(false,false,true,false))
  assertTrue(surfaceResetNeeded(false,false,false,true))
  assertFalse(surfaceResetNeeded(false,false,false,false))
  assertFalse(firstFrameTimedOut(false,true,false,5000))
  assertFalse(firstFrameTimedOut(true,true,true,5000))
  assertFalse(firstFrameTimedOut(true,true,false,2999))
  assertTrue(firstFrameTimedOut(true,true,false,3000))
 }
 @Test fun rapidZapSerializesReleaseBeforeNextOpen(){
  val order=mutableListOf<String>()
  var heldDecoder=false
  var surfaceOwner=0L
  val session=ZapSession()
  fun close(label:String){
   order.add("detach-$label")
   surfaceOwner=0
   order.add("release-$label")
   heldDecoder=false
  }
  fun open(label:String):Long{
   assertFalse("decoder still held before $label",heldDecoder)
   assertEquals(0L,surfaceOwner)
   val id=session.next()
   heldDecoder=true
   surfaceOwner=id
   order.add("open-$label")
   return id
  }
  val a=open("a")
  close("a")
  val b=open("b")
  assertFalse(session.accepts(a))
  assertTrue(session.accepts(b))
  close("b")
  val c=open("c")
  assertTrue(session.accepts(c))
  assertEquals(
   listOf("open-a","detach-a","release-a","open-b","detach-b","release-b","open-c"),
   order
  )
 }
}
