package com.mundi.iptvplayer

import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class FreeboxServerTest{
 @Test fun ranges(){
  assertEquals(0L to 99L,byteRange(null,100))
  assertEquals(10L to 99L,byteRange("bytes=10-",100))
  assertEquals(10L to 20L,byteRange("bytes=10-20",100))
  assertEquals(90L to 99L,byteRange("bytes=-10",100))
  assertNull(byteRange("bytes=200-",100))
 }

 @Test fun servesPartOfAFileOnlyWithItsKey(){
  val data=ByteArray(300000){(it%251).toByte()}
  val video=ReadAhead(File.createTempFile("serve","").apply{delete()},data.size.toLong(),1L shl 20,
   {at->ByteArrayInputStream(data,at.toInt(),data.size-at.toInt())})
  val server=FreeboxServer{video}
  val address=server.address("/a/Episodio 1.mp4")
  val request=URL(address).openConnection() as HttpURLConnection
  request.setRequestProperty("Range","bytes=1000-200999")
  assertEquals(206,request.responseCode)
  assertArrayEquals(data.copyOfRange(1000,201000),request.inputStream.readBytes())
  val wrong=URL(address.replaceFirst(Regex("/[0-9a-f]{32}/"),"/nope/")).openConnection() as HttpURLConnection
  assertEquals(404,wrong.responseCode)
  server.close()
  video.close()
 }
}
