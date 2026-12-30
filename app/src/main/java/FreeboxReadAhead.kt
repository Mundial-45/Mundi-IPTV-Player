package com.mundi.iptvplayer

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

// Waiting for a short stretch is quicker than starting a new transfer.
private const val NEAR=4L shl 20

/**
 * Downloads a file ahead of the reader into pieces on disk, so playback rides out a slow or cut link.
 * [open] returns the file from a byte offset. At most about [ahead] bytes are kept in front of the reader.
 */
internal class ReadAhead(private val dir:File,private var size:Long,private val ahead:Long,private val open:(Long)->InputStream,
 private val piece:Long=32L shl 20,private val patience:Long=30000){
 private class Part(val start:Long,val file:File){
  var length=0L
  val end get()=start+length
 }
 private val lock=ReentrantLock()
 private val changed=lock.newCondition()
 private val parts=ArrayList<Part>()
 private var want=0L
 // Next byte the writer will fetch, or -1 while it rests.
 private var head=-1L
 private var turn=0
 private var names=0
 private var error:IOException?=null
 private var closed=false
 // The piece being read stays open: the player asks for many small blocks.
 private var reading:Pair<Part,RandomAccessFile>?=null

 init{
  dir.mkdirs()
  Thread{fill()}.apply{isDaemon=true}.start()
 }

 fun length()=lock.withLock{size}

 fun read(position:Long,buffer:ByteArray,offset:Int,length:Int):Int=lock.withLock{
  var waited=0L
  var reached=head
  while(true){
   if(closed)throw IOException("FTP closed")
   if(position>=size)return@withLock -1
   want=position
   val part=find(position)
   if(part!=null){
    var edge=part.end
    while(true){edge=(find(edge) ?: break).end}
    // Keep fetching from where this unbroken run of bytes stops.
    if(edge<size && head!=edge && error==null)aim(edge)
    changed.signalAll()
    val handle=reading?.takeIf{it.first===part}?.second ?: run{
     reading?.second?.close()
     RandomAccessFile(part.file,"r").also{reading=part to it}
    }
    handle.seek(position-part.start)
    return@withLock handle.read(buffer,offset,minOf(length.toLong(),part.end-position).toInt())
   }
   error?.let{error=null;throw it}
   if(head<0 || position<head || position-head>NEAR)aim(position)
   changed.signalAll()
   try{changed.await(100,TimeUnit.MILLISECONDS)}catch(e:InterruptedException){throw InterruptedIOException()}
   if(head!=reached){reached=head;waited=0}else waited+=100
   if(waited>=patience)throw IOException("FTP transfer stalled")
  }
  @Suppress("UNREACHABLE_CODE") -1
 }

 private fun find(position:Long)=parts.lastOrNull{position>=it.start && position<it.end}
 private fun aim(position:Long){head=position;turn++}

 private fun fill(){
  while(true){
   var mine=0
   var at=0L
   lock.withLock{
    while(!closed && head<0)changed.await(200,TimeUnit.MILLISECONDS)
    mine=turn
    at=head
   }
   if(lock.withLock{closed})return
   try{
    open(at).use{copy(it,at,mine)}
   }catch(e:Exception){
    lock.withLock{if(mine==turn){error=IOException(e.message,e);head=-1;changed.signalAll()}}
   }
  }
 }

 private fun copy(input:InputStream,start:Long,mine:Int){
  var at=start
  var part:Part?=null
  var out:FileOutputStream?=null
  val chunk=ByteArray(65536)
  fun current()=lock.withLock{
   while(!closed && mine==turn && at-want>ahead)changed.await(200,TimeUnit.MILLISECONDS)
   !closed && mine==turn
  }
  try{
   while(current()){
    val count=input.read(chunk)
    val more=lock.withLock{
     if(closed || mine!=turn)false
     else if(count<0){
      if(size==Long.MAX_VALUE)size=at
      else if(at<size)error=IOException("FTP transfer cut")
      head=-1
      changed.signalAll()
      false
     }else{
      var target=part
      if(target==null || target.length>=piece){
       out?.close()
       target=Part(at,File(dir,"${names++}.part"))
       part=target
       parts.add(target)
       out=FileOutputStream(target.file)
       trim(target)
      }
      out!!.write(chunk,0,count)
      target.length+=count
      at+=count
      head=at
      changed.signalAll()
      true
     }
    }
    if(!more)break
   }
  }finally{out?.close()}
 }

 /** Drops what is well behind the reader, then whatever lies farthest, to stay within the space limit. */
 private fun trim(keep:Part){
  parts.filter{it!==keep && it.end<want-piece}.forEach(::drop)
  while(parts.size>1 && parts.sumOf{it.length}>ahead+2*piece){
   drop(parts.filter{it!==keep && !(want>=it.start && want<it.end)}.maxByOrNull{kotlin.math.abs(it.start-want)} ?: break)
  }
 }
 private fun drop(part:Part){
  if(reading?.first===part)forget()
  parts.remove(part)
  part.file.delete()
 }
 private fun forget(){
  runCatching{reading?.second?.close()}
  reading=null
 }

 fun close(){
  lock.withLock{
   closed=true
   turn++
   forget()
   parts.clear()
   changed.signalAll()
  }
  dir.deleteRecursively()
 }
}
