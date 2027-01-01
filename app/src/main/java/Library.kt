package com.mundi.iptvplayer

import android.content.Context
import android.database.sqlite.*
import android.net.Uri
import android.security.keystore.*
import android.util.*
import java.io.*
import java.net.*
import java.security.KeyStore
import java.util.zip.GZIPInputStream
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.security.SecureRandom
import org.xmlpull.v1.XmlPullParser

class Library(private val ctx:Context,profile:String=""):SQLiteOpenHelper(ctx,"mundi"+profile,null,14),java.io.Closeable {
 private val prefs by lazy{ctx.getSharedPreferences("ui"+profile,0)}
 private val lockTable="CREATE TABLE locks(kind TEXT,value TEXT,PRIMARY KEY(kind,value))"
 override fun onCreate(db:SQLiteDatabase) {
  db.execSQL(lockTable)
  db.execSQL("CREATE TABLE sources(id INTEGER PRIMARY KEY, label TEXT, addr TEXT, agent TEXT, ref TEXT, enabled INTEGER DEFAULT 1,direct INTEGER DEFAULT 0,xml TEXT)")
  addProperties(db)
  db.execSQL("CREATE TABLE media(id INTEGER PRIMARY KEY, src INTEGER, title TEXT, genre TEXT, epg TEXT, addr TEXT, movie INTEGER, fav INTEGER DEFAULT 0, seen INTEGER DEFAULT 0, pos INTEGER DEFAULT 0, tone INTEGER DEFAULT -1, hidden INTEGER DEFAULT 0, token TEXT, ordinal INTEGER, replay TEXT, channelNo INTEGER,customEpg INTEGER DEFAULT 0,customGenre INTEGER DEFAULT 0, UNIQUE(src,token))")
  addChannelFields(db)
  indexQuality(db)
  db.execSQL("CREATE INDEX channels ON media(src,epg)")
  db.execSQL("CREATE TABLE guide(src INTEGER, epg TEXT, beginAt INTEGER, finish INTEGER, title TEXT, details TEXT)")
  db.execSQL("CREATE INDEX programs ON guide(src,epg,finish)")
  addFeeds(db)
  addEpgOrder(db)
  createGuideTuning(db)
  createMarks(db)
 }
 private fun addFeeds(db:SQLiteDatabase){
  db.execSQL("ALTER TABLE sources ADD COLUMN epgAuto INTEGER NOT NULL DEFAULT 1")
  db.execSQL("ALTER TABLE sources ADD COLUMN epgMask INTEGER NOT NULL DEFAULT 0")
 }
 private fun addEpgOrder(db:SQLiteDatabase){
  db.execSQL("ALTER TABLE sources ADD COLUMN epgOrder TEXT NOT NULL DEFAULT ''")
 }
 private fun createMarks(db:SQLiteDatabase){
  db.execSQL("""CREATE TABLE marks(src INTEGER,token TEXT,stamp INTEGER,title TEXT,
    saved INTEGER DEFAULT 0,seen INTEGER DEFAULT 0,pos INTEGER DEFAULT 0,
    PRIMARY KEY(src,token,stamp,title))""")
  db.execSQL("CREATE TABLE alerts(src INTEGER,token TEXT,stamp INTEGER,title TEXT,id TEXT UNIQUE,due INTEGER,PRIMARY KEY(src,token,stamp,title))")
  db.execSQL("CREATE TABLE follows(title TEXT PRIMARY KEY)")
  db.execSQL("CREATE INDEX guideByStart ON guide(src,epg,beginAt)")
 }
 private fun indexQuality(db:SQLiteDatabase)=db.execSQL("CREATE INDEX IF NOT EXISTS quality ON media(src,title COLLATE NOCASE)")
 override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){
  if(old<13)createGuideTuning(db)
  // Hiding was removed from the app: anything hidden before must not stay out of reach.
  if(old<14)db.execSQL("UPDATE media SET hidden=0")
  if(old<12)addEpgOrder(db)
  if(old<11)addFeeds(db)
  if(old<10)createMarks(db)
  if(old<9)indexQuality(db)
  if(old<8)addChannelFields(db)
  if(old<7)addProperties(db)
  if(old<6)db.execSQL("ALTER TABLE media ADD COLUMN ordinal INTEGER")
  if(old<5)db.execSQL(lockTable)
  if(old<4){
   db.execSQL("ALTER TABLE media ADD COLUMN channelNo INTEGER")
   db.execSQL("ALTER TABLE media ADD COLUMN customEpg INTEGER DEFAULT 0")
   db.execSQL("ALTER TABLE media ADD COLUMN customGenre INTEGER DEFAULT 0")
  }
  if(old<3)db.execSQL("ALTER TABLE media ADD COLUMN replay TEXT")
  if(old<2)db.execSQL("ALTER TABLE sources ADD COLUMN xml TEXT")
 }
 private fun addChannelFields(db:SQLiteDatabase){
  db.execSQL("ALTER TABLE media ADD COLUMN logo TEXT")
  db.execSQL("ALTER TABLE media ADD COLUMN guideLogo TEXT")
  db.execSQL("ALTER TABLE media ADD COLUMN plays INTEGER NOT NULL DEFAULT 0")
 }
 private fun addProperties(db:SQLiteDatabase){
  for((key,value) in sourceDefaults)db.execSQL("ALTER TABLE sources ADD COLUMN $key INTEGER NOT NULL DEFAULT $value")
  for(key in sourceSecrets)db.execSQL("ALTER TABLE sources ADD COLUMN $key TEXT")
 }
 private val key by lazy {
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  ks.getKey("mundi",null) ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply{
   init(KeyGenParameterSpec.Builder("mundi",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
  }.generateKey()
 }
 // Keystore calls are slow on TV hardware, so it only protects one data key.
 // That key encrypts the thousands of channel addresses in software.
 private val dataKey:SecretKey by lazy {
  val vault=ctx.getSharedPreferences("vault",Context.MODE_PRIVATE)
  val stored=vault.getString("data",null)
  val raw=if(stored!=null)Base64.decode(openWithKeystore(stored),Base64.NO_WRAP) else {
   val fresh=ByteArray(32).also{SecureRandom().nextBytes(it)}
   check(vault.edit().putString("data",encrypt(key,Base64.encodeToString(fresh,Base64.NO_WRAP))).commit())
   fresh
  }
  SecretKeySpec(raw,"AES")
 }
 private fun encrypt(secret:java.security.Key,text:String):String=Cipher.getInstance("AES/GCM/NoPadding").run {
  init(Cipher.ENCRYPT_MODE,secret)
  Base64.encodeToString(iv+doFinal(text.toByteArray()),Base64.NO_WRAP)
 }
 private fun decrypt(secret:java.security.Key,text:String):String=Cipher.getInstance("AES/GCM/NoPadding").run {
  val data=Base64.decode(text,0)
  init(Cipher.DECRYPT_MODE,secret,GCMParameterSpec(128,data,0,12))
  String(doFinal(data,12,data.size-12))
 }
 private fun openWithKeystore(text:String)=decrypt(key,text)
 fun seal(s:String):String="2:"+encrypt(dataKey,s)
 // Values without the prefix were written by earlier versions with the Keystore key.
 fun open(s:String):String=if(s.startsWith("2:"))decrypt(dataKey,s.substring(2)) else openWithKeystore(s)
 fun rows(sql:String,vararg args:String)=readableDatabase.rawQuery(sql,args).use{ c ->
  buildList {while(c.moveToNext()) add(List(c.columnCount){c.getString(it).orEmpty()})}
 }
 fun exec(sql:String,vararg args:Any)=writableDatabase.execSQL(sql,args)
 private fun stream(url:String,agent:String,ref:String,attributes:Map<String,String> = emptyMap(),resolved:(String)->Unit={}):InputStream {
  if(url.startsWith("content:")) return requireNotNull(ctx.contentResolver.openInputStream(Uri.parse(url)))
  if(!url.startsWith("https://") && !url.startsWith("http://"))throw SourceError(Issue.SCHEME)
  return download(url,agent.ifBlank{prefs.getString("agent","").orEmpty()},ref,resolved,attributes)
 }
 fun load(label:String,url:String,agent:String,ref:String,id:String="",direct:Boolean=false,autoGuide:Boolean=true,progress:(Int)->Unit={},created:(String)->Unit={}):kotlin.Pair<Int,Int> {
  val db=writableDatabase
  db.beginTransactionNonExclusive()
  try {
   val updating=id.isNotEmpty() && secret(id,"addr")==url
   if(id.isEmpty()) exec("INSERT INTO sources(label,addr,agent,ref,direct,epgAuto) VALUES(?,?,?,?,?,?)",label,seal(url),seal(agent),seal(ref),if(direct)1 else 0,if(autoGuide)1 else 0)
   if(id.isNotEmpty())exec("UPDATE sources SET label=?,addr=?,agent=?,ref=? WHERE id=?",label,seal(url),seal(agent),seal(ref),id)
   val src=id.ifEmpty{rows("SELECT last_insert_rowid()").first()[0]}
   val attributes=customHeaders(secret(src,"attributes"))
   exec("CREATE TEMP TABLE pending(title,genre,epg,addr,movie,hash TEXT PRIMARY KEY,replay TEXT,logo TEXT)")
   val insert=db.compileStatement("INSERT OR IGNORE INTO pending VALUES(?,?,?,?,?,?,?,?)")
   var count=0
   fun add(e:Entry){
    // Separator rows often share a dummy URL. Keep them distinct from real channels.
    val separator=isChannelSeparator(e.title)
    val identity=if(separator)"separator\u0000${e.group}\u0000${e.title}\u0000${e.url}" else e.url
    val hash=Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()),2)
    listOf(e.title,e.group,e.epg,seal(e.url),if(vod(e.url))"1" else "0",hash,if(e.catchup.isBlank())"" else seal(e.catchup),if(separator || e.logo.isBlank())"" else seal(e.logo)).forEachIndexed{i,v->insert.bindString(i+1,v)}
    insert.executeInsert()
    count++
    if(count%250==0)progress(count)
   }
   insert.use {
    if(direct) add(Entry(label,"","",url))
    else if("/player_api.php?username=" in url) {
     val client=Xtream.parse(url)
     client.read(url.substringAfterLast("&catalog="),{stream(it,agent,ref,attributes).reader()},::add)
    }
    else {
     var base=url
     stream(url,agent,ref,attributes){base=it}.use{input->
      val limit=listOf(0,10,25,50,100,150,250)[choice("fileLimit",prefs.getInt("opt.fileLimit",0))]
      val raw=unpack(input)
      playlist((if(limit==0)raw else LimitedPlaylist(raw,limit*1024L*1024L)).reader(),base){entry->
       add(if(entry.title=="HLS" && entry.url==base)entry.copy(title=label) else entry)
      }
     }
    }
   }
   if(count==0)throw SourceError(Issue.EMPTY)
   if(updating){
    val before=rows("SELECT count(*) FROM media WHERE src=? AND movie=0 AND instr(title,'$CHANNEL_SEPARATOR')=0",src).single()[0].toLong()
    val after=rows("SELECT count(*) FROM pending WHERE movie='0' AND instr(title,'$CHANNEL_SEPARATOR')=0").single()[0].toLong()
    if(before>0 && after*4<=before*3)throw SourceError(Issue.PARTIAL)
   }
   exec("CREATE TEMP TABLE prevguide(token TEXT PRIMARY KEY, epg TEXT)")
   exec("INSERT INTO prevguide SELECT token,epg FROM media WHERE src=? AND movie=0 AND coalesce(customEpg,0)=0 AND epg<>''",src)
   exec("UPDATE media SET logo=(SELECT logo FROM pending WHERE hash=token),ordinal=(SELECT rowid FROM pending WHERE hash=token),replay=(SELECT replay FROM pending WHERE hash=token),epg=CASE WHEN customEpg=1 THEN epg ELSE (SELECT epg FROM pending WHERE hash=token) END,genre=CASE WHEN customGenre=1 THEN genre ELSE (SELECT genre FROM pending WHERE hash=token) END WHERE src=? AND token IN (SELECT hash FROM pending)",src)
   exec("INSERT OR IGNORE INTO media(src,title,genre,epg,addr,movie,token,replay,ordinal,logo) SELECT ?,title,genre,epg,addr,movie,hash,replay,rowid,logo FROM pending ORDER BY rowid",src)
   exec("DELETE FROM media WHERE src=? AND token NOT IN (SELECT hash FROM pending)",src)
   // Keep an auto-linked guide id when the playlist tvg-id still has no programmes.
   exec("UPDATE media SET epg=(SELECT epg FROM prevguide WHERE token=media.token) WHERE src=? AND movie=0 AND coalesce(customEpg,0)=0 AND token IN (SELECT token FROM prevguide) AND NOT EXISTS(SELECT 1 FROM guide g WHERE g.src=media.src AND g.epg=media.epg AND media.epg<>'') AND EXISTS(SELECT 1 FROM guide g WHERE g.src=media.src AND g.epg=(SELECT epg FROM prevguide WHERE token=media.token))",src)
   exec("DROP TABLE prevguide")
   val counts=rows("SELECT count(*),coalesce(sum(movie),0) FROM media WHERE src=?",src).single()
   exec("DROP TABLE pending")
   shareGuide(src)
   db.setTransactionSuccessful()
   created(src)
   return counts[0].toInt() to counts[1].toInt()
  } finally {db.endTransaction()}
 }
 // A channel without programmes takes the guide id of a channel with the same name in its list.
 private fun shareGuide(src:String){
  val donor="SELECT o.epg FROM media o WHERE o.src=media.src AND o.title=media.title COLLATE NOCASE AND o.epg<>'' AND EXISTS(SELECT 1 FROM guide g WHERE g.src=o.src AND g.epg=o.epg) LIMIT 1"
  exec("UPDATE media SET epg=($donor) WHERE src=? AND movie=0 AND coalesce(customEpg,0)=0 AND NOT EXISTS(SELECT 1 FROM guide g WHERE g.src=media.src AND g.epg=media.epg AND media.epg<>'') AND EXISTS($donor)",src)
 }
 fun guide(src:String,url:String,slot:Int=1) {
  require(slot in 1..5)
  val column=if(slot==1)"xml" else "xml$slot"
  reloadGuides(src,column,url)
 }
 // Called after each feed of a first load, once its programmes can be read.
 @Volatile var guidePart:(()->Unit)?=null
 fun reloadGuides(src:String,column:String="",url:String="") {
  val db=writableDatabase
  if(column.isNotEmpty())require(column in xmlColumns)
  val source=rows("SELECT epgAuto,epgMask,coalesce(epgOrder,'') FROM sources WHERE id=?",src).single()
  val ordered=orderedEnabledEpgFeeds(source[0]=="1",source[1].toInt(),source[2],if(source[0]=="1")automaticUrl(src) else null)
  val jobs=mutableListOf<OrderedEpgFeed>()
  val seen=hashSetOf<String>()
  for(name in xmlColumns){
   val manual=if(name==column)url else secret(src,name)
   if(manual.isNotBlank() && seen.add(manual))jobs+=OrderedEpgFeed(name,manual,false,null)
  }
  for(feed in ordered)if(seen.add(feed.url))jobs+=feed
  val agent=secret(src,"agent")
  val ref=secret(src,"ref")
  val headers=customHeaders(secret(src,"attributes"))
  val cache=java.io.File(ctx.cacheDir,"epg")
  fun downloadFeed(job:OrderedEpgFeed):java.io.File{
   if(!job.url.startsWith("https://") && !job.url.startsWith("http://"))throw SourceError(Issue.SCHEME)
   val own=job.key==epgAutoKey
   val name=if(own)agent.ifBlank{prefs.getString("agent","").orEmpty()}
    else if(job.isPublicFeed)"Mundi IPTV Player" else prefs.getString("agent","").orEmpty()
   return cachedGuide(cache,job.url){conditions,seenHeaders->
    download(job.url,name,if(own)ref else "",attributes=if(own)headers else emptyMap(),conditions=conditions,headers=seenHeaders)
   }
  }
  db.beginTransactionNonExclusive()
  try {
   if(column.isNotEmpty())exec("UPDATE sources SET $column=? WHERE id=?",if(url.isBlank())"" else seal(url),src)
   var failures=0
   var attempted=0
   var lastFailure:Exception?=null
   val shift=rows("SELECT minuteShift FROM sources WHERE id=?",src).single()[0].toLong()*60000L
   val days=listOf(0,1,2,3,7,14,30)[choice("retention",prefs.getInt("opt.retention",0))]
   val cutoff=if(days>0)System.currentTimeMillis()-days*86400000L else Long.MIN_VALUE
   // With nothing to show yet, publish feed by feed. A refresh keeps the old guide until the end.
   val progressive=rows("SELECT 1 FROM guide WHERE src=? LIMIT 1",src).isEmpty()
   val insert=db.compileStatement("INSERT INTO guide VALUES(?,?,?,?,?,?)")
   exec("DELETE FROM guide WHERE src=?",src)
   exec("DELETE FROM guidefrom WHERE src=?",src)
   exec("UPDATE media SET guideLogo=NULL WHERE src=?",src)
   var filled=hashSetOf<String>()
   val loadedChannelIds=hashSetOf<String>()
   val winningIcons=linkedMapOf<String,String>()
   fun applyGuideIcons(icons:Map<String,String>){
    for((key,icon) in icons){
     if(key.isBlank() || icon.isBlank())continue
     exec("UPDATE media SET guideLogo=? WHERE src=? AND epg=? AND (guideLogo IS NULL OR guideLogo='')",seal(icon),src,key)
    }
   }
   fun liveChannels()=rows("SELECT id,title,genre,epg,coalesce(customEpg,0) FROM media WHERE src=? AND movie=0",src)
    .map{LiveEpgChannel(it[0],it[1],it[2],it[3],it[4]=="1")}
   val originalEpg=liveChannels().associate{it.id to it.epg}
   fun markFilled(){
    filled=rows("SELECT id FROM media WHERE src=? AND movie=0 AND epg<>'' AND EXISTS(SELECT 1 FROM guide g WHERE g.src=media.src AND g.epg=media.epg)",src)
     .map{it[0]}.toHashSet()
   }
   val picks=guidePicks(src,jobs.map{it.key}.toSet())
   for((position,job) in jobs.withIndex()){
   // Cascade: the next guide is downloaded only while some channel it could cover has none.
   val missing=rows("SELECT id,title,genre,epg FROM media WHERE src=? AND movie=0 AND hidden=0 AND instr(title,'$CHANNEL_SEPARATOR')=0",src)
    .filter{it[0] !in filled}.map{detectChannelCountry(it[1],it[2],it[3])}
   val pinned=picks.filterValues{it==job.key}.keys
   if(job.url!=url && pinned.isEmpty() && !feedNeeded(job.country,missing))continue
   attempted++
   val link=job.url
   var stored:java.io.File?=null
   val base=rows("SELECT coalesce(max(rowid),0) FROM guide").single()[0].toLong()
   val icons=mutableMapOf<String,String>()
   val live=feedChannels(liveChannels(),picks,job.key)
   val xmltv=mutableListOf<XmltvGuideChannel>()
   val country=job.country
   val filledKeys=filledEpgKeys(live,filled-pinned,originalEpg)
   var links=emptyList<EpgLink>()
   var allowed=guideAllowedIds(live,links,xmltv)
   var resolved=false
   fun resolve(){
    links=linkEpgChannels(live,xmltv,country,filled-pinned)
    // The chosen guide replaces whatever another one stored under the same id.
    for(link in links.filter{it.mediaId in pinned}){
     exec("DELETE FROM guide WHERE src=? AND epg=?",src,link.xmltvId)
     loadedChannelIds.remove(epgChannelKey(link.xmltvId))
    }
    allowed=guideAllowedIds(live,links,xmltv)
    resolved=true
   }
   try{
   var parsed=0
   val insertedThisFeed=hashSetOf<String>()
   val input=if(link.startsWith("content:"))stream(link,"","") else downloadFeed(job).also{stored=it}.inputStream()
   input.buffered().use { raw ->
    raw.mark(2)
    val gz=raw.read()==31 && raw.read()==139
    raw.reset()
    val p=Xml.newPullParser()
    p.setInput(if(gz) GZIPInputStream(raw) else raw,null)
    while(p.next()!=XmlPullParser.END_DOCUMENT) {
     if(p.eventType==2 && p.name=="channel"){
      val key=p.getAttributeValue(null,"id").orEmpty()
      val names=mutableListOf<String>()
      while(p.next()!=1 && !(p.eventType==3 && p.name=="channel")){
       if(p.eventType==2 && p.name=="display-name"){
        val label=p.nextText().trim()
        if(label.isNotEmpty())names+=label
       }
       if(key.isNotBlank() && p.eventType==2 && p.name=="icon"){
        val icon=logoUrl(p.getAttributeValue(null,"src").orEmpty(),link)
        if(icon.isNotBlank())icons[key]=icon
       }
      }
      if(key.isNotBlank())xmltv+=XmltvGuideChannel(key,names)
      if(resolved)resolve()
     }
     if(p.eventType!=2 || p.name!="programme") continue
     if(!resolved)resolve()
     val channel=p.getAttributeValue(null,"channel") ?: continue
     parsed++
     if(skipLowerPriorityProgramme(channel,loadedChannelIds,filledKeys))continue
     // Only channels of this list are stored, whichever feed they come from.
     if(channel.lowercase() !in allowed)continue
     val start=runCatching{millis(p.getAttributeValue(null,"start"))}.getOrNull() ?: continue
     val end=runCatching{millis(p.getAttributeValue(null,"stop"))}.getOrNull() ?: continue
     var title=""
     val moved=shift+feedCorrection(link,channel)
     if(end<=start || end+moved<cutoff)continue
     var desc=""
     var year=""
     var age=""
     var rating=false
     while(p.next()!=1 && !(p.eventType==3 && p.name=="programme")) {
      if(p.eventType==3 && p.name=="rating")rating=false
      if(p.eventType==2) when(p.name) {
       "date"->year=p.nextText().trim().take(4).takeIf{it.length==4 && it.all(Char::isDigit)}.orEmpty()
       "rating"->rating=true
       "value"->if(rating)age=p.nextText().trim().take(24)
       "title"->title=p.nextText()
       "desc"->desc=p.nextText()
      }
     }
     insert.bindString(1,src)
     insert.bindString(2,channel)
     insert.bindLong(3,start+moved)
     insert.bindLong(4,end+moved)
     insert.bindString(5,cleanEpg(title))
     insert.bindString(6,guideDetails(cleanEpg(desc),year,age))
     insert.executeInsert()
     insertedThisFeed.add(channel)
    }
   }
   if(parsed==0)throw SourceError(Issue.EMPTY)
   if(!resolved)resolve()
   for(item in links)if(item.overwrite)exec("UPDATE media SET epg=? WHERE id=? AND coalesce(customEpg,0)=0",item.xmltvId,item.mediaId)
   for((key,icon) in icons)if(icon.isNotBlank() && key !in winningIcons)winningIcons[key]=icon
   applyGuideIcons(icons)
   for(id in insertedThisFeed)exec("INSERT OR REPLACE INTO guidefrom VALUES(?,?,?)",src,id,job.key)
   rememberLoadedChannels(loadedChannelIds,insertedThisFeed)
   markFilled()
   rememberFilledEpgKeys(loadedChannelIds,liveChannels(),filled,originalEpg)
   if(progressive && position<jobs.lastIndex){
    shareGuide(src)
    db.setTransactionSuccessful()
    db.endTransaction()
    db.beginTransactionNonExclusive()
    prefs.edit().putLong("xmlStamp",System.currentTimeMillis()).apply()
    guidePart?.invoke()
   }
   }catch(e:Exception){
    stored?.let(::dropCachedGuide)
    lastFailure=e
    if(e is android.database.sqlite.SQLiteException || link==url || ++failures==jobs.size)throw e
    exec("DELETE FROM guide WHERE src=? AND rowid>?",src,base)
   }
   }
   // Every guide tried failed: keep the previous one instead of saving an empty result.
   if(attempted>0 && failures==attempted)lastFailure?.let{throw it}
   if(jobs.size>1)exec("DELETE FROM guide WHERE src=? AND rowid NOT IN (SELECT min(rowid) FROM guide WHERE src=? GROUP BY epg,beginAt,finish)",src,src)
   exec("DELETE FROM marks WHERE src=? AND stamp<?",src,System.currentTimeMillis()-90L*86400000L)
   shareGuide(src)
   applyGuideShifts(src)
   applyGuideIcons(winningIcons)
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  prefs.edit().putLong("xmlStamp",System.currentTimeMillis()).apply()
 }
}
