package com.mundi.iptvplayer

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import android.view.KeyEvent
import java.net.ServerSocket
import kotlin.concurrent.thread

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class DeviceTest {
 @Test fun playGeneratedPcm(){
  val inst=InstrumentationRegistry.getInstrumentation()
  val file=java.io.File.createTempFile("tone",".wav",inst.targetContext.cacheDir)
  val buf=java.nio.ByteBuffer.allocate(32044).order(java.nio.ByteOrder.LITTLE_ENDIAN)
  buf.put("RIFF".toByteArray()).putInt(32036).put("WAVEfmt ".toByteArray()).putInt(16)
  buf.putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
  buf.put("data".toByteArray()).putInt(32000)
  repeat(16000){buf.putShort((2000*kotlin.math.sin(it*0.17)).toInt().toShort())}
  file.writeBytes(buf.array())
  val end=java.util.concurrent.CountDownLatch(1)
  lateinit var player:androidx.media3.exoplayer.ExoPlayer
  inst.runOnMainSync{
   val ctx=inst.targetContext
   player=androidx.media3.exoplayer.ExoPlayer.Builder(ctx,NextRender(ctx,Dsp().apply{tone=presets[1]})).build()
   player.addListener(object:androidx.media3.common.Player.Listener{
    override fun onPlaybackStateChanged(state:Int){if(state==androidx.media3.common.Player.STATE_ENDED)end.countDown()}
   })
   player.setMediaItem(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(file)))
   player.prepare()
   player.play()
  }
  try{assertTrue(end.await(20,java.util.concurrent.TimeUnit.SECONDS))}finally{
   inst.runOnMainSync{player.release()}
   file.delete()
  }
 }
 @Test fun transferOptions(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val name=java.util.UUID.randomUUID().toString()
  val prefs=ctx.getSharedPreferences(name,0)
  val pass=java.util.UUID.randomUUID().toString()
  try{
   Library(ctx,name).use{db->
    db.load("Example","https://example.invalid/stream.ts","","",direct=true)
    db.exec("UPDATE media SET channelNo=27,customGenre=1")
    db.exec("UPDATE sources SET reader=2,flatList=1,epgMask=34,epgAuto=0,attributes=?,xml5=?",db.seal("X-Test: demo"),db.seal("https://example.invalid/guide"))

    options.forEach{option->prefs.edit().putInt("opt."+option.key,option.choices.lastIndex).apply()}
    prefs.edit().putInt("opt.grid",2).putInt("opt.sleep",1).apply()
    val mark=Mark("1","demo",10000,"Test")
    db.changeMark(mark,"saved",1)
    db.changeMark(mark,"pos",12345)
    db.exec("INSERT INTO follows VALUES('Test')")
    val out=java.io.ByteArrayOutputStream()
    db.export(out,pass,prefs)
    prefs.edit().clear().apply()
    db.exec("DELETE FROM media")
    db.restore(out.toByteArray().inputStream(),pass,prefs)
    assertEquals(listOf("1","12345"),db.rows("SELECT saved,pos FROM marks").single())
    assertEquals("Test",db.rows("SELECT title FROM follows").single()[0])
    assertEquals(listOf("34","0"),db.rows("SELECT epgMask,epgAuto FROM sources").single())
    val source=db.rows("SELECT id,reader,flatList FROM sources").single()
    assertEquals(listOf("2","1"),source.drop(1))
    assertEquals("X-Test: demo",db.secret(source[0],"attributes"))
    assertEquals("https://example.invalid/guide",db.secret(source[0],"xml5"))
    assertEquals("27",db.rows("SELECT channelNo FROM media").single().single())
    assertEquals(2,prefs.getInt("opt.grid",0))
    assertFalse(prefs.contains("opt.sleep"))
    options.filter{it.key!="sleep" && it.key!="grid"}.forEach{
     assertEquals(it.key,it.choices.lastIndex,prefs.getInt("opt."+it.key,-1))
    }
   }
  }finally{ctx.deleteDatabase("mundi"+name);ctx.deleteSharedPreferences(name)}
 }
 @Test fun importAndNavigate(){
  val instrumentation=InstrumentationRegistry.getInstrumentation()
  val ctx=instrumentation.targetContext
  ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1")).use{server->
   val url="http://127.0.0.1:${server.localPort}/"
   val data=listOf("302","#EXTM3U\n#EXTINF:-1 tvg-id=\"demo\",Demo\ndemo.ts\n",
    """<tv><programme channel="demo" start="20260101000000 +0000" stop="20260101010000 +0000"><title>Demo</title><date>20240101</date><rating><value>12+</value></rating></programme></tv>""")
   thread(isDaemon=true){
    for(body in data+listOf(data.last(),data.last(),data.last().replace("Demo","Extra").replace("demo","extra")))(try{server.accept()}catch(e:java.net.SocketException){if(server.isClosed) return@thread else throw e}).use{socket->
     val input=socket.getInputStream().bufferedReader()
     while(!input.readLine().isNullOrEmpty())Unit
     if(body=="302")socket.getOutputStream().write("HTTP/1.1 302 Found\r\nLocation: /final/list.m3u\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
     else socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
    }
   }
   Library(ctx).use { db->
    assertEquals(1 to 0,db.load("Demo",url+"m3u/fake-id","",""))
    val row=db.rows("SELECT src,addr FROM media WHERE title='Demo' ORDER BY id DESC LIMIT 1").single()
    assertNotEquals(url+"final/demo.ts",row[1])
    assertEquals(url+"final/demo.ts",db.open(row[1]))
    assertEquals(url+"xml/fake-id",db.automaticFeed(row[0]))
    db.reloadGuides(row[0])
    assertTrue(db.hasGuide(row[0]))
    db.exec("UPDATE sources SET epgAuto=0 WHERE id=?",row[0])
    db.reloadGuides(row[0])
    assertFalse(db.hasGuide(row[0]))
    assertTrue(db.rows("SELECT title FROM guide WHERE src=?",row[0]).isEmpty())
    db.guide(row[0],url)
    db.guide(row[0],url+"two",2)
    assertEquals(2,db.rows("SELECT title FROM guide WHERE src=?",row[0]).size)
    assertEquals("2024 · 12+",db.rows("SELECT details FROM guide WHERE epg='demo' AND src=?",row[0]).single()[0])
    val time=db.rows("SELECT min(beginAt) FROM guide WHERE src=?",row[0]).single()[0].toLong()
    db.timeOffset(row[0],30)
    assertEquals(time+1800000,db.rows("SELECT min(beginAt) FROM guide WHERE src=?",row[0]).single()[0].toLong())
    db.timeOffset(row[0],0)
    assertEquals("Demo",db.rows("SELECT title FROM guide WHERE src=? AND epg='demo'",row[0]).single()[0])
    try{
     ActivityScenario.launch(Main::class.java).use { scenario->
      instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT)
      scenario.onActivity{assertTrue(it.panel.isShown);assertNotNull(it.currentFocus)}
      lateinit var dialog:android.app.AlertDialog
      scenario.onActivity{
       val field=android.widget.EditText(it)
       val toggle=it.urlVisibility(field)
       val link="https://example.invalid/list?key=a%2Bb"
       field.setText(link)
       assertNotNull(field.transformationMethod)
       toggle.performClick()
       assertNull(field.transformationMethod)
       assertEquals(link,field.text.toString())
       toggle.performClick()
       assertNotNull(field.transformationMethod)
       assertEquals(link,field.text.toString())
       dialog=it.timetable()
      }
      val deadline=android.os.SystemClock.elapsedRealtime()+5000
      var found=false
      while(!found && android.os.SystemClock.elapsedRealtime()<deadline){
       Thread.sleep(100)
       scenario.onActivity{
        val matches=ArrayList<android.view.View>()
        dialog.window!!.decorView.findViewsWithText(matches,"Demo",android.view.View.FIND_VIEWS_WITH_TEXT)
        found=matches.isNotEmpty()
       }
      }
      scenario.onActivity{dialog.dismiss()}
      assertTrue("No channel in timetable",found)
      scenario.onActivity{it.prefs.edit().putInt("opt.navPosition",2).apply()}
      scenario.recreate()
      scenario.onActivity{
       it.prefs.edit().remove("opt.navPosition").apply()
       assertTrue(it.tabs is android.widget.GridLayout)
      }
     }
    }finally{
     db.exec("DELETE FROM media WHERE src=?",row[0])
     db.exec("DELETE FROM guide WHERE src=?",row[0])
     db.exec("DELETE FROM sources WHERE id=?",row[0])
    }
   }
  }
 }
}

class FilterTest {
 @Test fun categoryAndAdultFilter(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val name=java.util.UUID.randomUUID().toString()
  try{
   Library(ctx,name).use{db->
    for(title in listOf("Example","Adult","Sports"))db.load(title,"https://example.invalid/$title","","",direct=true)
    db.exec("UPDATE media SET genre='Match' WHERE title='Sports'")
    db.exec("INSERT INTO locks VALUES('group','Match')")
    assertEquals("Example",db.rows("SELECT m.title FROM media m WHERE 1 $lockedFilter").single().single())
    db.exec("INSERT INTO locks SELECT 'item',token FROM media WHERE title='Example'")
    assertTrue(db.rows("SELECT m.title FROM media m WHERE 1 $lockedFilter").isEmpty())
   }
  }finally{ctx.deleteDatabase("mundi"+name)}
 }
}

class ProviderFiltersTest {
 @Test fun mergedGuideAndQuality(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val name=java.util.UUID.randomUUID().toString()
  try{
   Library(ctx,name).use{db->
    for(id in 1..2)db.exec("INSERT INTO sources(id,label) VALUES(?,?)",id,"Demo $id")
    fun channel(src:Int,title:String,group:String="Sport"){
     db.exec("INSERT INTO media(src,title,genre,epg,movie,token) VALUES(?,?,?,?,0,?)",src,title,group,title,title)
    }
    channel(1,"Demo SD")
    channel(1,"Demo HD")
    channel(1,"Only SD")
    channel(2,"Only HD")
    channel(2,"Delayed +1")
    channel(2,"Event 1","Events")
    val guard=channelFilters(true,true,true,100)
    assertEquals(2,db.shelves(false,guard).size)
    val combined=db.shelves(false,guard,true).single()
    assertEquals(3,combined.count)
    assertTrue(combined.matches("2","Sport"))
    val found=db.rows("SELECT m.title FROM media m JOIN sources s ON s.id=m.src WHERE ${combined.condition} $guard",*combined.args)
    assertEquals(setOf("Demo HD","Only SD","Only HD"),found.map{it[0]}.toSet())
    db.exec("UPDATE media SET hidden=1 WHERE title='Demo HD'")
    db.exec("INSERT INTO guide VALUES(2,'Event 1',101,201,'Match','')")
    assertEquals(2,db.shelves(false,guard,true).size)
    assertEquals(3,db.shelves(false,guard,true).first{it.name=="Sport"}.count)
    db.exec("UPDATE sources SET enabled=0 WHERE id=2")
    assertEquals(2,db.shelves(false,guard,true).single().count)
   }
  }finally{ctx.deleteDatabase("mundi"+name)}
 }
}

class ReplayDatabaseTest{
 @Test fun actualTemplate(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val name=java.util.UUID.randomUUID().toString()
  try{
   Library(ctx,name).use{db->
    db.load("Demo","https://example.invalid/live","","",direct=true)
    db.exec("UPDATE media SET epg='tv',replay=?",db.seal("https://example.invalid/{utc}/{duration}"))
    val row=db.rows("SELECT id,title,genre,fav,src,epg FROM media").single()
    val p=Programme(row,listOf("100000","160000","Demo","Test"))
    val first=db.eventInfo(p,200000,1,"")!!
    assertEquals("https://example.invalid/100/60",first.link)
    db.changeMark(first.mark,"pos",40000)
    assertEquals(40000L,db.eventInfo(p,200000,1,"")!!.position)
    db.exec("UPDATE sources SET archiveMode=1")
    assertNull(db.eventInfo(p,200000,1,"")!!.link)
    db.exec("UPDATE sources SET enabled=0")
    assertNull(db.eventInfo(p,200000,1,""))
   }
  }finally{ctx.deleteDatabase("mundi"+name)}
 }
}
