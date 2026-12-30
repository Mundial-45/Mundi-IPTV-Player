package com.mundi.iptvplayer

import android.os.SystemClock
import kotlinx.coroutines.*

internal fun retryDelay(attempt:Int,option:Int)=
 listOf(1000L shl attempt.coerceIn(0,4),500L,1000L,2000L,5000L)[option]

internal fun recoveryWait(engine:Int,live:Boolean,used:Int,option:Int):Long=
 if(live && fastZapReader(engine) && option==0)0L else retryDelay(used,option)

internal class PositionWatch(start:Long,private val startup:Long,private val stall:Long){
 private var changed=start
 private var last:Long?=null
 fun expired(now:Long,prepared:Boolean,paused:Boolean,position:Long):Boolean{
  if(!prepared)return now-changed>=startup
  if(paused || position!=last){
   last=position
   changed=now
  }
  return !paused && now-changed>=stall
 }
}

// Only live streams use this monitor. A new dialog always owns a new retry budget index.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class LiveRecovery(
 private val host:Main,private val owner:ReaderDialog,private val id:String,private val attempt:Int
){
 private var prepared=false
 private var failed=false
 private fun ownsStream()=host.current==id && host.alternative===owner && owner.isShowing &&
  !host.isFinishing && !host.isDestroyed

 fun ready(){
  if(!failed && ownsStream()){
   prepared=true
   host.brokenUntil.remove(id)
  }
 }

 fun monitor(paused:()->Boolean,position:()->Long){
  val check=PositionWatch(SystemClock.elapsedRealtime(),host.startupMillis(),LIVE_FREEZE_MS)
  host.watch=host.scope.launch{
   while(ownsStream() && !failed){
    delay(LIVE_FREEZE_TICK_MS)
    if(!ownsStream() || failed)break
    val stopped=prepared && paused()
    val time=if(prepared && !stopped)position() else 0L
    if(check.expired(SystemClock.elapsedRealtime(),prepared,stopped,time)){
     fail(if(prepared)"STALL" else "START")
     break
    }
   }
  }
 }

 fun fail(reason:String){
  if(failed || !ownsStream())return
  failed=true
  host.watch?.cancel()
  val limit=retryCounts[host.opt("retries")]
  host.liveError(id,owner.engine,reason,attempt,limit)
  if(attempt>=limit){
   host.markBroken(id)
   return
  }
  host.reconnect=host.scope.launch{
   delay(retryDelay(attempt,host.opt("retryWait")))
   while(ownsStream() && host.readerBusy())delay(250)
   if(ownsStream()){
    host.reconnect=null
    host.play(id,attempt=attempt+1,forcedEngine=owner.engine)
   }
  }
 }
}

internal fun Main.markBroken(id:String){
 val minutes=listOf(0,5,15,30,60)[opt("skipBroken")]
 if(minutes>0)brokenUntil[id]=SystemClock.elapsedRealtime()+minutes*60000L
}

// A retry must not take focus from a list, player controls or a nested settings dialog.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.readerBusy():Boolean{
 val dialog=alternative as? ReaderDialog
 return liveWindow?.isShowing==true || playerBarVisible || dialog?.toolbarVisible?.invoke()==true ||
  !(dialog?.window?.decorView?.hasWindowFocus()?:hasWindowFocus())
}

internal fun restartDefaultDecoder(engine:Int,live:Boolean,reason:String)=
 fastZapReader(engine) && live && !decoderFailureReason(reason)

private fun decoderFailureReason(reason:String)=reason.contains("DECOD") || reason.contains("AUDIO_TRACK")
