package com.mundi.iptvplayer
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Test
import org.junit.Assert.*

class PlaylistQrTest{
 private fun read(value:String):String{
  val image=QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,320,320)
  return decodePlaylist(320,320,IntArray(320*320){if(image[it%320,it/320])0xff000000.toInt() else -1})
 }
 @Test fun playlist(){
  val url="https://example.invalid/list?key=abc%201&ext=m3u"
  assertEquals(url,read(url))
 }
 @Test(expected=SourceError::class) fun rejectLocal(){read("file:///example.m3u")}
}
