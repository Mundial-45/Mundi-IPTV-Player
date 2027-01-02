package com.mundi.iptvplayer

import android.content.Context
import android.content.SharedPreferences
import java.io.*
import java.util.zip.*

private val tables=listOf("sources","media","guide","marks","alerts","follows","locks")
private val secretFields=setOf("addr","agent","ref","xml","replay","logo","guideLogo")+sourceSecrets
private const val END=0x4d554e32
private fun DataOutputStream.text(s:String){
 val b=s.toByteArray()
 require(b.size<=4194304)
 writeInt(b.size);write(b)
}
private fun DataInputStream.count(max:Int)=readInt().also{require(it in 0..max)}
private fun DataInputStream.text()=String(ByteArray(count(4194304)).also{readFully(it)},Charsets.UTF_8)
private fun DataOutputStream.preferences(map:Map<String,*>){
 writeInt(map.size)
 for((k,v) in map){
  text(k)
  when(v){
   is String->{writeByte(1);text(v)}
   is Boolean->{writeByte(2);writeBoolean(v)}
   is Int->{writeByte(3);writeInt(v)}
   is Long->{writeByte(4);writeLong(v)}
   is Float->{writeByte(5);writeFloat(v)}
   is Set<*>->{writeByte(6);writeInt(v.size);v.forEach{text(it as String)}}
   else->error("Unsupported preference")
  }
 }
}
private fun DataInputStream.preferences():Map<String,Any> = buildMap{
 repeat(count(100000)){
  val k=text()
  require(!containsKey(k))
  put(k,when(readUnsignedByte()){
   1->text()
   2->readBoolean()
   3->readInt()
   4->readLong()
   5->readFloat()
   6->List(count(100000)){text()}.toSet()
   else->error("Invalid setting")
  })
 }
}
@Suppress("UNCHECKED_CAST")
private fun SharedPreferences.replace(values:Map<String,*>){
 val e=edit().clear()
 for((k,v) in values)when(v){
  is String->e.putString(k,v)
  is Int->e.putInt(k,v)
  is Boolean->e.putBoolean(k,v)
  is Long->e.putLong(k,v)
  is Float->e.putFloat(k,v)
  is Set<*>->e.putStringSet(k,v as Set<String>)
 }
 check(e.commit())
}
private fun profiles(users:Map<String,*>):List<String>{
 val ids=listOf("")+users.keys.filter{it.startsWith("id-")}.sorted()
 require(ids.size<=128 && ids.drop(1).all{it=="id-"+java.util.UUID.fromString(it.drop(3))})
 require((users["active"]?:"") in ids)
 return ids
}
private fun Context.wall(id:String)=File(filesDir,"wall-${id.hashCode()}.jpg")
private val local=setOf("pin","blocked","attempts")
private fun Library.dump(out:DataOutputStream,guide:Boolean){
 val db=writableDatabase
 db.beginTransactionNonExclusive()
 try{
  for(table in tables){
   db.rawQuery("SELECT * FROM $table",null).use{c->
    val cols=c.columnNames
    out.text(table);out.writeInt(cols.size)
    cols.forEach{out.text(it)}
    // The guide is by far the biggest table and every device can download its own.
    while((guide || table!="guide") && c.moveToNext()){
     out.writeBoolean(true)
     for(i in cols.indices){
      val value=c.getString(i)
      out.writeBoolean(value!=null)
      if(value!=null)out.text(if(value.isNotEmpty() && cols[i] in secretFields)open(value) else value)
     }
    }
    out.writeBoolean(false)
   }
  }
  db.setTransactionSuccessful()
 }finally{db.endTransaction()}
}
internal fun Context.writeMundi(file:File,guide:Boolean=true){
 val global=getSharedPreferences("users",0).all-local
 DataOutputStream(BufferedOutputStream(GZIPOutputStream(file.outputStream().buffered()))).use{out->
  out.writeInt(END)
  out.preferences(global)
  for(id in profiles(global)){
   out.text(id)
   out.preferences(getSharedPreferences("ui"+id,0).all-"opt.sleep")
   val image=wall(id)
   val size=if(image.isFile)image.length() else 0L
   require(size<=32L*1024*1024)
   out.writeInt(size.toInt())
   if(size>0)image.inputStream().use{check(it.copyTo(out)==size)}
   Library(this,id).apply{setWriteAheadLoggingEnabled(true)}.use{it.dump(out,guide)}
  }
  out.writeInt(END)
 }
}

private fun Library.readTables(input:DataInputStream){
 val db=writableDatabase
 for(table in tables){
  require(input.text()==table)
  val cols=List(input.count(256)){input.text()}
  val known=db.rawQuery("SELECT * FROM $table LIMIT 0",null).use{it.columnNames.toSet()}
  require(cols.size==known.size && cols.toSet()==known)
  db.execSQL("DELETE FROM $table")
  val sql="INSERT INTO $table("+cols.joinToString()+") VALUES("+cols.joinToString{"?"}+")"
  db.compileStatement(sql).use{stmt->
   while(input.readBoolean()){
    for((i,k) in cols.withIndex()){
     if(!input.readBoolean())stmt.bindNull(i+1) else{
      val v=input.text()
      if(k=="attributes")customHeaders(v)
      stmt.bindString(i+1,if(k in secretFields && v.isNotEmpty())seal(v) else v)
     }
    }
    stmt.executeInsert()
   }
  }
 }
}


internal fun Context.readMundi(file:File){
 val users=getSharedPreferences("users",0)
 val stores=linkedMapOf<SharedPreferences,Map<String,*>>()
 val originals=linkedMapOf<SharedPreferences,Map<String,*>>()
 val pending=mutableListOf<Library>()
 val walls=linkedMapOf<File,File>()
 val previous=linkedMapOf<File,File>()
 var success=false
 try{
  DataInputStream(BufferedInputStream(GZIPInputStream(file.inputStream().buffered()))).use{input->
   require(input.readInt()==END)
   val global=input.preferences()-local
   for(id in profiles(global)){
    require(input.text()==id)
    val prefs=getSharedPreferences("ui"+id,0)
    val values=input.preferences()
    val existing=prefs.all
    for((k,v) in values){
     val old=existing[k]
     require(old==null || old.javaClass==v.javaClass || (old is Set<*> && v is Set<*>))
     if(k.startsWith("opt.") && k.drop(4) in byKey)require(v is Int)
    }
    stores[prefs]=values
    val tmp=File.createTempFile("wall",".tmp",filesDir)
    walls[wall(id)]=tmp
    var left=input.count(32*1024*1024)
    if(left>0)tmp.outputStream().use{out->
     val buf=ByteArray(8192)
     while(left>0){
      val n=minOf(left,buf.size)
      input.readFully(buf,0,n);out.write(buf,0,n);left-=n
     }
    }
    val lib=Library(this,id).apply{setWriteAheadLoggingEnabled(true)}
    lib.writableDatabase.beginTransaction()
    pending.add(lib)
    lib.readTables(input)
   }
   stores[users]=global+users.all.filterKeys{it in local}
   require(input.readInt()==END && input.read()==-1)
  }
  for((dst,tmp) in walls){
   if(dst.exists()){
    val old=File(tmp.path+".old")
    check(dst.renameTo(old))
    previous[dst]=old
   }else previous[dst]=File(tmp.path+".absent")
   if(tmp.length()>0)check(tmp.renameTo(dst))
  }
  for((prefs,values) in stores){
   originals[prefs]=prefs.all
   prefs.replace(values)
  }
  pending.forEach{it.writableDatabase.setTransactionSuccessful()}
  success=true
 }finally{
  pending.asReversed().forEach{lib->lib.use{it.writableDatabase.endTransaction()}}
  if(!success){
   originals.forEach{(p,old)->p.replace(old)}
   previous.forEach{(dst,old)->dst.delete();if(old.exists())old.renameTo(dst)}
  }else previous.values.forEach{it.delete()}
  walls.values.forEach{it.delete()}
 }
}

