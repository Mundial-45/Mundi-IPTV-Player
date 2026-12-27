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
   val a=line("Alpha","Z","alt.m3u8")
   val b=line("Beta","A","b.ts")
   val failOnce=java.util.concurrent.atomic.AtomicBoolean(false)
   val order=java.util.concurrent.atomic.AtomicReference(z+b+a)
   thread(isDaemon=true){
    while(!server.isClosed){
     val socket=try{server.accept()}catch(e:java.io.IOException){return@thread}
     socket.use{
      try{
       val reader=it.getInputStream().bufferedReader()
       val path=reader.readLine()?.substringAfter("GET /")?.substringBefore(' ')?:return@use
       while(!reader.readLine().isNullOrEmpty())Unit
       val bytes=if(path=="moving.m3u8" && failOnce.compareAndSet(true,false))"Invalid playlist".toByteArray() else if(path=="list")order.get().toByteArray() else assets[if(path=="alt.m3u8")"moving.m3u8" else path.substringBefore('?')]?:return@use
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
     db.exec("UPDATE media SET fav=1,seen=123 WHERE id=?",row[0])
     for(bad in listOf("#EXTM3U\n","<html>error</html>",z,z+a+b+"#EXTINF:-1,Missing\n")){
      order.set(bad)
      try{db.load("Grouped",base+"list","","",src);fail("Expected rejected update")}catch(_:SourceError){}
      assertEquals(listOf("Zeta","Alpha"),titles())
      assertEquals(listOf("1","123"),db.rows("SELECT fav,seen FROM media WHERE id=?",row[0]).single())
     }
     order.set(b+a+z)
     db.load("Grouped",base+"list","","",src)
     assertEquals(listOf("Alpha","Zeta"),titles())
     assertEquals(listOf("A","Z"),db.shelves(false,"").filter{it.source==src}.map{it.category})
     val now=System.currentTimeMillis()
     db.exec("UPDATE media SET epg='demo',fav=1,seen=? WHERE id=?",now,row[0])
     for(i in 0..5)db.exec("INSERT INTO guide VALUES(?,?,?,?,?,?)",src,"demo",now-900000+1800000*i,now+900000+1800000*i,"Demo ${i+1}","Mundi · HLS / AAC")
     val lineup=db.liveSchedule(src,"demo",now)
     assertEquals("Demo 1",lineup.now?.get(2))
     assertEquals("Mundi · HLS / AAC",lineup.now?.get(3))
     assertEquals(listOf("Demo 2","Demo 3","Demo 4","Demo 5"),lineup.next.map{it[2]})
     assertEquals("Demo 2",db.liveSchedule(src,"demo",now+900000).now?.get(2))
     assertNull(db.liveSchedule("-1","demo",now).now)
     ActivityScenario.launch(Main::class.java).use{scenario->
      val screens=InstrumentationRegistry.getArguments().getString("screens")=="yes"
      fun snap(name:String){
       Thread.sleep(470)
       val automation=inst.uiAutomation
       val img=android.os.ParcelFileDescriptor.AutoCloseInputStream(
        automation.executeShellCommand("screencap -p")
       ).use{
        val bytes=it.readBytes()
        if(bytes.isEmpty())return@use null
        android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)
       } ?: error("No display capture")
       val size=InstrumentationRegistry.getArguments().getString("size")
       check("${minOf(img.width,img.height)}x${maxOf(img.width,img.height)}"==size){"${img.width}x${img.height} expected $size"}
       val dir=java.io.File(ctx.filesDir,"screens").apply{mkdirs()}
       java.io.File(dir,"$name.jpg").outputStream().use{img.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it)}
       img.recycle()
      }
      fun key(code:Int){inst.sendKeyDownUpSync(code);inst.waitForIdleSync()}
      fun dismissForm(){
       key(4)
       Thread.sleep(400)
       var focused=false
       scenario.onActivity{focused=it.hasWindowFocus()}
       if(!focused)key(4)
       Thread.sleep(300)
      }
      fun waitForPane(label:String,ready:(Main)->Boolean){
       repeat(100){
        var ok=false
        scenario.onActivity{ok=ready(it)}
        if(ok)return
        Thread.sleep(60)
       }
       fail(label)
      }
      if(!screens){
       scenario.onActivity{it.select(0)}
       waitForPane("categories"){it.rail.isShown && it.rail.count>=2}
       scenario.onActivity{a->
        val i=(0 until a.rail.count).first{(a.rail.getItemAtPosition(it) as Shelf).category=="Z"}
        a.rail.performItemClick(null,i,i.toLong())
       }
       waitForPane("two fixed rows"){it.list.isShown && it.list.childCount>=2}
       scenario.onActivity{a->
        assertEquals(a.list.getChildAt(0).height,a.list.getChildAt(1).height)
        val label=a.list.getChildAt(1).findViewWithTag<android.widget.TextView>("channel-program")
        assertEquals(1,label.maxLines)
        assertEquals(android.text.TextUtils.TruncateAt.END,label.ellipsize)
       }
       key(4)
       waitForPane("Back restores Z"){it.rail.isShown && it.rail.hasFocus() && (it.rail.selectedItem as? Shelf)?.category=="Z"}
      }
      if(screens){
       snap("catalog")
       key(21)
       key(20)
       key(23)
       snap("group")
       key(22)
       scenario.onActivity{it.list.setSelection(1)}
       snap("catalogguide")
       scenario.onActivity{
        assertTrue(it.list.hasFocus())
        if(it.panel.width>=it.dp(600)){
         assertEquals("Demo 1",it.panel.findViewWithTag<android.widget.TextView>("epg-now").text.toString())
         assertTrue(it.panel.findViewWithTag<android.view.View>("epg-next-3").isShown)
        }
       }
       key(21)
       scenario.onActivity{assertTrue(it.rail.hasFocus());assertEquals(1,it.rail.selectedItemPosition)}
       key(22)
       scenario.onActivity{assertTrue(it.list.hasFocus())}
       scenario.onActivity{it.select(2)}
       snap("favorites")
       scenario.onActivity{it.context(it.items.first())}
       snap("context")
       key(20)
       key(23)
       snap("guide")
       key(23)
       snap("program")
       key(4)
       lateinit var grid:android.app.AlertDialog
       scenario.onActivity{grid=it.timetable()}
       var hasChannel=false
       val deadline=android.os.SystemClock.elapsedRealtime()+5000
       while(!hasChannel && android.os.SystemClock.elapsedRealtime()<deadline){
        Thread.sleep(100)
        scenario.onActivity{
         val views=ArrayList<android.view.View>()
         grid.window!!.decorView.findViewsWithText(views,"Zeta",android.view.View.FIND_VIEWS_WITH_TEXT)
         hasChannel=views.isNotEmpty()
        }
       }
       assertTrue("EPG channel missing",hasChannel)
       snap("grid")
       key(4)
       scenario.onActivity{it.select(3)}
       snap("history")
       scenario.onActivity{it.navigate(4)}
       snap("search")
       dismissForm()
       scenario.onActivity{it.profiles()}
       snap("profiles")
       key(4)
       scenario.onActivity{it.sources()}
       snap("sources")
       key(4)
       scenario.onActivity{it.sourceActions(src)}
       snap("sourceactions")
       key(20)
       key(23)
       snap("sourceproperties")
       key(23)
       snap("sourcereader")
       key(4)
       Thread.sleep(400)
       repeat(14){key(20)}
       snap("sourceguide")
       key(4)
       Thread.sleep(400)
       key(4)
       Thread.sleep(400)
       key(4)

       scenario.onActivity{it.navigate(50)}
       snap("interval")
       key(4)
       scenario.onActivity{it.navigate(44)}
       snap("size")
       key(4)
       scenario.onActivity{it.select(0)}
       Thread.sleep(400)
       scenario.onActivity{it.settings()}
       snap("settings")
       key(20)
       key(23)
       snap("picture")
       key(23)
       snap("choice")
       key(4)
       key(4)
       snap("back")
       key(4)
       for(page in pages.keys.filter{it!="root"}){
        scenario.onActivity{it.showPage(page)}
        snap(page.lowercase()+"page")
        if(page=="remote"){
         key(23)
         snap("keychoices")
         key(4)
         repeat(29){key(20)}
         snap("longpress")
        }
        key(4)
       }
       scenario.onActivity{it.showPage("player")}
       Thread.sleep(400)
       key(23)
       snap("engines")
       key(4)
       key(4)
       scenario.onActivity{it.providerForm(4)}
       snap("xtream")
       dismissForm()
       scenario.onActivity{it.add()}
       snap("add")
       key(23)
       snap("url")
       dismissForm()
      }
      if(!screens){
       db.exec("UPDATE media SET replay=? WHERE id=?",db.seal(base+"moving.m3u8?start={utc}&duration={duration}"),row[0])
       val channel=db.rows("SELECT id,title,genre,fav,src,epg FROM media WHERE id=?",row[0]).single()
       val archived=Programme(channel,listOf((now-20000).toString(),(now-12000).toString(),"Replay",""))
       val info=db.eventInfo(archived,now,1,"")!!
       val link=requireNotNull(info.link)
       assertTrue(link.endsWith("&duration=8"))
       scenario.onActivity{it.play(row[0],link,mark=info.mark)}
       fun checkReplay(minimum:Long){
        val deadline=android.os.SystemClock.elapsedRealtime()+15000
        while(android.os.SystemClock.elapsedRealtime()<deadline){
         var ok=false
         scenario.onActivity{ok=it.inArchive && it.player?.isPlaying==true && (it.player?.currentPosition?:0L)>=minimum}
         if(ok)return
         Thread.sleep(100)
        }
        fail("No archive progress")
       }
       checkReplay(1000)
       scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
       scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
       checkReplay(1000)
       db.exec("UPDATE media SET replay='' WHERE id=?",row[0])
      }
      scenario.onActivity{it.play(row[0],forcedEngine=0)}
      fun banner(a:Main)=(a.alternative?.window?:a.window).decorView.findViewWithTag<android.widget.LinearLayout>("channel-banner")
      var shown=false
      val limit=android.os.SystemClock.elapsedRealtime()+15000
      while(!shown && android.os.SystemClock.elapsedRealtime()<limit){
       Thread.sleep(100)
       scenario.onActivity{a->
        banner(a)?.let{b->
         assertTrue((b.getChildAt(1) as android.widget.TextView).text.endsWith("Demo 1"))
         assertTrue((b.getChildAt(3) as android.widget.TextView).text.endsWith("Demo 2"))
         shown=true
        }
       }
      }
      assertTrue("EPG banner",shown)
      if(screens)snap("channelbanner")
      Thread.sleep(3100)
      scenario.onActivity{assertNull(banner(it))}
      var audio=0
      var frames=0
      var position=0L
      val end=android.os.SystemClock.elapsedRealtime()+25000
      while(android.os.SystemClock.elapsedRealtime()<end && (frames<30 || position<2500 || audio<10)){
       Thread.sleep(250)
       scenario.onActivity{
        val player=it.player
        player?.videoDecoderCounters?.ensureUpdated()
        player?.audioDecoderCounters?.ensureUpdated()
        audio=player?.audioDecoderCounters?.renderedOutputBufferCount?:0
        frames=player?.videoDecoderCounters?.renderedOutputBufferCount?:0
        position=player?.currentPosition?:0L
       }
      }
      assertTrue("frames=$frames audio=$audio position=$position",frames>=30 && audio>=10 && position>=2500)
      scenario.onActivity{a->
       val player=requireNotNull(a.player)
       fun press(code:Int,elapsed:Long){
        val t=android.os.SystemClock.uptimeMillis()
        for(kind in 0..1)assertTrue(a.dispatchKeyEvent(android.view.KeyEvent(t,t+kind*elapsed,kind,code,0)))
       }
       press(186,10)
       assertTrue(player.playWhenReady)
       press(186,10)
       assertTrue(player.playWhenReady)
       a.prefs.edit().putInt("opt.key9",9).putInt("opt.key23",13).apply()
       press(23,2000)
       assertTrue(a.muted)
       assertTrue(player.playWhenReady)
       press(23,10)
       assertTrue(player.playWhenReady)
       press(23,10)
       press(23,2000)
       assertFalse(a.muted)
       a.prefs.edit().remove("opt.key9").remove("opt.key23").apply()
      }
      println("frames=$frames audio=$audio position=$position")
      if(screens){
       snap("video")
       key(19)
       snap("liveoverlay")
       key(4)
       scenario.onActivity{it.video.showController()}
       snap("hud")
       key(165)
       snap("wheel")
       key(4)
       scenario.onActivity{it.diagnostics()}
       snap("diagnostics")
       key(4)
       scenario.onActivity{it.controls()}
       snap("quick")
       key(23)
       snap("audio")
       key(4)
       scenario.onActivity{it.browse()}
       snap("preview")
      }
      scenario.onActivity{it.androidPlayback(row[0])}
      val nativeDeadline=android.os.SystemClock.elapsedRealtime()+20000
      var playing=false
      while(!playing && android.os.SystemClock.elapsedRealtime()<nativeDeadline){
       Thread.sleep(250)
       scenario.onActivity{
        val view=it.alternative?.window?.decorView?.findViewWithTag<android.widget.VideoView>("native-playback")
        playing=view!=null && view.isPlaying && view.currentPosition>=1000
       }
      }
      scenario.onActivity{it.alternative?.dismiss()}
      assertTrue("Android player did not advance",playing)
      if(!BuildConfig.LITE){
      scenario.onActivity{it.play(row[0])}
      val vlcDeadline=android.os.SystemClock.elapsedRealtime()+25000
      var vlcPosition=0L
      var vlcAudio=0
      var vlcVideo=0
      while(android.os.SystemClock.elapsedRealtime()<vlcDeadline){
       Thread.sleep(250)
       scenario.onActivity{
        val p=it.vlcPlayer
        if(p!=null && p.isPlaying){
         vlcPosition=p.time
         vlcAudio=p.audioTracksCount
         vlcVideo=p.videoTracksCount
        }
       }
       if(vlcPosition>=1000 && vlcAudio>0 && vlcVideo>0)break
      }
      if(screens)snap("vlc")
      scenario.onActivity{it.alternative?.dismiss()}
      assertTrue("VLC time=$vlcPosition audio=$vlcAudio video=$vlcVideo",vlcPosition>=1000 && vlcAudio>0 && vlcVideo>0)
      }
      if(!screens){
       val alpha=db.rows("SELECT id FROM media WHERE src=? AND title='Alpha'",src).single()[0]
       val group=db.shelves(false,"").first{it.source==src && it.category=="Z"}
       fun awaitState(label:String,ready:(Main)->Boolean){
        repeat(150){
         var ok=false
         scenario.onActivity{ok=ready(it)}
         if(ok)return
         Thread.sleep(100)
        }
        scenario.onActivity{a->fail("$label current=${a.current} engine=${(a.alternative as? ReaderDialog)?.engine} focus=${a.hasWindowFocus()} menu=${(a.alternative as? ReaderDialog)?.toolbarVisible?.invoke()} items=${a.items.size} exo=${a.player?.playbackState}")}
       }
       scenario.onActivity{a->
        val edit=a.prefs.edit()
        for(i in listOf(9,12,13))edit.putInt("opt.key$i",10)
        edit.putInt("opt.letterA",10).apply()
        a.mode=0
        a.selectedShelf=group
        a.catalogInside=true
        a.refresh()
       }
       awaitState("two channels"){it.items.map{r->r[0]}.toSet()==setOf(alpha,row[0])}
       for(engine in readerIds){
        fun playing(id:String){
         awaitState("engine=$engine id=$id"){a->
          a.current==id && (if(!dialogReader(engine) || engine==NEXTLIB)a.hasWindowFocus() else a.alternative?.window?.decorView?.hasWindowFocus()==true) && when(engine){
           0,FAST,CLASSIC,ADAPTIVE,RESILIENT,NEXTLIB->a.activeReader==engine && a.panel.visibility==android.view.View.GONE && a.player?.isPlaying==true &&
            (engine!=CLASSIC || (a.decoderName.contains("ffmpeg",true) && (a.player?.audioDecoderCounters?.renderedOutputBufferCount?:0)>0))
           1->a.alternative?.window?.decorView?.findViewWithTag<android.widget.VideoView>("native-playback")?.isPlaying==true
           MPV->(a.alternative as? ReaderDialog)?.engine==MPV
           else->a.vlcPlayer?.let{it.isPlaying && it.time>0}==true
          }
         }
        }
        for(code in listOf(23,20,19,29)){
         scenario.onActivity{it.play(row[0],forcedEngine=engine)}
         playing(row[0])
         if(code==23){
          var leaked=false
          lateinit var observer:android.view.ViewTreeObserver.OnPreDrawListener
          scenario.onActivity{a->
           observer=android.view.ViewTreeObserver.OnPreDrawListener{
            if(a.panel.isShown || a.liveWindow?.isShowing==true)leaked=true
            true
           }
           a.panel.viewTreeObserver.addOnPreDrawListener(observer)
          }
          for(button in listOf(22,21,166,167)){
           key(button)
           playing(if(button==22 || button==166)alpha else row[0])
           scenario.onActivity{assertFalse(it.panel.isShown || it.liveWindow?.isShowing==true)}
          }
          scenario.onActivity{it.panel.viewTreeObserver.removeOnPreDrawListener(observer)}
          if(engine==0){
           scenario.onActivity{a->
            val t=android.os.SystemClock.uptimeMillis()
            for(kind in 0..1)a.dispatchKeyEvent(android.view.KeyEvent(t,t+kind*2000,kind,20,0))
           }
           fun recent(a:Main)=a.liveWindow?.window?.decorView?.findViewWithTag<android.view.View>("recent-channels")!=null &&
            a.liveWindow?.window?.decorView?.findViewWithTag<android.widget.ListView>("live-list")?.selectedView!=null
           awaitState("held down history"){recent(it)}
           key(23)
           awaitState("return from history"){it.hasWindowFocus() && it.liveWindow==null}
           key(20)
           awaitState("short down history"){recent(it)}
           key(4)
           awaitState("back cancels history"){it.liveWindow==null && !it.historyDown && it.hasWindowFocus()}
          }
          if(engine==2){
           awaitState("VLC banner"){banner(it)!=null}
           scenario.onActivity{a->
            val d=a.alternative as ReaderDialog
            assertFalse(d.toolbarVisible())
            val t=android.os.SystemClock.uptimeMillis()
            for(kind in 0..1)d.dispatchKeyEvent(android.view.KeyEvent(t,t+kind*2000,kind,23,0))
            assertTrue(d.toolbarVisible())
            assertNull(banner(a))
           }
           key(4)
          }
          assertFalse("Catalog appeared between channels, engine=$engine",leaked)
         }
         fun position(a:Main)=when(engine){
          1->a.alternative?.window?.decorView?.findViewWithTag<android.widget.VideoView>("native-playback")?.currentPosition?.toLong()
          2->a.vlcPlayer?.time
          else->a.player?.currentPosition
         }?:-1L
         var before=0L
         var instance:Any?=null
         scenario.onActivity{before=position(it);instance=it.alternative?:it.player}
         key(code)
         awaitState("Direct engine=$engine code=$code"){a->
          val list=a.liveWindow?.window?.decorView?.findViewWithTag<android.widget.ListView>("live-list")
          val root=a.liveWindow?.window?.decorView
          val title=root?.findViewWithTag<android.widget.TextView>("epg-now")
          val desc=root?.findViewWithTag<android.widget.TextView>("epg-description")
          list?.count==2 && (list.selectedView as? android.widget.LinearLayout)?.let{it.findViewWithTag<android.widget.TextView>("channel-program").text.endsWith("Demo 1") && it.findViewWithTag<android.view.View>("epg-progress").isShown}==true && (a.alternative?:a.player)===instance && position(a)>before+100 &&
           title?.text=="Demo 1" && desc?.text=="Mundi · HLS / AAC" &&
           (0..3).all{root?.findViewWithTag<android.view.View>("epg-next-$it")?.visibility==android.view.View.VISIBLE}
         }
         if(code==23){
          fun channelList(a:Main)=a.liveWindow?.window?.decorView?.findViewWithTag<android.widget.ListView>("live-list")
          var start=-1
          scenario.onActivity{start=channelList(it)!!.selectedItemPosition}
          key(if(start==0)20 else 19)
          awaitState("highlight other channel engine=$engine"){channelList(it)?.selectedItemPosition==1-start}
          key(23)
          awaitState("confirm other channel engine=$engine"){it.liveWindow==null && it.current==alpha}
          playing(alpha)
         }else{
          key(4)
          awaitState("Back opens groups"){a->
           a.liveWindow?.window?.decorView?.findViewWithTag<android.widget.ListView>("live-list")?.selectedItem is String &&
            a.liveWindow?.window?.decorView?.findViewWithTag<android.widget.TextView>("channel-program")?.visibility==android.view.View.GONE
          }
          key(4)
          awaitState("Return to player"){it.liveWindow==null}
          playing(row[0])
         }
        }
       }
       // The generated eight-second HLS ends cleanly but is registered as live.
       // Wait for a new instance and real media progress without another key press.
       for(engine in readerIds.filter{it in 0..2}){
        fun advancing(a:Main)=when(engine){
         0->a.activeReader==0 && a.player?.isPlaying==true && (a.player?.currentPosition?:0)>250
         1->(a.alternative?.window?.decorView?.findViewWithTag<android.widget.VideoView>("native-playback")?.currentPosition?:0)>250
         else->(a.vlcPlayer?.time?:0)>250
        }
        scenario.onActivity{a->
         a.prefs.edit().putInt("opt.retries",1).putInt("opt.retryWait",1).apply()
         a.play(row[0],forcedEngine=engine)
        }
        fun sameEngine(a:Main)=if(engine==0)a.activeReader==0 && a.player!=null else (a.alternative as? ReaderDialog)?.engine==engine
        fun instance(a:Main):Any?=a.alternative?:a.player
        awaitState("initial live engine=$engine"){sameEngine(it) && advancing(it)}
        var original:Any?=null
        scenario.onActivity{original=instance(it)}
        awaitState("automatic EOF recovery engine=$engine"){
         it.current==row[0] && instance(it)!==original && sameEngine(it) && advancing(it)
        }
        scenario.onActivity{original=instance(it)}
        awaitState("persistent error after last retry engine=$engine"){
         val text=it.notice?.text.toString()
         sameEngine(it) && instance(it)===original && it.notice?.isShown==true &&
          "EOF" in text && "↻" in text && !it.panel.isShown && base !in text
        }
        key(23)
        awaitState("choose failed channel"){it.liveWindow?.window?.decorView?.findViewWithTag<android.widget.ListView>("live-list")?.selectedView!=null}
        key(23)
        awaitState("manual retry engine=$engine"){
         it.notice==null && sameEngine(it) && instance(it)!==original && advancing(it)
        }
       }
       scenario.onActivity{it.prefs.edit().remove("opt.retries").remove("opt.retryWait").apply()}
       scenario.onActivity{a->
        a.prefs.edit().putInt("opt.engine",RESILIENT).putInt("reader."+row[0],1).apply()
        failOnce.set(true)
        a.play(row[0])
       }
       awaitState("Live+ survives an invalid playlist without switching"){
        !failOnce.get() && it.activeReader==RESILIENT && it.player?.isPlaying==true && it.alternative==null
       }
       scenario.onActivity{it.prefs.edit().remove("opt.engine").remove("reader."+row[0]).apply()}
       if(!BuildConfig.LITE){
        failOnce.set(true)
        scenario.onActivity{it.release();it.play(row[0],forcedEngine=ADAPTIVE)}
        awaitState("Fast to Classic"){it.activeReader==CLASSIC && it.player?.isPlaying==true}
        failOnce.set(true)
        scenario.onActivity{it.play(row[0],forcedEngine=0)}
        awaitState("Media3 remains selected"){!failOnce.get() && it.activeReader==0 && it.player?.isPlaying==true && it.alternative==null}
        assertFalse(failOnce.get())
       }
       scenario.onActivity{a->
        a.prefs.edit().remove("opt.key9").remove("opt.key12").remove("opt.key13").remove("opt.letterA").apply()
       }
      }
     }
    }finally{
     db.exec("DELETE FROM guide WHERE src=?",src)
     db.exec("DELETE FROM media WHERE src=?",src)
     db.exec("DELETE FROM sources WHERE id=?",src)
    }
   }
  }
 }
}
