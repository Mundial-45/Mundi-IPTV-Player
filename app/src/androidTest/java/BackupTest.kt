package com.mundi.iptvplayer

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BackupTest {
 @Test fun roundTrip(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val id="id-"+java.util.UUID.randomUUID()
  val users=ctx.getSharedPreferences("users",0)
  val active=users.getString("active","")
  val p=ctx.getSharedPreferences("ui"+id,0)
  val file=File.createTempFile("test",".mun",ctx.cacheDir)
  val wall=File(ctx.filesDir,"wall-${id.hashCode()}.jpg")
  try{
   users.edit().putString(id,"Test").putString("active",id).commit()
   p.edit().putInt("eq0",4).putStringSet("autoTunes",setOf("one","two")).putBoolean("auto",true).putLong("sync",42).putFloat("test",0.5f).commit()
   wall.writeText("test")
   Library(ctx,id).use{db->
    db.load("Test","https://example.invalid/live.ts","UA","",direct=true)
    db.exec("UPDATE media SET fav=1,seen=120,pos=47,plays=5,logo=?,channelNo=12",db.seal("https://example.invalid/icon"))
    db.exec("INSERT INTO guide VALUES(1,'id',1,2,'Title',?)","A".repeat(70000))
    db.exec("INSERT INTO locks VALUES('group','Test')")
    db.exec("UPDATE sources SET attributes=?,epgMask=17",db.seal("X-Test: demo"))
   }
   ctx.writeMundi(file)
   assertTrue(file.length()>0)
   p.edit().clear().commit()
   wall.delete()
   users.edit().remove(id).remove("active").commit()
   ctx.deleteDatabase("mundi"+id)
   ctx.readMundi(file)
   assertEquals("Test",users.getString(id,""))
   assertEquals(id,users.getString("active",""))
   assertEquals("test",wall.readText())
   assertEquals(4,p.getInt("eq0",0))
   assertEquals(setOf("one","two"),p.getStringSet("autoTunes",null))
   assertTrue(p.getBoolean("auto",false))
   assertEquals(42L,p.getLong("sync",0))
   Library(ctx,id).use{db->
    assertEquals("UA",db.open(db.rows("SELECT agent FROM sources").single()[0]))
    assertEquals("Test",db.rows("SELECT value FROM locks").single()[0])
    assertEquals("70000",db.rows("SELECT length(details) FROM guide").single()[0])
    val row=db.rows("SELECT fav,seen,pos,plays,channelNo,logo FROM media").single()
    assertEquals(listOf("1","120","47","5","12"),row.take(5))
    assertEquals("https://example.invalid/icon",db.open(row.last()))
    db.exec("UPDATE media SET fav=0")
   }
   file.writeBytes(file.readBytes().dropLast(6).toByteArray())
   assertTrue(runCatching{ctx.readMundi(file)}.isFailure)
   Library(ctx,id).use{db->assertEquals("0",db.rows("SELECT fav FROM media").single()[0])}
  }finally{
   users.edit().remove(id).putString("active",active).commit()
   ctx.deleteDatabase("mundi"+id);ctx.deleteSharedPreferences("ui"+id)
   wall.delete();file.delete()
  }
 }
}
