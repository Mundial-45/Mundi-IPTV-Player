package com.mundi.iptvplayer

import android.app.AlertDialog
import android.view.WindowManager
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.*

private const val PORT=48765
internal const val LAN_CONSENT=943

/** While true both VPNs stay off, because the other device is reached over the local network. */
internal object LanOnly{@Volatile var active=false}

private fun address()=runCatching{
 NetworkInterface.getNetworkInterfaces().toList().filter{it.isUp && (it.name.startsWith("wlan") || it.name.startsWith("eth"))}
  .flatMap{it.inetAddresses.toList()}.filterIsInstance<Inet4Address>().firstOrNull{it.isSiteLocalAddress}?.hostAddress
}.getOrNull()

private suspend fun Main.leaveVpn(){
 LanOnly.active=true
 OpenVpn.plan();Ikev2Vpn.plan()
 delay(1500)
}
private fun backToVpn(){
 LanOnly.active=false
 OpenVpn.plan();Ikev2Vpn.plan()
}

private val busy get()=tr("Esperando a que termine la actualización de la lista o la guía…|Waiting for the list or guide update to finish…|En attente de la fin de la mise à jour…|في انتظار انتهاء تحديث القائمة أو الدليل…")
private val sendTitle get()=tr("Enviar a otro dispositivo|Send to another device|Envoyer vers un autre appareil|إرسال إلى جهاز آخر")
private val receiveTitle get()=tr("Recibir de otro dispositivo|Receive from another device|Recevoir d’un autre appareil|استقبال من جهاز آخر")

internal fun Main.lanSend(back:()->Unit){
 val code=transferCode()
 val server=runCatching{ServerSocket().apply{reuseAddress=true;bind(InetSocketAddress(PORT))}}.getOrNull()
 if(server==null){message(w[22]);back();return}
 var job:Job?=null
 val dialog=AlertDialog.Builder(this).setTitle(sendTitle).setMessage("…")
  .setNegativeButton(android.R.string.cancel,null).create()
 dialog.setOnDismissListener{
  job?.cancel()
  Thread{runCatching{server.close()}}.start()
  window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  backToVpn()
  back()
 }
 window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
 dialog.show()
 job=scope.launch{
  val file=File.createTempFile("mundi-",".send",cacheDir)
  try{
   // The copy is made before the VPN is left, so that an update under way can finish.
   dialog.setMessage(tr("Preparando la copia…|Preparing the copy…|Préparation de la copie…|جارٍ تحضير النسخة…"))
   withContext(Dispatchers.IO){whenDatabaseFree({withContext(Dispatchers.Main){dialog.setMessage(busy)}}){applicationContext.writeEverything(file)}}
   leaveVpn()
   val here=address()
   dialog.setMessage(
    tr("En el otro dispositivo: Copia de seguridad › Recibir|On the other device: Backup › Receive|Sur l’autre appareil : Sauvegarde › Recevoir|على الجهاز الآخر: النسخ › استقبال")+
    "\n\nIP  "+(here?:"?")+"\n"+tr("Código|Code|Code|الرمز")+"  "+code)
   val sent=withContext(Dispatchers.IO){
    var tries=0
    var done=false
    while(!done && tries<5 && isActive){
     server.accept().use{peer->
      peer.soTimeout=30_000
      done=runCatching{sendSealed(peer.getInputStream(),peer.getOutputStream(),code,file)}
       .onFailure{ErrorLog.add("Sync","send",ErrorLog.cause(it))}.getOrDefault(false)
     }
     tries++
    }
    done
   }
   message(if(sent)"✓ $sendTitle" else w[22]+" · $sendTitle")
   dialog.dismiss()
  }catch(e:CancellationException){throw e}
  catch(e:Exception){
   ErrorLog.add("Sync","send",ErrorLog.cause(e))
   dialog.setMessage(w[22]+" · "+e.javaClass.simpleName)
  }finally{file.delete()}
 }
}

internal fun Main.lanReceive(back:()->Unit){
 form(receiveTitle,listOf("IP (192.168.…)",tr("Código|Code|Code|الرمز"))){values->
  val host=values[0].trim()
  val code=cleanCode(values[1])
  if(!Regex("""(\d{1,3}\.){3}\d{1,3}""").matches(host) || code.length!=8){message(w[22]);return@form}
  AlertDialog.Builder(this).setTitle(receiveTitle)
   .setMessage(tr("Se reemplazarán los perfiles, las listas, los favoritos y los ajustes de este dispositivo, y se copiarán las claves de Freebox y VPN.|Profiles, playlists, favourites and settings on this device will be replaced, and the Freebox and VPN keys copied.|Les profils, listes, favoris et réglages seront remplacés, et les clés Freebox et VPN copiées.|ستستبدل الملفات والقوائم والمفضلة والإعدادات، وتنسخ مفاتيح Freebox و VPN."))
   .setNegativeButton(android.R.string.cancel,null)
   .setPositiveButton("OK"){_,_->receive(host,code)}.show()
 }
}

/** The error and the line of Mundi where it happened, to find the cause from a photo of the screen. */
private fun where(e:Throwable)=e.javaClass.simpleName+
 e.stackTrace.firstOrNull{it.className.startsWith("com.mundi")}?.let{" ("+it.fileName+":"+it.lineNumber+")"}.orEmpty()

private fun Main.receive(host:String,code:String){
 release();current="";previous="";timer?.cancel();updating?.cancel()
 val dialog=AlertDialog.Builder(this).setTitle(receiveTitle).setMessage(w[40]).setCancelable(false).show()
 scope.launch{
  val file=File.createTempFile("mundi-",".get",cacheDir)
  try{
   leaveVpn()
   withContext(Dispatchers.IO){
    Socket().use{peer->
     peer.connect(InetSocketAddress(host,PORT),8000)
     // The sender may still be writing its copy.
     peer.soTimeout=120_000
     receiveSealed(peer.getInputStream(),peer.getOutputStream(),code,file)
    }
    whenDatabaseFree({withContext(Dispatchers.Main){dialog.setMessage(busy)}}){applicationContext.readEverything(file)}
   }
   dialog.dismiss()
   message("✓ $receiveTitle")
   AppLocale.rememberSaved(users.getString(AppLocale.KEY,""))
   AppLocale.apply()
   UiCache.invalidate()
   // A copied IKEv2 account still needs this device's own permission for the VPN.
   val consent=if(Ikev2Vpn.active(this@receive))Ikev2Vpn.prepareIntent(this@receive) else null
   if(consent==null || runCatching{startActivityForResult(consent,LAN_CONSENT)}.isFailure)recreate()
  }catch(e:CancellationException){throw e}
  catch(e:Exception){
   ErrorLog.add("Sync","receive",where(e))
   schedule()
   val reason=if(e is WrongCode)tr("código incorrecto|wrong code|code incorrect|رمز خاطئ") else where(e)
   // A window stays on screen; a toast is gone before it can be read.
   AlertDialog.Builder(this@receive).setTitle(receiveTitle).setMessage(w[22]+" · "+reason).setPositiveButton("OK",null).show()
  }finally{file.delete();if(dialog.isShowing)dialog.dismiss();backToVpn()}
 }
}
