package com.mundi.iptvplayer

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.*

// Per channel: hours added to its guide, the guide it must come from, and where it came from.
internal fun createGuideTuning(db:SQLiteDatabase){
 db.execSQL("CREATE TABLE epgshift(src INTEGER,token TEXT,minutes INTEGER,PRIMARY KEY(src,token))")
 db.execSQL("CREATE TABLE epgpick(src INTEGER,token TEXT,feed TEXT,PRIMARY KEY(src,token))")
 db.execSQL("CREATE TABLE guidefrom(src INTEGER,epg TEXT,feed TEXT,PRIMARY KEY(src,epg))")
}

/** Channels a feed may serve: those not tied to a different one. */
internal fun feedChannels(live:List<LiveEpgChannel>,picks:Map<String,String>,feed:String)=
 live.filter{(picks[it.id]?:feed)==feed}

val guideShifts=listOf(-360,-300,-240,-180,-120,-60,-30,0,30,60,120,180,240,300,360)
internal fun shiftText(minutes:Int):String{
 if(minutes==0)return "0 h"
 val a=kotlin.math.abs(minutes)
 return (if(minutes<0)"−" else "+")+if(a%60==0)"${a/60} h" else "$a min"
}

fun feedLabel(key:String)=when{
 key==epgAutoKey->sourceEpgTitle
 else->key.toIntOrNull()?.let{guideFeeds.getOrNull(it)?.first}?:"XMLTV"
}

/** Media id to chosen feed, only for feeds that are going to be read. */
fun Library.guidePicks(src:String,feeds:Set<String>):Map<String,String> =
 rows("SELECT m.id,p.feed FROM epgpick p JOIN media m ON m.src=p.src AND m.token=p.token WHERE p.src=?",src)
  .filter{it[1] in feeds}.associate{it[0] to it[1]}

private fun Library.moveGuide(src:String,epg:String,minutes:Int){
 if(minutes!=0 && epg.isNotEmpty())exec("UPDATE guide SET beginAt=beginAt+?,finish=finish+? WHERE src=? AND epg=?",minutes*60000L,minutes*60000L,src,epg)
}

/** Run once on freshly imported programmes. */
fun Library.applyGuideShifts(src:String){
 for(row in rows("SELECT m.epg,max(s.minutes) FROM epgshift s JOIN media m ON m.src=s.src AND m.token=s.token WHERE s.src=? GROUP BY m.epg",src))
  moveGuide(src,row[0],row[1].toInt())
}

private fun Library.channelKey(id:String)=rows("SELECT src,token,epg FROM media WHERE id=?",id).single()

fun Library.guideShift(id:String):Int{
 val c=channelKey(id)
 return rows("SELECT max(s.minutes) FROM epgshift s JOIN media m ON m.src=s.src AND m.token=s.token WHERE s.src=? AND m.epg=?",c[0],c[2]).single()[0].toIntOrNull()?:0
}

/** Moves the stored programmes at once. Channels sharing the guide id move together. */
fun Library.setGuideShift(id:String,minutes:Int){
 val c=channelKey(id)
 val old=guideShift(id)
 writableDatabase.beginTransaction()
 try{
  exec("DELETE FROM epgshift WHERE src=? AND token IN (SELECT token FROM media WHERE src=? AND (epg=? OR id=?))",c[0],c[0],c[2],id)
  if(minutes!=0)exec("INSERT INTO epgshift VALUES(?,?,?)",c[0],c[1],minutes)
  moveGuide(c[0],c[2],minutes-old)
  writableDatabase.setTransactionSuccessful()
 }finally{writableDatabase.endTransaction()}
}

/** Small line for the channel banner: which guide this is and any correction. */
fun Library.guideNote(src:String,epg:String):String{
 val feed=rows("SELECT feed FROM guidefrom WHERE src=? AND epg=?",src,epg).firstOrNull()?.get(0)?:return ""
 val minutes=rows("SELECT max(s.minutes) FROM epgshift s JOIN media m ON m.src=s.src AND m.token=s.token WHERE s.src=? AND m.epg=?",src,epg).single()[0].toIntOrNull()?:0
 return feedLabel(feed)+if(minutes!=0)"  "+shiftText(minutes) else ""
}

val guideTimeTitle get()=tr("Hora de la guía|Guide time|Heure du guide|توقيت الدليل")
val guideSourceTitle get()=tr("Fuente de la guía|Guide source|Source du guide|مصدر الدليل")

fun Main.chooseGuideShift(id:String){
 scope.launch{
  val now=withContext(Dispatchers.IO){db.guideShift(id)}
  menu(guideTimeTitle,guideShifts.map(::shiftText),guideShifts.indexOf(now).coerceAtLeast(0)){
   val minutes=guideShifts[it]
   work{db.setGuideShift(id,minutes)}
  }
 }
}

fun Main.chooseGuideSource(id:String){
 scope.launch{
  val data=withContext(Dispatchers.IO){
   val c=db.rows("SELECT src,token FROM media WHERE id=?",id).single()
   val row=db.rows("SELECT epgAuto,epgMask,coalesce(epgOrder,'') FROM sources WHERE id=?",c[0]).single()
   val feeds=orderedEnabledEpgFeeds(row[0]=="1",row[1].toInt(),row[2],if(row[0]=="1")db.automaticUrl(c[0]) else null).map{it.key}
   val pick=db.rows("SELECT feed FROM epgpick WHERE src=? AND token=?",c[0],c[1]).firstOrNull()?.get(0)
   Triple(c,feeds,pick)
  }
  val (c,feeds,pick)=data
  val names=listOf(tr("Automática (por orden)|Automatic (by order)|Automatique (par ordre)|تلقائي (حسب الترتيب)"))+feeds.map(::feedLabel)
  menu(guideSourceTitle,names,feeds.indexOf(pick)+1){
   work{
    db.exec("DELETE FROM epgpick WHERE src=? AND token=?",c[0],c[1])
    if(it>0)db.exec("INSERT INTO epgpick VALUES(?,?,?)",c[0],c[1],feeds[it-1])
    db.reloadGuides(c[0])
   }
  }
 }
}
