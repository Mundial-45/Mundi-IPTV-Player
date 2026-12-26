package com.mundi.iptvplayer

import androidx.media3.exoplayer.DefaultRenderersFactory
import org.junit.Assert.*
import org.junit.Test
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PresetPlayerTest {
 @Test fun tiviKeepsHardwareVideoAndSmoothLiveBuffers(){
  assertTrue(tiviHardwareVideoOnly(TIVI))
  assertFalse(tiviHardwareVideoOnly(OTTN))
  assertFalse(decoderPassPreferSoftware(TIVI,false,0,true))
  assertFalse(decoderPassPreferSoftware(TIVI,false,1,false))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(TIVI,false,true))
  val live=loadPlan(true,false,TIVI,12,true)
  assertEquals(800,live.bufferForPlaybackMs)
  assertEquals(5000,live.minBufferMs)
  assertTrue(live.minBufferMs>=5000)
  assertEquals(188*8000,tsTimestampSearchBytes())
 }
 @Test fun tiviBypassesNeutralDspAndTunnelsOnlyOnTv(){
  assertTrue(tiviDspBypass(TIVI,true,false))
  assertFalse(tiviDspBypass(TIVI,false,false))
  assertTrue(tiviDspBypass(0,true,true))
  assertTrue(tiviTunnelingWanted(TIVI,true,true,true))
  assertFalse(tiviTunnelingWanted(TIVI,false,true,true))
  assertFalse(tiviTunnelingWanted(TIVI,true,false,true))
  assertFalse(tiviTunnelingWanted(TIVI,true,true,false))
  assertFalse(tiviTunnelingWanted(OTTN,true,true,true))
  assertTrue(tunnelingInitFailure(4001))
  assertTrue(tunnelingInitFailure(5001))
  assertFalse(tunnelingInitFailure(2001))
 }
 @Test fun ottnFallsBackToVlcOrSoftwareMedia3(){
  assertTrue(ottnHardwareFirst(OTTN,false))
  assertFalse(ottnHardwareFirst(OTTN,true))
  assertEquals(2,ottnFallbackEngine(false))
  assertEquals(OTTN,ottnFallbackEngine(true))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(OTTN,false,false))
  val live=loadPlan(true,false,OTTN,8,true)
  assertEquals(1000,live.bufferForPlaybackMs)
  assertEquals(5000,live.minBufferMs)
 }
 @Test fun externalPlayerLaunchKeepsSafeHeaders(){
  val launch=externalLaunch("https://example.invalid/live.ts","Demo","Mundi/0.1","https://ref.invalid/")
  assertEquals("video/*",launch.mime)
  assertEquals("Demo",launch.title)
  assertArrayEquals(arrayOf("User-Agent","Mundi/0.1","Referer","https://ref.invalid/"),externalHeaderPairs("Mundi/0.1","https://ref.invalid/"))
  assertArrayEquals(emptyArray<String>(),externalHeaderPairs("bad\nagent","bad\nref"))
  assertTrue(externalMissingPlayerNotice().isNotBlank())
  assertTrue(externalReader(EXTERNAL))
  assertEquals(EXTERNAL,resolveReader(EXTERNAL,-1,-1,0))
 }
 @Test fun mpvAbiNoticeKeepsAShortHint(){
  assertEquals("MPV · ABI",mpvAbiNotice(false,null))
  assertEquals("MPV · ABI",mpvAbiNotice(false,"  "))
  assertEquals("MPV · ABI · dlopen failed: cannot locate symbol to_chars",mpvAbiNotice(false,"dlopen failed: cannot locate symbol to_chars"))
  assertEquals(60,"x".repeat(60).length)
  assertTrue(mpvAbiNotice(false,"x".repeat(80)).endsWith("x".repeat(60)))
  assertEquals(mpvLiteNotice,mpvAbiNotice(true,"ignored"))
 }
 @Test fun nativePackagingKeepsMpvLibcxxAndDropsVlcCopy(){
  val mpv=File("../scripts/prepare_mpv_natives.py").takeIf{it.isFile}?:File("scripts/prepare_mpv_natives.py")
  val vlc=File("../scripts/prepare_vlc_natives.py").takeIf{it.isFile}?:File("scripts/prepare_vlc_natives.py")
  assertTrue(mpv.isFile)
  assertTrue(vlc.isFile)
  val mpvText=mpv.readText()
  val vlcText=vlc.readText()
  assertFalse(mpvText.contains("so.unlink()"))
  assertTrue(mpvText.contains("libc++_shared.so"))
  assertTrue(vlcText.contains("so.unlink()"))
  val generated=File("build/generated/mpv/jni/armeabi-v7a/libc++_shared.so")
  if(generated.isFile){
   assertTrue(generated.length()>600_000)
   val vlcCxx=File("build/generated/vlc/jni/armeabi-v7a/libc++_shared.so")
   assertFalse(vlcCxx.exists())
  }
 }
}
