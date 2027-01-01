package com.mundi.iptvplayer

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.strongswan.android.logic.CharonVpnService
import java.net.Inet4Address
import java.net.InetAddress

/** Built-in IKEv2 client. Stays on one FastVPN host and one pinned IP. */
internal object Ikev2Vpn{
 const val CONSENT=942
 private val handler=Handler(Looper.getMainLooper())
 private val shown=mutableSetOf<Activity>()
 private var app:Context?=null
 private var state=FailoverState(emptyList())
 private var connecting=false
 private var connected=false
 private var paused=false
 private var lastStart=0L
 var status=""; private set
 var notice=""; private set

 fun watch(application:Application){
  app=application
  application.registerActivityLifecycleCallbacks(object:Application.ActivityLifecycleCallbacks{
   override fun onActivityStarted(activity:Activity){shown+=activity;plan()}
   override fun onActivityStopped(activity:Activity){shown-=activity;plan()}
   override fun onActivityCreated(activity:Activity,saved:Bundle?){}
   override fun onActivityResumed(activity:Activity){}
   override fun onActivityPaused(activity:Activity){}
   override fun onActivitySaveInstanceState(activity:Activity,saved:Bundle){}
   override fun onActivityDestroyed(activity:Activity){}
  })
 }

 fun active(context:Context)=Ikev2Store.mode(context)==Ikev2Store.MODE_IKEV2 && Ikev2Store.configured(context)

 fun plan(){
  handler.removeCallbacks(apply)
  handler.post(apply)
 }

 private val apply=Runnable{
  val context=app?:return@Runnable
  if(!active(context))return@Runnable
  if(shown.any{it is FreeboxActivity}){paused=true;stop(context);return@Runnable}
  // Leaving Mundi keeps the tunnel: a new address can look like a new device.
  if(shown.isNotEmpty() || paused){paused=false;ensure(context)}
 }

 fun ensure(context:Context){
  if(!active(context))return
  if(connected && overVpn(context))return
  if(connecting && SystemClock.elapsedRealtime()-lastStart<20_000L)return
  if(VpnService.prepare(context)!=null)return
  startCurrent(context,resolve=state.pinnedIp.isNullOrBlank())
 }

 fun prepareIntent(context:Context)=VpnService.prepare(context)

 private fun startCurrent(context:Context,resolve:Boolean){
  val servers=Ikev2Store.servers(context)
  if(servers.isEmpty())return
  if(state.servers!=servers){
   val saved=Ikev2Store.index(context)
   val pin=if(Ikev2Store.pinHost(context)==servers.getOrNull(saved))Ikev2Store.pinned(context) else null
   state=startFailover(servers,saved,false,pin)
  }
  val host=state.current ?: return
  connecting=true
  connected=false
  lastStart=SystemClock.elapsedRealtime()
  status=host
  Thread({
   val target=if(!resolve && !state.pinnedIp.isNullOrBlank())state.pinnedIp!! else lookup(host) ?: host
   if(target!=host){
    state=pinAddress(state,target)
    Ikev2Store.savePin(context,state.pinnedIp)
    Ikev2Store.savePinHost(context,host)
   }
   handler.post{
    val user=Ikev2Store.user(context)
    val pass=Ikev2Store.password(context)
    if(user.isBlank() || pass.isBlank()){connecting=false;return@post}
    val intent=Intent(context,CharonVpnService::class.java)
     .putExtra(CharonVpnService.EXTRA_SERVER,target)
     .putExtra(CharonVpnService.EXTRA_REMOTE,host)
     .putExtra(CharonVpnService.EXTRA_USER,user)
     .putExtra(CharonVpnService.EXTRA_PASS,pass)
    runCatching{context.startForegroundService(intent)}.onFailure{
     connecting=false
     ErrorLog.add("VPN","ikev2",ErrorLog.cause(it))
    }
   }
  },"ikev2-lookup").start()
 }

 private fun lookup(host:String):String?=runCatching{
  InetAddress.getAllByName(host).filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
 }.getOrNull()

 fun stop(context:Context){
  connecting=false
  connected=false
  runCatching{context.stopService(Intent(context,CharonVpnService::class.java))}
 }

 @JvmStatic fun onEngineStatus(code:Int){
  handler.post{
   val context=app?:return@post
   when(code){
    CharonVpnService.STATE_CHILD_SA_UP->{
     connecting=false
     connected=true
     state=onVpnUp(state)
     Ikev2Store.saveIndex(context,state.index)
     status=state.current.orEmpty()
    }
    CharonVpnService.STATE_CHILD_SA_DOWN->{
     if(connected){connected=false;scheduleRetry(context)}
    }
    else->{
     connecting=false
     connected=false
     state=onVpnFailure(state,Ikev2Store.threshold(context))
     Ikev2Store.saveIndex(context,state.index)
     if(state.switchedTo!=null){
      notice=state.switchedTo!!
      Ikev2Store.savePin(context,null)
      Ikev2Store.savePinHost(context,null)
      android.widget.Toast.makeText(context,tr("VPN: servidor|VPN: server|VPN : serveur|VPN: الخادم")+" "+notice,android.widget.Toast.LENGTH_LONG).show()
     }
     scheduleRetry(context)
    }
   }
  }
 }

 @JvmStatic fun onEngineDown(){
  handler.post{
   if(connected || connecting){
    connected=false
    connecting=false
    app?.let{scheduleRetry(it)}
   }
  }
 }

 @JvmStatic fun onRevoked(){
  connected=false
  connecting=false
 }

 private fun scheduleRetry(context:Context){
  handler.postDelayed({
   if(active(context) && !shown.any{it is FreeboxActivity}){
    stop(context)
    handler.postDelayed({startCurrent(context,resolve=state.pinnedIp.isNullOrBlank())},1500)
   }
  },4000)
 }

 fun ready(context:Context)=!active(context) || (connected && overVpn(context))
 fun overVpn(context:Context):Boolean{
  val network=context.getSystemService(ConnectivityManager::class.java)
  return network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true
 }
 fun pinnedIp()=state.pinnedIp
 fun currentHost()=state.current
 fun takeNotice():String{val text=notice;notice="";return text}

 fun publicIp():String?=runCatching{
  val connection=java.net.URL("https://api.ipify.org").openConnection() as java.net.HttpURLConnection
  connection.connectTimeout=4000
  connection.readTimeout=4000
  connection.inputStream.bufferedReader().use{it.readText().trim()}.takeIf{it.length in 7..45}
 }.getOrNull()

 /** Called once when the process starts so the next launch can return to server 1. */
 fun onProcessStart(context:Context){
  if(Ikev2Store.returnToFirst(context)){
   Ikev2Store.saveIndex(context,0)
   Ikev2Store.savePin(context,null)
   Ikev2Store.savePinHost(context,null)
  }
  state=FailoverState(emptyList())
  lastStart=0L
 }
}
