package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
 private val slots=Semaphore(8)
 // One download per address. Redrawing a row stops its wait, not the download.
 private val inflight=java.util.concurrent.ConcurrentHashMap<String,Deferred<Bitmap?>>()
 private suspend fun fetch(url:String):Bitmap?{
  cache.get(url)?.let{return it}
  // Already on the TV: read it now instead of queueing behind network downloads.
  runCatching{fileFor(url).takeIf{it.isFile}?.let{decode(it.readBytes())}}.getOrNull()?.let{cache.put(url,it);return it}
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
 private val disk=java.io.File(host.cacheDir,"logos")
 // Mid-tone plate so dark and light logos stay readable on navy cards and on the light theme.
 private fun show(view:TextView,image:Bitmap){
  val plateW=host.dp(52)
  val plateH=host.dp(36)
  val pad=host.dp(4)
  val innerW=(plateW-pad*2).coerceAtLeast(1)
  val innerH=(plateH-pad*2).coerceAtLeast(1)
  val scale=minOf(innerW.toFloat()/image.width.coerceAtLeast(1),innerH.toFloat()/image.height.coerceAtLeast(1))
  val logoW=(image.width*scale).toInt().coerceAtLeast(1)
  val logoH=(image.height*scale).toInt().coerceAtLeast(1)
  val left=pad+(innerW-logoW)/2
  val top=pad+(innerH-logoH)/2
  val plate=(host.resources.getDrawable(R.drawable.logo_plate,host.theme).mutate() as GradientDrawable).apply{
   setSize(plateW,plateH)
  }
  val logo=BitmapDrawable(view.resources,image)
  val framed=object:LayerDrawable(arrayOf(plate,logo)){
   override fun getIntrinsicWidth()=plateW
   override fun getIntrinsicHeight()=plateH
  }.apply{
   setLayerInset(1,left,top,plateW-left-logoW,plateH-top-logoH)
   setBounds(0,0,plateW,plateH)
  }
  view.compoundDrawablePadding=host.dp(8)
  view.setCompoundDrawablesRelative(framed,null,null,null)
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
    if(bitmap!=null)runCatching{store(file,bytes)}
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
      val sealed=(when(mode){1->row.take(1);2->row.reversed();else->row}).firstOrNull{it.isNotBlank()}?:continue
      runCatching{
       val url=host.db.open(sealed)
       val file=fileFor(url)
       if(!file.isFile){
        val bytes=read(url)
        if(decode(bytes)!=null){store(file,bytes);total.addAndGet(bytes.size.toLong())}
       }
      }
     }
    }}
   }
  }
 }
 private fun fileFor(url:String)=java.io.File(disk,java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString(""){"%02x".format(it)})
 // Public collection github.com/tv-logo/tv-logos, pinned to one commit so file names stay valid.
 private val collection by lazy{LogoMatch(host.assets.open("tv-logos.txt").bufferedReader().readLines().asSequence())}
 private fun online(title:String,genre:String):String?{
  if(!host.enabled("onlineLogos"))return null
  return collection.find(title,genre)?.let{"https://raw.githubusercontent.com/tv-logo/tv-logos/d32e347bb7c4c640dceec23957802ad9182f58a6/countries/"+it}
 }
 fun bind(view:TextView,id:String?){
  jobs.remove(view)?.cancel()
  val mode=host.opt("logos")
  val known=if(mode==0 || id==null)null else shown["$mode:$id"]?.let{cache.get(it)}
  if(known!=null)show(view,known) else view.setCompoundDrawablesRelative(null,null,null,null)
  if(mode==0 || id==null)return
  jobs[view]=host.scope.launch{
   val image=withContext(Dispatchers.IO){
    run{
     val row=host.db.rows("SELECT logo,guideLogo,epg,title,src,genre FROM media WHERE id=?",id).firstOrNull()
     if(mode>=3 && row!=null){
      val local=runCatching{
       folder.find(row[2],row[3])?.let{uri->
        shown["$mode:$id"]=uri.toString()
        cache.get(uri.toString())?:host.contentResolver.openInputStream(uri)?.use{
         decode(LimitedPlaylist(it,512*1024L).readBytes())
        }?.also{cache.put(uri.toString(),it)}
       }
      }.getOrNull()
      if(local!=null || mode==3)return@withContext local
     }
     val urls=row?.let{
      val own=it.take(2).let{two->when(mode){1->two.take(1);2->two.reversed();else->two}}
      // Same name in the same list (another folder or address): borrow its logo.
      own.asSequence()+sequence{yieldAll(host.db.rows("SELECT logo FROM media WHERE src=? AND title=? COLLATE NOCASE AND id<>? AND logo<>'' LIMIT 8",it[4],it[3],id).map{other->other[0]})}
     }?.filter{it.isNotBlank()}?.map{runCatching{host.db.open(it)}.getOrNull()}
      // Last resort: search the online collection by channel name and country.
      ?.plus(sequence{online(row!![3],row!![5])?.let{yield(it)}})?.filterNotNull()?.toList().orEmpty()
     var found:Bitmap?=null
     for(url in urls){
      ensureActive()
      found=try{
       fetch(url)?.also{shown["$mode:$id"]=url}
      }catch(e:CancellationException){throw e}catch(_:Exception){null}
      if(found!=null)break
     }
     found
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
