package com.mundi.iptvplayer

import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.Writer
import kotlinx.coroutines.*

internal const val EXPORT_LINKS=86
internal const val EXPORT_PLAIN=87

/** One list entry. A null [url] leaves out the playback line. */
internal fun m3uEntry(title:String,group:String,epg:String,logo:String,url:String?,source:String=""):String{
 fun clean(s:String)=s.replace('\n',' ').replace('\r',' ')
 fun attr(s:String)=clean(s).replace('"','\'')
 return "#EXTINF:-1 tvg-id=\"${attr(epg)}\" tvg-logo=\"${attr(logo)}\" group-title=\"${attr(group)}\""+
  (if(source.isEmpty())"" else " mundi-logo=\"${attr(source)}\"")+",${clean(title)}\n"+
  (if(url==null)"" else clean(url)+"\n")
}

/** A logo address fit for sharing: nothing hosted by the provider, no user, password or query. */
internal fun shareableLogo(logo:String,private:Set<String>):String{
 if(logo.isBlank())return ""
 return runCatching{
  val url=java.net.URL(logo)
  if(url.host.lowercase() in private)"oculto" else java.net.URL(url.protocol,url.host,url.port,url.path).toString()
 }.getOrDefault("oculto")
}

internal fun hostOf(address:String)=runCatching{java.net.URL(address).host.lowercase()}.getOrDefault("")

private data class ExportCount(val total:Int,val missing:Int)

private fun Main.writeList(out:Writer,links:Boolean):ExportCount{
 val mode=opt("logos")
 val order=if(mode==0)emptyList() else logoOrder(mode,opt("onlineLogos"))
 val folder=LocalLogos(this)
 var total=0
 var missing=0
 // Every provider host is private, also the ones only seen in channel addresses.
 val hidden=hashSetOf<String>()
 val query="FROM media m JOIN sources s ON s.id=m.src WHERE s.enabled=1 AND m.movie=0 AND m.hidden=0 AND instr(m.title,'$CHANNEL_SEPARATOR')=0"
 db.rows("SELECT addr FROM sources").forEach{hidden.add(hostOf(db.open(it[0])))}
 if(!links)db.readableDatabase.rawQuery("SELECT m.addr $query",emptyArray()).use{c->
  while(c.moveToNext())runCatching{hidden.add(hostOf(db.open(c.getString(0))))}
 }
 fun open(s:String)=if(s.isBlank())"" else runCatching{db.open(s)}.getOrDefault("")
 out.write("#EXTM3U\n")
 db.readableDatabase.rawQuery("SELECT m.title,m.genre,m.epg,m.addr,m.logo,m.guideLogo $query ORDER BY m.src,m.ordinal",emptyArray()).use{c->
  while(c.moveToNext()){
   val row=List(c.columnCount){c.getString(it).orEmpty()}
   val (title,group,epg)=row
   val own=open(row[4])
   val guide=open(row[5])
   var logo=preferredLogoUrls(mode,own,guide).firstOrNull().orEmpty()
   var from="ninguno"
   for(source in order){
    when(source){
     LogoSource.COLLECTION->logos.collection(title,group,epg)?.let{from="coleccion Mundi: ${it.substringAfter('/')}"}
     LogoSource.FOLDER->if(runCatching{folder.find(epg,title)}.getOrNull()!=null)from="carpeta"
     LogoSource.PROVIDER->if(own.isNotBlank() || guide.isNotBlank())from=if(logo==own)"lista" else "guia XMLTV"
    }
    if(from!="ninguno")break
   }
   if(from=="ninguno")missing++
   total++
   if(!links)logo=shareableLogo(logo,hidden)
   out.write(m3uEntry(title,group,epg,logo,if(links)open(row[3]) else null,if(links)"" else from))
  }
 }
 return ExportCount(total,missing)
}

private fun exportName(links:Boolean)="Mundi-"+(if(links)"con-enlaces" else "sin-enlaces")+"-"+System.currentTimeMillis()/1000+".m3u"

internal fun Main.exportList(back:()->Unit){
 val names=listOf(
  tr("Sin enlaces (para revisar logotipos)|Without links (to check logos)|Sans liens (vérifier les logos)|بدون روابط (لفحص الشعارات)"),
  tr("Con enlaces de lectura (privado)|With playback links (private)|Avec liens de lecture (privé)|مع روابط التشغيل (خاص)"))
 menu(actions.getValue("exportList"),names,0,back){i->
  val links=i==1
  // Android 10+ writes straight to Downloads: many TVs have no file picker.
  if(Build.VERSION.SDK_INT>=29)saveList(null,links)
  else runCatching{startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/x-mpegurl")
    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,exportName(links)),if(links)EXPORT_LINKS else EXPORT_PLAIN)}
   .onFailure{message(tr("No hay selector de archivos|File picker unavailable|Sélecteur de fichiers indisponible|منتقي الملفات غير متاح"))}
 }
}

internal fun Main.saveList(chosen:Uri?,links:Boolean){
 val title=actions.getValue("exportList")
 val dialog=AlertDialog.Builder(this).setTitle(title).setMessage(w[40]).setCancelable(false).show()
 scope.launch{
  try{
   val name=exportName(links)
   val count=withContext(Dispatchers.IO){
    var created:Uri?=null
    val target=chosen ?: if(Build.VERSION.SDK_INT>=29){
     val values=ContentValues().apply{
      put(MediaStore.MediaColumns.DISPLAY_NAME,name)
      put(MediaStore.MediaColumns.MIME_TYPE,"audio/x-mpegurl")
      put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS)
     }
     requireNotNull(contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)).also{created=it}
    } else error("no file")
    try{requireNotNull(contentResolver.openOutputStream(target,"w")).bufferedWriter().use{writeList(it,links)}}
    catch(e:Exception){created?.let{contentResolver.delete(it,null,null)};throw e}
   }
   dialog.dismiss()
   val where=if(chosen==null)tr("Descargas|Downloads|Téléchargements|التنزيلات")+"/"+name+"\n" else ""
   AlertDialog.Builder(this@saveList).setTitle(title)
    .setMessage("✓ "+where+tr("Canales|Channels|Chaînes|القنوات")+": "+count.total+"\n"+tr("Sin logotipo|Without logo|Sans logo|بدون شعار")+": "+count.missing)
    .setPositiveButton("OK",null).show()
  }catch(e:CancellationException){throw e}
  catch(e:Exception){message(w[22]+" · "+title+" · "+e.javaClass.simpleName)}
  finally{if(dialog.isShowing)dialog.dismiss()}
 }
}
