package com.mundi.iptvplayer

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import android.view.KeyEvent
import java.net.ServerSocket
import kotlin.concurrent.thread

class DeviceTest {
 @Test fun importAndNavigate(){
  val instrumentation=InstrumentationRegistry.getInstrumentation()
  val ctx=instrumentation.targetContext
  ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1")).use{server->
   val url="http://127.0.0.1:${server.localPort}/"
   val data=listOf("#EXTM3U\n#EXTINF:-1 tvg-id=\"demo\",Demo\n${url}demo.ts\n",
    """<tv><programme channel="demo" start="20260101000000 +0000" stop="20260101010000 +0000"><title>Demo</title></programme></tv>""")
   thread(isDaemon=true){
    for(body in data)server.accept().use{socket->
     val input=socket.getInputStream().bufferedReader()
     while(!input.readLine().isNullOrEmpty())Unit
     socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
    }
   }
   Library(ctx).use { db->
    db.load("Demo",url,"","")
    val row=db.rows("SELECT src,addr FROM media WHERE title='Demo' ORDER BY id DESC LIMIT 1").single()
    assertNotEquals(url+"demo.ts",row[1])
    assertEquals(url+"demo.ts",db.open(row[1]))
    db.guide(row[0],url)
    assertEquals("Demo",db.rows("SELECT title FROM guide WHERE src=?",row[0]).single()[0])
    try{
     ActivityScenario.launch(Main::class.java).use { scenario->
      instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT)
      scenario.onActivity{assertTrue(it.panel.isShown);assertNotNull(it.currentFocus)}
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
