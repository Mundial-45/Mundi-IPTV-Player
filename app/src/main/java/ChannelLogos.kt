package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import android.widget.TextView
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal fun channelLabel(title:String,provider:String,style:Int)=when{
 provider.isBlank()->title
 style==1->"$provider · $title"
 style==2->"$title · $provider"
 else->title
}

internal class ChannelLogos(private val host:Main){
 @Volatile private var folder=LocalLogos(host)
 fun resetFolder(){folder=LocalLogos(host);cache.evictAll();shown.clear();failed.clear()}
 private val jobs=java.util.WeakHashMap<TextView,Job>()
 private val slots=Semaphore(4)
 private val cache=object:LruCache<String,Bitmap>(8*1024*1024){
  override fun sizeOf(key:String,value:Bitmap)=value.byteCount
 }
 // Last image key per row, so a redraw can show the logo again without waiting.
 private val shown=java.util.concurrent.ConcurrentHashMap<String,String>()
 // Addresses that failed recently; they are tried again after two minutes.
 private val failed=java.util.concurrent.ConcurrentHashMap<String,Long>()
 private val disk=java.io.File(host.cacheDir,"logos")
 private fun show(view:TextView,image:Bitmap){
  val size=host.dp(34)
  val width=(size*image.width/maxOf(image.width,image.height)).coerceAtLeast(1)
  val height=(size*image.height/maxOf(image.width,image.height)).coerceAtLeast(1)
  view.compoundDrawablePadding=host.dp(6)
  view.setCompoundDrawablesRelative(BitmapDrawable(view.resources,image).apply{setBounds(0,0,width,height)},null,null,null)
 }
 private fun load(url:String):Bitmap?{
  cache.get(url)?.let{return it}
  val now=System.currentTimeMillis()
  if(now-(failed[url]?:0L)<120_000L)return null
  val file=fileFor(url)
  val image=runCatching{if(file.isFile)decode(file.readBytes()) else null}.getOrNull()
   ?:runCatching{
    val bytes=read(url)
    val bitmap=decode(bytes)
    if(bitmap!=null)runCatching{disk.mkdirs();file.writeBytes(bytes)}
    bitmap
   }.getOrNull()
  if(image==null)failed[url]=now else{cache.put(url,image);failed.remove(url)}
  return image
 }
 private var warming:Job?=null
 /** Downloads missing logos to disk ahead of time, up to 40 MB, so rows do not wait for the network. */
 fun prefetch(){
  val mode=host.opt("logos")
  if(mode==0 || mode==3 || warming?.isActive==true)return
  warming=host.scope.launch(Dispatchers.IO){
   var used=disk.listFiles()?.sumOf{it.length()}?:0L
   val rows=host.db.rows("SELECT logo,guideLogo FROM media WHERE logo<>'' OR guideLogo<>'' LIMIT 3000")
   val next=java.util.concurrent.atomic.AtomicInteger()
   val total=java.util.concurrent.atomic.AtomicLong(used)
   coroutineScope{
    repeat(3){launch{
     while(isActive && total.get()<40L*1024*1024){
      val row=rows.getOrNull(next.getAndIncrement())?:break
      val sealed=(if(mode==2)row.reversed() else row).firstOrNull{it.isNotBlank()}?:continue
      runCatching{
       val url=host.db.open(sealed)
       val file=fileFor(url)
       if(!file.isFile){
        val bytes=read(url)
        if(decode(bytes)!=null){disk.mkdirs();file.writeBytes(bytes);total.addAndGet(bytes.size.toLong())}
       }
      }
     }
    }}
   }
  }
 }
 private fun fileFor(url:String)=java.io.File(disk,java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString(""){"%02x".format(it)})
 fun bind(view:TextView,id:String?){
  jobs.remove(view)?.cancel()
  val mode=host.opt("logos")
  val known=if(mode==0 || id==null)null else shown["$mode:$id"]?.let{cache.get(it)}
  if(known!=null)show(view,known) else view.setCompoundDrawablesRelative(null,null,null,null)
  if(mode==0 || id==null)return
  jobs[view]=host.scope.launch{
   if(known==null)delay(30)
   val image=withContext(Dispatchers.IO){
    slots.withPermit{
     val row=host.db.rows("SELECT logo,guideLogo,epg,title FROM media WHERE id=?",id).firstOrNull()
     if(mode>=3 && row!=null){
      val local=runCatching{
       folder.find(row[2],row[3])?.let{uri->
        shown["$mode:$id"]=uri.toString()
        cache.get(uri.toString())?:host.contentResolver.openInputStream(uri)?.use{
         decode(LimitedPlaylist(it,512*1024L).readBytes())
        }?.also{cache.put(uri.toString(),it)}
       }
      }.getOrNull()
      if(local!=null || mode==3)return@withPermit local
     }
     row?.take(2)?.let{if(mode==2)it.reversed() else it}?.filter{it.isNotBlank()}?.firstNotNullOfOrNull{sealed->
      ensureActive()
      runCatching{
       val url=host.db.open(sealed)
       load(url)?.also{shown["$mode:$id"]=url}
      }.getOrNull()
     }
    }
   }
   if(image==null){
    shown.remove("$mode:$id")
    view.setCompoundDrawablesRelative(null,null,null,null)
   }else show(view,image)
  }
 }
 private fun read(url:String):ByteArray{
  require(logoUrl(url,"")==url)
  return download(url,"","",connect={
   require((it.protocol=="http" || it.protocol=="https") && it.userInfo==null)
   it.openConnection() as java.net.HttpURLConnection
  }).use{LimitedPlaylist(it,512*1024L).readBytes()}
 }
 private fun decode(bytes:ByteArray):Bitmap?{
  val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
  require(options.outWidth in 1..4096 && options.outHeight in 1..4096)
  options.inJustDecodeBounds=false
  options.inSampleSize=1
  while(maxOf(options.outWidth,options.outHeight)>128*options.inSampleSize)options.inSampleSize*=2
  return BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
 }
}
