package com.mundi.iptvplayer

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import de.blinkt.openvpn.api.IOpenVPNAPIService
import de.blinkt.openvpn.api.IOpenVPNStatusCallback

/*
 * Trial: switches the separate "OpenVPN for Android" app on when Mundi is opened, off while
 * Mi Freebox is open, and lets nothing play without it. Mundi never sees the .ovpn file, the user or the password.
 * To remove it: this file, the aidl folder, APIVpnProfile.java and the lines that name OpenVpn.
 */
internal object OpenVpn{
 const val PACKAGE="de.blinkt.openvpn"
 const val CONSENT=940
 const val SYSTEM_CONSENT=941
 private const val RETRY_MS=8_000L
 private const val LEAVE_MS=3_000L
 private val handler=Handler(Looper.getMainLooper())
 private val shown=mutableSetOf<Activity>()
 private val waiting=mutableListOf<(IOpenVPNAPIService)->Unit>()
 private var app:Context?=null
 private var api:IOpenVPNAPIService?=null
 private var bound=false
 private var startedAt=0L
 private var level=""
 private var profileNow=""
 var state="";private set

 fun settings(context:Context)=context.applicationContext.getSharedPreferences("openvpn",Context.MODE_PRIVATE)
 fun enabled(context:Context)=settings(context).getBoolean("on",false)
 fun installed(context:Context)=runCatching{context.packageManager.getPackageInfo(PACKAGE,0)}.isSuccess

 private val callback=object:IOpenVPNStatusCallback.Stub(){
  override fun newStatus(uuid:String?,newState:String?,message:String?,newLevel:String?){
   handler.post{profileNow=uuid.orEmpty();state=newState.orEmpty();level=newLevel.orEmpty()}
  }
 }
 private val connection=object:ServiceConnection{
  override fun onServiceConnected(name:ComponentName,binder:IBinder){
   val service=IOpenVPNAPIService.Stub.asInterface(binder)
   api=service
   runCatching{service.registerStatusCallback(callback)}
   val jobs=waiting.toList();waiting.clear()
   // A moment for the first status to arrive, so a tunnel already up is not restarted.
   handler.postDelayed({jobs.forEach{it(service)}},300)
  }
  override fun onServiceDisconnected(name:ComponentName){api=null;level="";startedAt=0L}
 }

 /** Runs [job] with the OpenVPN app's service; false when that app cannot be reached. */
 fun with(context:Context,job:(IOpenVPNAPIService)->Unit):Boolean{
  api?.let{job(it);return true}
  val base=context.applicationContext
  app=base
  waiting+=job
  if(bound)return true
  bound=runCatching{base.bindService(Intent("de.blinkt.openvpn.api.IOpenVPNAPIService").setPackage(PACKAGE),connection,Context.BIND_AUTO_CREATE)}.getOrDefault(false)
  if(!bound)waiting.clear()
  return bound
 }

 private val apply=object:Runnable{
  override fun run(){
   val context=app?:return
   if(!enabled(context))return
   when{
    // Mi Freebox goes without this VPN.
    LanOnly.active || shown.any{it is FreeboxActivity}->disconnect(context)
    shown.isNotEmpty()->ensure(context)
    // Mundi was left: off, unless it is still playing in the background.
    !ListeningService.running && level!="LEVEL_WAITING_FOR_USER_INPUT"->disconnect(context)
   }
  }
 }

 fun plan(){
  handler.removeCallbacks(apply)
  // The wait covers turning the screen and other short jumps between screens.
  handler.postDelayed(apply,if(shown.isEmpty())LEAVE_MS else 0L)
 }

 /** Starts the chosen profile unless it is already up or on its way. */
 fun ensure(context:Context){
  if(LanOnly.active)return
  val profile=settings(context).getString("profile",null)?:return
  with(context){service->
   // Checked here: several requests can pile up while the service is being bound.
   if(startedAt>0 && SystemClock.elapsedRealtime()-startedAt<RETRY_MS)return@with
   if(level.isEmpty() || level=="LEVEL_NOTCONNECTED" || level=="LEVEL_AUTH_FAILED"){
    startedAt=SystemClock.elapsedRealtime()
    runCatching{service.startProfile(profile)}.onFailure{ErrorLog.add("VPN","start",ErrorLog.cause(it))}
   }
  }
 }

 /** True when this app's traffic really leaves through a VPN. */
 fun overVpn(context:Context):Boolean{
  val network=context.getSystemService(ConnectivityManager::class.java)
  return network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true
 }

 /** Nothing plays while the option is on and the chosen VPN is not carrying Mundi. */
 fun ready(context:Context)=!enabled(context) || (level=="LEVEL_CONNECTED" && overVpn(context))

 fun disconnect(context:Context){
  startedAt=0L
  with(context){service->runCatching{service.disconnect()}.onFailure{ErrorLog.add("VPN","stop",ErrorLog.cause(it))}}
 }

 fun restart(context:Context){
  disconnect(context)
  handler.postDelayed({plan()},2_000L)
 }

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
}

private val vpnTitle get()=tr("VPN con OpenVPN (prueba)|VPN with OpenVPN (trial)|VPN avec OpenVPN (essai)|VPN عبر OpenVPN (تجربة)")
private val vpnMissing get()=tr("Instala OpenVPN for Android e importa tu archivo .ovpn|Install OpenVPN for Android and import your .ovpn file|Installez OpenVPN for Android et importez votre fichier .ovpn|ثبّت OpenVPN for Android واستورد ملف .ovpn")

internal fun Main.openVpnSettings(back:()->Unit){
 val saved=OpenVpn.settings(this)
 val on=OpenVpn.enabled(this)
 val rows=listOf(
  (if(on)"✓" else "○")+"   "+tr("Usar VPN (sin ella no reproduce)|Use VPN (no playback without it)|Utiliser le VPN (pas de lecture sans)|استخدام VPN (لا تشغيل بدونه)"),
  tr("Perfil|Profile|Profil|الملف")+"\n"+saved.getString("name","—")+(if(OpenVpn.state.isEmpty())"" else "  ·  "+OpenVpn.state),
  tr("Abrir OpenVPN for Android|Open OpenVPN for Android|Ouvrir OpenVPN for Android|فتح OpenVPN for Android")+"\n"+
   tr("En el perfil, permite solo Mundi y guarda la contraseña|In the profile, allow only Mundi and save the password|Dans le profil, autorisez seulement Mundi et enregistrez le mot de passe|في الملف، اسمح لتطبيق Mundi فقط واحفظ كلمة المرور"))
 menu(vpnTitle,rows,0,back){i->
  when(i){
   0->if(on){saved.edit().putBoolean("on",false).apply();Ikev2Store.setMode(this,Ikev2Store.MODE_OFF);OpenVpn.disconnect(this);openVpnSettings(back)}else vpnSetUp()
   1->vpnSetUp()
   else->{
    val open=packageManager.getLaunchIntentForPackage(OpenVpn.PACKAGE)
     ?:packageManager.getLeanbackLaunchIntentForPackage(OpenVpn.PACKAGE)
     ?:Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+OpenVpn.PACKAGE))
    runCatching{startActivity(open)}.onFailure{message(vpnMissing)}
   }
  }
 }
}

/** Permission to control the OpenVPN app, permission for the VPN itself, then the profile. */
internal fun Main.vpnSetUp(){
 if(!OpenVpn.installed(this)){message(vpnMissing);return}
 val reached=OpenVpn.with(this){service->
  if(isFinishing)return@with
  runCatching{
   val control=service.prepare(packageName)
   if(control!=null){startActivityForResult(control,OpenVpn.CONSENT);return@runCatching}
   val system=service.prepareVPNService()
   if(system!=null){startActivityForResult(system,OpenVpn.SYSTEM_CONSENT);return@runCatching}
   val profiles=service.profiles.orEmpty()
   if(profiles.isEmpty()){message(vpnMissing);return@runCatching}
   val current=profiles.indexOfFirst{it.mUUID==OpenVpn.settings(this).getString("profile",null)}.coerceAtLeast(0)
   menu(vpnTitle,profiles.map{it.mName},current){n->
    OpenVpn.settings(this).edit().putString("profile",profiles[n].mUUID).putString("name",profiles[n].mName).putBoolean("on",true).apply()
    Ikev2Store.setMode(this,Ikev2Store.MODE_OPENVPN)
    runCatching{Ikev2Vpn.stop(this)}
    // Restart so a change of profile takes effect.
    OpenVpn.restart(this)
   }
  }.onFailure{ErrorLog.add("VPN","setup",ErrorLog.cause(it));message(ErrorLog.cause(it))}
 }
 if(!reached)message(vpnMissing)
}
