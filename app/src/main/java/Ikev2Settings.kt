package com.mundi.iptvplayer

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.ScrollView

private val vpnTitle get()=tr("VPN|VPN|VPN|VPN")

internal fun Main.vpnSettings(back:()->Unit){
 val mode=Ikev2Store.mode(this)
 val rows=listOf(
  tr("Modo|Mode|Mode|الوضع")+"\n"+modeLabel(mode),
  tr("IKEv2 integrada|Built-in IKEv2|IKEv2 intégrée|IKEv2 مدمجة"),
  tr("OpenVPN for Android|OpenVPN for Android|OpenVPN for Android|OpenVPN for Android"),
  tr("Estado|Status|État|الحالة"),
  tr("Diagnóstico VPN|VPN diagnostics|Diagnostic VPN|تشخيص VPN")
 )
 menu(vpnTitle,rows,0,back){i->
  when(i){
   0->chooseVpnMode{vpnSettings(back)}
   1->ikev2Settings{vpnSettings(back)}
   2->openVpnSettings{vpnSettings(back)}
   3->vpnStatus{vpnSettings(back)}
   else->vpnDiagnostics{vpnSettings(back)}
  }
 }
}

private fun modeLabel(mode:Int)=when(mode){
 Ikev2Store.MODE_IKEV2->tr("IKEv2 integrada|Built-in IKEv2|IKEv2 intégrée|IKEv2 مدمجة")
 Ikev2Store.MODE_OPENVPN->"OpenVPN for Android"
 else->tr("Sin VPN|No VPN|Sans VPN|بدون VPN")
}

private fun Main.chooseVpnMode(back:()->Unit){
 val mode=Ikev2Store.mode(this)
 val labels=listOf(
  tr("Sin VPN|No VPN|Sans VPN|بدون VPN"),
  tr("IKEv2 integrada|Built-in IKEv2|IKEv2 intégrée|IKEv2 مدمجة"),
  "OpenVPN for Android"
 )
 menu(tr("Modo VPN|VPN mode|Mode VPN|وضع VPN"),labels,mode,back){i->
  runCatching{
   if(i!=Ikev2Store.MODE_OPENVPN)OpenVpn.disconnect(this)
   if(i!=Ikev2Store.MODE_IKEV2)Ikev2Vpn.stop(this)
   Ikev2Store.setMode(this,i)
   if(i==Ikev2Store.MODE_IKEV2)askIkev2Permission()
   if(i==Ikev2Store.MODE_OPENVPN && !OpenVpn.enabled(this))vpnSetUp()
  }.onFailure{ErrorLog.add("VPN","mode",ErrorLog.cause(it));message(tr("No se pudo cambiar la VPN|Could not change the VPN|Impossible de changer le VPN|تعذر تغيير VPN"))}
  back()
 }
}

internal fun Main.askIkev2Permission(){
 runCatching{
  val prepare=Ikev2Vpn.prepareIntent(this)
  if(prepare!=null)runCatching{startActivityForResult(prepare,Ikev2Vpn.CONSENT)}
   .onFailure{message(tr("Este televisor no permite crear la VPN|This TV cannot create the VPN|Ce téléviseur ne permet pas le VPN|لا يمكن إنشاء VPN"))}
  else Ikev2Vpn.plan()
 }.onFailure{ErrorLog.add("VPN","consent",ErrorLog.cause(it))}
}

/** Trial: offer only AES-128-GCM for the traffic, the cheapest cipher for the device. */
internal fun lightCipher(context:android.content.Context)=context.getSharedPreferences("ikev2speed",0).getBoolean("light",false)

private fun Main.ikev2Settings(back:()->Unit){
 val servers=Ikev2Store.servers(this)
 val user=Ikev2Store.user(this)
 val rows=mutableListOf(
  tr("Usuario y contraseña|Username and password|Identifiant et mot de passe|اسم المستخدم وكلمة المرور")+"\n"+(user.ifBlank{"—"}),
  tr("Añadir servidor|Add server|Ajouter un serveur|إضافة خادم"),
  tr("Reintentos antes de cambiar|Retries before switching|Essais avant de changer|المحاولات قبل التغيير")+"\n"+Ikev2Store.threshold(this),
  (if(Ikev2Store.returnToFirst(this))"✓" else "○")+"   "+tr("Volver al servidor 1 al abrir|Return to server 1 on start|Revenir au serveur 1 au démarrage|العودة إلى الخادم 1 عند الفتح")
 )
 servers.forEachIndexed{i,host->rows+=("${i+1}.  $host")}
 rows+=(if(lightCipher(this))"✓" else "○")+"   "+tr("Cifrado ligero AES-128 (prueba)|Light AES-128 cipher (trial)|Chiffrement léger AES-128 (essai)|تشفير خفيف AES-128 (تجربة)")
 menu(tr("IKEv2 integrada|Built-in IKEv2|IKEv2 intégrée|IKEv2 مدمجة"),rows,0,back){i->
  if(i==rows.lastIndex){
   getSharedPreferences("ikev2speed",0).edit().putBoolean("light",!lightCipher(this)).apply()
   // The tunnel is opened again so that the change takes effect.
   Ikev2Vpn.stop(this)
   android.os.Handler(mainLooper).postDelayed({Ikev2Vpn.plan()},2_000L)
   ikev2Settings(back);return@menu
  }
  when(i){
   0->editIkev2Account{ikev2Settings(back)}
   1->pickVpnCountry{ikev2Settings(back)}
   2->menu(tr("Reintentos|Retries|Essais|المحاولات"),(2..6).map{it.toString()},Ikev2Store.threshold(this)-2,{ikev2Settings(back)}){
    Ikev2Store.setThreshold(this,it+2);ikev2Settings(back)
   }
   3->{Ikev2Store.setReturnToFirst(this,!Ikev2Store.returnToFirst(this));ikev2Settings(back)}
   else->editVpnServer(i-4){ikev2Settings(back)}
  }
 }
}

private fun Main.editIkev2Account(back:()->Unit){
 val box=box()
 val user=EditText(this).apply{hint=tr("Usuario de red|Network username|Identifiant réseau|اسم مستخدم الشبكة");setText(Ikev2Store.user(this@editIkev2Account));setSingleLine()}
 val pass=EditText(this).apply{
  hint=tr("Contraseña de red|Network password|Mot de passe réseau|كلمة مرور الشبكة")
  setText(Ikev2Store.password(this@editIkev2Account))
  setSingleLine()
  inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
 }
 box.addView(user);box.addView(pass)
 AlertDialog.Builder(this).setTitle(tr("Cuenta FastVPN|FastVPN account|Compte FastVPN|حساب FastVPN"))
  .setView(ScrollView(this).apply{addView(box)})
  .setPositiveButton(w[21]){_,_->
   Ikev2Store.saveAccount(this,user.text.toString(),pass.text.toString())
   if(Ikev2Store.configured(this)){
    Ikev2Store.setMode(this,Ikev2Store.MODE_IKEV2)
    askIkev2Permission()
   }
   back()
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.show()
}

private fun catalog(context:Main)=parseCatalogJson(context.assets.open("fastvpn-hosts.json").bufferedReader().use{it.readText()})

private fun Main.pickVpnCountry(back:()->Unit){
 val locations=catalog(this)
 val countries=catalogCountries(locations)
 val labels=countries.map{cc->cc+"  ·  "+catalogCities(locations,cc).joinToString(", "){it.city}}
 menu(tr("País|Country|Pays|البلد"),labels+tr("Escribir un nombre de servidor|Type a server hostname|Saisir un nom de serveur|اكتب اسم الخادم"),0,back){i->
  if(i==countries.size)typeVpnHost(back) else pickVpnCity(countries[i],back)
 }
}

private fun Main.pickVpnCity(cc:String,back:()->Unit){
 val cities=catalogCities(catalog(this),cc)
 menu(cc,cities.map{it.city},0,back){i->pickVpnHost(cities[i],back)}
}

private fun Main.pickVpnHost(location:VpnLocation,back:()->Unit){
 menu(location.city,location.hosts,0,back){i->addVpnServer(location.hosts[i],back)}
}

private fun Main.typeVpnHost(back:()->Unit){
 val field=EditText(this).apply{hint="mad-a05.vpn.wlvpn.com";setSingleLine()}
 AlertDialog.Builder(this).setTitle(tr("Servidor|Server|Serveur|الخادم")).setView(field)
  .setPositiveButton(w[21]){_,_->
   val host=field.text.toString().trim().lowercase()
   if(validVpnHost(host))addVpnServer(host,back) else {message(tr("Nombre no válido|Invalid name|Nom invalide|اسم غير صالح"));back()}
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.show()
}

private fun Main.addVpnServer(host:String,back:()->Unit){
 val servers=Ikev2Store.servers(this).toMutableList()
 if(host !in servers)servers+=host
 Ikev2Store.saveServers(this,servers)
 back()
}

private fun Main.editVpnServer(index:Int,back:()->Unit){
 val servers=Ikev2Store.servers(this).toMutableList()
 if(index !in servers.indices){back();return}
 val rows=listOf(
  tr("Subir|Move up|Monter|أعلى"),
  tr("Bajar|Move down|Descendre|أسفل"),
  tr("Quitar|Remove|Retirer|إزالة")
 )
 menu(servers[index],rows,0,back){i->
  when(i){
   0->if(index>0){val item=servers.removeAt(index);servers.add(index-1,item)}
   1->if(index<servers.lastIndex){val item=servers.removeAt(index);servers.add(index+1,item)}
   else->servers.removeAt(index)
  }
  Ikev2Store.saveServers(this,servers)
  back()
 }
}

private fun Main.vpnStatus(back:()->Unit){
 val host=Ikev2Vpn.currentHost() ?: Ikev2Store.servers(this).getOrNull(Ikev2Store.index(this)) ?: "—"
 val pin=Ikev2Vpn.pinnedIp() ?: Ikev2Store.pinned(this) ?: "—"
 val connected=vpnReallyConnected(Ikev2Vpn.childSaUp() || Ikev2Diag.lastStatus(this)==Ikev2Vpn.STATE_CHILD_SA_UP,Ikev2Diag.vpnNetworkForApp(this))
 val init=Ikev2Diag.initError(this)
 val base=tr("Servidor|Server|Serveur|الخادم")+": $host\n"+
  tr("IP fijada|Pinned IP|IP fixée|IP مثبت")+": $pin\n"+
  tr("Estado|Status|État|الحالة")+": "+(if(connected)tr("conectado|connected|connecté|متصل") else tr("no conectado|not connected|non connecté|غير متصل"))+
  (if(init.isNotBlank())"\n"+init else "")+
  (if(!connected){
   val reason=vpnFailureReason(Ikev2Diag.lastStatus(this),Ikev2Diag.charonLogTail(this,Ikev2Store.password(this),Ikev2Store.user(this)))
   if(reason.isNotBlank() && reason!="—" && Ikev2Diag.lastStatus(this) !in listOf(0,1,2))"\n"+tr("Motivo|Reason|Motif|السبب")+": $reason" else ""
  } else "")
 message(base)
 Thread{
  val exit=if(connected)Ikev2Vpn.publicIp() else null
  if(exit!=null)runOnUiThread{message(base+"\n"+tr("IP de salida|Exit IP|IP de sortie|IP الخروج")+": $exit")}
 }.start()
 back()
}

internal fun Main.vpnDiagnostics(back:()->Unit){
 val title=tr("Diagnóstico VPN|VPN diagnostics|Diagnostic VPN|تشخيص VPN")
 val loading=Ikev2Diag.report(this,null)
 val dialog=android.app.AlertDialog.Builder(this).setTitle(title).setMessage(loading)
  .setPositiveButton("OK"){_,_->back()}
  .setNeutralButton(tr("Copiar|Copy|Copier|نسخ")){_,_->
   getSystemService(android.content.ClipboardManager::class.java)
    .setPrimaryClip(android.content.ClipData.newPlainText("Mundi VPN",loading))
  }.setOnCancelListener{back()}.show()
 Thread{
  val connected=vpnReallyConnected(
   Ikev2Vpn.childSaUp() || Ikev2Diag.lastStatus(this)==Ikev2Vpn.STATE_CHILD_SA_UP,
   Ikev2Diag.vpnNetworkForApp(this)
  )
  val exit=if(connected)Ikev2Vpn.publicIp() else null
  val report=Ikev2Diag.report(this,exit)
  runOnUiThread{
   if(!isFinishing){
    dialog.setMessage(report)
    dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener{
     getSystemService(android.content.ClipboardManager::class.java)
      .setPrimaryClip(android.content.ClipData.newPlainText("Mundi VPN",report))
    }
   }
  }
 }.start()
}
