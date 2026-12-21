package com.mundi.iptvplayer

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import java.net.ServerSocket
import kotlin.concurrent.thread

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class VideoTest {
 @Test fun groupedHlsVideo(){
  val inst=InstrumentationRegistry.getInstrumentation()
  val ctx=inst.targetContext
  ServerSocket(0,8,java.net.InetAddress.getByName("127.0.0.1")).use{server->
   val base="http://127.0.0.1:${server.localPort}/"
   val assets=(listOf("moving.m3u8")+(0..3).map{"moving$it.ts"}).associateWith{
    inst.context.assets.open(it).use{input->input.readBytes()}
   }
   fun line(name:String,group:String,path:String)="#EXTINF:-1 group-title=\"$group\",$name\n$base$path\n"
   val z=line("Zeta","Z","moving.m3u8")
   val a=line("Alpha","Z","a.ts")
   val b=line("Beta","A","b.ts")
   val order=java.util.concurrent.atomic.AtomicReference(z+b+a)
   thread(isDaemon=true){
    while(!server.isClosed){
     val socket=try{server.accept()}catch(e:java.io.IOException){return@thread}
     socket.use{
      try{
       val reader=it.getInputStream().bufferedReader()
       val path=reader.readLine()?.substringAfter("GET /")?.substringBefore(' ')?:return@use
       while(!reader.readLine().isNullOrEmpty())Unit
       val bytes=if(path=="list")order.get().toByteArray() else assets[path]?:return@use
       val mime=if(path.endsWith("ts"))"video/mp2t" else "application/vnd.apple.mpegurl"
       val out=it.getOutputStream()
       out.write("HTTP/1.1 200 OK\r\nContent-Type: $mime\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
       out.write(bytes)
      }catch(_:java.io.IOException){}
     }
    }
   }
   Library(ctx).use{db->
    db.load("Grouped",base+"list","","")
    val row=db.rows("SELECT id,src FROM media WHERE title='Zeta' ORDER BY id DESC LIMIT 1").single()
    val src=row[1]
    try{
     fun titles()=db.rows("SELECT m.title FROM media m WHERE m.src=? AND genre='Z' ORDER BY "+sortOrder(7),src).map{it[0]}
     assertEquals(listOf("Zeta","Alpha"),titles())
     assertEquals(listOf("Z","A"),db.shelves(false,"").filter{it.source==src}.map{it.category})
     order.set(b+a+z)
     db.load("Grouped",base+"list","","",src)
     assertEquals(listOf("Alpha","Zeta"),titles())
     assertEquals(listOf("A","Z"),db.shelves(false,"").filter{it.source==src}.map{it.category})
     ActivityScenario.launch(Main::class.java).use{scenario->
      scenario.onActivity{it.play(row[0])}
      var frames=0
      var position=0L
      val end=android.os.SystemClock.elapsedRealtime()+25000
      while(android.os.SystemClock.elapsedRealtime()<end && (frames<30 || position<2500)){
       Thread.sleep(250)
       scenario.onActivity{
        val player=it.player
        player?.videoDecoderCounters?.ensureUpdated()
        frames=player?.videoDecoderCounters?.renderedOutputBufferCount?:0
        position=player?.currentPosition?:0L
       }
      }
      assertTrue("frames=$frames position=$position",frames>=30 && position>=2500)
     }
    }finally{
     db.exec("DELETE FROM media WHERE src=?",src)
     db.exec("DELETE FROM sources WHERE id=?",src)
    }
   }
  }
 }
}
