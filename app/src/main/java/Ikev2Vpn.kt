package com.mundi.iptvplayer

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.net.Inet4Address
import java.net.InetAddress

/** Built-in IKEv2 client. Stays on one FastVPN host and one pinned IP. */
internal object Ikev2Vpn{
 const val CONSENT=942
 const val SERVICE_CLASS="org.strongswan.android.logic.CharonVpnService"
 const val EXTRA_SERVER="server"
 const val EXTRA_REMOTE="remote"
 const val EXTRA_USER="user"
 const val EXTRA_PASS="pass"
 const val ACTION_STATUS="com.mundi.iptvplayer.IKEV2_STATUS"
 const val ACTION_DOWN="com.mundi.iptvplayer.IKEV2_DOWN"
 const val ACTION_REVOKED="com.mundi.iptvplayer.IKEV2_REVOKED"
 const val ACTION_READY="com.mundi.iptvplayer.IKEV2_READY"
 const val STATE_CHILD_SA_UP=1
 const val STATE_CHILD_SA_DOWN=2
 const val STATE_INIT_ERROR=9
 private val handler=Handler(Looper.getMainLooper())
 private val shown=mutableSetOf<Activity>()
 private var app:Context?=null
 private var state=FailoverState(emptyList())
 private var connecting=false
 private var connected=false
 private var idle=false
 private var lastStart=0L
 private var watching=false
 private var lastCode=0
 // Raised when the user picks a server, so that a retry of the previous one is dropped.
 private var generation=0
 private var question:android.app.AlertDialog?=null
 var status=""; private set
 var notice=""; private set
 var openDiagnostics=false

 fun watch(application:Application){
  if(watching)return
  watching=true
  app=application
  runCatching{
   application.registerActivityLifecycleCallbacks(object:Application.ActivityLifecycleCallbacks{
    override fun onActivityStarted(activity:Activity){shown+=activity;plan()}
    override fun onActivityStopped(activity:Activity){shown-=activity;plan()}
    override fun onActivityCreated(activity:Activity,saved:Bundle?){}
    override fun onActivityResumed(activity:Activity){showRecoverNotice(activity)}
    override fun onActivityPaused(activity:Activity){}
    override fun onActivitySaveInstanceState(activity:Activity,saved:Bundle){}
    override fun onActivityDestroyed(activity:Activity){}
   })
  }.onFailure{fail(application,"watch",it)}
  val filter=IntentFilter().apply{
   addAction(ACTION_STATUS);addAction(ACTION_DOWN);addAction(ACTION_REVOKED);addAction(ACTION_READY)
  }
  val receiver=object:BroadcastReceiver(){
   override fun onReceive(context:Context,intent:Intent){
    runCatching{
     when(intent.action){
      ACTION_READY->{Ikev2Guard.clearStarting(context);connecting=true}
      ACTION_STATUS->{
       lastCode=intent.getIntExtra("code",0)
       onEngineStatus(lastCode)
      }
      ACTION_DOWN->onEngineDown()
      ACTION_REVOKED->onRevoked()
     }
    }.onFailure{fail(context,"ipc",it)}
   }
  }
  runCatching{
   if(Build.VERSION.SDK_INT>=33)application.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
   else application.registerReceiver(receiver,filter)
  }.onFailure{fail(application,"receiver",it)}
 }

 fun active(context:Context)=runCatching{
  Ikev2Store.mode(context)==Ikev2Store.MODE_IKEV2 && Ikev2Store.configured(context)
 }.getOrDefault(false)

 fun plan(){
  handler.removeCallbacks(apply)
  handler.postDelayed(apply,if(shown.isEmpty())3_000L else 0L)
 }

 private val apply=Runnable{
  val context=app?:return@Runnable
  runCatching{
   if(!active(context))return@Runnable
   if(LanOnly.active || shown.any{it is FreeboxActivity}){idle=true;stop(context);return@Runnable}
   if(shown.isNotEmpty())ensure(context)
   // Mundi was left: off, unless it is still playing in the background.
   else if(!ListeningService.running){idle=true;stop(context)}
  }.onFailure{fail(context,"plan",it)}
 }

 // While connected, the time is written down every minute: the app can be killed without notice.
 private val heartbeat=object:Runnable{
  override fun run(){
   val context=app?:return
   if(!connected)return
   Ikev2Store.saveSeen(context,System.currentTimeMillis())
   handler.postDelayed(this,60_000L)
  }
 }

 /** The user's own choice of server, which may change it at any time. */
 fun connectTo(context:Context,index:Int){
  generation++
  stop(context)
  Ikev2Store.startOver(context)
  Ikev2Store.saveIndex(context,index)
  Ikev2Store.saveSeen(context,0L)
  state=FailoverState(emptyList())
  plan()
 }

 fun ensure(context:Context){
  runCatching{
   if(!active(context) || LanOnly.active)return
   // Back after a long while: free to draw another server.
   if(idle && !Ikev2Store.sticky(context)){
    Ikev2Store.startOver(context)
    state=FailoverState(emptyList())
   }
   idle=false
   if(connected && overVpn(context))return
   if(connecting && SystemClock.elapsedRealtime()-lastStart<20_000L)return
   if(VpnService.prepare(context)!=null)return
   startCurrent(context,resolve=state.pinnedIp.isNullOrBlank())
  }.onFailure{fail(context,"ensure",it)}
 }

 fun prepareIntent(context:Context)=runCatching{VpnService.prepare(context)}.getOrNull()

 private fun startCurrent(context:Context,resolve:Boolean){
  val servers=Ikev2Store.servers(context)
  if(servers.isEmpty())return
  if(state.servers!=servers){
   // A reordered list must not move a recent connection to another server.
   val kept=if(Ikev2Store.sticky(context))servers.indexOf(Ikev2Store.pinHost(context)) else -1
   val saved=if(kept>=0)kept else Ikev2Store.index(context)
   val pin=if(Ikev2Store.pinHost(context)==servers.getOrNull(saved))Ikev2Store.pinned(context) else null
   state=startFailover(servers,saved,pin)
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
    runCatching{
     // Mundi may have been left while the address was being looked up.
     if(idle){connecting=false;return@post}
     val user=Ikev2Store.user(context)
     val pass=Ikev2Store.password(context)
     if(user.isBlank() || pass.isBlank()){connecting=false;return@post}
     Ikev2Guard.markStarting(context)
     val intent=Intent().setClassName(context.packageName,SERVICE_CLASS)
      .putExtra(EXTRA_SERVER,target)
      .putExtra(EXTRA_REMOTE,ikeRemoteId(host))
      .putExtra(EXTRA_USER,eapMsChapV2Identity(user))
      .putExtra(EXTRA_PASS,pass)
     // The engine is never started twice in one process: a leftover one is ended first.
     val wait=if(killEngine(context)){context.stopService(Intent().setClassName(context.packageName,SERVICE_CLASS));700L}else 0L
     handler.postDelayed({
      runCatching{
       if(idle){connecting=false;Ikev2Guard.clearStarting(context)}
       else{
        context.startForegroundService(intent)
        handler.postDelayed({checkStart(context)},12_000)
       }
      }.onFailure{
       connecting=false
       Ikev2Guard.clearStarting(context)
       fail(context,"start",it)
      }
     },wait)
    }.onFailure{
     connecting=false
     Ikev2Guard.clearStarting(context)
     fail(context,"start",it)
    }
   }
  },"ikev2-lookup").start()
 }

 private fun checkStart(context:Context){
  runCatching{
   if(!active(context))return
   if(connected)return
   if(Ikev2Diag.lastStatus(context)==STATE_INIT_ERROR)return
   // Auth or lookup failures leave the start flag cleared. Only a dead :vpn
   // process after a start attempt is treated as a crash.
   if(Ikev2Guard.startPending(context) && !Ikev2Guard.vpnProcessAlive(context)){
    Ikev2Guard.crashed(context)
    connecting=false
    notice=recoverText()
    showRecoverNotice(shown.filterIsInstance<Main>().lastOrNull())
   }
  }.onFailure{fail(context,"check",it)}
 }

 private fun lookup(host:String):String?=runCatching{
  InetAddress.getAllByName(host).filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
 }.getOrNull()

 /** Ends the :vpn process; true if there was one. Android closes its tunnel with it. */
 private fun killEngine(context:Context):Boolean=runCatching{
  val name=context.packageName+":vpn"
  val found=context.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty().filter{it.processName==name}
  found.forEach{android.os.Process.killProcess(it.pid)}
  found.isNotEmpty()
 }.getOrDefault(false)

 fun stop(context:Context){
  if(connected)Ikev2Store.saveSeen(context,System.currentTimeMillis())
  connecting=false
  connected=false
  Ikev2Guard.clearStarting(context)
  // The system keeps a running VPN service bound, so stopService alone does not close the tunnel.
  // Ending its process does, and the next connection starts clean.
  killEngine(context)
  runCatching{context.stopService(Intent().setClassName(context.packageName,SERVICE_CLASS))}
   .onFailure{ErrorLog.add("VPN","stop",ErrorLog.cause(it))}
 }

 fun onEngineStatus(code:Int){
  handler.post{
   val context=app?:return@post
   // Closing the tunnel on purpose is not a server failure.
   if(idle)return@post
   runCatching{
    when(code){
     STATE_CHILD_SA_UP->{
      connecting=false
      connected=true
      Ikev2Diag.markSuccessfulStart(context)
      Ikev2Guard.clearStarting(context)
      question?.let{runCatching{it.dismiss()}}
      state=onVpnUp(state)
      Ikev2Store.saveIndex(context,state.index)
      status=state.current.orEmpty()
      handler.removeCallbacks(heartbeat)
      heartbeat.run()
     }
     STATE_CHILD_SA_DOWN->{
      if(connected){connected=false;scheduleRetry(context)}
     }
     STATE_INIT_ERROR->{
      connecting=false
      connected=false
      Ikev2Guard.clearStarting(context)
      status=Ikev2Diag.initError(context).ifBlank{
       tr("charon no pudo iniciarse|charon failed to start|charon n'a pas pu démarrer|تعذر بدء charon")
      }
      notice=status
     }
     else->{
      connecting=false
      connected=false
      Ikev2Guard.clearStarting(context)
      status=vpnFailureReason(code,Ikev2Diag.charonLogTail(context,Ikev2Store.password(context),Ikev2Store.user(context)))
      // Without internet no server answers: nothing to ask, only to keep trying.
      if(online(context)){
       state=onVpnFailure(state)
       if(shouldWarn(state))askServer(context)
      }
      scheduleRetry(context)
     }
    }
   }.onFailure{fail(context,"status",it)}
  }
 }

 fun onEngineDown(){
  handler.post{
   val context=app
   if(context!=null && Ikev2Diag.lastStatus(context)==STATE_INIT_ERROR){
    connected=false
    connecting=false
    return@post
   }
   if(connected || connecting){
    connected=false
    connecting=false
    context?.let{scheduleRetry(it)}
   }
  }
 }

 fun onRevoked(){
  connected=false
  connecting=false
 }

 private fun scheduleRetry(context:Context){
  val mine=generation
  handler.postDelayed({
   runCatching{
    if(mine==generation && !idle && active(context) && !shown.any{it is FreeboxActivity}){
     stop(context)
     handler.postDelayed({startCurrent(context,resolve=state.pinnedIp.isNullOrBlank())},1500)
    }
   }.onFailure{fail(context,"retry",it)}
  },4000)
 }

 fun ready(context:Context)=!active(context) || (childSaUp() && overVpn(context))
 fun childSaUp()=connected || lastCode==STATE_CHILD_SA_UP
 fun lastEngineCode()=lastCode
 fun overVpn(context:Context):Boolean=Ikev2Diag.vpnNetworkForApp(context) || run{
  val network=context.getSystemService(ConnectivityManager::class.java)
  network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true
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
  runCatching{
   if(!Ikev2Store.sticky(context))Ikev2Store.startOver(context)
   state=FailoverState(emptyList())
   lastStart=0L
   if(Ikev2Guard.takeRecoverNotice(context))notice=recoverText()
  }.onFailure{fail(context,"boot",it)}
 }

 fun recoverText()=tr("La VPN IKEv2 se ha cerrado sola.|The IKEv2 VPN closed by itself.|Le VPN IKEv2 s’est fermé tout seul.|أُغلقت VPN IKEv2 من تلقاء نفسها.")

 private fun online(context:Context)=runCatching{
  val network=context.getSystemService(ConnectivityManager::class.java)
  @Suppress("DEPRECATION")
  network.allNetworks.any{
   val can=network.getNetworkCapabilities(it)
   can!=null && !can.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && can.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  }
 }.getOrDefault(true)

 /** After several failures the user decides: nothing changes while the window is open. */
 private fun askServer(context:Context){
  val main=shown.filterIsInstance<Main>().lastOrNull() ?: return
  if(question?.isShowing==true || main.isFinishing)return
  val servers=state.servers
  val other=otherServer(servers.size,state.index)
  runCatching{
   val builder=android.app.AlertDialog.Builder(main)
    .setTitle(tr("El servidor no responde|The server is not answering|Le serveur ne répond pas|الخادم لا يستجيب"))
    .setMessage(state.current.orEmpty()+"\n"+status)
    .setNegativeButton(tr("Seguir intentando|Keep trying|Continuer d’essayer|مواصلة المحاولة"),null)
   if(other!=null)builder.setPositiveButton(tr("Cambiar|Change|Changer|تغيير")){_,_->connectTo(context,other)}
    .setNeutralButton(tr("Elegir|Choose|Choisir|اختيار")){_,_->
     main.menu(tr("Servidor|Server|Serveur|الخادم"),servers,state.index){connectTo(context,it)}
    }
   question=builder.show().apply{setOnDismissListener{question=null}}
  }.onFailure{ErrorLog.add("VPN","ask",ErrorLog.cause(it))}
 }

 fun showRecoverNotice(activity:Activity?){
  val main=activity as? Main ?: return
  if(notice!=recoverText() || main.isFinishing)return
  takeNotice()
  runCatching{
   android.app.AlertDialog.Builder(main)
    .setMessage(recoverText())
    .setPositiveButton(tr("Reintentar|Retry|Réessayer|إعادة المحاولة")){_,_->ensure(main)}
    .setNegativeButton(tr("Desactivar VPN|Turn VPN off|Désactiver le VPN|إيقاف VPN")){_,_->
     Ikev2Store.setMode(main,Ikev2Store.MODE_OFF)
     stop(main)
    }
    .setNeutralButton(tr("Diagnóstico|Diagnostics|Diagnostic|التشخيص")){_,_->main.vpnDiagnostics{}}
    .show()
  }
 }

 private fun fail(context:Context,where:String,error:Throwable){
  ErrorLog.add("VPN",where,ErrorLog.cause(error))
  connecting=false
 }
}
