package com.mundi.iptvplayer

import android.os.SystemClock
import kotlinx.coroutines.*

internal fun retryDelay(attempt:Int,option:Int)=
 listOf(1000L shl attempt.coerceIn(0,4),500L,1000L,2000L,5000L)[option]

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
  val check=PositionWatch(SystemClock.elapsedRealtime(),host.startupMillis(),listOf(10L,20L,30L,60L)[host.opt("stall")]*1000)
  host.watch=host.scope.launch{
   while(ownsStream() && !failed){
    delay(1000)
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
  if(!prepared && attempt==0 && host.switchOnFailure(id,owner.engine))return
  val limit=retryCounts[host.opt("retries")]
  if(attempt>=limit){
   host.markBroken(id)
   host.message(host.w[22]+" · "+reason)
   host.switchingReader()
   host.liveWindow?.dismiss()
   host.browse()
   return
  }
  host.message("↻ "+(attempt+1)+"/"+limit+" · "+reason)
  host.reconnect=host.scope.launch{
   delay(retryDelay(attempt,host.opt("retryWait")))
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
