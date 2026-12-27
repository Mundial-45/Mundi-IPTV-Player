package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.widget.TextView
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Preferred remote logo addresses for a logos mode. Mode 1 keeps IPTV first, mode 2 keeps XMLTV first. */
internal fun preferredLogoUrls(mode:Int,logo:String,guideLogo:String):List<String>{
 val ordered=when(mode){
  1->listOf(logo,guideLogo)
  2->listOf(guideLogo,logo)
  else->listOf(logo,guideLogo)
 }
 return ordered.filter{it.isNotBlank()}.distinct()
}

/** Empty or missing guideLogo can take the winning feed icon; a filled value stays until the next reload clears it. */
internal fun shouldStoreGuideLogo(current:String?,incoming:String)=incoming.isNotBlank() && current.isNullOrBlank()

internal fun channelLabel(title:String,provider:String,style:Int)=when{
 provider.isBlank()->title
 style==1->"$provider · $title"
 style==2->"$title · $provider"
 else->title
}

/** Fit src into box with pad, preserving aspect ratio. Returns left, top, right, bottom. */
internal fun fitLogoRect(srcW:Int,srcH:Int,boxW:Int,boxH:Int,pad:Int):IntArray{
 val availW=(boxW-pad*2).coerceAtLeast(1)
 val availH=(boxH-pad*2).coerceAtLeast(1)
 val scale=minOf(availW.toFloat()/srcW.coerceAtLeast(1),availH.toFloat()/srcH.coerceAtLeast(1))
 val dstW=(srcW*scale).roundToInt().coerceAtLeast(1)
 val dstH=(srcH*scale).roundToInt().coerceAtLeast(1)
 val left=(boxW-dstW)/2
 val top=(boxH-dstH)/2
 return intArrayOf(left,top,left+dstW,top+dstH)
}

internal class ChannelLogos(private val host:Main){
 @Volatile private var folder=LocalLogos(host)
 private var guideStamp=0L
 private val disk=persistentLogoDir(host.filesDir)
 init{migrateLogoCache(legacyLogoDir(host.cacheDir),disk)}
 fun resetFolder(){folder=LocalLogos(host);cache.evictAll();shown.clear();failed.clear()}
 fun noteGuideStamp(stamp:Long){
  if(stamp==guideStamp)return
  guideStamp=stamp
  shown.clear()
  failed.clear()
 }
 private val jobs=java.util.WeakHashMap<TextView,Job>()
 private val slots=Semaphore(8)
 // One download per address. Redrawing a row stops its wait, not the download.
 private val inflight=java.util.concurrent.ConcurrentHashMap<String,Deferred<Bitmap?>>()
 private suspend fun fetch(url:String):Bitmap?{
  cache.get(url)?.let{return it}
  // Already on the TV: read it now instead of queueing behind network downloads.
  runCatching{fileFor(url).takeIf{it.isFile}?.let{readCached(it)}}.getOrNull()?.let{cache.put(url,it);return it}
  val task=inflight.computeIfAbsent(url){
   host.scope.async(Dispatchers.IO,start=CoroutineStart.LAZY){
    try{slots.withPermit{load(url)}}finally{inflight.remove(url)}
   }
  }
  return task.await()
 }
 // Written to a temporary file first, so a half-written image is never read.
 private fun store(file:java.io.File,bytes:ByteArray){
  disk.mkdirs()
  val part=java.io.File.createTempFile("logo",".part",disk)
  part.writeBytes(bytes)
  if(!part.renameTo(file))part.delete()
 }
 private val cache=object:LruCache<String,Bitmap>(8*1024*1024){
  override fun sizeOf(key:String,value:Bitmap)=value.byteCount
 }
 // Last image key per row, so a redraw can show the logo again without waiting.
 private val shown=java.util.concurrent.ConcurrentHashMap<String,String>()
 // Addresses that failed recently; they are tried again after two minutes.
 private val failed=java.util.concurrent.ConcurrentHashMap<String,Long>()
 private fun bundled(url:String?):String?{
  val file=url?.substringBefore('?')?.substringAfterLast('/')?:return null
  return file.takeIf{(it=="IberaliaCaza.webp" || it=="IberaliaPesca.webp") &&
   url.startsWith("https://raw.githubusercontent.com/Mundial-45/Mundi-IPTV-Player/main/Logos/TV/")}
 }
 private fun show(view:TextView,image:Bitmap,key:String){
  val framed=LogoPlate(host,image,bundled(shown[key])!=null).apply{setBounds(0,0,intrinsicWidth,intrinsicHeight)}
  view.compoundDrawablePadding=host.dp(8)
  view.setCompoundDrawablesRelative(framed,null,null,null)
 }
 private fun load(url:String):Bitmap?{
  cache.get(url)?.let{return it}
  val now=System.currentTimeMillis()
  if(now-(failed[url]?:0L)<120_000L)return null
  val file=fileFor(url)
  val image=runCatching{if(file.isFile)readCached(file) else null}.getOrNull()
   ?:runCatching{
    val bytes=read(url)
    val bitmap=decode(bytes)?.let(::thumbnail)
    if(bitmap!=null)runCatching{store(file,encode(bitmap))}
    bitmap
   }.getOrNull()
  if(image==null)failed[url]=now else{cache.put(url,image);failed.remove(url)}
  return image
 }
 private var warming:Job?=null
 /** Downloads missing logos to disk ahead of time, up to 40 MB, so rows do not wait for the network. */
 fun prefetch(){
  val mode=host.opt("logos")
  if(mode==0 || mode==3 || host.opt("onlineLogos")==2 || warming?.isActive==true)return
  warming=host.scope.launch(Dispatchers.IO){
   var used=disk.listFiles()?.sumOf{it.length()}?:0L
   val rows=host.db.rows("SELECT logo,guideLogo FROM media WHERE instr(title,'$CHANNEL_SEPARATOR')=0 AND (logo<>'' OR guideLogo<>'') LIMIT 3000")
   val next=java.util.concurrent.atomic.AtomicInteger()
   val total=java.util.concurrent.atomic.AtomicLong(used)
   coroutineScope{
    repeat(3){launch{
     while(isActive && total.get()<40L*1024*1024){
      val row=rows.getOrNull(next.getAndIncrement())?:break
      for(sealed in preferredLogoUrls(mode,row[0],row[1])){
       runCatching{
        val url=host.db.open(sealed)
        val file=fileFor(url)
        if(!file.isFile){
         val bytes=read(url)
         val thumb=decode(bytes)?.let(::thumbnail)
         if(thumb!=null){
          val packed=encode(thumb)
          store(file,packed)
          total.addAndGet(packed.size.toLong())
         }
        }
       }
      }
     }
    }}
   }
  }
 }
 private fun fileFor(url:String)=java.io.File(disk,java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString(""){"%02x".format(it)})
 private val collection by lazy{
  host.assets.open("spain.tsv").bufferedReader().useLines{SpainLogos(it)}
 }
 private val artwork by lazy{
  host.assets.open("artwork.tsv").bufferedReader().useLines{Artwork(it)}
 }
 private fun online(title:String,genre:String,epg:String):String?{
  val path=artwork.find(title,genre)?:collection.find(title.replace('┃','|').trimStart('|'),genre,epg)?.let{"España/$it"}?:return null
  return "https://raw.githubusercontent.com/Mundial-45/Mundi-IPTV-Player/main/Logos/"+android.net.Uri.encode(path,"/")+"?v=58"
 }
 fun sourceChanged(){
  warming?.cancel()
  warming=null
  jobs.values.forEach{it.cancel()}
  shown.clear()
  prefetch()
 }
 fun bind(view:TextView,id:String?){
  jobs.remove(view)?.cancel()
  val mode=host.opt("logos")
  val policy=host.opt("onlineLogos")
  val key="$mode:$policy:$id"
  val known=if(mode==0 || id==null)null else shown[key]?.let{cache.get(it)}
  if(known!=null)show(view,known,key) else view.setCompoundDrawablesRelative(null,null,null,null)
  if(mode==0 || id==null)return
  jobs[view]=host.scope.launch{
   val image=withContext(Dispatchers.IO){
    val row=host.db.rows("SELECT logo,guideLogo,epg,title,src,genre FROM media WHERE id=?",id).firstOrNull()
     ?:return@withContext null
    suspend fun remote(url:String):Bitmap?{
     ensureActive()
     return try{fetch(url)?.also{shown[key]=url}}
     catch(e:CancellationException){throw e}catch(_:Exception){null}
    }
    for(source in logoOrder(mode,policy)){
     ensureActive()
     when(source){
      LogoSource.COLLECTION->online(row[3],row[5],row[2])?.let{url->
       remote(url)?.let{return@withContext it}
      }
      LogoSource.FOLDER->{
       val local=runCatching{
        folder.find(row[2],row[3])?.let{uri->
         val path=uri.toString()
         val image=cache.get(path)?:host.contentResolver.openInputStream(uri)?.use{
          decode(LimitedPlaylist(it,512*1024L).readBytes())?.let(::thumbnail)
         }?.also{cache.put(path,it)}
         image?.also{shown[key]=path}
        }
       }.getOrNull()
       if(local!=null)return@withContext local
      }
      LogoSource.PROVIDER->{
       val urls=sequence{
        yieldAll(preferredLogoUrls(mode,row[0],row[1]))
        // Borrow a sibling logo only after both direct addresses fail.
        for(other in host.db.rows("SELECT logo FROM media WHERE src=? AND title=? COLLATE NOCASE AND id<>? AND logo<>'' LIMIT 8",row[4],row[3],id))yield(other[0])
       }
       for(sealed in urls.distinct()){
        val url=runCatching{host.db.open(sealed)}.getOrNull()?:continue
        remote(url)?.let{return@withContext it}
       }
      }
     }
    }
    null
   }
   if(image==null){
    shown.remove(key)
    view.setCompoundDrawablesRelative(null,null,null,null)
   }else show(view,image,key)
  }
 }
 private fun read(url:String):ByteArray{
  bundled(url)?.let{return host.assets.open(it).use{input->input.readBytes()}}
  require(logoUrl(url,"")==url)
  return download(url,"","",connect={
   require((it.protocol=="http" || it.protocol=="https") && it.userInfo==null)
   it.openConnection() as java.net.HttpURLConnection
  }).use{LimitedPlaylist(it,512*1024L).readBytes()}
 }
 private fun readCached(file:java.io.File):Bitmap?{
  val bytes=file.readBytes()
  val image=decode(bytes)?:return null
  val thumb=thumbnail(image)
  if(thumb!==image || maxOf(image.width,image.height)>LOGO_THUMB_MAX)runCatching{store(file,encode(thumb))}
  return thumb
 }
 fun warm(ids:List<String>){
  val mode=host.opt("logos")
  if(ids.isEmpty() || mode==0 || mode==3)return
  val first=host.opt("onlineLogos")==2
  host.scope.launch(Dispatchers.IO){
   ids.take(24).forEach{id->
    runCatching{
     val row=host.db.rows("SELECT logo,guideLogo,title,genre,epg FROM media WHERE id=? AND instr(title,'$CHANNEL_SEPARATOR')=0",id).firstOrNull()?:return@forEach
     if(first){
      val url=online(row[2],row[3],row[4])
      if(url!=null && fetch(url)!=null)return@forEach
     }
     for(sealed in preferredLogoUrls(mode,row[0],row[1])){
      val url=runCatching{host.db.open(sealed)}.getOrNull()?:continue
      if(url.isNotBlank() && fetch(url)!=null)break
     }
    }
   }
  }
 }
 private fun thumbnail(image:Bitmap):Bitmap{
  val size=logoThumbSize(image.width,image.height)
  if(size[0]==image.width && size[1]==image.height)return image
  return Bitmap.createScaledBitmap(image,size[0],size[1],true).also{if(it!==image)image.recycle()}
 }
 private fun encode(image:Bitmap):ByteArray{
  val out=java.io.ByteArrayOutputStream()
  image.compress(Bitmap.CompressFormat.WEBP,85,out)
  return out.toByteArray()
 }
 private fun decode(bytes:ByteArray):Bitmap?{
  val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
  require(options.outWidth in 1..4096 && options.outHeight in 1..4096)
  options.inJustDecodeBounds=false
  options.inSampleSize=1
  while(maxOf(options.outWidth,options.outHeight)>LOGO_THUMB_MAX*3*options.inSampleSize)options.inSampleSize*=2
  val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)?:return null
  if(!bitmap.hasAlpha())return bitmap
  val w=bitmap.width
  val h=bitmap.height
  val pixels=IntArray(w*h)
  bitmap.getPixels(pixels,0,w,0,0,w,h)
  val bounds=visibleBounds(pixels,w,h)?:return null
  return Bitmap.createBitmap(bitmap,bounds[0],bounds[1],bounds[2]-bounds[0],bounds[3]-bounds[1])
 }
}

private class LogoPlate(host:Main,private val image:Bitmap,private val light:Boolean):Drawable(){
 private val plateW=host.dp(56)
 private val plateH=host.dp(30)
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private val dest=Rect()
 override fun getIntrinsicWidth()=plateW
 override fun getIntrinsicHeight()=plateH
 override fun draw(canvas:Canvas){
  val b=bounds
  val fit=fitLogoRect(image.width,image.height,b.width(),b.height(),0)
  dest.set(b.left+fit[0],b.top+fit[1],b.left+fit[2],b.top+fit[3])
  if(light){
   paint.color=0xfff6f9fc.toInt()
   canvas.drawRoundRect(b.left.toFloat(),b.top.toFloat(),b.right.toFloat(),b.bottom.toFloat(),5f,5f,paint)
   dest.inset(2,1)
  }
  canvas.drawBitmap(image,null,dest,paint)
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha}
 override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter}
 @Deprecated("Deprecated in Java")
 override fun getOpacity()=PixelFormat.TRANSLUCENT
}
