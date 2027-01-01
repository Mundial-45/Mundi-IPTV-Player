package com.mundi.iptvplayer

import android.app.AlertDialog
import android.view.WindowManager
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request

/*
 * Download speed as Mundi sees it, so with the VPN on it is the VPN's speed.
 * Cloudflare's public test server is used; no account or channel of the user is touched.
 */
private const val TEST="https://speed.cloudflare.com/"
private const val SECONDS=8
private const val PART=25_000_000
// Cloudflare refuses an address that has tested many times in a row; OVH's public file takes over.
private const val SPARE="https://proof.ovh.net/files/100Mb.dat"

internal val speedTitle get()=tr("Test de velocidad|Speed test|Test de débit|اختبار السرعة")

internal fun megabits(bytes:Long,millis:Long)=if(millis<=0)0.0 else bytes*8.0/millis/1000.0

/** The cipher of the last IKEv2 connection, as the engine wrote it in its log. */
private fun cipher(folder:java.io.File)=runCatching{
 Regex("selected proposal: ESP:([A-Z0-9_]+)").findAll(java.io.File(folder,"charon.log").readText()).lastOrNull()?.groupValues?.get(1)
}.getOrNull()

private fun request(path:String)=Request.Builder().url(TEST+path).build()

/** Downloads over [lines] connections for a few seconds and returns Mb/s. */
private suspend fun download(client:OkHttpClient,url:String,lines:Int,progress:(Double)->Unit):Double=coroutineScope{
 val total=AtomicLong()
 val calls=java.util.Collections.synchronizedSet(mutableSetOf<Call>())
 var failure:Throwable?=null
 val workers=List(lines){launch(Dispatchers.IO){
  val buffer=ByteArray(64*1024)
  runCatching{
   while(isActive){
    val call=client.newCall(Request.Builder().url(url).build())
    calls+=call
    call.execute().use{reply->
     if(!reply.isSuccessful)throw java.io.IOException("HTTP ${reply.code}")
     val input=reply.body!!.byteStream()
     while(isActive){val n=input.read(buffer);if(n<0)break;total.addAndGet(n.toLong())}
    }
    calls-=call
   }
  }.onFailure{if(isActive)failure=it}
 }}
 try{
  // The first second is the connection speeding up, so it is not counted.
  delay(1000)
  val from=total.get();val start=System.nanoTime()
  var speed=0.0
  repeat(SECONDS*2){
   delay(500)
   speed=megabits(total.get()-from,(System.nanoTime()-start)/1_000_000)
   progress(speed)
  }
  if(speed==0.0)failure?.let{throw it}
  speed
 }finally{
  workers.forEach{it.cancel()}
  val open=synchronized(calls){calls.toList()}
  Thread{runCatching{open.forEach{it.cancel()}}}.start()
 }
}

fun Main.speedTest(back:()->Unit){
 val dialog=AlertDialog.Builder(this).setTitle(speedTitle).setMessage("…")
  .setPositiveButton(tr("Repetir|Again|Refaire|إعادة"),null)
  .setNegativeButton(android.R.string.cancel,null).create()
 val wasPlaying=player?.playWhenReady==true
 var job:Job?=null
 fun start(){
  job?.cancel()
  job=scope.launch{
   // HTTP/1.1 so that every line is a connection of its own.
   val client=OkHttpClient.Builder().protocols(listOf(Protocol.HTTP_1_1)).connectionPool(ConnectionPool())
    .connectTimeout(10,TimeUnit.SECONDS).readTimeout(10,TimeUnit.SECONDS).build()
   val lines=mutableListOf<String>()
   fun show(extra:String=""){dialog.setMessage((lines+extra).filter{it.isNotEmpty()}.joinToString("\n\n"))}
   val vpn=OpenVpn.overVpn(this@speedTest)
   lines+=if(vpn)"VPN ✓" else tr("Sin VPN|No VPN|Sans VPN|بدون VPN")
   if(vpn && Ikev2Store.mode(this@speedTest)==Ikev2Store.MODE_IKEV2)cipher(noBackupFilesDir)?.let{lines+="IKEv2 · $it"}
   show("…")
   try{
    val trace=withContext(Dispatchers.IO){client.newCall(request("cdn-cgi/trace")).execute().use{it.body!!.string()}}
     .lines().associate{it.substringBefore('=') to it.substringAfter('=')}
    lines+="IP "+trace["ip"].orEmpty()+"  ·  "+trace["loc"].orEmpty()
    show("…")
    val ping=withContext(Dispatchers.IO){List(5){
     val start=System.nanoTime()
     client.newCall(request("__down?bytes=0")).execute().use{it.body!!.bytes()}
     (System.nanoTime()-start)/1_000_000
    }.min()}
    lines+="Ping $ping ms"
    val one=tr("1 conexión (como un canal)|1 connection (like a channel)|1 connexion (comme une chaîne)|اتصال واحد (مثل قناة)")
    var source=TEST+"__down?bytes=$PART"
    val single=try{download(client,source,1){show("$one: %.1f Mb/s".format(it))}}
     catch(e:java.io.IOException){
      ErrorLog.add("VPN","speed",e.message.orEmpty())
      lines+=tr("Servidor de reserva|Spare server|Serveur de secours|الخادم الاحتياطي")+" (OVH, "+e.message.orEmpty()+")"
      source=SPARE
      download(client,source,1){show("$one: %.1f Mb/s".format(it))}
     }
    lines+="$one: %.1f Mb/s".format(single)
    if(single==0.0){show(tr("No llegan datos. Si la VPN está puesta, desconéctala y vuelve a conectarla.|No data arrives. If the VPN is on, turn it off and on again.|Aucune donnée. Si le VPN est actif, coupez-le puis réactivez-le.|لا تصل أي بيانات. إذا كان VPN مفعلا فأوقفه ثم شغله من جديد."));return@launch}
    val four=tr("4 conexiones|4 connections|4 connexions|4 اتصالات")
    // A server that refuses four lines at once must not hide what one line measured.
    try{
     val all=download(client,source,4){show("$four: %.1f Mb/s".format(it))}
     lines+="$four: %.1f Mb/s".format(all)
    }catch(e:java.io.IOException){
     ErrorLog.add("VPN","speed",e.message.orEmpty())
     lines+="$four: "+tr("el servidor no deja|refused by the server|refusé par le serveur|الخادم يرفض")+" ("+(e.message?:e.javaClass.simpleName)+")"
    }
    show()
   }catch(e:CancellationException){throw e}
   catch(e:Exception){
    ErrorLog.add("VPN","speed",ErrorLog.cause(e))
    show(tr("No se pudo medir|Could not measure|Mesure impossible|تعذر القياس")+": "+(e.message?.takeIf{it.startsWith("HTTP ")}?:e.javaClass.simpleName))
   }finally{Thread{runCatching{client.connectionPool.evictAll()}}.start()}
  }
 }
 dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{start()}}
 dialog.setOnDismissListener{
  job?.cancel()
  window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  if(wasPlaying)player?.play()
  back()
 }
 // A playing channel would take part of the speed being measured.
 player?.pause()
 window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
 dialog.show()
 start()
}
