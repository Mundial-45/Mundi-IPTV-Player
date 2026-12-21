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
 }
}
fun Library.restore(input:InputStream,password:String,prefs:SharedPreferences){
 Archive.read(input,password){data->
  val edit=prefs.edit().clear().putBoolean("auto",data.readBoolean())
  settings.forEach{key->data.readInt().takeIf{it!=Int.MIN_VALUE}?.let{edit.putInt(key,it)}}
  val db=writableDatabase
  db.beginTransaction()
  try{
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
   require(data.read()==-1)
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
  edit.apply()
 }
}
