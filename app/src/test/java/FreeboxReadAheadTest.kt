package com.mundi.iptvplayer

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FreeboxReadAheadTest{
 private val data=ByteArray(6 shl 20){(it*31 % 251).toByte()}
 private fun source(at:Long)=ByteArrayInputStream(data,at.toInt(),data.size-at.toInt())

 private fun check(reader:ReadAhead,from:Int,count:Int){
  val buffer=ByteArray(4096)
  var at=from
  while(at<from+count){
   val read=reader.read(at.toLong(),buffer,0,buffer.size)
   assertTrue(read>0)
   for(i in 0 until read)assertEquals(data[at+i],buffer[i])
   at+=read
  }
 }

 @Test fun readsAndJumps(){
  val dir=File.createTempFile("ahead","").apply{delete()}
  val reader=ReadAhead(dir,data.size.toLong(),1L shl 20,::source,piece=256L*1024)
  check(reader,0,300000)
  check(reader,data.size-20000,10000)
  check(reader,1000,4000000)
  assertEquals(-1,reader.read(data.size.toLong(),ByteArray(10),0,10))
  reader.close()
  assertFalse(dir.exists())
 }
 @Test fun primingFetchesTheIndexAtTheEnd(){
  val movie=ByteArray(3 shl 20)
  fun box(at:Int,length:Int,type:String){
   for(i in 0..3)movie[at+i]=(length ushr (24-8*i)).toByte()
   type.toByteArray().copyInto(movie,at+4)
  }
  val index=200000
  box(0,16,"ftyp");box(16,movie.size-16-index,"mdat");box(movie.size-index,index,"moov")
  val opened=java.util.Collections.synchronizedList(ArrayList<Long>())
  val reader=ReadAhead(File.createTempFile("ahead","").apply{delete()},movie.size.toLong(),8L shl 20,
   {at->opened.add(at);ByteArrayInputStream(movie,at.toInt(),movie.size-at.toInt())})
  reader.prime(256L*1024)
  assertTrue(opened.contains((movie.size-index).toLong()))
  val before=opened.size
  val buffer=ByteArray(1000)
  assertTrue(reader.read((movie.size-index).toLong(),buffer,0,1000)>0)
  assertTrue(reader.read(0,buffer,0,1000)>0)
  assertTrue(opened.drop(before).none{it==0L || it==(movie.size-index).toLong()})
  reader.close()
 }
 @Test fun unknownSizeEndsWithTheStream(){
  val reader=ReadAhead(File.createTempFile("ahead","").apply{delete()},Long.MAX_VALUE,1L shl 20,::source)
  check(reader,data.size-9000,9000)
  assertEquals(-1,reader.read(data.size.toLong(),ByteArray(10),0,10))
  reader.close()
 }
}
