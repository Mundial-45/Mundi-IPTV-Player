package com.mundi.iptvplayer

const val LIVE_FREEZE_MS=7000L
const val LIVE_FREEZE_TICK_MS=1000L

// Count consecutive stalled intervals, ignoring pauses, audio-only and suppressed playback.
class FrameWatch(private val bufferingTicks:Int=10, private val freezeTicks:Int=7) {
 private var lastFrames=-1
 private var stalled=0
 fun tick(active:Boolean,buffering:Boolean,video:Boolean,frames:Int):Boolean{
  if(!active || (!video && !buffering) || frames!=lastFrames)stalled=0 else stalled++
  lastFrames=frames
  return stalled>=if(buffering)bufferingTicks else freezeTicks
 }
}

class FreezeWatch(private val timeoutMs:Long=LIVE_FREEZE_MS) {
 private var lastToken=Long.MIN_VALUE
 private var changedAt=0L
 private var armed=false
 fun tick(now:Long,active:Boolean,paused:Boolean,token:Long):Boolean {
  if(!active || paused){
   armed=false
   lastToken=token
   changedAt=now
   return false
  }
  if(!armed || token!=lastToken){
   armed=true
   lastToken=token
   changedAt=now
   return false
  }
  return now-changedAt>=timeoutMs
 }
}

fun freezeProgressToken(frames:Long,positionMs:Long)=if(frames>=0)frames else positionMs

fun hlsHint(link:String):Boolean {
 val path=link.substringBefore('?').lowercase()
 return path.endsWith(".m3u8") || link.contains("output=m3u8",true) || link.contains("format=m3u8",true) || link.contains("extension=m3u8",true)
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

fun enginePrefersFfmpeg(engine:Int,softAudio:Boolean)=false

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun media3ExtensionRendererMode(engine:Int,softAudio:Boolean,preferSoftware:Boolean,forceHardware:Boolean=false)=
 if(engine==TIVI || forceHardware || !preferSoftware)
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
 else
  androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER

fun media3DecoderFallback(fallback:Boolean,attempt:Int)=true

fun nextDecoderPass(pass:Int,errorCode:Int):Int? {
 if(!decoderOrSinkFailure(errorCode) || pass<0 || pass>=DECODER_PASS_LIMIT) return null
 return pass+1
}

fun decoderPassPreferSoftware(engine:Int,softAudio:Boolean,pass:Int,userPreferSoftware:Boolean):Boolean {
 if(engine==TIVI) return false
 if(userPreferSoftware || pass>=DECODER_PASS_LIMIT) return true
 return pass>0
}

fun tiviHardwareVideoOnly(engine:Int)=engine==TIVI
fun tiviDspBypass(engine:Int,toneNeutral:Boolean,clean:Boolean)=clean || ((engine==TIVI || engine==OTTN) && toneNeutral)
// NextLib, TiVi and OttN share the quick tune, output reuse and stall recovery.
fun fastZapReader(engine:Int)=engine==NEXTLIB || engine==TIVI || engine==OTTN
// TiVi and OttN keep multichannel audio on TV unless compatible audio or a retry asks for stereo.
fun stereoOnly(engine:Int,tv:Boolean,clean:Boolean,compatible:Boolean,attempt:Int)=
 !tv || (clean && ((engine!=TIVI && engine!=OTTN) || compatible || attempt>0))
fun tiviTunnelingWanted(engine:Int,tv:Boolean,dspBypass:Boolean,tunnelAllowed:Boolean)=
 engine==TIVI && tv && dspBypass && tunnelAllowed
fun tunnelingInitFailure(errorCode:Int)=decoderInitFailure(errorCode) || errorCode in 5001..5004
fun mpvAbiNotice(lite:Boolean,detail:String?):String {
 if(lite)return mpvLiteNotice
 val hint=detail?.replace('\n',' ')?.trim().orEmpty().take(60)
 return if(hint.isBlank())"MPV · ABI" else "MPV · ABI · $hint"
}
fun vlcAbiNotice(detail:String?):String {
 val hint=detail?.replace('\n',' ')?.trim().orEmpty().take(60)
 return if(hint.isBlank())"VLC · ABI" else "VLC · ABI · $hint"
}

fun decoderPassForceHardware(engine:Int,softAudio:Boolean,pass:Int)=false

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

fun loadPlan(live:Boolean,fast:Boolean,engine:Int,bufferSeconds:Int,lowRam:Boolean,quickTune:Boolean=false):LoadPlan {
 val playback=when {
  !live -> 900
  fastZapReader(engine) && quickTune -> 350
  engine==FAST || engine==TIVI -> 800
  else -> 1000
 }
 val rebuffer=when {
  !live -> if(fast) 1200 else 2000
  else -> 2500
 }
 val min=maxOf(if(live) 5000 else 3000, playback, rebuffer)
 val requested=(bufferSeconds*1000).coerceAtLeast(min)
 val max=if(live) requested.coerceAtLeast(if(lowRam)12000 else 16000) else requested
 val bytes=(if(lowRam)12 else 20)*1024*1024
 return LoadPlan(min,max,playback,rebuffer,bytes,live)
}

fun liveBufferSeconds(selected:Int,lowRam:Boolean)=if(selected>0)selected else if(lowRam)12 else 16

fun vlcCacheMs(bufferSeconds:Int,live:Boolean,lowRam:Boolean):Int {
 val seconds=if(live)liveBufferSeconds(bufferSeconds,lowRam) else bufferSeconds.coerceAtLeast(if(lowRam)8 else 12)
 return (seconds*1000).coerceAtLeast(if(live)3000 else 1500)
}

fun vlcLiveOptions(cacheMs:Int,live:Boolean,software:Boolean,speedMode:Int):List<String> {
 val cache=cacheMs.coerceAtLeast(if(live)3000 else 1500)
 val args=arrayListOf(
  "--quiet",
  "--network-caching=$cache",
  "--live-caching=$cache",
  "--file-caching=$cache",
  "--clock-jitter=0",
  "--clock-synchro=0",
  "--no-drop-late-frames",
  "--no-skip-frames",
  "--avcodec-hw=${if(software)"none" else "any"}"
 )
 if(speedMode==1)args.add("--avcodec-skiploopfilter=4")
 if(speedMode==2)args.add("--avcodec-skiploopfilter=0")
 return args
}

fun mpvHwdec(software:Boolean,attempt:Int)=if(software || attempt>0)"no" else "mediacodec-copy,mediacodec"

fun mpvCacheSeconds(bufferSeconds:Int,live:Boolean,lowRam:Boolean)=
 if(live)liveBufferSeconds(bufferSeconds,lowRam) else bufferSeconds.coerceAtLeast(if(lowRam)8 else 12)

fun mpvCanLoad(surfaceReady:Boolean,alreadyLoaded:Boolean)=surfaceReady && !alreadyLoaded

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun tsExtractorFlags()=
 androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS or
  androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
  androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS

fun tsTimestampSearchBytes()=188*8000

// A growing buffer is progress, but a trickle must not postpone recovery forever.
internal class BufferProgress(private val timeout:Long){
 private var started=-1L
 private var changed=0L
 private var high=0L
 fun expired(now:Long,waiting:Boolean,bufferMs:Long):Boolean{
  if(!waiting){started=-1L;return false}
  if(started<0){
   started=now
   changed=now
   high=bufferMs
  }else if(bufferMs-high>=250){
   changed=now
   high=bufferMs
  }
  return now-changed>=timeout || now-started>=timeout*2
 }
}

// Retain only the TV output. Each channel still gets a fresh decoder and HTTP call.
internal fun keepNextLibOutput(previous:Int,next:Int,changed:Boolean,live:Boolean,
 playingVideo:Boolean,attempt:Int,decoderPass:Int,validSurface:Boolean)=
 fastZapReader(next) && previous==next && changed && live && playingVideo &&
 attempt==0 && decoderPass==0 && validSurface
