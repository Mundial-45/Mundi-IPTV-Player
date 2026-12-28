package com.mundi.iptvplayer

import android.view.View
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.*

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class SidebarTest {
 @Test fun visibilityBeforeAndAfterCatalogLoad(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val users=ctx.getSharedPreferences("users",0)
  val old=users.getString("active","")
  val id="id-"+java.util.UUID.randomUUID()
  val prefs=ctx.getSharedPreferences("ui"+id,0)
  try{
   users.edit().putString("active",id).putString(id,"Test").commit()
   prefs.edit().putInt("opt.navPosition",1).putInt("opt.plain",0)
    .putInt("opt.moduleLive",1).putInt("opt.moduleFav",0)
    .putInt("opt.moduleGuide",0).putInt("opt.moduleVod",0)
    .putInt("opt.moduleSources",1).putString("shortcut","old/app")
    .putInt("opt.moduleResume",0).commit()
   Library(ctx,id).use{db->
    db.load("Test","https://example.invalid/test.ts","","",direct=true)
    db.exec("UPDATE media SET genre='Test',movie=0")
    for(g in 1..40)for(n in 1..(if(g==20)41 else 1)){
     db.exec("INSERT INTO media(src,title,genre,epg,addr,movie,token) SELECT src,?,?,'',addr,0,? FROM media WHERE id=1","Item $n","Group $g","$g-$n")
    }
   }
   ActivityScenario.launch(Main::class.java).use{scenario->
    fun checkTabs(){
     var job:Job?=null
     fun verify(m:Main){
      assertEquals(8,m.tabs.childCount)
      assertEquals(m.w[3],m.tabs.getChildAt(5).contentDescription.toString())
      for(i in 0..7)assertEquals("Tab $i",if(i in listOf(0,4,5,7))View.VISIBLE else View.GONE,m.tabs.getChildAt(i).visibility)
     }
     scenario.onActivity{verify(it);job=it.fetching}
     runBlocking{withTimeout(10000){job?.join()}}
     scenario.onActivity{verify(it)}
    }
    checkTabs()
    scenario.onActivity{assertEquals(View.GONE,it.list.visibility);it.catalogInside=true;it.refresh()}
    checkTabs()
    scenario.onActivity{assertEquals(View.VISIBLE,it.list.visibility);it.select(0)}
    checkTabs()
    fun settle(){
     InstrumentationRegistry.getInstrumentation().waitForIdleSync()
     android.os.SystemClock.sleep(300)
     InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
    fun centered(view:android.widget.AbsListView){
     assertEquals(20,view.selectedItemPosition)
     val row=requireNotNull(view.selectedView)
     assertTrue("Offset "+(row.top+row.bottom-view.height),kotlin.math.abs(row.top+row.bottom-view.height)<10)
    }
    settle()
    scenario.onActivity{it.rail.setSelection(20)}
    settle()
    scenario.onActivity{it.catalogInside=true;it.refresh()}
    checkTabs()
    settle()
    scenario.onActivity{it.list.requestFocus();it.list.setSelection(20)}
    settle()
    scenario.onActivity{it.onBackPressed()}
    checkTabs()
    settle()
    scenario.onActivity{centered(it.rail);it.catalogInside=true;it.refresh()}
    checkTabs()
    settle()
    scenario.onActivity{centered(it.list)}
    for(system in listOf(true,false)){
     scenario.onActivity{m->
      m.current=m.items[20][0]
      m.full()
      assertFalse(m.panel.isShown)
      if(system)m.onBackPressed() else{
       for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)){
        val repeat=if(action==KeyEvent.ACTION_DOWN && m.panel.isShown)1 else 0
        assertTrue(m.dispatchKeyEvent(KeyEvent(1L,2L,action,KeyEvent.KEYCODE_BACK,repeat)))
       }
      }
      assertFalse(m.isFinishing)
      assertTrue(m.panel.isShown)
     }
     settle()
     scenario.onActivity{centered(it.list);assertTrue(it.catalogInside)}
    }
    for(engine in listOf(2,MPV)){
     scenario.onActivity{m->
      m.switchingReader()
      val dialog=ReaderDialog(m,engine)
      m.alternative=dialog
      var detached=false
      dialog.beforeSwitch={
       assertTrue(dialog.isShowing)
       detached=true
       dialog.dismiss()
       m.alternative=null
       m.browse()
      }
      dialog.show()
      dialog.onBackPressed()
      assertTrue(detached)
      assertTrue(m.panel.isShown)
      assertFalse(m.isFinishing)
     }
     settle()
    }
    scenario.recreate()
    checkTabs()
   }
  }finally{
   users.edit().remove(id).putString("active",old).commit()
   ctx.deleteSharedPreferences("ui"+id)
   ctx.deleteDatabase("mundi"+id)
  }
 }
}
