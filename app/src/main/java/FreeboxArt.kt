package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Small covers kept on the device: an image from the folder, or else a frame of the video. */
internal class FreeboxArt(private val dir:File,private val profile:String){
 fun file(path:String):File{
  val hash=java.security.MessageDigest.getInstance("SHA-1").digest("$profile|$path".toByteArray())
  return File(dir,hash.joinToString(""){"%02x".format(it)}+".jpg")
 }
 fun load(path:String):Bitmap?=file(path).takeIf{it.length()>0}?.let{BitmapFactory.decodeFile(it.path)}

 private fun save(path:String,picture:Bitmap){
  val width=320
  val small=if(picture.width<=width)picture else Bitmap.createScaledBitmap(picture,width,(picture.height.toLong()*width/picture.width).toInt().coerceAtLeast(1),true)
  dir.mkdirs()
  file(path).outputStream().use{small.compress(Bitmap.CompressFormat.JPEG,80,it)}
 }
 fun copy(from:String,to:String){
  if(file(from).length()>0 && file(to).length()==0L)file(from).copyTo(file(to),true)
 }

 fun fromImage(pool:FtpPool,image:String,path:String){
  val bytes=ByteArrayOutputStream()
  pool.stream(image,0).use{input->
   val chunk=ByteArray(65536)
   while(true){
    val count=input.read(chunk)
    if(count<0)break
    bytes.write(chunk,0,count)
    if(bytes.size()>12 shl 20)throw IOException("image too large")
   }
  }
  fromBytes(path,bytes.toByteArray())
 }

 fun fromBytes(path:String,data:ByteArray){
  val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  BitmapFactory.decodeByteArray(data,0,data.size,bounds)
  val options=BitmapFactory.Options().apply{inSampleSize=(bounds.outWidth/320).coerceAtLeast(1)}
  BitmapFactory.decodeByteArray(data,0,data.size,options)?.let{save(path,it)}
 }

 /** Reads only the parts of the video needed for one frame, and gives up past [limit] bytes. */
 fun fromVideo(pool:FtpPool,video:String,cancelled:()->Boolean,limit:Long=24L shl 20){
  val size=pool.size(video) ?: return
  val source=object:MediaDataSource(){
   private var input:InputStream?=null
   private var at=0L
   private var total=0L
   override fun getSize()=size
   override fun readAt(position:Long,buffer:ByteArray,offset:Int,length:Int):Int{
    if(cancelled() || total>limit)throw IOException("thumbnail stopped")
    if(position>=size)return -1
    var stream=input
    if(stream==null || position<at || position-at>512*1024){
     stream?.close()
     stream=pool.stream(video,position)
     input=stream
     at=position
    }
    while(at<position){
     val skipped=stream.read(ByteArray(minOf(position-at,65536L).toInt()))
     if(skipped<0)return -1
     at+=skipped
     total+=skipped
    }
    val count=stream.read(buffer,offset,length)
    if(count>0){at+=count;total+=count}
    return count
   }
   override fun close(){input?.close();input=null}
  }
  val reader=MediaMetadataRetriever()
  try{
   reader.setDataSource(source)
   val length=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
   val moment=if(length>200000)180000000L else length*300
   reader.getFrameAtTime(moment,MediaMetadataRetriever.OPTION_PREVIOUS_SYNC)?.let{save(video,it)}
  }finally{
   runCatching{reader.release()}
   source.close()
  }
 }
}
