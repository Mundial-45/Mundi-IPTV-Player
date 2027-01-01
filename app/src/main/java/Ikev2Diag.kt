package com.mundi.iptvplayer

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

internal const val VPN_JAVA_CRASH="vpn-java-crash.txt"
internal const val VPN_STATUS_FILE="vpn-status.txt"
internal const val VPN_INIT_ERROR="vpn-init-error.txt"
internal const val VPN_STARTED_FILE="vpn-started.txt"
internal const val CHARON_LOG="charon.log"

internal fun redactVpnSecrets(text:String,password:String,user:String=""):String{
 var out=text
 if(password.isNotBlank())out=out.replace(password,"***")
 if(user.isNotBlank()){
  out=out.replace("password = \"$user\"","password = \"***\"")
 }
 out=out.replace(Regex("""(?i)(password\s*[=:]\s*)("[^"]*"|'[^']*'|\S+)"""),"$1***")
 return out
}

internal fun charonStatusWords(code:Int)=when(code){
 0->"—"
 1->"CHILD_SA up"
 2->"CHILD_SA down"
 3->"auth error"
 4->"peer auth / certificate"
 5->"lookup error"
 6->"unreachable"
 7->"certificate unavailable"
 8->"generic error"
 9->"init error"
 else->"status $code"
}

internal fun vpnFailureReason(code:Int,log:String=""):String{
 val text=log.lowercase()
 val cert=code==4 || code==7 || "no trusted" in text || ("certificate" in text && "auth_failed" in text)
 val eap=code==3 || "eap" in text && ("fail" in text || "mschap" in text)
 val unreachable=code==6 || "unreachable" in text || "timed out" in text
 return when{
  cert->tr("certificado no confiable|certificate not trusted|certificat non fiable|الشهادة غير موثوقة")
  eap->tr("usuario o contraseña incorrectos|wrong username or password|identifiant ou mot de passe incorrect|اسم المستخدم أو كلمة المرور غير صحيحة")
  unreachable->tr("servidor no alcanzable|server unreachable|serveur injoignable|الخادم غير قابل للوصول")
  code==5->tr("no se pudo resolver el servidor|could not resolve the server|impossible de résoudre le serveur|تعذر العثور على الخادم")
  code==9->tr("charon no pudo iniciarse|charon failed to start|charon n'a pas pu démarrer|تعذر بدء charon")
  code==8->tr("error de la VPN|VPN error|erreur VPN|خطأ VPN")
  else->charonStatusWords(code)
 }
}

internal fun formatExitStamp(timestamp:Long):String{
 if(timestamp<=0L)return ""
 return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.US).format(java.util.Date(timestamp))
}

internal fun exitIsAfterStart(exitTimestamp:Long,startedAt:Long)=startedAt<=0L || exitTimestamp>startedAt

internal fun vpnReallyConnected(childSaUp:Boolean,vpnNetwork:Boolean)=childSaUp && vpnNetwork

internal fun charonCriticalPluginFailure(log:String)=
 log.contains("failed to load") && (log.contains("critical plugin") || log.contains("plugin_create not found"))

internal fun writeSynced(file:File,text:String){
 file.parentFile?.mkdirs()
 java.io.FileOutputStream(file).use{out->
  out.write(text.toByteArray(Charsets.UTF_8))
  out.flush()
  out.fd.sync()
 }
}

internal data class TombstoneSummary(
 val abort:String="",
 val signal:String="",
 val frames:List<String> = emptyList()
)

internal fun parseTombstone(text:String):TombstoneSummary{
 val abort=Regex("""Abort message:\s*(.+)""").find(text)?.groupValues?.get(1)?.trim().orEmpty()
 val signal=Regex("""signal\s+\d+\s+\(([^)]+)\)""").find(text)?.groupValues?.get(1)?.trim()
  ?: Regex("""signal\s+(\d+)""").find(text)?.groupValues?.get(1)?.let{"signal $it"}.orEmpty()
 val frames=text.lineSequence().map{it.trim()}.filter{it.startsWith("#") && it.contains("pc ")}.take(8).map{line->
  val lib=Regex("""(/[^\s]+\.so)""").find(line)?.groupValues?.get(1)?.substringAfterLast('/') ?: ""
  val sym=Regex("""\(([^)]+)\)""").find(line)?.groupValues?.get(1) ?: ""
  listOf(lib,sym).filter{it.isNotBlank()}.joinToString(" ").ifBlank{line.take(80)}
 }.toList()
 return TombstoneSummary(abort.take(160),signal,frames)
}

internal fun tailLines(text:String,limit:Int=40)=text.lineSequence().toList().takeLast(limit).joinToString("\n")

internal object Ikev2Diag{
 fun charonCriticalPluginFailure(log:String)=com.mundi.iptvplayer.charonCriticalPluginFailure(log)

 fun installVpnCrashHandler(context:Context){
  val app=context.applicationContext
  val previous=Thread.getDefaultUncaughtExceptionHandler()
  if(previous is VpnCrashHandler)return
  Thread.setDefaultUncaughtExceptionHandler(VpnCrashHandler(app,previous))
 }

 fun writeStatus(context:Context,code:Int){
  runCatching{
   writeSynced(
    File(context.applicationContext.noBackupFilesDir,VPN_STATUS_FILE),
    "$code ${System.currentTimeMillis()}"
   )
  }
 }

 fun markSuccessfulStart(context:Context){
  runCatching{
   writeSynced(
    File(context.applicationContext.noBackupFilesDir,VPN_STARTED_FILE),
    System.currentTimeMillis().toString()
   )
  }
 }

 fun lastSuccessfulStart(context:Context):Long{
  val raw=runCatching{File(context.noBackupFilesDir,VPN_STARTED_FILE).takeIf{it.isFile}?.readText()}.getOrNull().orEmpty()
  return raw.trim().toLongOrNull() ?: 0L
 }

 fun writeInitError(context:Context,reason:String){
  runCatching{
   writeSynced(File(context.applicationContext.noBackupFilesDir,VPN_INIT_ERROR),reason.take(2000))
  }
  writeStatus(context,9)
 }

 fun clearInitError(context:Context){
  runCatching{File(context.applicationContext.noBackupFilesDir,VPN_INIT_ERROR).delete()}
 }

 fun initError(context:Context):String{
  val file=File(context.noBackupFilesDir,VPN_INIT_ERROR)
  return runCatching{if(file.isFile)file.readText() else ""}.getOrDefault("")
 }

 fun lastStatus(context:Context):Int{
  val raw=runCatching{File(context.noBackupFilesDir,VPN_STATUS_FILE).takeIf{it.isFile}?.readText()}.getOrNull().orEmpty()
  return raw.trim().split(' ').firstOrNull()?.toIntOrNull() ?: 0
 }

 fun vpnNetworkForApp(context:Context):Boolean{
  return runCatching{
   val cm=context.getSystemService(ConnectivityManager::class.java)
   cm.allNetworks.any{network->
    val caps=cm.getNetworkCapabilities(network) ?: return@any false
    if(!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return@any false
    if(Build.VERSION.SDK_INT>=30)caps.ownerUid==Process.myUid() else true
   }
  }.getOrDefault(false)
 }

 fun charonLogTail(context:Context,password:String,user:String):String{
  val file=File(context.noBackupFilesDir,CHARON_LOG)
  val raw=runCatching{if(file.isFile)file.readText() else ""}.getOrDefault("")
  if(raw.isBlank())return ""
  return redactVpnSecrets(tailLines(raw,40),password,user)
 }

 fun javaCrash(context:Context):String{
  val file=File(context.noBackupFilesDir,VPN_JAVA_CRASH)
  return runCatching{if(file.isFile)file.readText() else ""}.getOrDefault("")
 }

 fun nativeExit(context:Context):String{
  if(Build.VERSION.SDK_INT<30)return ""
  return runCatching{
   val started=lastSuccessfulStart(context)
   val exits=context.getSystemService(ActivityManager::class.java)
    .getHistoricalProcessExitReasons(context.packageName,0,16)
   val exit=exits.firstOrNull{
    it.processName.endsWith(":vpn") && exitIsAfterStart(it.timestamp,started) && it.reason in listOf(
     ApplicationExitInfo.REASON_CRASH,ApplicationExitInfo.REASON_CRASH_NATIVE,
     ApplicationExitInfo.REASON_ANR,ApplicationExitInfo.REASON_SIGNALED
    )
   } ?: return@runCatching ""
   buildString{
    val stamp=formatExitStamp(exit.timestamp)
    if(stamp.isNotBlank())append(stamp).append(" ")
    append("reason=").append(exit.reason)
    append(" status=").append(exit.status)
    val description=exit.description?.trim().orEmpty()
    if(description.isNotBlank())append(" description=").append(description)
    else if(exit.reason==ApplicationExitInfo.REASON_CRASH)append(" description=crash")
    if(Build.VERSION.SDK_INT>=31){
     val trace=runCatching{exit.traceInputStream?.bufferedReader()?.use{it.readText()}}.getOrNull().orEmpty()
     if(trace.isNotBlank()){
      val parsed=parseTombstone(trace)
      if(parsed.signal.isNotBlank())append("\nsignal ").append(parsed.signal)
      if(parsed.abort.isNotBlank())append("\nabort ").append(parsed.abort)
      parsed.frames.forEach{append("\n").append(it)}
     }
    }
   }.trim()
  }.getOrDefault("")
 }

 fun report(context:Context,exitIp:String?):String{
  val host=Ikev2Vpn.currentHost() ?: Ikev2Store.servers(context).getOrNull(Ikev2Store.index(context)) ?: "—"
  val pin=Ikev2Vpn.pinnedIp() ?: Ikev2Store.pinned(context) ?: "—"
  val child=lastStatus(context)==Ikev2Vpn.STATE_CHILD_SA_UP || Ikev2Vpn.childSaUp()
  val vpnNet=vpnNetworkForApp(context)
  val connected=vpnReallyConnected(child,vpnNet)
  val user=Ikev2Store.user(context)
  val pass=Ikev2Store.password(context)
  return buildList{
   add(tr("Diagnóstico VPN|VPN diagnostics|Diagnostic VPN|تشخيص VPN"))
   add("Mundi "+runCatching{context.packageManager.getPackageInfo(context.packageName,0).versionName}.getOrDefault(""))
   add(tr("Estado real|Real state|État réel|الحالة الفعلية")+": "+
    if(connected)tr("conectado|connected|connecté|متصل") else tr("no conectado|not connected|non connecté|غير متصل"))
   val init=initError(context)
   if(init.isNotBlank())add(tr("Error de inicio charon|Charon start error|Erreur de démarrage charon|خطأ بدء charon")+": $init")
   add("CHILD_SA: "+if(child)"up" else "down")
   add("TRANSPORT_VPN: "+if(vpnNet)"yes" else "no")
   add(tr("Servidor|Server|Serveur|الخادم")+": $host")
   add(tr("IP fijada|Pinned IP|IP fixée|IP مثبت")+": $pin")
   add(tr("IP de salida|Exit IP|IP de sortie|IP الخروج")+": "+(exitIp ?: "—"))
   add(tr("Último estado charon|Last charon state|Dernier état charon|آخر حالة charon")+": "+charonStatusWords(lastStatus(context)))
   if(!connected){
    val reason=vpnFailureReason(lastStatus(context),charonLogTail(context,pass,user))
    if(reason.isNotBlank() && reason!="—" && lastStatus(context) !in listOf(0,1,2))
     add(tr("Motivo|Reason|Motif|السبب")+": $reason")
   }
   val log=charonLogTail(context,pass,user)
   add(tr("Registro charon|Charon log|Journal charon|سجل charon")+":")
   add(if(log.isBlank())"—" else log)
   val java=javaCrash(context)
   add(tr("Última excepción Java :vpn|Last :vpn Java exception|Dernière exception Java :vpn|آخر استثناء Java :vpn")+":")
   add(if(java.isBlank())"—" else redactVpnSecrets(java,pass,user).take(2500))
   val native=nativeExit(context)
   add(tr("Cierre nativo :vpn|Native :vpn exit|Arrêt natif :vpn|خروج أصلي :vpn")+":")
   add(if(native.isBlank())"—" else native.take(1500))
  }.joinToString("\n")
 }

 private class VpnCrashHandler(
  private val context:Context,
  private val previous:Thread.UncaughtExceptionHandler?
 ):Thread.UncaughtExceptionHandler{
  override fun uncaughtException(thread:Thread,error:Throwable){
   runCatching{
    val writer=StringWriter()
    error.printStackTrace(PrintWriter(writer))
    writeSynced(
     File(context.noBackupFilesDir,VPN_JAVA_CRASH),
     "v"+BuildConfig.VERSION_NAME+" · "+thread.name+"\n"+writer.toString().take(8000)
    )
   }
   previous?.uncaughtException(thread,error)
  }
 }
}
