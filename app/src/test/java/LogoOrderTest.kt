package com.mundi.iptvplayer

import com.mundi.iptvplayer.LogoSource.*
import org.junit.Assert.*
import org.junit.Test

class LogoOrderTest{
 @Test fun preserveExistingSettings(){
  assertEquals(1,choice("onlineLogos",null))
  assertEquals(listOf(PROVIDER),logoOrder(1,0))
  assertEquals(listOf(PROVIDER,COLLECTION),logoOrder(2,1))
  assertEquals(listOf(FOLDER,PROVIDER,COLLECTION),logoOrder(4,1))
 }
 @Test fun priorityAndFallback(){
  assertEquals(2,choice("onlineLogos",2))
  assertEquals(listOf(COLLECTION,PROVIDER),logoOrder(1,2))
  assertEquals(listOf(COLLECTION,PROVIDER),logoOrder(2,2))
  assertEquals(listOf(COLLECTION,FOLDER,PROVIDER),logoOrder(4,2))
 }
 @Test fun offlineModes(){
  for(policy in 0..2){
   assertTrue(logoOrder(0,policy).isEmpty())
   assertEquals(listOf(FOLDER),logoOrder(3,policy))
  }
 }
}
