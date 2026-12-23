package com.mundi.iptvplayer

import android.app.AlertDialog
import kotlinx.coroutines.*

val epgTitle get()=tr("Fuentes EPG|EPG sources|Sources EPG|مصادر دليل البرامج")
val automaticTitle get()=tr("EPG automática del proveedor|Automatic provider EPG|EPG automatique du fournisseur|دليل المزود التلقائي")

fun Library.automaticUrl(id:String)=if(rows("SELECT direct FROM sources WHERE id=?",id).single()[0]=="0")deriveGuide(secret(id,"addr")) else null
fun Library.automaticFeed(id:String)=if(rows("SELECT epgAuto FROM sources WHERE id=?",id).single()[0]=="1")automaticUrl(id) else null
fun Library.publicFeeds(id:String)=selectedFeeds(rows("SELECT epgMask FROM sources WHERE id=?",id).single()[0].toInt())

fun Main.chooseEpg(back:()->Unit){
 if(restricted()){parental();return}
 scope.launch{
  val sources=withContext(Dispatchers.IO){db.rows("SELECT id,label FROM sources ORDER BY id")}
  if(sources.isEmpty()){message(tr("Añade un proveedor|Add a provider|Ajoutez un fournisseur|أضف مزودًا"));back();return@launch}
  menu(epgTitle,sources.map{it[1]},0,back){epgPicker(sources[it][0]){chooseEpg(back)}}
 }
}

fun Main.epgPicker(id:String,back:()->Unit){
 if(restricted()){parental();return}
 scope.launch{
  val row=withContext(Dispatchers.IO){db.rows("SELECT label,epgAuto,epgMask FROM sources WHERE id=?",id).single()}
  val automatic=withContext(Dispatchers.IO){db.automaticUrl(id)!=null}
  val names=guideFeeds.map{it.first}.toMutableList()
  val flags=guideFeeds.indices.map{row[2].toInt() and (1 shl it)!=0}.toMutableList()
  if(automatic){names.add(0,automaticTitle);flags.add(0,row[1]=="1")}
  AlertDialog.Builder(this@epgPicker).setTitle(epgTitle+" · "+row[0])
   .setMultiChoiceItems(names.toTypedArray(),flags.toBooleanArray()){_,i,on->flags[i]=on}
   .setNegativeButton(android.R.string.cancel){_,_->back()}.setOnCancelListener{back()}
   .setPositiveButton(w[21]){_,_->
    val mask=flags.takeLast(guideFeeds.size).foldIndexed(0){i,n,on->if(on)n or (1 shl i) else n}
    val auto=if(automatic)if(flags.first())1 else 0 else row[1].toInt()
    work{
     db.exec("UPDATE sources SET epgAuto=?,epgMask=? WHERE id=?",auto,mask,id)
     db.reloadGuides(id)
    }
   }.show()
 }
}
