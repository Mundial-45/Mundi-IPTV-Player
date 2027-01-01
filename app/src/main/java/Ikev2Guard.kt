package com.mundi.iptvplayer

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

/** Pure crash-loop decision. Auth or network errors do not turn IKEv2 off. */
internal data class Ikev2GuardInput(
 val modeIkev2:Boolean,
 val startPending:Boolean,
 val lastCrashFresh:Boolean,
 val lastExitCrashed:Boolean,
 val vpnProcessAlive:Boolean=false
)

internal fun shouldDisableIkev2(input:Ikev2GuardInput)=
 shouldDisableIkev2AfterCrash(input.modeIkev2,input.lastCrashFresh || input.lastExitCrashed)

internal fun shouldDisableIkev2AfterCrash(modeIkev2:Boolean,vpnCrashed:Boolean)=
 modeIkev2 && vpnCrashed

internal object Ikev2Guard{
 const val NOTICE_KEY="recover"
 private const val START_FLAG="ikev2-starting"
 private const val HANDLED="ikev2-crash-handled"

 fun isVpnProcess():Boolean{
  val name=processName()
  return name.endsWith(":vpn")
 }

 fun processName():String{
  if(Build.VERSION.SDK_INT>=28)return Application.getProcessName()
  return runCatching{File("/proc/self/cmdline").readText().trim('\u0000',' ','\n')}.getOrDefault("")
 }

 fun startFlag(context:Context)=File(context.applicationContext.noBackupFilesDir,START_FLAG)
 fun markStarting(context:Context){runCatching{startFlag(context).writeText(System.currentTimeMillis().toString())}}
 fun clearStarting(context:Context){runCatching{startFlag(context).delete()}}
 fun startPending(context:Context)=startFlag(context).isFile

 fun vpnProcessAlive(context:Context):Boolean{
  return runCatching{
   val am=context.getSystemService(ActivityManager::class.java)
   am.runningAppProcesses?.any{it.processName.endsWith(":vpn")}==true
  }.getOrDefault(false)
 }

 /** Called in the UI process before any IKEv2 start. Turns a real :vpn crash into Sin VPN. */
 fun recover(context:Context){
  runCatching{
   val app=context.applicationContext
   ErrorLog.init(app)
   val handled=handledStamp(app)
   val crashFresh=vpnJavaCrashFresh(app,handled) || uiCrashDuringVpn(app,handled)
   val exitCrash=recentVpnCrashExit(app,handled)
   val pending=startPending(app)
   val alive=vpnProcessAlive(app)
   val crashed=crashFresh || exitCrash || (pending && !alive && startAgeMs(app)>8_000L && !recentEngineAlive(app))
   if(!shouldDisableIkev2AfterCrash(Ikev2Store.mode(app)==Ikev2Store.MODE_IKEV2,crashed))return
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

 private fun startAgeMs(context:Context):Long{
  val stamp=startFlag(context).takeIf{it.isFile}?.readText()?.toLongOrNull() ?: return Long.MAX_VALUE
  return System.currentTimeMillis()-stamp
 }

 private fun vpnJavaCrashFresh(context:Context,handled:Long):Boolean{
  val crash=File(context.noBackupFilesDir,VPN_JAVA_CRASH)
  return crash.isFile && crash.lastModified()>handled && System.currentTimeMillis()-crash.lastModified()<2L*24*60*60*1000
 }

 private fun uiCrashDuringVpn(context:Context,handled:Long):Boolean{
  val crash=context.noBackupFilesDir.resolve("last-crash.txt")
  if(!crash.isFile || crash.lastModified()<=handled)return false
  if(System.currentTimeMillis()-crash.lastModified()>=2L*24*60*60*1000)return false
  val text=runCatching{crash.readText()}.getOrDefault("")
  return text.contains("CharonVpnService") || text.contains("strongswan") || startPending(context)
 }

 private fun recentEngineAlive(context:Context):Boolean{
  val status=File(context.noBackupFilesDir,VPN_STATUS_FILE)
  return status.isFile && System.currentTimeMillis()-status.lastModified()<20_000L
 }

 private fun recentVpnCrashExit(context:Context,handled:Long):Boolean{
  if(Build.VERSION.SDK_INT<30)return false
  return runCatching{
   val exits=context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName,0,16)
   exits.any{exit->
    exit.timestamp>handled && exit.processName.endsWith(":vpn") && exit.reason in setOf(
     ApplicationExitInfo.REASON_CRASH,
     ApplicationExitInfo.REASON_CRASH_NATIVE,
     // Not REASON_SIGNALED: Mundi itself ends the process to close the tunnel.
     ApplicationExitInfo.REASON_ANR
    )
   }
  }.getOrDefault(false)
 }
}
