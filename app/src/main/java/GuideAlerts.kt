package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.*
import java.util.UUID

private const val CHANNEL="programme"
internal fun Library.alertId(mark:Mark)=rows("SELECT id FROM alerts WHERE src=? AND token=? AND stamp=? AND title=?",*mark.args).firstOrNull()?.first()
private fun Context.alarm(id:String,profile:String)=PendingIntent.getBroadcast(this,0,
 Intent(this,GuideAlertReceiver::class.java).setAction(id).putExtra("profile",profile),
 PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
private fun Context.plan(id:String,profile:String,due:Long){
 getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,alarm(id,profile))
}
internal fun Main.restoreAlerts(){
 scope.launch(Dispatchers.IO){
  db.exec("DELETE FROM alerts WHERE due<?",System.currentTimeMillis()-3600000)
  db.rows("SELECT id,due FROM alerts WHERE due>?",System.currentTimeMillis().toString()).forEach{
   runCatching{plan(it[0],profile,it[1].toLong())}
  }
 }
}
internal fun Main.toggleAlert(mark:Mark,due:Long,existing:String?){
 if(existing==null && Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
  pendingAlert={toggleAlert(mark,due,null)}
  requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),904)
  return
 }
 val manager=getSystemService(NotificationManager::class.java)
 manager.createNotificationChannel(NotificationChannel(CHANNEL,guideSections[5],NotificationManager.IMPORTANCE_HIGH))
 if(existing==null && (!manager.areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL)?.importance==NotificationManager.IMPORTANCE_NONE || due<=System.currentTimeMillis())){
  message(w[22]+" · "+guideSections[5]);return
 }
 scope.launch{
  try{
   withContext(Dispatchers.IO){
    if(existing!=null){
     db.exec("DELETE FROM alerts WHERE id=?",existing)
     getSystemService(AlarmManager::class.java).cancel(alarm(existing,profile))
    }else{
     val id=UUID.randomUUID().toString()
     db.exec("INSERT OR REPLACE INTO alerts(src,token,stamp,title,id,due) VALUES(?,?,?,?,?,?)",*mark.args,id,due)
     try{plan(id,profile,due)}catch(e:Exception){db.exec("DELETE FROM alerts WHERE id=?",id);throw e}
    }
   }
   message("✓ "+guideSections[5])
  }catch(e:CancellationException){throw e}catch(_:Exception){message(w[22])}
 }
}

class GuideAlertReceiver:BroadcastReceiver(){
 @android.annotation.SuppressLint("MissingPermission")
 override fun onReceive(context:Context,intent:Intent){
  val localized=AppLocale.wrap(context)
  val id=intent.action?:return
  val profile=intent.getStringExtra("profile")?:return
  val users=localized.getSharedPreferences("users",0)
  if(users.getString("active","")!=profile)return
  val result=goAsync()
  CoroutineScope(Dispatchers.IO).launch{
   try{
    Library(localized,profile).use{db->
     val row=db.rows("""SELECT a.title,m.title,a.due FROM alerts a JOIN media m ON m.token=a.token AND m.src=a.src
      JOIN sources s ON s.id=m.src WHERE a.id=? AND s.enabled=1 AND m.hidden=0 AND s.liveEnabled=1""",id).firstOrNull()?:return@use
     db.exec("DELETE FROM alerts WHERE id=?",id)
     if(System.currentTimeMillis()-row[2].toLong()>3600000)return@use
     val manager=localized.getSystemService(NotificationManager::class.java)
     if(!manager.areNotificationsEnabled())return@use
     val open=PendingIntent.getActivity(localized,0,Intent(localized,Main::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
     val text=if(users.contains("pin"))guideSections[5] else row[0]+" · "+row[1]
     manager.notify(id,1,Notification.Builder(localized,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle("Mundi IPTV Player").setContentText(text).setContentIntent(open)
      .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build())
    }
   }catch(_:Exception){}finally{result.finish()}
  }
 }
}
