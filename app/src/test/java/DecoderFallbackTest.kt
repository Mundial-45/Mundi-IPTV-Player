package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class DecoderFallbackTest {
 @Test fun detectsDecoderInitAndSinkFailures(){
  assertTrue(decoderInitFailure(4001))
  assertTrue(decoderInitFailure(4002))
  assertFalse(decoderInitFailure(4003))
  assertTrue(decoderOrSinkFailure(4001))
  assertTrue(decoderOrSinkFailure(4005))
  assertTrue(decoderOrSinkFailure(5001))
  assertFalse(decoderOrSinkFailure(2001))
 }
 @Test fun hardwareReadersEscalateToFfmpegThenSoftware(){
  assertEquals(1,nextDecoderPass(0,4001))
  assertEquals(2,nextDecoderPass(1,4001))
  assertNull(nextDecoderPass(2,4001))
  assertNull(nextDecoderPass(0,2001))
  assertFalse(decoderPassPreferSoftware(0,false,0,false))
  assertTrue(decoderPassPreferSoftware(0,false,1,false))
  assertTrue(decoderPassPreferSoftware(FAST,false,1,false))
  assertTrue(decoderPassSoftwareCodecs(2))
  assertFalse(decoderPassForceHardware(0,false,1))
 }
 @Test fun ffmpegReadersEscalateToHardwareThenSoftwareWithoutLooping(){
  assertFalse(decoderPassPreferSoftware(NEXTLIB,false,0,false))
  assertTrue(decoderPassPreferSoftware(NEXTLIB,false,1,false))
  assertFalse(decoderPassPreferSoftware(TIVI,false,1,true))
  assertFalse(decoderPassPreferSoftware(TIVI,false,2,true))
  assertFalse(decoderPassForceHardware(CLASSIC,false,1))
  assertTrue(decoderPassPreferSoftware(CLASSIC,false,2,false))
  assertEquals(listOf(0,1,2),generateSequence(0){pass->nextDecoderPass(pass,4001)}.toList())
  var pass=0
  var steps=0
  while(shouldEscalateDecoder(pass,4001) && steps<8){
   pass=nextDecoderPass(pass,4001)!!
   steps++
  }
  assertEquals(2,pass)
  assertEquals(2,steps)
  assertFalse(shouldEscalateDecoder(pass,4001))
 }
 @Test fun sinkFailureAlsoEscalatesOncePerPass(){
  assertEquals(1,nextDecoderPass(0,5001))
  assertEquals(2,nextDecoderPass(1,5002))
  assertNull(nextDecoderPass(2,5004))
 }
}
