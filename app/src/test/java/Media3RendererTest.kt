package com.mundi.iptvplayer

import androidx.media3.exoplayer.DefaultRenderersFactory
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Media3RendererTest {
 @Test fun hardwareReadersKeepMediaCodecFirst(){
  for(engine in listOf(0,FAST,ADAPTIVE,RESILIENT,TIVI,OTTN)){
   assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(engine,false,false))
  }
 }
 @Test fun classicNextlibAndSoftAudioKeepHardwareVideoFirst(){
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(CLASSIC,false,false))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(NEXTLIB,false,false))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(0,true,false))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER,media3ExtensionRendererMode(FAST,false,true))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER,media3ExtensionRendererMode(RESILIENT,true,true))
 }
 @Test fun decoderFallbackAlwaysEnabled(){
  assertTrue(media3DecoderFallback(false,0))
  assertTrue(media3DecoderFallback(true,0))
  assertTrue(media3DecoderFallback(false,1))
  assertTrue(media3DecoderFallback(true,2))
 }
 @Test fun forcedHardwareKeepsMediaCodecFirstOnClassicRetry(){
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(CLASSIC,false,false,true))
  assertEquals(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,media3ExtensionRendererMode(NEXTLIB,false,true,true))
 }
}
