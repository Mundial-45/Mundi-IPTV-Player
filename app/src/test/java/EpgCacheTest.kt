package com.mundi.iptvplayer

import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPInputStream
import org.junit.Assert.*
import org.junit.Test

class EpgCacheTest {
 private fun text(file:File)=GZIPInputStream(file.inputStream()).bufferedReader().use{it.readText()}

 @Test fun unchangedGuideIsNotDownloadedAgain(){
  val dir=Files.createTempDirectory("epg").toFile()
  val first=cachedGuide(dir,"https://example.invalid/g.xml"){sent,headers->
   assertTrue(sent.isEmpty())
   headers("\"v1\"",null)
   "<tv/>".byteInputStream()
  }
  assertEquals("<tv/>",text(first))
  val second=cachedGuide(dir,"https://example.invalid/g.xml"){sent,_->
   assertEquals("\"v1\"",sent["If-None-Match"])
   throw SourceError(Issue.HTTP,304)
  }
  assertEquals("<tv/>",text(second))
  dropCachedGuide(second)
  cachedGuide(dir,"https://example.invalid/g.xml"){sent,_->assertTrue(sent.isEmpty());"<tv/>".byteInputStream()}
  dir.deleteRecursively()
 }

 @Test fun serverErrorsAreNotHidden(){
  val dir=Files.createTempDirectory("epg").toFile()
  val error=assertThrows(SourceError::class.java){
   cachedGuide(dir,"https://example.invalid/g.xml"){_,_->throw SourceError(Issue.HTTP,500)}
  }
  assertEquals(500,error.status)
  dir.deleteRecursively()
 }
}
