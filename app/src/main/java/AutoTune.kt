package com.mundi.iptvplayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

internal const val AUTO_TUNE_PREFIX="tune:"
internal val autoTuneTitle get()=tr("Empezar a reproducir cuando empiece el programa|Start playback when the programme begins|Lancer la lecture au début du programme|بدء التشغيل عند بداية البرنامج")
internal val autoTuneCancelTitle get()=tr("Cancelar reproducción automática|Cancel automatic playback|Annuler la lecture automatique|إلغاء التشغيل التلقائي")
internal val autoTuneStarted get()=tr("Empieza el programa|The programme is starting|Le programme commence|يبدأ البرنامج")

internal data class ScheduledTune(val id:String,val channelId:String,val mark:Mark,val due:Long)

internal fun encodeTune(tune:ScheduledTune)="${tune.id}\t${tune.channelId}\t${tune.mark.source}\t${tune.mark.token}\t${tune.mark.stamp}\t${tune.mark.title.replace('\t',' ')}\t${tune.due}"

internal fun decodeTune(raw:String):ScheduledTune?{
 val parts=raw.split('\t')
 if(parts.size<7)return null
 val stamp=parts[4].toLongOrNull()?:return null
 val due=parts[6].toLongOrNull()?:return null
 if(parts[0].isBlank() || parts[1].isBlank())return null
 return ScheduledTune(parts[0],parts[1],Mark(parts[2],parts[3],stamp,parts[5]),due)
}

internal fun autoTuneDue(begin:Long,shiftMs:Long)=begin+shiftMs

internal fun tuneMatches(tune:ScheduledTune,mark:Mark)=tune.mark.source==mark.source && tune.mark.token==mark.token && tune.mark.stamp==mark.stamp && tune.mark.title==mark.title

internal fun tuneIsDue(due:Long,now:Long,graceMs:Long=3_600_000L)=now>=due && now-due<=graceMs

private fun Context.tuneAlarm(id:String,profile:String,channelId:String)=PendingIntent.getBroadcast(this,id.hashCode(),
 Intent(this,AutoTuneReceiver::class.java).setAction(AUTO_TUNE_PREFIX+id).putExtra("profile",profile).putExtra("channel",channelId).putExtra("tune",id),
 PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

private fun Main.tuneStore()=prefs
private fun Main.readTunes()=tuneStore().getStringSet("autoTunes",emptySet()).orEmpty().mapNotNull(::decodeTune)

private fun Main.writeTunes(tunes:List<ScheduledTune>){
 tuneStore().edit().putStringSet("autoTunes",tunes.map(::encodeTune).toSet()).apply()
}

internal fun Main.scheduledTune(mark:Mark)=readTunes().firstOrNull{tuneMatches(it,mark)}
internal fun Main.hasAutoTune(channelId:String,title:String)=readTunes().any{it.channelId==channelId && it.mark.title==title}

internal fun Main.restoreAutoTunes(){
 scope.launch(Dispatchers.IO){
  val now=System.currentTimeMillis()
  val kept=readTunes().filter{it.due>now-3_600_000L}
  writeTunes(kept)
  kept.filter{it.due>now}.forEach{runCatching{planTune(it)}}
 }
 watchAutoTunes()
}

private fun Main.planTune(tune:ScheduledTune){
 getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,tune.due,tuneAlarm(tune.id,profile,tune.channelId))
}

internal fun Main.toggleAutoTune(channelId:String,mark:Mark,due:Long){
 val existing=scheduledTune(mark)
 if(existing==null && due<=System.currentTimeMillis()){
  message(w[22]+" · "+autoTuneTitle)
  return
 }
 scope.launch{
  try{
   withContext(Dispatchers.IO){
    val current=readTunes().toMutableList()
    if(existing!=null){
     current.removeAll{it.id==existing.id}
     getSystemService(AlarmManager::class.java).cancel(tuneAlarm(existing.id,profile,existing.channelId))
    }else{
     val tune=ScheduledTune(UUID.randomUUID().toString(),channelId,mark,due)
     current+=tune
     try{planTune(tune)}catch(e:Exception){current.removeAll{it.id==tune.id};writeTunes(current);throw e}
    }
    writeTunes(current)
   }
   message(if(existing==null)"✓ "+autoTuneTitle else "× "+autoTuneCancelTitle)
   watchAutoTunes()
  }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){message(w[22])}
 }
}

internal fun Main.watchAutoTunes(){
 autoTuneJob?.cancel()
 autoTuneJob=scope.launch{
  while(isActive){
   val now=System.currentTimeMillis()
   val next=withContext(Dispatchers.IO){readTunes().minByOrNull{it.due}}
   if(next==null){
    delay(30_000)
    continue
   }
   val wait=(next.due-now).coerceAtLeast(0L)
   if(wait>0)delay(wait.coerceAtMost(30_000L))
   val due=withContext(Dispatchers.IO){readTunes().filter{tuneIsDue(it.due,System.currentTimeMillis())}}
   due.forEach{fireAutoTune(it)}
   if(due.isEmpty() && wait==0L)delay(1_000)
  }
 }
}

internal fun Main.fireAutoTune(tune:ScheduledTune){
 scope.launch{
  withContext(Dispatchers.IO){
   writeTunes(readTunes().filter{it.id!=tune.id})
   getSystemService(AlarmManager::class.java).cancel(tuneAlarm(tune.id,profile,tune.channelId))
  }
  if(isFinishing || isDestroyed)return@launch
  message(autoTuneStarted+" · "+tune.mark.title)
  play(tune.channelId)
 }
}

internal fun Main.consumeAutoTuneIntent(intent:Intent?){
 val channel=intent?.getStringExtra("autoTuneChannel")?:return
 intent.removeExtra("autoTuneChannel")
 if(channel.isNotBlank()){
  message(autoTuneStarted)
  play(channel)
 }
}

class AutoTuneReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  val localized=AppLocale.wrap(context)
  val id=intent.getStringExtra("tune")?:intent.action?.removePrefix(AUTO_TUNE_PREFIX)?:return
  val profile=intent.getStringExtra("profile")?:return
  val channel=intent.getStringExtra("channel")?:return
  val users=localized.getSharedPreferences("users",0)
  if(users.getString("active","")!=profile)return
  val prefs=localized.getSharedPreferences("ui"+profile,0)
  val remaining=prefs.getStringSet("autoTunes",emptySet()).orEmpty().mapNotNull(::decodeTune).filter{it.id!=id}
  prefs.edit().putStringSet("autoTunes",remaining.map(::encodeTune).toSet()).apply()
  val open=Intent(localized,Main::class.java)
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
   .putExtra("autoTuneChannel",channel)
  runCatching{localized.startActivity(open)}
 }
}
