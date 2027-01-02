package com.mundi.iptvplayer

import android.content.Context

internal object Ikev2Store{
 const val MODE_OFF=0
 const val MODE_IKEV2=1
 const val MODE_OPENVPN=2

 fun prefs(context:Context)=context.applicationContext.getSharedPreferences("ikev2",Context.MODE_PRIVATE)

 fun mode(context:Context):Int{
  val saved=prefs(context)
  if(saved.contains("mode"))return saved.getInt("mode",MODE_OFF)
  // Previous versions only had the OpenVPN switch.
  return if(OpenVpn.settings(context).getBoolean("on",false))MODE_OPENVPN else MODE_OFF
 }

 fun setMode(context:Context,mode:Int){
  prefs(context).edit().putInt("mode",mode).commit()
  OpenVpn.settings(context).edit().putBoolean("on",mode==MODE_OPENVPN).commit()
 }

 private fun vault(context:Context)=Library(context.applicationContext)

 fun user(context:Context)=open(context,"user")
 fun password(context:Context)=open(context,"pass")
 fun saveAccount(context:Context,user:String,password:String){
  val db=vault(context)
  try{
   prefs(context).edit().putString("user",db.seal(user.trim())).putString("pass",db.seal(password)).apply()
  }finally{db.close()}
 }

 fun servers(context:Context)=prefs(context).getString("servers","")!!.split('\n').map{it.trim().lowercase()}.filter(::validVpnHost)
 fun saveServers(context:Context,servers:List<String>){
  prefs(context).edit().putString("servers",servers.joinToString("\n")).apply()
 }

 fun index(context:Context)=prefs(context).getInt("index",0)
 fun saveIndex(context:Context,index:Int){prefs(context).edit().putInt("index",index).apply()}
 fun pinned(context:Context)=prefs(context).getString("pin",null)
 fun savePin(context:Context,ip:String?){
  prefs(context).edit().apply{if(ip.isNullOrBlank())remove("pin") else putString("pin",ip)}.apply()
 }
 fun pinHost(context:Context)=prefs(context).getString("pinHost",null)
 fun savePinHost(context:Context,host:String?){
  prefs(context).edit().apply{if(host.isNullOrBlank())remove("pinHost") else putString("pinHost",host)}.apply()
 }

 fun lastSeen(context:Context)=prefs(context).getLong("seen",0L)
 fun saveSeen(context:Context,time:Long){prefs(context).edit().putLong("seen",time).apply()}
 fun sticky(context:Context)=sticky(lastSeen(context),System.currentTimeMillis())
 /** Forgets the server in use, so the next connection starts from the first of the list. */
 fun startOver(context:Context){saveIndex(context,0);savePin(context,null);savePinHost(context,null)}

 fun threshold(context:Context)=prefs(context).getInt("fails",3).coerceIn(2,8)
 fun setThreshold(context:Context,value:Int){prefs(context).edit().putInt("fails",value.coerceIn(2,8)).apply()}
 fun returnToFirst(context:Context)=prefs(context).getBoolean("returnFirst",true)
 fun setReturnToFirst(context:Context,value:Boolean){prefs(context).edit().putBoolean("returnFirst",value).apply()}
 fun saveRecoverNotice(context:Context,value:Boolean){prefs(context).edit().putBoolean("recover",value).commit()}
 fun takeRecoverNotice(context:Context):Boolean{
  val pending=prefs(context).getBoolean("recover",false)
  if(pending)prefs(context).edit().remove("recover").commit()
  return pending
 }

 fun configured(context:Context)=user(context).isNotBlank() && password(context).isNotBlank() && servers(context).isNotEmpty()

 private fun open(context:Context,key:String):String{
  val stored=prefs(context).getString(key,null) ?: return ""
  val db=vault(context)
  return try{db.open(stored)}catch(_:Exception){""}finally{db.close()}
 }
}
