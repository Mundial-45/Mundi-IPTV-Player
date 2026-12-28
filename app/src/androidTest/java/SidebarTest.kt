package com.mundi.iptvplayer

import android.view.View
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
    .putInt("opt.moduleSources",0).putInt("opt.moduleRecent",0)
    .putInt("opt.moduleResume",0).commit()
   Library(ctx,id).use{db->
    db.load("Test","https://example.invalid/test.ts","","",direct=true)
    db.exec("UPDATE media SET genre='Test',movie=0")
   }
   ActivityScenario.launch(Main::class.java).use{scenario->
    fun checkTabs(){
     var job:Job?=null
     fun verify(m:Main){
      for(i in 0..9)assertEquals("Tab $i",if(i in listOf(0,1,5,7))View.VISIBLE else View.GONE,m.tabs.getChildAt(i).visibility)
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
