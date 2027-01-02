package com.mundi.iptvplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Small covers kept on the device, made from the images put next to the videos. */
internal class FreeboxArt(private val dir:File,private val profile:String){
 fun file(path:String):File{
  val hash=java.security.MessageDigest.getInstance("SHA-1").digest("$profile|$path".toByteArray())
  return File(dir,hash.joinToString(""){"%02x".format(it)}+".jpg")
 }
 // The size of the image a cover came from, so that a replaced image is fetched again.
 private fun stamp(path:String)=File(file(path).path+".size")
 fun current(path:String,size:Long)=file(path).length()>0 && runCatching{stamp(path).readText()}.getOrNull()==size.toString()
 fun note(path:String,size:Long){if(file(path).length()>0)stamp(path).writeText(size.toString())}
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
  val data=bytes.toByteArray()
  val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  BitmapFactory.decodeByteArray(data,0,data.size,bounds)
  val options=BitmapFactory.Options().apply{inSampleSize=(bounds.outWidth/320).coerceAtLeast(1)}
  BitmapFactory.decodeByteArray(data,0,data.size,options)?.let{save(path,it)}
 }
}
