package com.mundi.iptvplayer

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import java.net.ServerSocket
import kotlin.concurrent.thread

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class BackVideoTest {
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
   val a=line("Alpha","Z","alt.m3u8")
   val b=line("Beta","A","b.ts")
   val directReads=java.util.concurrent.atomic.AtomicInteger()
   val playlistReads=java.util.concurrent.atomic.AtomicInteger()
   val blockSegment=java.util.concurrent.atomic.AtomicBoolean(false)
   val failOnce=java.util.concurrent.atomic.AtomicBoolean(false)
   val order=java.util.concurrent.atomic.AtomicReference(z+b+a+(1..42).joinToString(""){line("Channel $it","Z","moving.m3u8?item=$it")})
   thread(isDaemon=true){
    while(!server.isClosed){
     val socket=try{server.accept()}catch(e:java.io.IOException){return@thread}
     thread(isDaemon=true){socket.use{
      try{
       val reader=it.getInputStream().bufferedReader()
       val path=reader.readLine()?.substringAfter("GET /")?.substringBefore(' ')?:return@use
       while(!reader.readLine().isNullOrEmpty())Unit
       if(path=="b.ts"){
        // Raw MPEG-TS, no playlist or content length. Keep the failed socket
        // open past the client timeout, serving the same URL on a new socket.
        val first=directReads.incrementAndGet()==1
        val stream=it.getOutputStream()
        stream.write("HTTP/1.1 200 OK\r\nContent-Type: video/mp2t\r\nConnection: close\r\n\r\n".toByteArray())
        for(n in 0..3){
         stream.write(assets.getValue("moving$n.ts"))
         stream.flush()
         if(first && n==1)Thread.sleep(30000)
        }
        Thread.sleep(8000)
        return@use
       }
       if(path.substringBefore('?').endsWith(".m3u8"))playlistReads.incrementAndGet()
       if(path=="moving2.ts" && blockSegment.compareAndSet(true,false))Thread.sleep(25000)
       val bytes=if(path=="moving.m3u8" && failOnce.compareAndSet(true,false))"Invalid playlist".toByteArray() else if(path=="list")order.get().toByteArray() else assets[if(path=="alt.m3u8")"moving.m3u8" else path.substringBefore('?')]?:return@use
       val mime=if(path.endsWith("ts"))"video/mp2t" else "application/vnd.apple.mpegurl"
       val out=it.getOutputStream()
       out.write("HTTP/1.1 200 OK\r\nContent-Type: $mime\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
       out.write(bytes)
      }catch(_:java.io.IOException){} }
     }
    }
   }
   Library(ctx).use{db->
    db.load("Grouped",base+"list","","")
    db.exec("UPDATE media SET movie=0")
    ActivityScenario.launch(Main::class.java).use{scenario->
     fun await(label:String,ready:(Main)->Boolean){
      repeat(240){
       var ok=false
       scenario.onActivity{ok=ready(it)}
       if(ok)return
       Thread.sleep(100)
      }
      fail(label)
     }
     await("groups"){it.rail.count>0}
     scenario.onActivity{it.catalogInside=true;it.refresh()}
     await("channels"){it.items.size>=2}
     for(engine in listOf(2,MPV,1).filter{it in readerIds}+readerIds.filter{!dialogReader(it) && !externalReader(it)}){
      for(touch in listOf(true,false)){
       inst.setInTouchMode(touch)
       scenario.onActivity{m->
        val index=minOf(20,m.items.lastIndex)
        m.list.setSelection(index)
        if(engine==NEXTLIB){
         m.prefs.edit().putInt("opt.stall",0).apply()
         blockSegment.set(true)
        }
        m.play(m.items[index][0],forcedEngine=engine)
       }
       await("playing $engine touch=$touch"){a->when(engine){
        MPV->(a.alternative as? ReaderDialog)?.let{it.spinner?.visibility==android.view.View.GONE && it.playing()}==true
        1->a.alternative?.window?.decorView?.findViewWithTag<android.widget.VideoView>("native-playback")?.isPlaying==true
        2->a.vlcPlayer?.let{it.isPlaying && it.time>0}==true
        else->a.activeReader==engine && a.player?.isPlaying==true
       }}
       Thread.sleep(450)
       if(!touch && engine!=1){
        await("focused $engine"){a->(a.alternative?.window?:a.window).decorView.hasWindowFocus()}
        scenario.onActivity{a->
         val reader=a.alternative as? ReaderDialog
         fun press(code:Int,elapsed:Long=10){
          val t=android.os.SystemClock.uptimeMillis()
          for(kind in 0..1){
           val e=android.view.KeyEvent(t,t+kind*elapsed,kind,code,0)
           if(reader!=null)reader.dispatchKeyEvent(e) else a.dispatchKeyEvent(e)
          }
         }
         val before=a.current
         press(23,2000)
         val strip=requireNotNull(reader?.toolbarStrip?:a.playerStrip)
         assertTrue("open $engine",strip.isShown)
         press(22)
         assertTrue("right $engine",strip.getChildAt(1).hasFocus())
         press(21)
         press(21)
         assertTrue("left $engine",strip.getChildAt(0).hasFocus())
         assertEquals(before,a.current)
         assertEquals("",a.pendingId)
         press(4)
         assertFalse(strip.isShown)
         a.prefs.edit().putInt("opt.zapDelay",5).apply()
         press(22)
         assertTrue("zap restored $engine",a.pendingId.isNotBlank() && a.pendingId!=before)
         a.pendingZap?.cancel()
         a.pendingId=""
         a.prefs.edit().remove("opt.zapDelay").apply()
        }
       }
       if(engine==NEXTLIB){
        var old:Any?=null
        val reads=playlistReads.get()
        var channel=""
        scenario.onActivity{a->
         old=a.player
         channel=a.current
         assertTrue(a.videoResolution().contains("×"))
         if(!touch)a.livePanel()
        }
        if(touch){
         await("automatic BUFFER retry"){it.player!==old}
        }else{
         fun tagged(a:Main,tag:String)=a.liveWindow?.window?.decorView?.findViewWithTag<android.view.View>(tag)
         await("channels focus"){tagged(it,"live-list")?.hasFocus()==true}
         inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_LEFT)
         await("categories"){tagged(it,"live-sidebar")?.isShown==true}
         inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_LEFT)
         await("sidebar"){tagged(it,"live-sidebar")?.hasFocus()==true}
         await("live buffering"){it.player?.playbackState==androidx.media3.common.Player.STATE_BUFFERING}
         await("live timeout"){it.retryChannel!=null}
         Thread.sleep(1500)
         scenario.onActivity{a->
          assertSame(old,a.player)
          assertTrue(tagged(a,"live-sidebar")?.hasFocus()==true)
          assertNull(a.notice)
         }
         inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
         await("return to categories"){tagged(it,"live-list")?.hasFocus()==true}
         inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        }
        await("NextLib reconnected"){a->a.liveWindow==null && a.player!==old && a.activeReader==NEXTLIB &&
         a.current==channel && playlistReads.get()>reads &&
         a.player?.isPlaying==true && (a.player?.currentPosition?:0)>500 &&
         (a.player?.videoDecoderCounters?.renderedOutputBufferCount?:0)>5 &&
         (a.player?.audioDecoderCounters?.renderedOutputBufferCount?:0)>5}
       }
       if(touch)scenario.onActivity{m->m.alternative?.onBackPressed()?:m.onBackPressed()}
       else inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
       await("back $engine touch=$touch"){it.panel.isShown && it.alternative==null && it.hasWindowFocus() && !it.isFinishing}
       Thread.sleep(1000)
       scenario.onActivity{m->
        assertTrue(m.list.isShown)
        assertNull("Still playing after Back $engine",m.player)
        assertNull(m.video.player)
        assertNull(m.vlcPlayer)
        assertFalse(m.reconnect?.isActive==true)
        assertFalse(m.pendingZap?.isActive==true)
       }
      }
     }
     val direct=db.rows("SELECT id FROM media WHERE title='Beta'").single().first()
     scenario.onActivity{m->
      m.prefs.edit().putInt("opt.stall",0).putInt("opt.retries",2).apply()
      m.play(direct,forcedEngine=NEXTLIB)
     }
     fun output(m:Main):Boolean{
      val p=m.player?:return false
      p.videoDecoderCounters?.ensureUpdated()
      p.audioDecoderCounters?.ensureUpdated()
      return m.current==direct && m.activeReader==NEXTLIB && p.isPlaying && p.currentPosition>500 &&
       (p.videoDecoderCounters?.renderedOutputBufferCount?:0)>5 &&
       (p.audioDecoderCounters?.renderedOutputBufferCount?:0)>5
     }
     await("raw TS initial A/V"){output(it)}
     var initial:Any?=null
     val stalled=java.util.concurrent.atomic.AtomicLong()
     scenario.onActivity{
      initial=it.player
      it.player!!.addListener(object:androidx.media3.common.Player.Listener{
       override fun onPlaybackStateChanged(state:Int){
        if(state==androidx.media3.common.Player.STATE_BUFFERING)stalled.compareAndSet(0L,android.os.SystemClock.elapsedRealtime())
       }
      })
     }
     await("raw TS blocked"){stalled.get()>0}
     await("raw TS fresh connection and A/V"){it.player!==initial && directReads.get()>=2 && output(it)}
     val elapsed=android.os.SystemClock.elapsedRealtime()-stalled.get()
     android.util.Log.i("MundiTest","Direct TS resumed with decoded A/V and position >500ms after ${elapsed}ms")
     assertTrue("slow TS recovery: $elapsed ms",elapsed<8000)
     val target=db.rows("SELECT id FROM media WHERE title='Alpha'").single().first()
     for(next in listOf(target,direct)){
      val start=android.os.SystemClock.elapsedRealtime()
      scenario.onActivity{m->
       val cover=m.video.findViewWithTag<android.view.View>("channel-curtain")
       assertFalse(cover.isShown)
       m.play(next,forcedEngine=NEXTLIB)
       assertTrue("Previous frame exposed during lookup",cover.isShown)
      }
      await("first visible frame after channel change"){m->
       m.current==next && m.player?.isPlaying==true &&
        !m.video.findViewWithTag<android.view.View>("channel-curtain").isShown &&
        (m.player?.videoDecoderCounters?.renderedOutputBufferCount?:0)>0
      }
      android.util.Log.i("MundiTest","NextLib visible after ${android.os.SystemClock.elapsedRealtime()-start}ms")
     }
     val ok=android.view.KeyEvent.KEYCODE_DPAD_CENTER
     val back=android.view.KeyEvent.KEYCODE_BACK
     var playing:Any?=null
     var position=0L
     scenario.onActivity{m->
      playing=m.player
      position=m.player!!.currentPosition
     }
     inst.sendKeyDownUpSync(ok)
     await("OK keeps advancing under the list"){m->
      m.liveWindow?.isShowing==true && m.player===playing &&
       m.player?.isPlaying==true && (m.player?.currentPosition?:0L)>position+400
     }
     scenario.onActivity{it.liveWindow?.dismiss()}
     await("return to video"){it.hasWindowFocus() && it.player===playing && it.player?.isPlaying==true}
     inst.sendKeyDownUpSync(back)
     await("Back stops audio and video"){it.panel.isShown && it.player==null && it.video.player==null}
     Thread.sleep(1200)
     scenario.onActivity{assertNull(it.player);assertFalse(it.isFinishing)}
    }
   }
  }
 }
}
