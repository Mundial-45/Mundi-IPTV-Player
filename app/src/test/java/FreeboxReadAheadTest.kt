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
 @Test fun unknownSizeEndsWithTheStream(){
  val reader=ReadAhead(File.createTempFile("ahead","").apply{delete()},Long.MAX_VALUE,1L shl 20,::source)
  check(reader,data.size-9000,9000)
  assertEquals(-1,reader.read(data.size.toLong(),ByteArray(10),0,10))
  reader.close()
 }
}
