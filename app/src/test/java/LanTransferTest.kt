package com.mundi.iptvplayer

import java.io.File
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class LanTransferTest{
 private fun run(sendCode:String,getCode:String,bytes:ByteArray):Pair<Boolean,ByteArray?>{
  val source=File.createTempFile("send",".bin").apply{writeBytes(bytes)}
  val target=File.createTempFile("recv",".bin")
  ServerSocket(0).use{server->
   var sent=false
   val sender=thread{server.accept().use{sent=sendSealed(it.getInputStream(),it.getOutputStream(),sendCode,source)}}
   val got=Socket("127.0.0.1",server.localPort).use{
    try{receiveSealed(it.getInputStream(),it.getOutputStream(),getCode,target);target.readBytes()}catch(e:WrongCode){null}
   }
   sender.join(20000)
   source.delete();target.delete()
   return sent to got
  }
 }
 @Test fun fileArrivesWhole(){
  val data=ByteArray(700_000){(it%251).toByte()}
  val (sent,got)=run("ABCD2345","ABCD2345",data)
  assertTrue(sent);assertArrayEquals(data,got)
 }
 @Test fun wrongCodeGetsNothing(){
  val (sent,got)=run("ABCD2345","ABCD2346",ByteArray(10))
  assertFalse(sent);assertNull(got)
 }
 @Test fun codesAreReadAsTyped()=assertEquals("ABCD2345",cleanCode(" abcd-2345 "))
 @Test fun freeboxIdentifierIsRead(){
  assertEquals("1a2b",freeboxUid("""{"box_model_name":"x","uid" : "1a2b"}"""))
  assertNull(freeboxUid("<html></html>"))
 }
}
