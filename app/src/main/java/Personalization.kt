package com.mundi.iptvplayer

import android.app.Application
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.widget.EditText
import java.io.File
import java.util.Locale
import kotlinx.coroutines.*

class MundiApplication:Application(){
 override fun onCreate(){
  super.onCreate()
  val code=getSharedPreferences("users",0).getString("locale","").orEmpty()
  if(code in listOf("es","en","fr","ar"))Locale.setDefault(Locale.forLanguageTag(code))
 }
}
fun Main.chooseLanguage(back:()->Unit){
 val tags=listOf("","es","en","fr","ar")
 val active=tags.indexOf(users.getString("locale",""))
 menu(actions.getValue("language"),languages.take(5).mapIndexed{i,v->if(i==active)"✓  $v" else v},active,back){i->
  users.edit().putString("locale",tags[i]).apply()
  AlertDialog.Builder(this).setMessage(tr("El idioma cambiará al reiniciar el proceso de la aplicación.|Language changes on a cold app restart.|La langue changera au redémarrage complet de l’application.|تتغير اللغة عند إعادة تشغيل التطبيق بالكامل."))
   .setPositiveButton("OK"){_,_->back()}.setOnCancelListener{back()}.show()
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
