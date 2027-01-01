package com.mundi.iptvplayer

import android.app.*
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.PowerManager
import androidx.media3.common.*

/** Foreground notification while the user has explicitly enabled screen-off playback. */
class ListeningService:Service(){
 override fun attachBaseContext(base:android.content.Context){
  super.attachBaseContext(AppLocale.wrap(base))
 }
 companion object{@Volatile var running=false;private set}
 override fun onDestroy(){running=false;OpenVpn.plan();Ikev2Vpn.plan();super.onDestroy()}
 override fun onBind(intent:Intent?)=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  val channel="mundi-listening"
  getSystemService(NotificationManager::class.java).createNotificationChannel(
   NotificationChannel(channel,"Mundi IPTV Player",NotificationManager.IMPORTANCE_LOW))
  val open=PendingIntent.getActivity(this,0,Intent(this,Main::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE)
  val style=Notification.MediaStyle()
  @Suppress("DEPRECATION")
  val token=intent?.getParcelableExtra<MediaSession.Token>("token")
  if(token!=null)style.setMediaSession(token)
  startForeground(27,Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_media_play)
   .setContentTitle("Mundi IPTV Player").setContentIntent(open).setStyle(style)
   .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).build())
  running=true
  return START_NOT_STICKY
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class SystemPlayback(private val host:Main){
 private var session:MediaSession?=null
 private var service=false
 fun start(live:Boolean,reader:Int){
  close()
  val s=MediaSession(host,"Mundi")
  session=s
  s.setCallback(object:MediaSession.Callback(){
   override fun onSkipToNext(){if(live && session===s)host.zap(1,reader)}
   override fun onSkipToPrevious(){if(live && session===s)host.zap(-1,reader)}
   override fun onStop(){if(session===s){host.alternative?.dismiss();host.release();host.current="";host.browse()}}
   private fun playing(value:Boolean){
    if(session!==s || live)return
    host.player?.let{it.playWhenReady=value}
    val d=host.alternative as? ReaderDialog
    if(d!=null && d.playing()!=value)d.readerAction(9)
   }
   override fun onPlay()=playing(true)
   override fun onPause()=playing(false)
  })
  s.isActive=true
  update(false,live)
  if(host.enabled("listenOff") && host.player!=null && host.getSystemService(PowerManager::class.java).isInteractive){
   service=runCatching{host.startForegroundService(Intent(host,ListeningService::class.java).putExtra("token",s.sessionToken))!=null}.getOrDefault(false)
  }
 }
 fun update(playing:Boolean,live:Boolean){
  val keys=if(live)PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
   else PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE
  session?.setPlaybackState(PlaybackState.Builder().setActions(keys or PlaybackState.ACTION_STOP)
   .setState(if(playing)PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,if(playing)1f else 0f).build())
 }
 fun keepAudio()=service && !host.isFinishing && !host.unlocked && host.player?.isPlaying==true &&
  !host.getSystemService(PowerManager::class.java).isInteractive
 fun close(){
  session?.release()
  session=null
  if(service)host.stopService(Intent(host,ListeningService::class.java))
  service=false
 }
}
