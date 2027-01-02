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

// Playback sessions, video surfaces, sources and releasing the players.
internal fun Main.reconfigureDsp(){
 val p=player?:return
 val live=!movie && !inArchive
 val pos=p.currentPosition
 val playing=p.playWhenReady
 p.stop()
 p.prepare()
 if(!live && pos>0)p.seekTo(pos)
 if(playing)p.play()
}
internal fun Main.httpFactory(agent:String,referer:String,live:Boolean,fast:Boolean,fresh:Boolean,delivery:TsDelivery?):HttpDataSource.Factory{
 // Discard any keep-alive connection associated with a failed live session.
 // Segments within the new stream still share their own connection pool.
 val client=if(fresh)streamClient.newBuilder()
  .connectionPool(okhttp3.ConnectionPool(2,30,java.util.concurrent.TimeUnit.SECONDS)).build() else streamClient
 val http:HttpDataSource.Factory=if(live || fast)
  androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(delivery?.calls(client)?:client).setUserAgent(agent)
 else DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setUserAgent(agent)
 if(referer.isNotBlank())http.setDefaultRequestProperties(mapOf("Referer" to referer))
 return http
}
internal fun Main.liveExtractors()=DefaultExtractorsFactory()
 .setTsExtractorFlags(tsExtractorFlags())
 .setTsExtractorTimestampSearchBytes(tsTimestampSearchBytes())
 .setConstantBitrateSeekingEnabled(true)
internal fun Main.liveItem(link:String)=MediaItem.Builder().setUri(link).apply{
 if(hlsHint(link))setMimeType(MimeTypes.APPLICATION_M3U8)
 setLiveConfiguration(
  MediaItem.LiveConfiguration.Builder()
   .setMinPlaybackSpeed(1f)
   .setMaxPlaybackSpeed(1f)
   .build()
 )
}.build()
internal fun Main.mediaSourceFor(link:String,http:HttpDataSource.Factory,extractors:DefaultExtractorsFactory,delivery:TsDelivery?):MediaSource{
 val data=DefaultDataSource.Factory(this,http)
 if(delivery!=null)data.setTransferListener(delivery)
 val item=liveItem(link)
 return if(hlsHint(link)) HlsMediaSource.Factory(data).setAllowChunklessPreparation(true).createMediaSource(item)
 else DefaultMediaSourceFactory(data,extractors).createMediaSource(item)
}
internal fun Main.startupMillis()=listOf(5000L,8000L,12000L,20000L)[opt("startLimit")]
internal fun Main.switchOnFailure(id:String):Boolean{
 if(current!=id || isFinishing || isDestroyed)return false
 val source=activeReader
 val target=profileFallback(source)?:return false
 message(readerNames[source]+" → "+readerNames[target])
 release()
 reviveVideoSurface(true)
 play(id,forcedEngine=target)
 return true
}
internal fun Main.beginPlaybackSession():Long {
 playSession+=1
 return playSession
}
internal fun Main.sessionActive(session:Long)=playbackSessionActive(session,playSession)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.reviveVideoSurface(force:Boolean=false){
 val surface=video.videoSurfaceView
 val invalid=surface==null || surface.width==0 || surface.height==0 || surface.visibility!=View.VISIBLE
 if(force || surfaceResetNeeded(false,false,false,invalid)){
  surface?.visibility=View.INVISIBLE
  surface?.visibility=View.VISIBLE
 }else surface?.visibility=View.VISIBLE
 video.visibility=View.VISIBLE
 video.setShowBuffering(if(enabled("hideBuffer"))PlayerView.SHOW_BUFFERING_NEVER else PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
}
// Sound without picture leaves no error behind: count the frames that reach the screen.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.watchPicture(){
 pictureJob?.cancel()
 if(pictureId!=current){pictureId=current;pictureRepairs=0}
 pictureJob=scope.launch{
  var seen:ExoPlayer?=null
  var frames=0
  var bad=0
  while(true){
   delay(3000)
   val p=player
   if(p==null || listening){seen=null;bad=0;continue}
   val count=p.videoDecoderCounters?.let{it.ensureUpdated();it.renderedOutputBufferCount}?:0
   val advanced=if(p===seen)count>frames else count>0
   seen=p
   frames=count
   val surface=video.videoSurfaceView as? android.view.SurfaceView
   val surfaceReady=video.player===p && surface!=null && surface.isShown && surface.width>0 && surface.holder.surface.isValid
   val groups=p.currentTracks.groups.filter{it.type==C.TRACK_TYPE_VIDEO}
   val facts=arrayOf(logName,readerNames[activeReader],"pista de vídeo "+when{groups.isEmpty()->"no";groups.any{it.isSelected}->"sí";else->"sin elegir"},
    if(advanced)"imágenes sí" else "imágenes no",if(surfaceReady)"pantalla sí" else "pantalla no")
   if(justReturned){justReturned=false;ErrorLog.add("VUELTA",*facts)}
   val playing=p.isPlaying
   bad=if(playing && groups.isNotEmpty() && !(advanced && surfaceReady))bad+1 else 0
   val repair=pictureRepair(playing,groups.isNotEmpty(),advanced,surfaceReady,bad,pictureRepairs)
   if(repair==0)continue
   ErrorLog.add("SIN VIDEO",*facts)
   pictureRepairs+=1
   bad=0
   // A film or catch-up keeps its player, so the position is not lost.
   if(repair==1 || !playingLive)rebindVideoSurface(p)
   else{
    val id=current
    release()
    reviveVideoSurface(true)
    openedAt=SystemClock.elapsedRealtime()
    play(id)
    return@launch
   }
  }
 }
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.rebindVideoSurface(p:ExoPlayer){
 if(player!==p)return
 try{p.clearVideoSurface()}catch(_:Exception){}
 video.player=null
 reviveVideoSurface()
 video.videoSurfaceView?.visibility=View.INVISIBLE
 video.videoSurfaceView?.visibility=View.VISIBLE
 video.player=p
}
internal fun Main.switchingReader(){
 panel.visibility=View.INVISIBLE
 alternative?.let{
  alternative=null
  val reader=it as? ReaderDialog
  if(reader?.engine==2 || reader?.engine==MPV)reader.beforeSwitch() else it.dismiss()
 }
}
internal fun Main.clearBanner(){
 bannerJob?.cancel()
 bannerJob=null
 bannerView?.let{(it.parent as? ViewGroup)?.removeView(it)}
 bannerView=null
 bannerHeader?.let{(it.parent as? ViewGroup)?.removeView(it)}
 bannerHeader=null
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.release(keepOutput:Boolean=false){
 levelNotice.clear()
 barJob?.cancel()
 barZoom=1f
 systemPlayback.close()
 if(!keepOutput)restoreDisplay()
 clearNotice()
 clearBanner()
 liveWindow?.dismiss()
 hidePlayerBar()
 watch?.cancel()
 firstFrameJob?.cancel()
 firstFrameJob=null
 firstFrameRendered=false
 readyForFrameAt=0L
 pendingZap?.cancel()
 pendingId=""
 clockView.visibility=View.GONE
 qualityView.visibility=View.GONE
 reconnect?.cancel()
 playerListener?.let{player?.removeListener(it)}
 analyticsListener?.let{player?.removeAnalyticsListener(it)}
 playerListener=null
 analyticsListener=null
 activeDsp=null
 playerKey=null
 tsConnection?.abort()
 tsConnection=null
 val p=player
 if(p!=null){
  try{p.clearVideoSurface()}catch(_:Exception){}
 }
 video.player=null
 video.videoSurfaceView?.visibility=View.VISIBLE
 if(p==null)return
 val savedMark=archiveMark
 if(savedMark!=null && enabled("resume") && p.playbackState!=Player.STATE_IDLE){
  val pos=if(p.playbackState==Player.STATE_ENDED)0L else p.currentPosition
  scope.launch(Dispatchers.IO){db.changeMark(savedMark,"pos",pos)}
 }
 archiveMark=null
 archiveUrl=null
 if(movie){
  val id=current
  val pos=if(p.playbackState==Player.STATE_ENDED)0L else p.currentPosition
  scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",pos,id)}
 }
 video.keepScreenOn=false
 video.player=null
 p.release()
 player=null
}
