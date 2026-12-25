package com.mundi.iptvplayer

import android.content.SharedPreferences
import java.io.*

private val columns=listOf(
 "sources" to "id,label,addr,agent,ref,enabled,direct,xml",
 "media" to "id,src,title,genre,epg,addr,movie,fav,seen,pos,tone,hidden,token",
 "guide" to "src,epg,beginAt,finish,title,details"
)
private val settings=listOf("tone","balance","ratio","size")+(0..9).map{"eq$it"}
fun Library.export(output:OutputStream,password:String,prefs:SharedPreferences){
 Archive.write(output,password){out->
  out.writeBoolean(prefs.getBoolean("auto",false))
  settings.forEach{out.writeInt(prefs.getInt(it,Int.MIN_VALUE))}
  for((table,fields) in columns){
   readableDatabase.rawQuery("SELECT $fields FROM $table",null).use{c->
    while(c.moveToNext()){
     out.writeBoolean(true)
     for(i in 0 until c.columnCount){
      val value=c.getString(i).orEmpty()
      out.writeUTF(if(value.isEmpty() && c.getColumnName(i)=="xml")"" else if(c.getColumnName(i) in listOf("addr","agent","ref","xml"))open(value) else value)
     }
    }
    out.writeBoolean(false)
   }
  }
  // Appendix after original tables. Backups without it retain their old defaults.
  out.writeByte(6)
  val extra=options.filter{it.key!="sleep"}
  out.writeInt(extra.size)
  extra.forEach{
   out.writeUTF(it.key)
   out.writeInt(storedChoice(it.key,choice(it.key,prefs.getInt("opt."+it.key,-1))))
  }
  out.writeInt(prefs.getInt("hours",0))
  readableDatabase.rawQuery("SELECT id,channelNo,customEpg,customGenre,replay FROM media WHERE channelNo IS NOT NULL OR customEpg=1 OR customGenre=1 OR length(replay)>0",null).use{c->
   while(c.moveToNext()){
    out.writeBoolean(true)
    out.writeLong(c.getLong(0))
    out.writeInt(c.getInt(1))
    out.writeBoolean(c.getInt(2)==1)
    out.writeBoolean(c.getInt(3)==1)
    out.writeUTF(c.getString(4).orEmpty().let{if(it.isEmpty())"" else open(it)})
   }
   out.writeBoolean(false)
  }
  readableDatabase.rawQuery("SELECT id,ordinal FROM media WHERE ordinal IS NOT NULL",null).use{c->
   while(c.moveToNext()){
    out.writeBoolean(true)
    out.writeLong(c.getLong(0))
    out.writeLong(c.getLong(1))
   }
   out.writeBoolean(false)
  }
  for(row in rows("SELECT id,$sourceFields FROM sources")){
   out.writeBoolean(true)
   out.writeLong(row.first().toLong())
   row.drop(1).forEachIndexed{i,v->out.writeUTF(if(i>=sourceDefaults.size && v.isNotEmpty())open(v) else v)}
  }
  out.writeBoolean(false)
  readableDatabase.rawQuery("SELECT src,token,stamp,title,saved,seen,pos FROM marks",null).use{c->
   while(c.moveToNext()){
    out.writeBoolean(true)
    repeat(7){out.writeUTF(c.getString(it))}
   }
  }
  out.writeBoolean(false)
  rows("SELECT title FROM follows").forEach{out.writeBoolean(true);out.writeUTF(it[0])}
  out.writeBoolean(false)
  for(row in rows("SELECT id,epgMask,epgAuto FROM sources")){
   out.writeBoolean(true);out.writeLong(row[0].toLong());out.writeInt(row[1].toInt());out.writeBoolean(row[2]=="1")
  }
  out.writeBoolean(false)
  for(row in rows("SELECT id,coalesce(epgOrder,'') FROM sources")){
   out.writeBoolean(true);out.writeLong(row[0].toLong());out.writeUTF(row[1])
  }
  out.writeBoolean(false)
 }
}
fun Library.restore(input:InputStream,password:String,prefs:SharedPreferences){
 Archive.read(input,password){data->
  val edit=prefs.edit().clear().putBoolean("auto",data.readBoolean())
  settings.forEach{key->data.readInt().takeIf{it!=Int.MIN_VALUE}?.let{edit.putInt(key,it)}}
  val db=writableDatabase
  db.beginTransaction()
  try{
   exec("DELETE FROM marks")
   exec("DELETE FROM alerts")
   exec("DELETE FROM follows")
   for((table,fields) in columns){
    val keys=fields.split(',')
    exec("DELETE FROM $table")
    val placeholders=keys.joinToString(","){"?"}
    db.compileStatement("INSERT INTO $table($fields) VALUES($placeholders)").use{stmt->
     while(data.readBoolean()){
      keys.forEachIndexed{i,k->
       val value=data.readUTF()
       stmt.bindString(i+1,if(value.isEmpty() && k=="xml")"" else if(k in listOf("addr","agent","ref","xml"))seal(value) else value)
      }
      stmt.executeInsert()
     }
    }
   }
   val extension=data.read()
   if(extension!=-1){
    require(extension in 1..6)
    val count=data.readInt()
    require(count in 0..500)
    repeat(count){
     val key=data.readUTF()
     val value=data.readInt()
     if(key in byKey && key!="sleep")edit.putInt("opt.$key",storedChoice(key,choice(key,value)))
    }
    val hours=data.readInt()
    if(hours in listOf(0,6,12,18,24,48))edit.putInt("hours",hours)
    while(data.readBoolean()){
     val id=data.readLong()
     val n=data.readInt()
     val epg=if(data.readBoolean())1 else 0
     val genre=if(data.readBoolean())1 else 0
     val template=data.readUTF()
     exec("UPDATE media SET channelNo=nullif(?,0),customEpg=?,customGenre=?,replay=? WHERE id=?",n,epg,genre,if(template.isEmpty())"" else seal(template),id)
    }
    if(extension>=2)while(data.readBoolean()){
     val id=data.readLong()
     exec("UPDATE media SET ordinal=? WHERE id=?",data.readLong(),id)
    }
    if(extension>=3)while(data.readBoolean()){
     val id=data.readLong()
     for(key in sourceDefaults.keys)exec("UPDATE sources SET $key=? WHERE id=?",data.readUTF().toInt(),id)
     for(key in sourceSecrets){
      val value=data.readUTF()
      if(key=="attributes")customHeaders(value)
      if(value.isNotEmpty())exec("UPDATE sources SET $key=? WHERE id=?",seal(value),id)
     }
    }
    if(extension>=4){
     while(data.readBoolean()){
      val values=Array(7){data.readUTF()}
      exec("INSERT INTO marks(src,token,stamp,title,saved,seen,pos) VALUES(?,?,?,?,?,?,?)",*values)
     }
     while(data.readBoolean())exec("INSERT INTO follows(title) VALUES(?)",data.readUTF())
    }
    if(extension>=5)while(data.readBoolean()){
     val id=data.readLong()
     exec("UPDATE sources SET epgMask=?,epgAuto=? WHERE id=?",data.readInt(),if(data.readBoolean())1 else 0,id)
    }
    if(extension>=6)while(data.readBoolean()){
     val id=data.readLong()
     exec("UPDATE sources SET epgOrder=? WHERE id=?",encodeEpgOrder(normalizeEpgOrder(data.readUTF())),id)
    }
    require(data.read()==-1)
   }
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  edit.apply()
 }
}
