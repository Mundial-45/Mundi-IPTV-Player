package com.mundi.iptvplayer

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream

private const val GUIDE_CACHE_MS=14*86400000L

/**
 * Downloads a guide into [dir]. When the server sent ETag or Last-Modified before,
 * it is asked only for changes and a 304 answer reuses the stored copy.
 */
internal fun cachedGuide(
 dir:File,url:String,
 fetch:(Map<String,String>,(String?,String?)->Unit)->InputStream
):File{
 dir.mkdirs()
 val now=System.currentTimeMillis()
 dir.listFiles()?.forEach{if(now-it.lastModified()>GUIDE_CACHE_MS)it.delete()}
 val name=MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString(""){"%02x".format(it)}
 val data=File(dir,"$name.gz")
 val meta=File(dir,"$name.meta")
 val known=if(data.isFile && meta.isFile)meta.readLines() else emptyList()
 val conditions=buildMap{
  known.getOrNull(0)?.takeIf{it.isNotBlank()}?.let{put("If-None-Match",it)}
  known.getOrNull(1)?.takeIf{it.isNotBlank()}?.let{put("If-Modified-Since",it)}
 }
 var etag:String?=null
 var modified:String?=null
 val input=try{fetch(conditions){tag,date->etag=tag;modified=date}}catch(e:SourceError){
  if(e.status!=304 || conditions.isEmpty())throw e
  data.setLastModified(now)
  meta.setLastModified(now)
  return data
 }
 val part=File.createTempFile("guide",".part",dir)
 try{
  input.use{source->
   object:GZIPOutputStream(part.outputStream()){init{def.setLevel(Deflater.BEST_SPEED)}}.use{source.copyTo(it,65536)}
  }
  meta.delete()
  if(!part.renameTo(data))throw java.io.IOException("cache")
  if(!etag.isNullOrBlank() || !modified.isNullOrBlank())meta.writeText(etag.orEmpty()+"\n"+modified.orEmpty())
 }finally{part.delete()}
 return data
}

internal fun dropCachedGuide(file:File){
 File(file.parentFile,file.name.removeSuffix(".gz")+".meta").delete()
 file.delete()
}
