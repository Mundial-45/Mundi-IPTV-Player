package com.mundi.iptvplayer

import java.io.*
import java.net.*
import java.util.zip.GZIPInputStream
import javax.net.ssl.SSLException

enum class Issue { PARTIAL,REDIRECT,LOOP,DOWNGRADE, ADDRESS,SCHEME,EMPTY,HTML,JSON,LOCAL_HLS,HTTP,FORMAT,HEADER,ACCOUNT }
class SourceError(val issue:Issue,val status:Int=0):IOException(issue.name)

fun sourceAddress(value:String,direct:Boolean=false):String{
 val raw=value.trim().trim('\uFEFF','\u200B','"','\'').trim()
 if(raw.isBlank() || raw.any{it.isISOControl()})throw SourceError(Issue.ADDRESS)
 val scheme=raw.substringBefore("://","").lowercase()
 if(scheme !in listOf("https","http") && !(direct && scheme in listOf("rtsp","rtmp","udp")))throw SourceError(Issue.SCHEME)
 val result=scheme+"://"+raw.substringAfter("://").replace(" ","%20")
 val uri=runCatching{URI(result)}.getOrNull()
 if(uri?.host.isNullOrBlank() || uri!!.port !in -1..65535 || uri.port==0)throw SourceError(Issue.ADDRESS)
 return result
}

fun unpack(input:InputStream):InputStream{
 val data=input.buffered()
 try{
  data.mark(2)
  val gzip=data.read()==31 && data.read()==139
  data.reset()
  return if(gzip)GZIPInputStream(data) else data
 }catch(e:IOException){data.close();throw e}
}

fun importReason(error:Exception):String=when(error){
 is SourceError->when(error.issue){
  Issue.PARTIAL->tr("Lista incompleta o reducida. Se conservan los canales anteriores.|Incomplete or reduced playlist. Previous channels kept.|Liste incomplète ou réduite. Chaînes précédentes conservées.|القائمة ناقصة أو مصغرة. تم الاحتفاظ بالقنوات السابقة")
  Issue.REDIRECT->"HTTP ${error.status} · "+tr("Redirección sin destino válido. Revisa el enlace de la lista.|Missing or invalid redirect address.|Redirection sans adresse valide. Vérifiez le lien de la liste.|عنوان إعادة التوجيه غير صالح")
  Issue.LOOP->tr("Redirecciones repetidas. Pide un enlace directo al proveedor.|Too many redirects. Ask for a direct link.|Trop de redirections. Demandez un lien direct au fournisseur.|اطلب رابطاً مباشراً من المزود")
  Issue.DOWNGRADE->tr("El servidor redirige a HTTP sin cifrar. Solicita un enlace HTTPS.|Insecure HTTP redirect. Request an HTTPS link.|Redirection HTTP non sécurisée. Demandez un lien HTTPS.|اطلب رابط HTTPS آمناً")
  Issue.SCHEME->tr("Incluye http:// o https:// al principio de la URL.|Start the URL with http:// or https://.|Commencez l’adresse par http:// ou https://.|ابدأ الرابط بـ http:// أو https://")
  Issue.ADDRESS->tr("Revisa la URL completa, el servidor y el puerto.|Check the full URL, host and port.|Vérifiez l’adresse complète, le serveur et le port.|تحقق من الرابط والخادم والمنفذ")
  Issue.EMPTY->tr("No se encontraron canales. Comprueba que sea un enlace de lista M3U.|No channels found. Check the M3U link.|Aucune chaîne trouvée. Vérifiez le lien M3U.|لم يتم العثور على قنوات. تحقق من رابط M3U")
  Issue.HTML->tr("El servidor devolvió una página web. Usa el enlace directo de la lista.|Web page received. Use the direct playlist link.|Le serveur renvoie une page web. Utilisez le lien direct de la liste.|استخدم رابط القائمة المباشر بدلاً من صفحة الويب")
  Issue.JSON->tr("Se recibió JSON. Comprueba los datos o usa la opción Xtream API.|JSON received. Check access or use Xtream API.|Réponse JSON. Vérifiez les accès ou utilisez Xtream API.|تحقق من البيانات أو استخدم Xtream API")
  Issue.LOCAL_HLS->tr("Usa la URL de la emisión HLS en Canal directo.|Enter the HLS URL as a direct channel.|Utilisez le lien HLS comme chaîne directe.|أدخل رابط HLS كقناة مباشرة")
  Issue.HTTP->"HTTP "+error.status+" · "+when(error.status){
   401,403->tr("Acceso denegado. Consulta al proveedor.|Access denied. Contact your provider.|Accès refusé. Contactez votre fournisseur.|تم رفض الوصول")
   429->tr("Demasiadas solicitudes. Espera antes de volver a intentarlo.|Too many requests. Wait before retrying.|Trop de requêtes. Patientez avant de réessayer.|طلبات كثيرة. انتظر قبل إعادة المحاولة")
   404->tr("Lista no encontrada.|Playlist not found.|Liste introuvable.|القائمة غير موجودة")
   else->tr("El servidor no entregó la lista.|No playlist from the server.|Le serveur n’a pas fourni la liste.|لم يرسل الخادم القائمة")
  }
  Issue.HEADER->tr("Revisa las cabeceras avanzadas.|Check the advanced headers.|Vérifiez les en-têtes avancés.|تحقق من الترويسات")
  Issue.ACCOUNT->tr("Introduce usuario y contraseña.|Enter username and password.|Saisissez les identifiants.|أدخل اسم المستخدم وكلمة المرور")
  Issue.FORMAT->tr("Formato de lista no válido.|Invalid playlist format.|Format de liste invalide.|تنسيق القائمة غير صالح")
 }
 is SocketTimeoutException->tr("Se agotó el tiempo de espera.|Request timed out.|Délai de connexion dépassé.|انتهت مهلة الاتصال")
 is UnknownHostException,is ConnectException->tr("No se puede conectar. Comprueba el servidor y la red.|Check server and network.|Connexion impossible. Vérifiez le serveur et le réseau.|تحقق من الشبكة والخادم")
 is SSLException->tr("No se pudo verificar la conexión segura.|Secure connection failed.|Échec de la connexion sécurisée.|تعذر الاتصال الآمن")
 else->tr("Error al importar. Revisa el enlace y el formato.|Import failed. Check link and format.|Importation impossible. Vérifiez le lien et le format.|تعذر الاستيراد. تحقق من الرابط والتنسيق")
}

class LimitedPlaylist(input:InputStream,private val limit:Long):FilterInputStream(input){
 private var consumed=0L
 private fun count(amount:Int){
  if(amount>0)consumed+=amount
  if(consumed>limit)throw IOException("M3U size limit")
 }
 override fun read():Int=super.read().also{if(it>=0)count(1)}
 override fun read(bytes:ByteArray,off:Int,len:Int)=super.read(bytes,off,len).also{count(it)}
}
