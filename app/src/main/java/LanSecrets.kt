package com.mundi.iptvplayer

import android.content.Context
import java.io.*

/*
 * What the exported backup file leaves out: Freebox access, the IKEv2 account and the athan settings.
 * It only travels from device to device, inside the encrypted transfer, never as a file to keep.
 * OpenVPN is not copied: its profile belongs to the OpenVPN app of each device.
 */
private const val MARK=0x4d554e53
// Values the screens keep sealed with a key of this device: opened here and sealed again there.
private val sealedFreebox=setOf("config","host","port","user","password","shortcuts","marks","progress","uid")
private val sealedVpn=setOf("user","pass")

private fun DataOutputStream.text(value:String){val bytes=value.toByteArray();writeInt(bytes.size);write(bytes)}
private fun DataInputStream.count(max:Int)=readInt().also{if(it !in 0..max)throw IOException("size")}
private fun DataInputStream.text()=String(ByteArray(count(4_194_304)).also{readFully(it)},Charsets.UTF_8)

private class Store(val name:String,val profile:String,val values:List<Triple<String,Any,Boolean>>)

private fun Context.collect(name:String,profile:String,sealed:Set<String>,skip:Set<String>):Store{
 val all=getSharedPreferences(name,0).all
 val db=Library(applicationContext,profile)
 try{
  return Store(name,profile,all.entries.mapNotNull{(key,value)->
   if(key in skip || value==null)null
   else if(key in sealed)Triple(key,db.open(value as String),true)
   else Triple(key,value,false)
  })
 }finally{db.close()}
}

private fun Context.stores():List<Store>{
 val users=getSharedPreferences("users",0).all.keys.filter{it.startsWith("id-")}
 val boxes=(listOf("")+users).map{collect("freebox$it",it,sealedFreebox,emptySet())}
 // The pinned address and the server in use are found again by each device.
 val temporary=setOf("index","pin","pinHost","recover","seen")+
  if(Ikev2Store.mode(this)==Ikev2Store.MODE_OPENVPN)setOf("mode") else emptySet()
 return (boxes+collect("ikev2","",sealedVpn,temporary)+collect("athan","",emptySet(),emptySet())).filter{it.values.isNotEmpty()}
}

/** The secrets followed by the ordinary backup. */
internal fun Context.writeEverything(file:File){
 val backup=File.createTempFile("mundi-",".copy",cacheDir)
 try{
  writeMundi(backup,guide=false)
  val stores=stores()
  DataOutputStream(BufferedOutputStream(file.outputStream())).use{out->
   out.writeInt(MARK);out.writeInt(stores.size)
   for(store in stores){
    out.text(store.name);out.text(store.profile);out.writeInt(store.values.size)
    for((key,value,sealed) in store.values){
     out.text(key);out.writeBoolean(sealed)
     when(value){
      is String->{out.writeByte(1);out.text(value)}
      is Boolean->{out.writeByte(2);out.writeBoolean(value)}
      is Int->{out.writeByte(3);out.writeInt(value)}
      is Long->{out.writeByte(4);out.writeLong(value)}
      else->throw IOException("type")
     }
    }
   }
   backup.inputStream().use{it.copyTo(out)}
  }
 }finally{backup.delete()}
}

internal fun Context.readEverything(file:File){
 val backup=File.createTempFile("mundi-",".copy",cacheDir)
 try{
  val stores=DataInputStream(BufferedInputStream(file.inputStream())).use{input->
   if(input.readInt()!=MARK)throw IOException("version")
   val read=List(input.count(1000)){
    val name=input.text()
    if(name!="ikev2" && name!="athan" && !name.startsWith("freebox"))throw IOException("store")
    val profile=input.text()
    Store(name,profile,List(input.count(1000)){
     val key=input.text()
     val sealed=input.readBoolean()
     val value:Any=when(input.readByte().toInt()){
      1->input.text()
      2->input.readBoolean()
      3->input.readInt()
      4->input.readLong()
      else->throw IOException("type")
     }
     Triple(key,value,sealed)
    })
   }
   backup.outputStream().use{input.copyTo(it)}
   read
  }
  readMundi(backup)
  for(store in stores){
   val db=Library(applicationContext,store.profile)
   try{
    val edit=getSharedPreferences(store.name,0).edit()
    // Freebox settings are replaced whole; the VPN keeps what this device found out itself.
    if(store.name.startsWith("freebox"))edit.clear()
    for((key,value,sealed) in store.values)when(value){
     is String->edit.putString(key,if(sealed)db.seal(value) else value)
     is Boolean->edit.putBoolean(key,value)
     is Int->edit.putInt(key,value)
     is Long->edit.putLong(key,value)
    }
    if(store.name=="ikev2")edit.remove("index").remove("pin").remove("pinHost")
    edit.commit()
   }finally{db.close()}
  }
 }finally{backup.delete()}
}
