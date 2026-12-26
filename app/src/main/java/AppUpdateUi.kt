package com.mundi.iptvplayer

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.*

internal val updateTitle get()=tr("Actualizar aplicación|Update app|Mettre à jour l’application|تحديث التطبيق")
internal val updateChecking get()=tr("Comprobando actualizaciones…|Checking for updates…|Recherche de mises à jour…|جارٍ التحقق من التحديثات…")
internal val updateCurrent get()=tr("Ya tienes la última versión|You already have the latest version|Vous avez déjà la dernière version|لديك أحدث إصدار بالفعل")
internal val updateAvailable get()=tr("Hay una nueva versión|Update available|Mise à jour disponible|يتوفر تحديث")
internal val updateDownload get()=tr("Descargar e instalar|Download and install|Télécharger et installer|تنزيل وتثبيت")
internal val updateInstall get()=tr("Instalar|Install|Installer|تثبيت")
internal val updateCancel get()=tr("Cancelar|Cancel|Annuler|إلغاء")
internal val updateNetwork get()=tr("No se pudo consultar GitHub. Comprueba la conexión.|Could not reach GitHub. Check the connection.|Impossible de joindre GitHub. Vérifiez la connexion.|تعذر الوصول إلى GitHub. تحقق من الاتصال.")
internal val updateMissing get()=tr("La última publicación no incluye el APK de esta edición.|The latest release has no APK for this edition.|La dernière version n’inclut pas l’APK de cette édition.|الإصدار الأخير لا يتضمن ملف APK لهذه النسخة.")
internal val updateDownloading get()=tr("Descargando actualización|Downloading update|Téléchargement de la mise à jour|جارٍ تنزيل التحديث")
internal val updateFailed get()=tr("La descarga no se completó.|The download did not finish.|Le téléchargement n’a pas abouti.|لم يكتمل التنزيل.")
internal val updateUnknown get()=tr("Android pide permiso para instalar aplicaciones desconocidas. Actívalo para Mundi IPTV Player y vuelve a pulsar Instalar. El APK ya está descargado.|Android needs permission to install unknown apps. Enable it for Mundi IPTV Player, then tap Install again. The APK is already downloaded.|Android demande l’autorisation d’installer des applications inconnues. Activez-la pour Mundi IPTV Player, puis touchez Installer. L’APK est déjà téléchargé.|يحتاج Android إلى إذن لتثبيت تطبيقات غير معروفة. فعّله لـ Mundi IPTV Player ثم اضغط تثبيت مرة أخرى. ملف APK جاهز.")
internal val updateSizeLabel get()=tr("Tamaño|Size|Taille|الحجم")
internal val updateNotesLabel get()=tr("Novedades|What's new|Nouveautés|ما الجديد")

internal fun updateActionLabel()=updateTitle+"\n"+installedVersionLabel()

internal fun cleanupInstalledUpdates(context:android.content.Context){
 val installed=runCatching{context.packageManager.getPackageInfo(context.packageName,0).versionName}.getOrNull()?:BuildConfig.VERSION_NAME
 cleanupUpdateCache(context.cacheDir,installed.orEmpty()){apk->
  runCatching{context.packageManager.getPackageArchiveInfo(apk.absolutePath,0)?.versionName}.getOrNull()
 }
}

fun Main.checkAppUpdate(back:()->Unit){
 val cancelled=booleanArrayOf(false)
 val checking=AlertDialog.Builder(this).setTitle(updateTitle).setMessage(updateChecking+"\n"+installedVersionLabel()).setCancelable(true)
  .setNegativeButton(updateCancel,null)
  .setOnCancelListener{cancelled[0]=true;back()}
  .create()
 checking.show()
 scope.launch{
  val installed=BuildConfig.VERSION_NAME
  val latest=try{
   withContext(Dispatchers.IO){fetchLatestUpdate()}
  }catch(e:CancellationException){throw e}
  catch(e:Exception){
   if(isFinishing || cancelled[0])return@launch
   checking.dismiss()
   val cached=withContext(Dispatchers.IO){readyUpdateApk(cacheDir,installed)}
   if(cached!=null){
    offerCachedInstall(cached,cachedUpdateVersion(cacheDir).orEmpty(),back)
   }else{
    val issue=(e as? UpdateException)?.issue
    showUpdateMessage(if(issue==UpdateIssue.ASSET)updateMissing else updateNetwork,back)
   }
   return@launch
  }
  if(isFinishing || cancelled[0])return@launch
  checking.dismiss()
  if(!isNewerVersion(latest.version,installed)){
   showUpdateMessage(updateCurrent+"\n"+installedVersionLabel(),back)
   return@launch
  }
  val ready=withContext(Dispatchers.IO){readyUpdateApk(cacheDir,installed)?.takeIf{cachedUpdateVersion(cacheDir)==latest.version}}
  showAvailableUpdate(latest,ready,back)
 }
}

private fun Main.showUpdateMessage(text:String,back:()->Unit){
 AlertDialog.Builder(this).setTitle(updateTitle).setMessage(text)
  .setPositiveButton("OK"){_,_->back()}
  .setOnCancelListener{back()}
  .show()
}

private fun Main.showAvailableUpdate(latest:LatestUpdate,ready:File?,back:()->Unit){
 val notes=summarizeReleaseNotes(latest.notes)
 val body=buildString{
  append(updateAvailable).append('\n')
  append(latest.tag).append(" · ").append(editionLabel()).append('\n')
  append(updateSizeLabel).append(": ").append(formatUpdateSize(latest.asset.size)).append('\n')
  append(installedVersionLabel())
  if(notes.isNotBlank())append("\n\n").append(updateNotesLabel).append('\n').append(notes)
 }
 AlertDialog.Builder(this).setTitle(updateTitle).setMessage(body)
  .setPositiveButton(if(ready!=null)updateInstall else updateDownload){_,_->
   if(ready!=null)installUpdateApk(ready,back) else downloadAndInstall(latest,back)
  }
  .setNegativeButton(updateCancel){_,_->back()}
  .setOnCancelListener{back()}
  .show()
}

private fun Main.offerCachedInstall(apk:File,version:String,back:()->Unit){
 AlertDialog.Builder(this).setTitle(updateTitle)
  .setMessage(updateNetwork+"\n\n"+updateAvailable+"\n"+(if(version.isBlank())apk.name else "v$version")+" · "+formatUpdateSize(apk.length()))
  .setPositiveButton(updateInstall){_,_->installUpdateApk(apk,back)}
  .setNegativeButton(updateCancel){_,_->back()}
  .setOnCancelListener{back()}
  .show()
}

private fun Main.downloadAndInstall(latest:LatestUpdate,back:()->Unit){
 val cancelled=booleanArrayOf(false)
 val dialog=AlertDialog.Builder(this).setTitle(updateDownloading).setMessage("0 %").setCancelable(false)
  .setNegativeButton(updateCancel){_,_->cancelled[0]=true}.create()
 dialog.show()
 scope.launch{
  val apk=try{
   withContext(Dispatchers.IO){
    downloadUpdateApk(latest.asset,cacheDir,latest.version,"Mundi-IPTV-Player/${BuildConfig.VERSION_NAME}",cancelled={cancelled[0]},progress={done,total->
     val percent=if(total>0)((done*100)/total).toInt().coerceIn(0,100) else 0
     val text=if(total>0)"$percent % · ${formatUpdateSize(done)} / ${formatUpdateSize(total)}" else formatUpdateSize(done)
     runOnUiThread{if(dialog.isShowing)dialog.setMessage(text)}
    })
   }
  }catch(e:CancellationException){throw e}
  catch(e:Exception){
   if(isFinishing)return@launch
   dialog.dismiss()
   if((e as? UpdateException)?.issue==UpdateIssue.CANCELLED || cancelled[0])back()
   else showUpdateMessage(updateFailed+"\n"+updateNetwork,back)
   return@launch
  }
  if(isFinishing)return@launch
  dialog.dismiss()
  installUpdateApk(apk,back)
 }
}

private fun Main.installUpdateApk(apk:File,back:()->Unit){
 if(!apk.isFile || apk.length()<=0L){
  showUpdateMessage(updateFailed,back)
  return
 }
 if(Build.VERSION.SDK_INT>=26 && !packageManager.canRequestPackageInstalls()){
  AlertDialog.Builder(this).setTitle(updateTitle).setMessage(updateUnknown)
   .setPositiveButton("OK"){_,_->
    runCatching{
     startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
    }.onFailure{message(w[22])}
    back()
   }
   .setNegativeButton(updateCancel){_,_->back()}
   .setOnCancelListener{back()}
   .show()
  return
 }
 val launched=runCatching{
  val uri=FileProvider.getUriForFile(this,"$packageName.fileprovider",apk)
  startActivity(Intent(Intent.ACTION_VIEW).apply{
   setDataAndType(uri,"application/vnd.android.package-archive")
   addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
  })
 }
 if(launched.isFailure)showUpdateMessage(w[22],back) else back()
}
