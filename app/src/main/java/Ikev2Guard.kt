package com.mundi.iptvplayer

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File

/** Pure crash-loop decision. A leftover start flag or a recent crash turns IKEv2 off. */
internal data class Ikev2GuardInput(
 val modeIkev2:Boolean,
 val startPending:Boolean,
 val lastCrashFresh:Boolean,
 val lastExitCrashed:Boolean
)

internal fun shouldDisableIkev2(input:Ikev2GuardInput)=
 input.modeIkev2 && (input.startPending || input.lastCrashFresh || input.lastExitCrashed)

internal object Ikev2Guard{
 const val NOTICE_KEY="recover"
 private const val START_FLAG="ikev2-starting"
 private const val HANDLED="ikev2-crash-handled"

 fun isVpnProcess():Boolean{
  val name=if(Build.VERSION.SDK_INT>=28)Application.getProcessName() else ""
  return name.endsWith(":vpn")
 }

 fun startFlag(context:Context)=File(context.applicationContext.noBackupFilesDir,START_FLAG)
 fun markStarting(context:Context){runCatching{startFlag(context).writeText(System.currentTimeMillis().toString())}}
 fun clearStarting(context:Context){runCatching{startFlag(context).delete()}}
 fun startPending(context:Context)=startFlag(context).isFile

 /** Called in the UI process before any IKEv2 start. Turns a crash loop into Sin VPN. */
 fun recover(context:Context){
  runCatching{
   val app=context.applicationContext
   ErrorLog.init(app)
   val crash=app.noBackupFilesDir.resolve("last-crash.txt")
   val handled=handledStamp(app)
   val crashFresh=crash.isFile && crash.lastModified()>handled && System.currentTimeMillis()-crash.lastModified()<2L*24*60*60*1000
   val exitCrash=recentCrashExit(app,handled)
   val input=Ikev2GuardInput(
    modeIkev2=Ikev2Store.mode(app)==Ikev2Store.MODE_IKEV2,
    startPending=startPending(app),
    lastCrashFresh=crashFresh,
    lastExitCrashed=exitCrash
   )
   if(!shouldDisableIkev2(input))return
   disable(app,"crash")
  }.onFailure{ErrorLog.add("VPN","recover",ErrorLog.cause(it))}
 }

 fun disable(context:Context,reason:String){
  val app=context.applicationContext
  runCatching{
   Ikev2Store.setMode(app,Ikev2Store.MODE_OFF)
   Ikev2Vpn.stop(app)
   clearStarting(app)
   markHandled(app)
   Ikev2Store.saveRecoverNotice(app,true)
   ErrorLog.add("VPN","ikev2-off",reason)
  }.onFailure{ErrorLog.add("VPN","disable",ErrorLog.cause(it))}
 }

 fun takeRecoverNotice(context:Context)=Ikev2Store.takeRecoverNotice(context)

 private fun handledFile(context:Context)=File(context.noBackupFilesDir,HANDLED)
 private fun handledStamp(context:Context)=handledFile(context).takeIf{it.isFile}?.readText()?.toLongOrNull() ?: 0L
 private fun markHandled(context:Context){runCatching{handledFile(context).writeText(System.currentTimeMillis().toString())}}

 private fun recentCrashExit(context:Context,handled:Long):Boolean{
  if(Build.VERSION.SDK_INT<30)return false
  return runCatching{
   val exits=context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName,0,12)
   exits.any{exit->
    exit.timestamp>handled && exit.reason in 4..6 && (exit.processName==context.packageName || exit.processName.endsWith(":vpn"))
   }
  }.getOrDefault(false)
 }
}
