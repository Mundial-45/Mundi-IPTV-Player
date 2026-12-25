package com.mundi.iptvplayer

// Count consecutive stalled intervals, ignoring pauses, audio-only and suppressed playback.
class FrameWatch(private val bufferingTicks:Int=10) {
 private var lastFrames=-1
 private var stalled=0
 fun tick(active:Boolean,buffering:Boolean,video:Boolean,frames:Int):Boolean{
  if(!active || (!video && !buffering) || frames!=lastFrames)stalled=0 else stalled++
  lastFrames=frames
  return stalled>=if(buffering)bufferingTicks else 5
 }
}

fun hlsHint(link:String):Boolean {
 val path=link.substringBefore('?').lowercase()
 return path.endsWith(".m3u8") || link.contains("output=m3u8",true) || link.contains("format=m3u8",true)
}

fun tsHint(link:String):Boolean {
 val path=link.substringBefore('?').substringBefore('#').lowercase()
 return path.endsWith(".ts") || path.endsWith(".mts") || path.endsWith(".m2ts")
}

fun allowHlsContainerFallback(link:String,started:Boolean,triedHls:Boolean):Boolean {
 if(started || triedHls) return false
 if(!(link.startsWith("http://") || link.startsWith("https://"))) return false
 return !tsHint(link) && !hlsHint(link)
}

fun decoderOrSinkFailure(errorCode:Int)=errorCode in 4001..4005 || errorCode in 5001..5004

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun media3ExtensionRendererMode(engine:Int,softAudio:Boolean,preferSoftware:Boolean)=
 if(engine==NEXTLIB || engine==CLASSIC || softAudio || preferSoftware)
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
 else
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON

fun media3DecoderFallback(fallback:Boolean,attempt:Int)=fallback || attempt>0

data class PlayerReuseKey(
 val engine:Int,
 val clean:Boolean,
 val preferSoftware:Boolean,
 val software:Boolean,
 val softAudio:Boolean,
 val fallback:Boolean,
 val buffer:Int,
 val vodBuffer:Int,
 val step:Int,
 val movie:Boolean,
 val listenOff:Boolean,
 val live:Boolean,
 val archive:Boolean
)

fun canReuseLivePlayer(active:PlayerReuseKey?,next:PlayerReuseKey,attempt:Int,hasPlayer:Boolean,hasError:Boolean):Boolean {
 if(!hasPlayer || active==null || attempt!=0 || hasError) return false
 if(!active.live || !next.live || active.movie || next.movie || active.archive || next.archive) return false
 return active==next
}

data class LoadPlan(
 val minBufferMs:Int,
 val maxBufferMs:Int,
 val bufferForPlaybackMs:Int,
 val bufferForPlaybackAfterRebufferMs:Int,
 val targetBufferBytes:Int,
 val live:Boolean
)

fun loadPlan(live:Boolean,fast:Boolean,engine:Int,bufferSeconds:Int,lowRam:Boolean):LoadPlan {
 val playback=when {
  !live -> 900
  engine==FAST -> 200
  else -> 250
 }
 val rebuffer=when {
  !live -> if(fast) 1200 else 2000
  fast || engine==FAST -> 1000
  else -> 1500
 }
 val min=maxOf(if(live) 2000 else 3000, playback, rebuffer)
 val max=(bufferSeconds*1000).coerceAtLeast(min)
 return LoadPlan(min,max,playback,rebuffer,(if(lowRam)10 else 16)*1024*1024,live)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun tsExtractorFlags()=
 androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS or
  androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
  androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS
