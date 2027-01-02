package com.mundi.iptvplayer

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.*
import java.io.*
import java.security.MessageDigest

internal fun Main.backupPicker(code:Int){
 fun choose(){
  val save=code==46
  val i=if(save)Intent(Intent.ACTION_CREATE_DOCUMENT).putExtra(Intent.EXTRA_TITLE,"Mundi-${System.currentTimeMillis()}.mun") else Intent(Intent.ACTION_OPEN_DOCUMENT)
  runCatching{startActivityForResult(i.setType(if(save)"application/octet-stream" else "*/*").addCategory(Intent.CATEGORY_OPENABLE),code)}
   .onFailure{message(tr("No hay selector de archivos|File picker unavailable|Sélecteur de fichiers indisponible|منتقي الملفات غير متاح"))}
 }
 if(code==47){choose();return}
 AlertDialog.Builder(this).setTitle(w[46]).setMessage(tr("Todos los perfiles y listas. Sin contraseña. El archivo incluye enlaces y credenciales de proveedores. Guárdalo en privado.|All profiles and playlists. No password. The file includes provider URLs and credentials. Keep it private.|Tous les profils et listes, sans mot de passe. Le fichier contient les liens et identifiants des fournisseurs. Gardez-le privé.|جميع الملفات والقوائم بدون كلمة مرور. تحتوي النسخة على روابط وبيانات الدخول للمصادر. احفظها بأمان."))
  .setNegativeButton(android.R.string.cancel,null).setPositiveButton(w[46]){_,_->choose()}.show()
}

private fun InputStream.digest():ByteArray=use{
 val hash=MessageDigest.getInstance("SHA-256")
 val buf=ByteArray(32768)
 while(true){
  val n=read(buf)
  if(n<0)break
  hash.update(buf,0,n)
 }
 hash.digest()
}

internal fun Main.transferFile(code:Int,uri:Uri,legacy:String?=null){
 val save=code==46
 fun execute(){
  if(!save){release();current="";previous="";timer?.cancel();updating?.cancel()}
  val dialog=AlertDialog.Builder(this).setTitle(w[code]).setMessage(w[40]).setCancelable(false).show()
  scope.launch{
   try{
    val length=withContext(Dispatchers.IO){
     val ctx=applicationContext
     val tmp=File.createTempFile("mundi-",".tmp",ctx.cacheDir)
     try{
      fun source()=requireNotNull(contentResolver.openInputStream(uri))
      if(save){
       whenDatabaseFree{ctx.writeMundi(tmp)}
       val output=try{contentResolver.openOutputStream(uri,"wt")}catch(_:FileNotFoundException){contentResolver.openOutputStream(uri,"w")}
       requireNotNull(output).use{out->tmp.inputStream().use{check(it.copyTo(out)==tmp.length())}}
       check(tmp.inputStream().digest().contentEquals(source().digest()))
      }else if(legacy!=null){
       source().use{db.restore(it,legacy,prefs)}
      }else{
       source().use{input->tmp.outputStream().use{input.copyTo(it)}}
       if(tmp.inputStream().use{DataInputStream(it).readInt()}==0x4d554e31)return@withContext -1L
       whenDatabaseFree{ctx.readMundi(tmp)}
      }
      tmp.length()
     }finally{tmp.delete()}
    }
    dialog.dismiss()
    if(length<0){
     schedule()
     form(w[47],listOf(w[38])){transferFile(code,uri,it.first())}
    }else{
     message("✓ "+w[code]+if(save)" · $length B" else "")
     if(!save){
      AppLocale.rememberSaved(users.getString(AppLocale.KEY,""))
      AppLocale.apply()
      UiCache.invalidate()
      recreate()
     }
    }
   }catch(e:CancellationException){throw e}
   catch(e:Exception){
    if(!save)schedule()
    message(w[22]+" · "+w[code]+" · "+e.javaClass.simpleName)
   }finally{if(dialog.isShowing)dialog.dismiss()}
  }
 }
 if(save || legacy!=null)execute()
 else AlertDialog.Builder(this).setTitle(w[47]).setMessage(tr("Usa solo una copia de confianza. Se reemplazarán los perfiles, las listas y los ajustes. El PIN de este dispositivo se conserva.|Only use a trusted backup. Profiles, playlists and settings will be replaced. This device keeps its PIN.|Utilisez une copie fiable. Les profils, listes et réglages seront remplacés. Le code PIN de cet appareil reste inchangé.|استخدم نسخة موثوقة فقط. ستستبدل الملفات والقوائم والإعدادات مع الاحتفاظ برمز الجهاز."))
  .setNegativeButton(android.R.string.cancel,null).setPositiveButton(w[47]){_,_->execute()}.show()
}

