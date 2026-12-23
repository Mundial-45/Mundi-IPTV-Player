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
 fun resetFolder(){folder=LocalLogos(host);cache.evictAll()}
 private val jobs=java.util.WeakHashMap<TextView,Job>()
 private val slots=Semaphore(2)
 private val cache=object:LruCache<String,Bitmap>(2*1024*1024){
  override fun sizeOf(key:String,value:Bitmap)=value.byteCount
 }
 fun bind(view:TextView,id:String?){
  jobs.remove(view)?.cancel()
  view.setCompoundDrawablesRelative(null,null,null,null)
  val mode=host.opt("logos")
  if(mode==0 || id==null)return
  jobs[view]=host.scope.launch{
   delay(120)
   val image=withContext(Dispatchers.IO){
    slots.withPermit{
     val row=host.db.rows("SELECT logo,guideLogo,epg,title FROM media WHERE id=?",id).firstOrNull()
     if(mode>=3 && row!=null){
      val local=runCatching{
       folder.find(row[2],row[3])?.let{uri->
        cache.get(uri.toString())?:host.contentResolver.openInputStream(uri)?.use{
         decode(LimitedPlaylist(it,512*1024L).readBytes())
        }?.also{cache.put(uri.toString(),it)}
       }
      }.getOrNull()
      if(local!=null || mode==3)return@withPermit local
     }
     row?.take(2)?.let{if(mode==2)it.reversed() else it}?.filter{it.isNotBlank()}?.firstNotNullOfOrNull{sealed->
      ensureActive()
      cache.get(sealed)?:runCatching{read(host.db.open(sealed))}.getOrNull()?.also{cache.put(sealed,it)}
     }
    }
   }?:return@launch
   val size=host.dp(34)
   val width=(size*image.width/maxOf(image.width,image.height)).coerceAtLeast(1)
   val height=(size*image.height/maxOf(image.width,image.height)).coerceAtLeast(1)
   view.compoundDrawablePadding=host.dp(6)
   view.setCompoundDrawablesRelative(BitmapDrawable(view.resources,image).apply{setBounds(0,0,width,height)},null,null,null)
  }
 }
 private fun read(url:String):Bitmap?{
  require(logoUrl(url,"")==url)
  val bytes=download(url,"","",connect={
   require((it.protocol=="http" || it.protocol=="https") && it.userInfo==null)
   it.openConnection() as java.net.HttpURLConnection
  }).use{LimitedPlaylist(it,512*1024L).readBytes()}
  return decode(bytes)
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
