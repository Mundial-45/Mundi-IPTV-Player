package com.mundi.iptvplayer

import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class RedirectChecks {
 private class Reply(url:URL,val code:Int,val location:String?):HttpURLConnection(url){
  var closed=false
  override fun connect()=Unit
  override fun disconnect(){closed=true}
  override fun usingProxy()=false
  override fun getResponseCode()=code
  override fun getHeaderField(name:String)=if(name=="Location")location else null
  override fun getInputStream()="OK".byteInputStream()
 }
 @Test fun partialResponse(){
  val error=assertThrows(SourceError::class.java){download("https://example.invalid/list","",""){Reply(it,206,null)}}
  assertEquals(Issue.PARTIAL,error.issue)
 }
 @Test fun upgradeAndRelativePath(){
  val trace=mutableListOf<Reply>()
  var final=""
  val body=download("http://example.invalid/m3u/demo","custom","private",{final=it}){url->
   when(trace.size){
    0->Reply(url,302,"https://example.invalid/m3u/demo")
    1->Reply(url,307,"../final/list?x=1")
    2->Reply(url,308,"?x=2")
    else->Reply(url,200,null)
   }.also{trace.add(it)}
  }
  assertEquals("OK",body.bufferedReader().use{it.readText()})
  assertEquals("https://example.invalid/final/list?x=2",final)
  assertTrue(trace.all{it.closed && !it.instanceFollowRedirects})
  assertEquals("private",trace.last().getRequestProperty("Referer"))
 }
 @Test fun differentHostDropsHeaders(){
  val trace=mutableListOf<Reply>()
  download("https://a.invalid/demo","custom","private",attributes=mapOf("X-Test" to "value")){url->
   (if(trace.isEmpty())Reply(url,301,"//b.invalid/demo") else Reply(url,200,null)).also{trace.add(it)}
  }.close()
  assertEquals("value",trace.first().getRequestProperty("X-Test"))
  assertNull(trace.last().getRequestProperty("X-Test"))
  assertNull(trace.last().getRequestProperty("Referer"))
  assertNotEquals("custom",trace.last().getRequestProperty("User-Agent"))
 }
 @Test fun rejectedTargets(){
  for((location,reason) in listOf(null to Issue.REDIRECT,"file:///demo" to Issue.REDIRECT,"/a" to Issue.LOOP,"http://example.invalid/b" to Issue.DOWNGRADE)){
   val failure=assertThrows(SourceError::class.java){
    download("https://example.invalid/a","",""){Reply(it,302,location)}
   }
   assertEquals(reason,failure.issue)
  }
 }
 @Test fun limit(){
  var calls=0
  val failure=assertThrows(SourceError::class.java){
   download("https://example.invalid/a","",""){Reply(it,303,"/${++calls}")}
  }
  assertEquals(Issue.LOOP,failure.issue)
  assertEquals(6,calls)
 }
}
