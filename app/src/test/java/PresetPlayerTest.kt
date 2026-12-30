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
 @Test fun ottnStaysInItsReaderWithQuickLiveStart(){
  assertTrue(tiviDspBypass(OTTN,true,false))
  assertTrue(fastZapReader(TIVI) && fastZapReader(OTTN))
  assertEquals(350,loadPlan(true,false,TIVI,12,true,true).bufferForPlaybackMs)
  assertEquals(350,loadPlan(true,false,OTTN,12,true,true).bufferForPlaybackMs)
  assertTrue(keepNextLibOutput(OTTN,OTTN,true,true,true,0,0,true))
  assertFalse(keepNextLibOutput(TIVI,OTTN,true,true,true,0,0,true))
  assertFalse(stereoOnly(TIVI,true,true,false,0))
  assertTrue(stereoOnly(TIVI,true,true,false,1))
  assertTrue(stereoOnly(OTTN,true,true,true,0))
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
 @Test fun vlcAbiNoticeKeepsAShortHint(){
  assertEquals("VLC · ABI",vlcAbiNotice(null))
  assertEquals("VLC · ABI",vlcAbiNotice("  "))
  assertEquals("VLC · ABI · dlopen failed: cannot locate symbol",vlcAbiNotice("dlopen failed: cannot locate symbol"))
  assertTrue(vlcAbiNotice("x".repeat(80)).endsWith("x".repeat(60)))
 }
 @Test fun nativePackagingIsolatesMpvCxxAndKeepsStockVlc(){
  val mpv=File("../scripts/prepare_mpv_natives.py").takeIf{it.isFile}?:File("scripts/prepare_mpv_natives.py")
  val check=File("../scripts/check_native_packaging.py").takeIf{it.isFile}?:File("scripts/check_native_packaging.py")
  val gradle=File("build.gradle.kts").takeIf{it.isFile}?:File("app/build.gradle.kts")
  assertTrue(mpv.isFile)
  assertTrue(check.isFile)
  assertTrue(gradle.isFile)
  val mpvText=mpv.readText()
  val gradleText=gradle.readText()
  assertTrue(mpvText.contains("libmpv_shared.so"))
  assertTrue(mpvText.contains("libc++_shared.so"))
  assertFalse(mpvText.contains("so.unlink()"))
  assertTrue(gradleText.contains("org.videolan.android:libvlc-all:3.6.5"))
  assertFalse(gradleText.contains("prepare_vlc_natives.py"))
  assertTrue(gradleText.contains("**/libmpv_shared.so"))
  assertFalse(File("../scripts/prepare_vlc_natives.py").isFile || File("scripts/prepare_vlc_natives.py").isFile)
  for(abi in listOf("armeabi-v7a","arm64-v8a")){
   val generated=File("build/generated/mpv/jni/$abi/libmpv_shared.so")
   if(!generated.isFile)continue
   assertTrue(generated.length()>600_000)
   assertFalse(File("build/generated/mpv/jni/$abi/libc++_shared.so").exists())
   val mpvSo=File("build/generated/mpv/jni/$abi/libmpv.so").readBytes().decodeToString(throwOnInvalidSequence=false)
   val playerSo=File("build/generated/mpv/jni/$abi/libplayer.so").readBytes().decodeToString(throwOnInvalidSequence=false)
   assertTrue(mpvSo.contains("libmpv_shared.so"))
   assertFalse(mpvSo.contains("libc++_shared.so"))
   assertTrue(playerSo.contains("libmpv_shared.so"))
   assertFalse(playerSo.contains("libc++_shared.so"))
  }
  val nextlib=File("build/generated/nextlib/jni/armeabi-v7a/libmedia3ext.so")
  if(nextlib.isFile){
   val needed=nextlib.readBytes().decodeToString(throwOnInvalidSequence=false)
   assertTrue(needed.contains("libnxcodec.so"))
   assertFalse(needed.contains("libc++_shared.so"))
  }
  val full=listOf(
   File("build/outputs/apk/release/app-universal-release-unsigned.apk"),
   File("../app/build/outputs/apk/release/app-universal-release-unsigned.apk")
  ).firstOrNull{it.isFile}
  val lite=listOf(
   File("build/outputs/apk/release/app-lite-release-unsigned.apk"),
   File("../app/build/outputs/apk/release/app-lite-release-unsigned.apk")
  ).firstOrNull{it.isFile}
  if(full!=null && lite!=null){
   val proc=ProcessBuilder("python3",check.absolutePath,full.absolutePath,lite.absolutePath).redirectErrorStream(true).start()
   val out=proc.inputStream.bufferedReader().readText()
   assertEquals(out,0,proc.waitFor())
  }
 }
}
