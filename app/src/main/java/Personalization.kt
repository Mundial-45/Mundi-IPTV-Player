package com.mundi.iptvplayer

import android.app.Application
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.widget.EditText
import java.io.File
import kotlinx.coroutines.*

class MundiApplication:Application(){
 internal val updateCleanup=java.util.concurrent.CompletableFuture<Unit>()
 // Do not wrap the base context here: Android casts it when it delivers a broadcast,
 // and a wrapper closes the app. Activities, services and receivers wrap their own.
 override fun attachBaseContext(base:android.content.Context){
  super.attachBaseContext(base)
  // Saved language first: later init must not fill string caches from the device locale.
  runCatching{AppLocale.bind(this)}
  // :vpn can die before Application.onCreate. Install the recorder as soon as
  // the process has a context, and write the stack before the process exits.
  if(Ikev2Guard.isVpnProcess())runCatching{Ikev2Diag.installVpnCrashHandler(this)}
 }
 override fun onCreate(){
  super.onCreate()
  runCatching{AppLocale.bind(this)}
  runCatching{recordLastCrash()}
  // The VPN engine lives in :vpn. A native abort there must not take the UI with it.
  if(Ikev2Guard.isVpnProcess()){
   runCatching{ErrorLog.init(this)}
   runCatching{Ikev2Diag.installVpnCrashHandler(this)}
   updateCleanup.complete(Unit)
   return
  }
  runCatching{ErrorLog.init(this)}
  runCatching{Ikev2Guard.recover(this)}
  runCatching{Athan.watch(this)}
  runCatching{OpenVpn.watch(this)}
  runCatching{Ikev2Vpn.onProcessStart(this)}
  runCatching{Ikev2Vpn.watch(this)}
  runCatching{AppLocale.bind(this)}
  Thread({
   try{runCatching{cleanupInstalledUpdates(this)}}finally{updateCleanup.complete(Unit)}
  },"update-cache").start()
 }
}
fun Main.chooseLanguage(back:()->Unit){
 val tags=AppLocale.tags
 val active=tags.indexOf(AppLocale.saved(this)).coerceAtLeast(0)
 menu(actions.getValue("language"),languages.take(5).mapIndexed{i,v->if(i==active)"✓  $v" else v},active,back){i->
  val code=tags[i]
  AppLocale.persist(this,code)
  AppLocale.bind(this)
  UiCache.invalidate()
  recreate()
 }
}

internal val Main.backgroundFile get()=File(filesDir,"wall-${profile.hashCode()}.jpg")
fun Main.chooseBackground(back:()->Unit){
 menu(actions.getValue("wallpaper"),listOf(w[9],off,"HTTPS"),back=back){
  if(it==0)runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),82)}.onFailure{message(w[22])}
  else if(it==2)form(actions.getValue("wallpaper"),listOf("URL")){fields->
   val url=fields[0]
   if(url.startsWith("https://",true) && Uri.parse(url).userInfo==null)backgroundImage(Uri.parse(url)) else message(w[22])
   back()
  }
  else {backgroundFile.delete();wallpaperImage=null;stylePanel();back()}
 }
}
fun Main.backgroundImage(uri:Uri?=null){
 scope.launch{
  try{
   val file=backgroundFile
   val bitmap=withContext(Dispatchers.IO){
    if(uri==null)return@withContext if(file.exists())BitmapFactory.decodeFile(file.path) else null
    val bytes=if(uri.scheme.equals("https",true))download(uri.toString(),"","").use{LimitedPlaylist(it,4*1024*1024L).readBytes()} else null
    fun input()=bytes?.inputStream()?:contentResolver.openInputStream(uri)
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    input()?.use{BitmapFactory.decodeStream(it,null,bounds)}
    require(bounds.outWidth>0 && bounds.outHeight>0)
    val opts=BitmapFactory.Options().apply{
     inPreferredConfig=Bitmap.Config.RGB_565
     inSampleSize=1
     while(maxOf(bounds.outWidth,bounds.outHeight)/inSampleSize>1280)inSampleSize*=2
    }
    val image=requireNotNull(input()?.use{BitmapFactory.decodeStream(it,null,opts)})
    file.outputStream().use{check(image.compress(Bitmap.CompressFormat.JPEG,88,it))}
    image
   }
   wallpaperImage=bitmap
   stylePanel()
  }catch(e:Exception){if(e !is CancellationException)message(w[22])}
 }
}

fun Main.editValue(key:String,back:()->Unit){
 val field=EditText(this).apply{
  setSingleLine()
  isSaveEnabled=false
  setText(prefs.getString(key,""))
 }
 AlertDialog.Builder(this).setTitle(actions.getValue(key)).setView(field)
  .setPositiveButton(w[21]){_,_->
   val value=field.text.toString().trim()
   if(value.length>256 || value.any{it.isISOControl()} || key=="agent" && value.any{it.code !in 32..126})message(w[22])
   else{prefs.edit().putString(key,value).apply();refresh()}
   back()
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.setOnCancelListener{back()}.show()
}
fun trimChannel(title:String,affix:String):String{
 if(affix.isBlank())return title
 return title.removePrefix(affix).removeSuffix(affix).trim().ifBlank{title}
}
