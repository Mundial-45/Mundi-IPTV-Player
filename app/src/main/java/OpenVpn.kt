package com.mundi.iptvplayer

import android.app.Activity
import android.app.Application
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import de.blinkt.openvpn.api.IOpenVPNAPIService
import de.blinkt.openvpn.api.IOpenVPNStatusCallback

/*
 * Trial: switches the separate "OpenVPN for Android" app on while Mundi is on screen, and off when
 * Mundi is left or Mi Freebox is open. Mundi never sees the .ovpn file, the user or the password.
 * To remove it: this file, the aidl folder, APIVpnProfile.java and the lines that name OpenVpn.
 */
internal object OpenVpn{
 const val PACKAGE="de.blinkt.openvpn"
 const val CONSENT=940
 const val SYSTEM_CONSENT=941
 private const val LEAVE_MS=2_000L
 private val handler=Handler(Looper.getMainLooper())
 private val shown=mutableSetOf<Activity>()
 private val waiting=mutableListOf<(IOpenVPNAPIService)->Unit>()
 private var app:Context?=null
 private var api:IOpenVPNAPIService?=null
 private var bound=false
 private var started=false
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
  override fun onServiceDisconnected(name:ComponentName){api=null;started=false}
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

 private fun run(context:Context,label:String,job:(IOpenVPNAPIService)->Unit){
  with(context){service->runCatching{job(service)}.onFailure{ErrorLog.add("VPN",label,ErrorLog.cause(it))}}
 }

 private val apply=object:Runnable{
  override fun run(){
   val context=app?:return
   if(!enabled(context))return
   val freebox=shown.any{it is FreeboxActivity}
   val wanted=shown.isNotEmpty() && !freebox
   if(wanted){
    if(!started)connect(context)
    return
   }
   if(!freebox){
    if(ListeningService.running)return
    // The OpenVPN app may be asking for the password on top of Mundi.
    if(started && level=="LEVEL_WAITING_FOR_USER_INPUT")return
    if(!started)return
   }
   disconnect(context)
  }
 }

 fun plan(){
  handler.removeCallbacks(apply)
  val delay=when{shown.any{it is FreeboxActivity}->0L;shown.isEmpty()->LEAVE_MS;else->800L}
  handler.postDelayed(apply,delay)
 }

 private fun connect(context:Context){
  val profile=settings(context).getString("profile",null)?:return
  started=true
  // Lets Mundi hear about being swiped away from the recent apps.
  runCatching{context.startService(Intent(context,VpnExitService::class.java))}
  run(context,"start"){if(!(level=="LEVEL_CONNECTED" && profileNow==profile))it.startProfile(profile)}
 }

 fun disconnect(context:Context){
  started=false
  run(context,"stop"){it.disconnect()}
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

/** Swiping Mundi away from the recent apps stops no activity in time, so a service disconnects. */
class VpnExitService:Service(){
 override fun onBind(intent:Intent?)=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int)=START_NOT_STICKY
 override fun onTaskRemoved(rootIntent:Intent?){
  if(OpenVpn.enabled(this))OpenVpn.disconnect(applicationContext)
  stopSelf()
 }
}

private val vpnTitle get()=tr("VPN con OpenVPN (prueba)|VPN with OpenVPN (trial)|VPN avec OpenVPN (essai)|VPN عبر OpenVPN (تجربة)")
private val vpnMissing get()=tr("Instala OpenVPN for Android e importa tu archivo .ovpn|Install OpenVPN for Android and import your .ovpn file|Installez OpenVPN for Android et importez votre fichier .ovpn|ثبّت OpenVPN for Android واستورد ملف .ovpn")

internal fun Main.vpnSettings(back:()->Unit){
 val saved=OpenVpn.settings(this)
 val on=OpenVpn.enabled(this)
 val rows=listOf(
  (if(on)"✓" else "○")+"   "+tr("Conectar al abrir Mundi|Connect when Mundi opens|Connecter à l’ouverture de Mundi|الاتصال عند فتح Mundi"),
  tr("Perfil|Profile|Profil|الملف")+"\n"+saved.getString("name","—")+(if(OpenVpn.state.isEmpty())"" else "  ·  "+OpenVpn.state),
  tr("Abrir OpenVPN for Android|Open OpenVPN for Android|Ouvrir OpenVPN for Android|فتح OpenVPN for Android")+"\n"+
   tr("En el perfil, permite solo Mundi y guarda la contraseña|In the profile, allow only Mundi and save the password|Dans le profil, autorisez seulement Mundi et enregistrez le mot de passe|في الملف، اسمح لتطبيق Mundi فقط واحفظ كلمة المرور"))
 menu(vpnTitle,rows,0,back){i->
  when(i){
   0->if(on){saved.edit().putBoolean("on",false).apply();OpenVpn.disconnect(this);vpnSettings(back)}else vpnSetUp()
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
    // Restart so a change of profile takes effect.
    OpenVpn.disconnect(this)
    OpenVpn.plan()
   }
  }.onFailure{ErrorLog.add("VPN","setup",ErrorLog.cause(it));message(ErrorLog.cause(it))}
 }
 if(!reached)message(vpnMissing)
}
