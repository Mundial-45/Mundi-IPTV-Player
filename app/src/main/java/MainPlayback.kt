@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

// Opening a channel, waiting for its first picture and recovering it.
internal fun Main.play(id:String,archive:String?=null,attempt:Int=0,preferSoftware:Boolean=false,resumeAt:Long?=null,forcedEngine:Int?=null,previewOnly:Boolean=false,mark:Mark?=null,decoderPass:Int=0){
 if(!previewOnly)vpnHeld?.cancel()
 if(!VpnGate.ready(this)){
  if(!previewOnly)holdForVpn{play(id,archive,attempt,preferSoftware,resumeAt,forcedEngine,previewOnly,mark,decoderPass)}
  return
 }
 pausedArchive=null
 previewJob?.cancel()
 firstFrameJob?.cancel()
 val retryingChannel=id==current && retryChannel!=null
 // Read before it is cleared: an output that never showed a picture must not be kept for the next channel.
 val pictureShown=firstFrameRendered
 val reopen=id!=current || attempt>0 || decoderPass>0 || archive!=null || previewOnly || player?.playerError!=null
 val session=if(reopen)beginPlaybackSession() else playSession
 if(reopen){
  firstFrameRendered=false
  readyForFrameAt=0L
  openedAt=SystemClock.elapsedRealtime()
 }
 clearNotice()
 if(id!=current && !previewOnly){
  channelCurtain.visibility=View.VISIBLE
  clearBanner()
  alternative?.window?.apply{
   setWindowAnimations(0)
   attributes=attributes.apply{alpha=0f}
  }
 }
 if(alternative!=null)switchingReader()
 watch?.cancel()
 reconnect?.cancel()
 pendingZap?.cancel()
 pendingId=""
 playbackJob?.cancel()
 playbackJob=scope.launch{
  try{
   withTimeoutOrNull(RELEASE_WAIT_MS){vlcClosing?.join()}
   withTimeoutOrNull(RELEASE_WAIT_MS){mpvClosing?.join()}
   withTimeoutOrNull(RELEASE_WAIT_MS){androidClosing?.join()}
   if(!sessionActive(session))return@launch
   val info=withContext(Dispatchers.IO){
    val r=db.rows("""SELECT m.addr,agent,ref,movie,pos,tone,s.reader,m.title FROM media m JOIN sources s ON s.id=m.src
     WHERE m.id=? AND enabled=1 AND hidden=0 ${limitSql()}""",id).first()
    r.take(3).map{db.open(it)}+r.drop(3)
   }
   if(!sessionActive(session))return@launch
   if(attempt>0 || decoderPass>0){
    while(sessionActive(session) && readerBusy())delay(250)
    if(!sessionActive(session) || pendingId.isNotEmpty())return@launch
   }
   val engine=if(archive!=null)0 else if(attempt>0 || decoderPass>0)forcedEngine?:activeReader else if(enabled("fixedReader") && forcedEngine==null && prefs.contains("opt.engine"))readerIds[opt("engine")] else resolveReader(forcedEngine,prefs.getInt("reader.$id",-1),info[6].toInt(),readerIds[opt("engine")])
   if(id!=current){
    tiviTunnelAllowed=true
   }
   if(externalReader(engine)){
    if(id!=current && !previewOnly){
     video.setKeepContentOnPlayerReset(false)
     video.player=null
    }
    release()
    playbackJob=null
    externalPlayback(id)
    return@launch
   }
   if(dialogReader(engine)){
     if(id!=current && !previewOnly){
      video.setKeepContentOnPlayerReset(false)
      video.player=null
     }
     release()
     reviveVideoSurface(true)
     playbackJob=null
     when(engine){
      1->androidPlayback(id,attempt)
      2->vlcPlayback(id,attempt)
      else->mpvPlayback(id,attempt)
     }
     return@launch
   }
   if(engine==activeReader && attempt==0 && id==current && player!=null && video.player===player && !inArchive && archive==null && player?.playerError==null && player?.playbackState==Player.STATE_READY){
    channelCurtain.visibility=View.GONE
    full()
    if(!movie)channelBanner(video.parent as FrameLayout,id)
    player?.play()
    monitor(player!!,id,null,0,preferSoftware,session,decoderPass)
    return@launch
   }
   val resume=resumeAt?:if(info[3]=="1" && archive==null)resumePoint(info[4].toLong()) else 0L
   val fast=engine==FAST || engine==ADAPTIVE
   val wasBrowsing=previewOnly || attempt>0 && panel.visibility==View.VISIBLE
   val movieItem=info[3]=="1"
   val liveItem=!movieItem && archive==null
   val manager=getSystemService(ActivityManager::class.java)
   val ram=ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
   val low=BuildConfig.TCL || manager.isLowRamDevice || ram.totalMem<=2147483648L
   val selectedBuffer=bufferSeconds[if(movieItem && opt("vodBuffer")!=0)opt("vodBuffer") else opt("buffer")]
   val buffer=if(liveItem)liveBufferSeconds(selectedBuffer,low) else selectedBuffer.takeIf{it>0}?:if(low)8 else 12
   val toneChoice=tone(info[5].toInt().takeIf{it>=0}?:prefs.getInt("tone",0))
   val automatic=liveItem && enabled("autoLevel")
   val trim=if(liveItem)channelTrim(id) else 0
   val clean=tiviDspBypass(engine,toneChoice==presets.first() && !automatic && trim==0,enabled("clean") || (attempt>0 && !(liveItem && fastZapReader(engine) && decoderPass==0)))
   val passPrefer=preferSoftware || decoderPassPreferSoftware(engine,enabled("softAudio"),decoderPass,preferSoftware)
   val nextKey=PlayerReuseKey(engine,clean,passPrefer,enabled("software"),enabled("softAudio"),true,opt("buffer"),opt("vodBuffer"),opt("step"),movieItem,enabled("listenOff"),liveItem,archive!=null)
   val reuse=canReuseLivePlayer(playerKey,nextKey,attempt,player!=null && video.player===player,player?.playerError!=null)
   val agent=info[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   val link=archive?:if(info[3]=="0" && opt("streamFormat")==1)hlsForm(info[0]) else info[0]
   logName=cleanLabel(info[7])
   logKind=streamKind(link)
   playingLive=!movie && archive==null
   val delivery=if(fastZapReader(engine) && liveItem && !hlsHint(link) && link.startsWith("http",true))
    TsDelivery(link.substringBefore('?').endsWith(".ts",true) || link.contains("output=ts",true)) else null
   val http=httpFactory(agent,info[2],liveItem,fast,liveItem && fastZapReader(engine) && (attempt>0 || decoderPass>0 || retryingChannel),delivery)
   val extractors=liveExtractors()
   val factory=DefaultMediaSourceFactory(DefaultDataSource.Factory(this@play,http),extractors)
   if(!reuse){
    val surface=video.videoSurfaceView as? android.view.SurfaceView
    val keepOutput=keepNextLibOutput(activeReader,engine,id!=current,
     liveItem && !movie && !inArchive && !previewOnly,
     pictureShown && player?.isPlaying==true && video.player===player && player?.videoFormat!=null,
     attempt,decoderPass,surface?.holder?.surface?.isValid==true && surface.isShown)
    if(keepOutput)tsConnection?.abort()
    if(id!=current && !previewOnly){
     video.setKeepContentOnPlayerReset(false)
     video.player=null
    }
    release(keepOutput)
    reviveVideoSurface(!keepOutput && (id!=current || decoderPass>0 || attempt>0))
   }else{
    playerListener?.let{player?.removeListener(it)}
    analyticsListener?.let{player?.removeAnalyticsListener(it)}
    playerListener=null
    analyticsListener=null
    watch?.cancel()
    reconnect?.cancel()
    readyAt=0L
    decoderName=""
   }
   tsConnection=delivery
   activeReader=engine
   decoderName=""
   if(current!=id){previous=current;current=id}
   inArchive=archive!=null
   archiveMark=mark
   archiveUrl=archive
   movie=movieItem
   cleanAudio=clean
   val p=if(reuse){
    val existing=player!!
    activeDsp?.tone=toneChoice
    existing
   }else{
    val dsp=if(clean)null else Dsp(liveItem).also{it.tone=toneChoice;it.automatic=automatic;it.trimDb=trim;activeDsp=it}
    val renderer=when {
     engine==TIVI -> TiviRender(this@play,dsp)
     clean -> io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory(this@play)
     else -> NextRender(this@play,dsp!!)
    }
    renderer.setEnableDecoderFallback(media3DecoderFallback(enabled("fallback"),attempt))
    if(android.os.Build.VERSION.SDK_INT<29)renderer.forceDisableMediaCodecAsynchronousQueueing()
    val audioSoft=enabled("softAudio") || decoderPassSoftwareCodecs(decoderPass)
    val videoSoft=!tiviHardwareVideoOnly(engine) && (passPrefer || enabled("software") || decoderPassSoftwareCodecs(decoderPass))
    renderer.setExtensionRendererMode(media3ExtensionRendererMode(engine,enabled("softAudio"),videoSoft,decoderPassForceHardware(engine,enabled("softAudio"),decoderPass) || tiviHardwareVideoOnly(engine)))
    if(tiviHardwareVideoOnly(engine) || videoSoft || audioSoft){
     renderer.setMediaCodecSelector(MediaCodecSelector{mime,secure,tunnel->
      val codecs=MediaCodecSelector.DEFAULT.getDecoderInfos(mime,secure,tunnel)
      when {
       tiviHardwareVideoOnly(engine) && mime.startsWith("video/") -> codecs.sortedBy{it.softwareOnly}
       (videoSoft && mime.startsWith("video/")) || (audioSoft && mime.startsWith("audio/")) -> codecs.sortedByDescending{it.softwareOnly}
       else -> codecs
      }
     })
    }
    val step=seekSteps[opt("step")]*1000L
    val plan=loadPlan(liveItem,fast,engine,buffer,low,quickTune=(delivery!=null || hlsHint(link)) && attempt==0 && decoderPass==0 && !retryingChannel)
    val load=DefaultLoadControl.Builder()
     .setBufferDurationsMs(plan.minBufferMs,plan.maxBufferMs,plan.bufferForPlaybackMs,plan.bufferForPlaybackAfterRebufferMs)
     .setTargetBufferBytes(plan.targetBufferBytes)
     .setPrioritizeTimeOverSizeThresholds(true)
    if(plan.live)load.setBackBuffer(0,false)
    val selector=DefaultTrackSelector(this@play)
    val tv=packageManager.hasSystemFeature("android.software.leanback")
    tiviTunnelingActive=tiviTunnelingWanted(engine,tv,clean,tiviTunnelAllowed)
    selector.parameters=selector.buildUponParameters().setTunnelingEnabled(tiviTunnelingActive).build()
    val created=ExoPlayer.Builder(this@play,renderer)
     .setTrackSelector(selector)
     .setSeekBackIncrementMs(step).setSeekForwardIncrementMs(step).setMediaSourceFactory(factory)
     .setLoadControl(load.build()).build()
    player=created
    playerKey=nextKey
    if(enabled("listenOff"))created.setWakeMode(C.WAKE_MODE_NETWORK)
    reviveVideoSurface()
    video.player=created
    created
   }
   systemPlayback.start(!movie && archive==null,engine)
   watchPicture()
   readyAt=0L
   val analytics=object:androidx.media3.exoplayer.analytics.AnalyticsListener{
    override fun onAudioDecoderInitialized(eventTime:androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,decoderName:String,initializedTimestampMs:Long,initializationDurationMs:Long){
     if(player===p)this@play.decoderName=decoderName
    }
   }
   analyticsListener=analytics
   p.addAnalyticsListener(analytics)
   configurePlayer()
   if(stereoOnly(engine,packageManager.hasSystemFeature("android.software.leanback"),clean,enabled("clean"),attempt)){
    val selector=p.trackSelector as? DefaultTrackSelector
    if(selector!=null){
     selector.parameters=selector.buildUponParameters()
      .setMaxAudioChannelCount(2)
      .setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC,MimeTypes.AUDIO_MPEG)
      .setTunnelingEnabled(tiviTunnelingActive)
      .build()
    }else p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
     .setMaxAudioChannelCount(2)
     .setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC,MimeTypes.AUDIO_MPEG)
     .build()
   }
   if(wasBrowsing)browse() else full()
   val fallbackAllowed=attempt==0 && !movie && archive==null && profileFallback(engine)!=null
   val listener=object:Player.Listener{
    val edge=LiveEdge()
    override fun onIsPlayingChanged(isPlaying:Boolean){
     if(player===p)systemPlayback.update(isPlaying,!movie && archive==null)
    }
    override fun onRenderedFirstFrame(){
     if(player!==p || !sessionActive(session))return
     channelCurtain.visibility=View.GONE
     if(!firstFrameRendered && openedAt>0)ErrorLog.add("Abierto",logName,readerNames[activeReader],logKind,"${SystemClock.elapsedRealtime()-openedAt} ms",
      p.videoFormat?.let{"${it.sampleMimeType} ${it.width}x${it.height}"}.orEmpty())
     firstFrameRendered=true
     firstFrameJob?.cancel()
     firstFrameJob=null
     if(enabled("autoCrop"))measureBars()
    }
    override fun onVideoSizeChanged(size:VideoSize){
     if(player===p)pictureEffects()
     if(player===p && panel.visibility==View.GONE)matchRefresh(p.videoFormat?.frameRate?:-1f)
    }
    var triedHls=hlsHint(link)
    var started=false
    override fun onPlayerError(error:PlaybackException){
     if(player!==p || !sessionActive(session))return
     if(error.errorCode==PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && edge.rejoin(!movie && archive==null,engine)){
      readyAt=0L
      p.seekToDefaultPosition()
      p.prepare()
      return
     }
     if(error.errorCode==PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && allowHlsContainerFallback(link,started,triedHls)){
      triedHls=true
      p.setMediaItem(liveItem(link).buildUpon().setMimeType(MimeTypes.APPLICATION_M3U8).build())
      p.prepare()
      p.play()
      return
     }
     if(!movie && archive==null && readerBusy()){
      recover(p,id,null,attempt,preferSoftware,errorCode(error),decoderPass)
      return
     }
     if(engine==TIVI && tiviTunnelAllowed && tunnelingInitFailure(error.errorCode) &&
        tiviTunnelingActive){
      tiviTunnelAllowed=false
      watch?.cancel()
      reconnect?.cancel()
      firstFrameJob?.cancel()
      release()
      reviveVideoSurface(true)
      play(id,archive,attempt,false,resumeAt,engine,previewOnly,mark,0)
      return
     }
     val nextPass=if(engine==TIVI)null else nextDecoderPass(decoderPass,error.errorCode)
     if(nextPass!=null){
      watch?.cancel()
      reconnect?.cancel()
      firstFrameJob?.cancel()
      release()
      reviveVideoSurface(true)
      play(id,archive,attempt,decoderPassPreferSoftware(engine,enabled("softAudio"),nextPass,preferSoftware),resumeAt,engine,previewOnly,mark,nextPass)
      return
     }
     if(!started && fallbackAllowed && switchOnFailure(id))return
     val decoder=decoderOrSinkFailure(error.errorCode)
     recover(p,id,archive,attempt,preferSoftware || decoder,errorCode(error),decoderPass)
    }
    override fun onPlaybackStateChanged(state:Int){
     if(player!==p || !sessionActive(session))return
     if(state==Player.STATE_BUFFERING && started && delivery!=null && p.playWhenReady &&
        opt("retries")>0 && opt("retryWait")==0 && !triedHls){
      val since=SystemClock.elapsedRealtime()
      scope.launch{
       if(!delivery.starved(p.totalBufferedDuration))delay(650)
       if(player===p && sessionActive(session) && p.playWhenReady && p.playbackState==Player.STATE_BUFFERING &&
          p.playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE && (delivery.starved(p.totalBufferedDuration) || delivery.stalledSince(since)))
        recover(p,id,null,attempt,preferSoftware,"BUFFER",decoderPass)
      }
     }
     if(state==Player.STATE_ENDED && !movie && archive==null && p.playWhenReady){
      recover(p,id,null,attempt,preferSoftware,"LIVE · EOF",decoderPass)
     }
     if(state==Player.STATE_READY){
      if(p.playWhenReady && readyAt==0L)readyAt=SystemClock.elapsedRealtime()
      if(readyForFrameAt==0L)readyForFrameAt=SystemClock.elapsedRealtime()
      if(panel.visibility==View.GONE)matchRefresh(p.videoFormat?.frameRate?:-1f)
      armFirstFrameWatch(p,id,archive,attempt,passPrefer,session,decoderPass,engine,mark,previewOnly)
     }
     if(state==Player.STATE_READY && !started){
      started=true
      if(!movie && archive==null && panel.visibility==View.GONE)channelBanner(video.parent as FrameLayout,id)
      brokenUntil.remove(id)
      showQuality()
      if(mark!=null && enabled("history"))scope.launch(Dispatchers.IO){db.changeMark(mark,"seen",System.currentTimeMillis())}
      if(!movie && enabled("history"))prefs.edit().putString("last",id).apply()
      if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
     }
    }
   }
   playerListener=listener
   p.addListener(listener)
   if(reuse){
    p.stop()
    p.setMediaSource(mediaSourceFor(link,http,extractors,delivery),true)
   }else{
    p.setMediaSource(mediaSourceFor(link,http,extractors,delivery))
    if(resume>0)p.seekTo(resume)
   }
   if(!sessionActive(session)){
    if(player===p)release()
    return@launch
   }
   p.prepare()
   p.play()
   monitor(p,id,archive,attempt,passPrefer,session,decoderPass)
  }catch(e:CancellationException){
   if(sessionActive(session) && player!=null && video.player==null)release()
   throw e
  }
  catch(e:Exception){if(video.player==null){release();browse()};message(w[22]+" · "+e.javaClass.simpleName)}
 }
}
internal fun Main.armFirstFrameWatch(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,session:Long,decoderPass:Int,engine:Int,mark:Mark?,previewOnly:Boolean){
 if(firstFrameRendered || listening || enabled("mono") || movie || archive!=null || p.videoFormat==null)return
 firstFrameJob?.cancel()
 firstFrameJob=scope.launch{
  delay(FIRST_FRAME_TIMEOUT_MS)
  if(!sessionActive(session) || player!==p || firstFrameRendered)return@launch
  if(p.playbackState!=Player.STATE_READY)return@launch
  rebindVideoSurface(p)
  delay(1500)
  if(!sessionActive(session) || player!==p || firstFrameRendered)return@launch
  if(readerBusy()){
   recover(p,id,archive,attempt,software,"VIDEO",decoderPass)
   return@launch
  }
  if(engine==TIVI && tiviTunnelingActive){
   tiviTunnelAllowed=false
   release()
   reviveVideoSurface(true)
   play(id,archive,attempt,false,null,TIVI,previewOnly,mark,0)
   return@launch
  }
  val nextPass=if(engine==TIVI)null else nextDecoderPass(decoderPass,4001)
  if(nextPass!=null){
   release()
   reviveVideoSurface(true)
   play(id,archive,attempt,decoderPassPreferSoftware(engine,enabled("softAudio"),nextPass,software),null,engine,previewOnly,mark,nextPass)
  }else recover(p,id,archive,attempt,true,"VIDEO",decoderPass)
 }
}
internal fun Main.monitor(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,session:Long=playSession,decoderPass:Int=0){
 watch?.cancel()
 watch=scope.launch{
  val start=SystemClock.elapsedRealtime()
  var ready=false
  var ticks=0
  val check=FrameWatch(listOf(10,20,30,60)[opt("stall")],(LIVE_FREEZE_MS/LIVE_FREEZE_TICK_MS).toInt())
  val freeze=FreezeWatch()
  val audioWatch=FreezeWatch(12000L)
  val gainGate=GainNoticeGate()
  val loading=BufferProgress(listOf(10L,20L,30L,60L)[opt("stall")]*1000L)
  val nextLive=fastZapReader(activeReader) && !movie && archive==null
  var hadAudio=false
  while(player===p && sessionActive(session)){
   delay(LIVE_FREEZE_TICK_MS)
   if(player!==p || !sessionActive(session))break
   ticks++
   if(ticks%2==0)showQuality()
   val gain=activeDsp?.reportedGain?:0.0
   val visible=panel.visibility==View.GONE && gain>0 && p.isPlaying && p.volume>0f && !readerBusy() && enabled("levelNotice")
   gainGate.read(if(visible)gain else 0.0,SystemClock.elapsedRealtime())?.let{levelNotice.show(it)}
   val buffering=p.playbackState==Player.STATE_BUFFERING
   if(p.playbackState==Player.STATE_READY)ready=true
   if(nextLive){
    val now=SystemClock.elapsedRealtime()
    // Preserve an earned reset when a stable channel enters buffering.
    if(!p.isPlaying && retriesUsed(1,readyAt,now)!=0)readyAt=0L
    else if(p.isPlaying && readyAt==0L)readyAt=now
   }
   if(!ready && buffering && p.playWhenReady && !movie && archive==null && attempt==0 &&
      SystemClock.elapsedRealtime()-start>=startupMillis()){
    if(readerBusy() || !switchOnFailure(id))recover(p,id,archive,attempt,software,"START",decoderPass)
    break
   }
   if(ready && firstFrameTimedOut(true,p.videoFormat!=null && !listening && !enabled("mono"),firstFrameRendered,SystemClock.elapsedRealtime()-(readyForFrameAt.takeIf{it>0}?:start))){
    rebindVideoSurface(p)
   }
   val counters=p.videoDecoderCounters
   counters?.ensureUpdated()
   val frames=counters?.renderedOutputBufferCount?:0
   val video=p.videoFormat!=null && !listening && !enabled("mono")
   val active=p.playWhenReady && p.playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
    (buffering || p.playbackState==Player.STATE_READY)
   if(nextLive){
    if(loading.expired(SystemClock.elapsedRealtime(),active && buffering,p.totalBufferedDuration)){
     recover(p,id,null,attempt,software,"BUFFER",decoderPass)
     break
    }
    val audio=p.audioDecoderCounters
    audio?.ensureUpdated()
    val rendered=audio?.renderedOutputBufferCount?:0
    if(rendered>0 && p.audioFormat!=null)hadAudio=true
    val expected=p.isPlaying && p.volume>0 && hadAudio && !listening && !p.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
    if(audioWatch.tick(SystemClock.elapsedRealtime(),expected,false,rendered.toLong())){
     recover(p,id,null,attempt,software,"AUDIO",decoderPass)
     break
    }
   }
   if(check.tick(active && !(nextLive && buffering),buffering,video,frames)){
    recover(p,id,archive,attempt,software || !buffering,if(buffering)"BUFFER" else "VIDEO",decoderPass)
    break
   }
   if(!movie && archive==null &&
      freeze.tick(SystemClock.elapsedRealtime(),active && ready && !buffering && video,false,freezeProgressToken(frames.toLong(),p.currentPosition))){
    recover(p,id,archive,attempt,software,"VIDEO",decoderPass)
    break
   }
  }
 }
}
internal fun Main.recover(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,reason:String,decoderPass:Int=0){
 if(player!==p || reconnect?.isActive==true)return
 watch?.cancel()
 firstFrameJob?.cancel()
 val limit=retryCounts[opt("retries")]
 val used=if(!movie && archive==null && (activeReader==RESILIENT || fastZapReader(activeReader)))retriesUsed(attempt,readyAt,SystemClock.elapsedRealtime()) else attempt
 val live=!movie && archive==null
 val engine=activeReader
 val reset=restartDefaultDecoder(engine,live,reason)
 if(live){
  p.pause()
  // Cancel outstanding segment reads before the backoff, even with an open menu.
  // Keep the player object for controls until the replacement is ready to start.
  if(fastZapReader(engine)){tsConnection?.abort();p.stop()}
  liveError(id,activeReader,reason,used,limit)
 }
 if(used>=limit){
  if(live)markBroken(id)
  else {release();browse();message(w[22]+" · "+reason)}
  return
 }
 if(!live)message("↻ "+(used+1)+"/"+limit+" · "+reason)
 reconnect=scope.launch{
  delay(recoveryWait(engine,live,used,opt("retryWait")))
  while(live && player===p && readerBusy())delay(250)
  if(player===p && pendingId.isEmpty() && (live || p.playWhenReady)){
   val pos=if(movie || archive!=null)p.currentPosition else null
   reconnect=null
   val pass=if(reset)0 else if(software)decoderPass.coerceAtLeast(1) else decoderPass
   play(id,archive,used+1,software && !reset,pos,forcedEngine=engine,mark=archiveMark,decoderPass=pass)
  }else if(player===p)monitor(p,id,archive,used,software,decoderPass=decoderPass)
 }
}
