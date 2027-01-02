package com.mundi.iptvplayer

import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*

class Checks {
 @Test fun large(){
  var total=0
  playlist(buildString{repeat(10000){append("#EXTINF:-1 tvg-id=\"x\" group-title=\"G\",Demo\n$it.ts\n")}}.reader(),"https://example.invalid/list"){
   assertEquals(Entry("Demo","G","x","https://example.invalid/$total.ts"),it)
   total++
  }
  assertEquals(10000,total)
 }
 @Test fun timestamps(){assertEquals(millis("20260201000000 +0000"),millis("20260201020000 +0200"))}
 @Test fun movies(){assertTrue(vod("https://example.invalid/movie.MKV?sig=z")); assertFalse(vod("https://example.invalid/live.ts"))}
 @Test fun bypass(){
  val v=Voice(48000,presets.first())
  v.frame(1500.0,-2400.0)
  assertEquals(1500,v.l.toInt())
  assertEquals(-2400,v.r.toInt())
 }
 @Test fun dialogue(){
  fun energy(hz:Int):Double{
   val v=Voice(48000,presets[2])
   return (1..48000).sumOf{
    v.frame(2000*sin(it*2*PI*hz/48000),0.0)
    v.l.toDouble().pow(2)
   }
  }
  assertTrue(energy(2000)>energy(125)*3)
 }
 @Test fun limiter(){
  val v=Voice(44100,presets[5])
  repeat(20000){v.frame(80000.0,-80000.0);assertTrue(v.l>0 && v.r<0)}
 }
}

class ApiChecks {
 @Test fun stream(){
  val source=Xtream("https://example.invalid","abc +","a&b")
  assertEquals(source.api,Xtream.parse(source.api+"&catalog=live").api)
  val result=mutableListOf<Entry>()
  source.read("live",{url->
   if(url.endsWith("_categories")) """[{"category_id":3,"category_name":"A"}]""".reader()
   else """[{"stream_id":"12","category_id":"3","name":"Channel","epg_channel_id":"XYZ","unused":null}]""".reader()
  },result::add)
  assertEquals(Entry("Channel","A","XYZ","https://example.invalid/live/abc%20%2B/a%26b/12.ts"),result.single())
 }
}

class ArchiveChecks {
 @Test fun encrypted(){
  val out=java.io.ByteArrayOutputStream()
  val password=java.util.UUID.randomUUID().toString()
  Archive.write(out,password){it.writeUTF("Demo")}
  val bytes=out.toByteArray()
  Archive.read(bytes.inputStream(),password){assertEquals("Demo",it.readUTF())}
  bytes[bytes.lastIndex]=0x42.toByte().let{(bytes.last().toInt() xor it.toInt()).toByte()}
  assertTrue(runCatching{Archive.read(bytes.inputStream(),password){}}.isFailure)
 }
}

class ReplayChecks {
 @Test fun pastOnly(){
  val url="https://example.invalid/{utc}/{duration}/{utcend}"
  assertEquals("https://example.invalid/1/5/6",replay(url,1000,6000,7000))
  assertTrue(runCatching{replay(url,1000,6000,5000)}.isFailure)
 }
}

class OptionsChecks {
 @Test fun findPreference(){
  val compact=byKey.getValue("gap")
  assertTrue(compact in matchingSettings("  "+compact.title.uppercase()+"  "))
  assertTrue(matchingSettings(" ").isEmpty())
  assertTrue(matchingSettings("XXX0000").isEmpty())
 }
 @Test fun optionsAreValid(){
  assertEquals(options.size,byKey.size)
  options.forEach{option->
   assertTrue(option.default in option.choices.indices)
   assertEquals(option.default,choice(option.key,-1))
   assertEquals(option.default,choice(option.key,Int.MAX_VALUE))
   assertTrue(option.group in sections.indices)
  }
  assertEquals(0,corrections[byKey.getValue("shift").default])
 }
 @Test fun sortSelection(){
  assertEquals(9,byKey.getValue("sort").choices.indices.map(::sortOrder).distinct().size)
  assertEquals(sortOrder(0),sortOrder(-1))
 }
}

class GuideChecks {
 @Test fun clipping(){
  assertEquals(Segment(0,25),segment(0,125,100,200,100))
  assertEquals(Segment(25,75),segment(125,300,100,200,100))
  assertNull(segment(200,201,100,200,100))
  assertNull(segment(1,100,100,200,100))
  assertNull(segment(150,145,100,200,100))
 }
 @Test fun display(){
  assertEquals("HH:mm",clockPattern(false,false))
  assertEquals("hh:mm:ss a",clockPattern(true,true))
  assertEquals(keyNames.indices.toSet(),remoteOrder.toSet())
  assertEquals(shortNames.size,remoteCodes.distinct().size)
  assertEquals(46,remoteDefaults.size)
  for(i in listOf(9,12,13))assertEquals(10,choice("key$i",-1))
  assertEquals(5,choice("key23",-1))
  assertEquals(9,buttonIndex(66))
  assertEquals(49,remoteActions.lastIndex)
 }
}

class ImportChecks {
 @Test fun url(){
  val plain="http://m3u4u.com/m3u/fictional-example"
  assertEquals(plain,sourceAddress(plain))
  val input="example.invalid/get.php?username=a&password=b%2Bc"
  assertEquals("https://"+input,sourceAddress(" HTTPS://"+input+" "))
  assertEquals(Issue.SCHEME,assertThrows(SourceError::class.java){sourceAddress(input)}.issue)
  assertEquals(Issue.ADDRESS,assertThrows(SourceError::class.java){sourceAddress("http://bad host/path")}.issue)
 }
 @Test fun badResponse(){
  val base="https://example.invalid/list"
  for((body,issue) in listOf("<html>login</html>" to Issue.HTML,"{\"auth\":0}" to Issue.JSON)){
   assertEquals(issue,assertThrows(SourceError::class.java){playlist(body.reader(),base){fail()}}.issue)
  }
  playlist("access denied".reader(),base){fail()}
 }
 @Test fun hls(){
  val entries=mutableListOf<Entry>()
  val url="https://example.invalid/master.m3u8"
  playlist("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=200000\nlow.m3u8\n".reader(),url,entries::add)
  assertEquals(url,entries.single().url)
 }
 @Test fun compressedRelative(){
  val b=java.io.ByteArrayOutputStream()
  java.util.zip.GZIPOutputStream(b).use{it.write("#EXTM3U\n#EXTINF:-1,Demo\nmy stream.ts".toByteArray())}
  val rows=mutableListOf<Entry>()
  playlist(unpack(b.toByteArray().inputStream()).reader(),"https://example.invalid/p/list",rows::add)
  assertEquals("https://example.invalid/p/my%20stream.ts",rows.single().url)
 }
}

class CatalogChecks {
 @Test fun keepsProviderOrderAndGroupNames(){
  val rows=mutableListOf<Entry>()
  playlist("""#EXTM3U
#EXTINF:-1 GROUP-TITLE = "Z, ES",Zeta
https://example.invalid/z
#EXTINF:-1,Alpha
#EXTGRP:Noticias
https://example.invalid/a
#EXTINF:-1 group-title='Z, ES',Beta
https://example.invalid/b""".reader(),"https://example.invalid/list",rows::add)
  assertEquals(listOf("Zeta","Alpha","Beta"),rows.map{it.title})
  assertEquals(listOf("Z, ES","Noticias","Z, ES"),rows.map{it.group})
  assertEquals(7,choice("sort",null))
 }
 @Test fun detectsStalledFrames(){
  val check=FrameWatch()
  repeat(10){assertFalse(check.tick(true,false,true,it))}
  repeat(6){assertFalse(check.tick(true,false,true,9))}
  assertTrue(check.tick(true,false,true,9))
  repeat(15){assertFalse(check.tick(false,false,true,9))}
  repeat(15){assertFalse(check.tick(true,false,false,9))}
  repeat(9){assertFalse(check.tick(true,true,true,9))}
  assertTrue(check.tick(true,true,true,9))
 }
 @Test fun streamFormat(){
  assertTrue(hlsHint("https://example.invalid/live?output=m3u8"))
  assertTrue(hlsHint("https://example.invalid/ch.M3U8?x=5"))
  assertFalse(hlsHint("https://example.invalid/ch.ts"))
 }
}

class PreferenceChecks{
 @Test fun rtmpOnlyForMedia(){
  val link="rtmp://example.invalid/live/demo"
  assertEquals(link,sourceAddress(link,true))
  assertTrue(runCatching{sourceAddress(link)}.isFailure)
  val entries=mutableListOf<Entry>()
  playlist("#EXTM3U\n#EXTINF:-1,Demo\n$link".reader(),"https://example.invalid/list"){entries.add(it)}
  assertEquals(link,entries.single().url)
 }
 @Test fun sourcesFirstAndBackupInSystem(){
  val root=pages.getValue("root").rows
  assertEquals("#5",root.first())
  assertTrue("@system" in root)
  for((parent,child) in listOf("style" to "home","lists" to "logos","player" to "audio","player" to "subtitles","system" to "remote"))assertTrue("@$child" in pages.getValue(parent).rows)
  assertTrue("@backup" in pages.getValue("system").rows)
  assertEquals(listOf("#46","#47","!lanSend","!lanReceive"),pages.getValue("backup").rows)
 }
 @Test fun allSettingsReachable(){
  val rows=mutableSetOf<String>()
  val reached=mutableSetOf<String>()
  val seen=mutableSetOf<String>()
  fun visit(key:String){
   assertTrue("cycle $key",seen.add(key))
   for(row in pages.getValue(key).rows){
    assertTrue("Duplicate setting $row in $key",rows.add(row))
    when(row.first()){
     '@'->visit(row.drop(1))
     '#'->assertTrue(row.drop(1).toInt() in words.indices)
     '!'->assertTrue(row,row.drop(1) in actions)
     else->{assertTrue(row,row in byKey);reached.add(row)}
    }
   }
   seen.remove(key)
  }
  visit("root")
  assertEquals(byKey.keys,reached)
 }
 @Test fun brokenChannels(){
  val ids=listOf("a","b","c")
  assertEquals(2,zapIndex(ids,0,1,true,mapOf("b" to 12L),1))
  assertEquals(1,zapIndex(ids,0,1,true,mapOf("b" to 12L),12))
  assertNull(zapIndex(ids,0,-1,false,emptyMap(),1))
  assertNull(zapIndex(ids,0,-1,true,ids.associateWith{9L},1))
 }
 @Test fun formatting(){
  assertEquals("Canal",stripCountry("[ES] Canal"))
  assertEquals("Demo",stripCountry("FR: Demo"))
  assertEquals("FOX News",stripCountry("FOX News"))
  assertEquals("FHD",qualityName(1080))
  assertEquals("HD",qualityName(720))
 }
 @Test fun enforcePlaylistLimit(){
  val bytes="abc".toByteArray()
  assertTrue(LimitedPlaylist(bytes.inputStream(),3).readBytes().contentEquals(bytes))
  assertTrue(runCatching{LimitedPlaylist(bytes.inputStream(),2).readBytes()}.isFailure)
 }
}

class ProviderChecks{
 @Test fun readerPrecedence(){
  assertEquals(if(BuildConfig.LITE)0 else 2,choice("engine",-1))
  readerIds.forEach{assertEquals(it,storedChoice("engine",choice("engine",it)))}
  assertEquals(CLASSIC,profileFallback(ADAPTIVE))
  readerIds.filter{it!=ADAPTIVE}.forEach{assertNull(profileFallback(it))}
  assertEquals(if(BuildConfig.LITE)1 else 2,resolveReader(2,1,0,1))
  assertEquals(1,resolveReader(null,1,2,0))
  assertEquals(if(BuildConfig.LITE)0 else 2,resolveReader(null,-1,2,0))
  assertEquals(0,resolveReader(null,-1,-1,0))
 }
 @Test fun headers(){
  assertEquals(mapOf("X-A" to "one:two","X-B" to "three"),customHeaders("X-A: one:two\nX-B: three"))
  for(value in listOf("Host: bad","Accept","Connection: close","X-A: a\nx-a: b","a: \u0000b")){
   assertThrows(IllegalArgumentException::class.java){customHeaders(value)}
  }
 }
}

class ChannelChecks {
 @org.junit.Test fun labelsAndIcons(){
  check(channelLabel("TV","Demo",1)=="Demo · TV")
  check(channelLabel("TV","Demo",2)=="TV · Demo")
  check(logoUrl("http://demo.invalid/icon","")=="http://demo.invalid/icon")
  check(logoUrl("ftp://demo.invalid/icon","")=="")
  check(logoUrl("https://user@demo.invalid/icon","")=="")
  playlist("#EXTM3U\n#EXTINF:-1 tvg-logo=\"tv.png\",TV\nstream".reader(),"https://demo.invalid/list"){
   check(it.logo=="https://demo.invalid/tv.png")
  }
 }
}
