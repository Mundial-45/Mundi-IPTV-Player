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

fun decoderInitFailure(errorCode:Int)=errorCode==4001 || errorCode==4002

const val DECODER_PASS_LIMIT=2
const val FIRST_FRAME_TIMEOUT_MS=3000L
const val RELEASE_WAIT_MS=2500L

fun enginePrefersFfmpeg(engine:Int,softAudio:Boolean)=engine==NEXTLIB || engine==CLASSIC || softAudio

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun media3ExtensionRendererMode(engine:Int,softAudio:Boolean,preferSoftware:Boolean,forceHardware:Boolean=false)=
 if(forceHardware)
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
 else if(enginePrefersFfmpeg(engine,softAudio) || preferSoftware)
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
 else
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON

fun media3DecoderFallback(fallback:Boolean,attempt:Int)=true

fun nextDecoderPass(pass:Int,errorCode:Int):Int? {
 if(!decoderOrSinkFailure(errorCode) || pass<0 || pass>=DECODER_PASS_LIMIT) return null
 return pass+1
}

fun decoderPassPreferSoftware(engine:Int,softAudio:Boolean,pass:Int,userPreferSoftware:Boolean):Boolean {
 if(userPreferSoftware || pass>=DECODER_PASS_LIMIT) return true
 if(pass<=0) return enginePrefersFfmpeg(engine,softAudio)
 return !enginePrefersFfmpeg(engine,softAudio)
}

fun decoderPassForceHardware(engine:Int,softAudio:Boolean,pass:Int)=
 pass==1 && enginePrefersFfmpeg(engine,softAudio)

fun decoderPassSoftwareCodecs(pass:Int)=pass>=DECODER_PASS_LIMIT

fun shouldEscalateDecoder(pass:Int,errorCode:Int)=nextDecoderPass(pass,errorCode)!=null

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
 // Android 8 TV devices often expose one hardware decoder. Reusing ExoPlayer
 // called stop() without waiting for the codec to leave, so the next channel
 // inherited a busy decoder and a stale Surface. Live zaps always release first.
 return false
}

fun playbackSessionActive(session:Long,current:Long,closed:Boolean=false)=
 session>0L && !closed && session==current

fun zapMustReleasePrevious(hasPlayer:Boolean,channelChanged:Boolean,engineChanged:Boolean,hasError:Boolean)=
 hasPlayer && (channelChanged || engineChanged || hasError)

fun surfaceResetNeeded(engineChanged:Boolean,decoderFailed:Boolean,firstFrameTimedOut:Boolean,surfaceInvalid:Boolean)=
 engineChanged || decoderFailed || firstFrameTimedOut || surfaceInvalid

fun firstFrameTimedOut(ready:Boolean,hasVideo:Boolean,firstFrame:Boolean,readyForMs:Long,timeoutMs:Long=FIRST_FRAME_TIMEOUT_MS)=
 ready && hasVideo && !firstFrame && readyForMs>=timeoutMs

class ZapSession {
 var current=0L
  private set
 fun next():Long {
  current+=1
  return current
 }
 fun accepts(session:Long,closed:Boolean=false)=playbackSessionActive(session,current,closed)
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
