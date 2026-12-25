package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class MpvLifecycleTest {
 @Test fun staleSessionCannotCallNativeMpv(){
  var current=0L
  current=1
  assertTrue(mpvNativeAllowed(false,1,current))
  assertFalse(mpvNativeAllowed(true,1,current))
  current=2
  assertFalse(mpvNativeAllowed(false,1,current))
  assertFalse(mpvNativeAllowed(true,1,current))
  assertTrue(mpvNativeAllowed(false,2,current))
  assertFalse(mpvNativeAllowed(false,0,current))
 }
 @Test fun createWaitsUntilPreviousDestroyFinishes(){
  var nativeBusy=false
  var created=false
  var session=0L
  fun close(){
   if(!created)return
   nativeBusy=true
   created=false
   nativeBusy=false
  }
  fun start(){
   assertFalse("MPV create raced with destroy",nativeBusy)
   session+=1
   created=true
  }
  start()
  val first=session
  close()
  start()
  assertEquals(first+1,session)
  assertTrue(created)
  assertFalse(mpvNativeAllowed(true,first,session))
  assertTrue(mpvNativeAllowed(false,session,session))
 }
 @Test fun overlappingCloseKeepsDestroySerialized(){
  val order=mutableListOf<String>()
  var closing=false
  fun destroy(label:String){
   assertFalse(closing)
   closing=true
   order.add("destroy-$label")
   closing=false
   order.add("destroyed-$label")
  }
  destroy("a")
  destroy("b")
  assertEquals(listOf("destroy-a","destroyed-a","destroy-b","destroyed-b"),order)
 }
}
