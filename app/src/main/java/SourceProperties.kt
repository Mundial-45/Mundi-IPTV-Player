package com.mundi.iptvplayer

import android.app.AlertDialog
import android.net.Uri
import android.view.WindowManager
import android.widget.*
import kotlinx.coroutines.*

val sourceDefaults=linkedMapOf("reader" to -1,"liveEnabled" to 1,"flatList" to 0,"alphabetic" to 0,"minuteShift" to 0,"archiveLimit" to 0,"archiveMode" to 0)
val xmlColumns=listOf("xml","xml2","xml3","xml4","xml5")
val sourceSecrets=listOf("attributes")+xmlColumns.drop(1)
val sourceFields=(sourceDefaults.keys+sourceSecrets).joinToString(",")
val propertiesTitle get()=tr("Propiedades del proveedor|Provider properties|Propriétés du fournisseur|خصائص المزود")
fun resolveReader(forced:Int?,channel:Int,source:Int,profile:Int)=listOfNotNull(forced,channel,source,profile).firstOrNull{it in readerIds}?:0

fun customHeaders(raw:String):Map<String,String>{
 require(raw.length<=4096)
 val result=linkedMapOf<String,String>()
 for(line in raw.lines().filter{it.isNotBlank()}){
  val name=line.substringBefore(':').trim()
  val value=line.substringAfter(':',"").trim()
  require(name.matches(Regex("[A-Za-z0-9_-]+")) && value.isNotEmpty() && value.all{it.code in 32..126})
  require(name.lowercase() !in setOf("host","connection","content-length","transfer-encoding","proxy-authorization","user-agent","referer","upgrade","accept-encoding"))
  require(result.keys.none{it.equals(name,true)})
  result[name]=value
 }
 return result
}
fun Library.secret(id:String,column:String):String{
 require(column in sourceSecrets || column in listOf("xml","agent","ref","addr"))
 return rows("SELECT $column FROM sources WHERE id=?",id).single()[0].takeIf{it.isNotEmpty()}?.let(::open).orEmpty()
}
fun Library.hasGuide(id:String)=automaticFeed(id)!=null || publicFeeds(id).isNotEmpty() || xmlColumns.any{secret(id,it).isNotBlank()}
fun Library.timeOffset(id:String,minutes:Int){
 require(minutes in corrections)
 val sql=writableDatabase
 sql.beginTransactionNonExclusive()
 try{
  val diff=(minutes-rows("SELECT minuteShift FROM sources WHERE id=?",id).single()[0].toInt())*60000L
  exec("UPDATE guide SET beginAt=beginAt+?,finish=finish+? WHERE src=?",diff,diff,id)
  exec("UPDATE sources SET minuteShift=? WHERE id=?",minutes,id)
  sql.setTransactionSuccessful()
 }finally{sql.endTransaction()}
}
private fun Main.sourceWork(next:()->Unit,task:()->Unit){
 scope.launch{
  try{withContext(Dispatchers.IO){task()};refresh()}
  catch(e:CancellationException){throw e}
  catch(e:Exception){message(if(e is SourceError)importReason(e) else w[22])}
  if(!isFinishing && !restricted())next()
 }
}
fun Main.sourceActions(id:String){
 if(restricted()){parental();return}
 scope.launch{
  val s=withContext(Dispatchers.IO){db.rows("SELECT label,enabled,direct FROM sources WHERE id=?",id).firstOrNull()}?:return@launch
  val edit=tr("Editar|Edit|Modifier|تعديل")
  val state=if(s[1]=="1")tr("Desactivar|Disable|Désactiver|تعطيل") else tr("Activar|Enable|Activer|تفعيل")
  val actions=listOf(edit,propertiesTitle,state,w[14])+if(s[2]=="0")listOf(w[12]) else emptyList()
  menu(s[0],actions,back={sources()}){index->
   when(index){
    0->sourceEditor(id,s[0],s[2]=="1")
    1->sourceProperties(id)
    2->sourceWork({sources()}){db.exec("UPDATE sources SET enabled=1-enabled WHERE id=?",id)}
    4->syncSources(listOf(id)){sourceActions(id)}
    3->AlertDialog.Builder(this@sourceActions).setTitle(w[14]+" "+s[0]+"?")
     .setPositiveButton("OK"){_,_->sourceWork({sources()}){
      val sql=db.writableDatabase
      sql.beginTransaction()
      try{
       db.exec("DELETE FROM media WHERE src=?",id)
       db.exec("DELETE FROM guide WHERE src=?",id)
       db.exec("DELETE FROM marks WHERE src=?",id)
       db.exec("DELETE FROM alerts WHERE src=?",id)
       for(table in listOf("epgshift","epgpick","guidefrom"))db.exec("DELETE FROM $table WHERE src=?",id)
       db.exec("DELETE FROM sources WHERE id=?",id)
       sql.setTransactionSuccessful()
      }finally{sql.endTransaction()}
     }}.setNegativeButton(android.R.string.cancel){_,_->sourceActions(id)}.show()
   }
  }
 }
}
private fun Main.sourceEditor(id:String,label:String,direct:Boolean){
 scope.launch{
  val old=withContext(Dispatchers.IO){db.secret(id,"addr")}
  val form=box()
  val name=EditText(this@sourceEditor).apply{setText(label);hint=w[11];setSingleLine()}
  val url=EditText(this@sourceEditor).apply{hint="URL";setSingleLine();setText(old)}
  form.addView(name)
  form.addView(url)
  form.addView(urlVisibility(url))
  url.isEnabled=!old.startsWith("content:")
  val dialog=AlertDialog.Builder(this@sourceEditor).setTitle(label).setView(form)
   .setPositiveButton(w[21]){_,_->
    val value=url.text.toString().trim()
    val title=name.text.toString().trim()
    sourceWork({sourceActions(id)}){
     require(title.isNotEmpty())
     val sameOrigin=Uri.parse(old).let{a->Uri.parse(value).let{b->a.scheme==b.scheme && a.host==b.host && a.port==b.port}}
     if(!sameOrigin && listOf("attributes","agent","ref").any{db.secret(id,it).isNotBlank()})throw SourceError(Issue.HEADER)
     when{
      old==value->db.exec("UPDATE sources SET label=? WHERE id=?",title,id)
      direct->{
       val link=sourceAddress(value,true)
       val sql=db.writableDatabase
       sql.beginTransaction()
       try{
        db.exec("UPDATE sources SET label=?,addr=? WHERE id=?",title,db.seal(link),id)
        db.exec("UPDATE media SET title=?,addr=?,movie=? WHERE src=?",title,db.seal(link),if(vod(link))1 else 0,id)
        sql.setTransactionSuccessful()
       }finally{sql.endTransaction()}
      }
      else->db.load(title,sourceAddress(value),db.secret(id,"agent"),db.secret(id,"ref"),id)
     }
    }
   }.setNegativeButton(android.R.string.cancel){_,_->sourceActions(id)}.setOnCancelListener{sourceActions(id)}.create()
  dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  dialog.show()
 }
}
private fun Main.editSecret(id:String,column:String,title:String,back:()->Unit){
 scope.launch{
  val old=withContext(Dispatchers.IO){db.secret(id,column)}
  val field=EditText(this@editSecret).apply{
   isSaveEnabled=false
   if(column!="attributes")setSingleLine() else {minLines=3;hint="X-Name: value"}
   setText(old)
  }
  val form=box()
  form.addView(field)
  val mask=android.text.method.PasswordTransformationMethod.getInstance()
  field.transformationMethod=mask
  form.addView(CheckBox(this@editSecret).apply{
   text=tr("Mostrar valor|Show value|Afficher la valeur|إظهار القيمة")
   setOnCheckedChangeListener{_,show->field.transformationMethod=if(show)null else mask}
  })
  val dialog=AlertDialog.Builder(this@editSecret).setTitle(title).setView(form).setPositiveButton(w[21]){_,_->
   val value=field.text.toString().trim()
   sourceWork(back){
    when(column){
     in xmlColumns->db.guide(id,if(value==old || value.isBlank())value else sourceAddress(value),xmlColumns.indexOf(column)+1)
     else->{
      require(column in listOf("agent","ref","attributes"))
      if(column=="attributes")customHeaders(value) else require(value.length<=4096 && value.all{it.code in 32..126})
      db.exec("UPDATE sources SET $column=? WHERE id=?",db.seal(value),id)
     }
    }
   }
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.setOnCancelListener{back()}.create()
  dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  dialog.show()
 }
}
fun Main.sourceProperties(id:String,selected:Int=0){
 if(restricted()){parental();return}
 scope.launch{
  val row=withContext(Dispatchers.IO){db.rows("SELECT label,direct,$sourceFields,xml FROM sources WHERE id=?",id).firstOrNull()}?:return@launch
  val values=sourceDefaults.keys.zip(row.drop(2).map{it.toIntOrNull()?:0}).toMap()
  val keys=buildList{
   add("reader")
   if(row[1]=="0")add("refresh")
   addAll(listOf("liveEnabled","archiveLimit","archiveMode","agent","ref"))
   if(row[1]=="0")add("attributes")
   add("connections")
   addAll(listOf("flatList","alphabetic","minuteShift"))
   add("epgSources")
   addAll(xmlColumns)
   add("file")
  }
  val dayOptions=listOf(0,1,2,3,5,7,10,14,30)
  val choices=mapOf("reader" to (listOf(auto)+engines),"archiveLimit" to dayOptions.map{if(it==0)auto else "$it d"},
   "archiveMode" to listOf("M3U · catchup-source",off),"minuteShift" to corrections.map{"$it min"})
  val names=mapOf("epgSources" to epgTitle,"reader" to engineTitle,"liveEnabled" to w[0],"refresh" to w[12],"archiveLimit" to tr("Días de catch-up|Catch-up days|Jours de replay|أيام الإعادة"),
   "archiveMode" to tr("Tipo de catch-up|Catch-up type|Type de replay|نوع الإعادة"),
   "agent" to "HTTP User-Agent","ref" to "HTTP Referer",
   "attributes" to tr("Cabeceras HTTP de lista|Playlist HTTP headers|En-têtes HTTP de liste|ترويسات القائمة"),
   "connections" to tr("Conexiones de reproducción|Playback connections|Connexions de lecture|اتصالات التشغيل"),
   "flatList" to byKey.getValue("plain").title,"alphabetic" to (byKey.getValue("sort").title+" A → Z"),
   "minuteShift" to byKey.getValue("shift").title,"file" to "XMLTV · "+w[9])
  fun title(key:String)=names[key]?:"XMLTV · "+(xmlColumns.indexOf(key)+1)
  fun index(key:String):Int{
   val v=values[key]?:0
   return when(key){"reader"->readerIds.indexOf(v)+1;"minuteShift"->corrections.indexOf(v);"archiveLimit"->dayOptions.indexOf(v);else->v}.coerceAtLeast(0)
  }
  val labels=keys.map{key->
   val list=choices[key]
   when{
    list!=null->title(key)+"\n"+list.getOrElse(index(key)){auto}
    key in values->(if(index(key)==1)"✓   " else "○   ")+title(key)
    key=="connections"->title(key)+"   ·   1"
    key in xmlColumns->title(key)+if(row[if(key=="xml")row.lastIndex else 2+sourceDefaults.size+sourceSecrets.indexOf(key)].isNotEmpty())"   ✓" else ""
    else->title(key)+"   ›"
   }
  }
  menu(propertiesTitle+"\n"+row[0],labels,selected,{sourceActions(id)}){i->
   val key=keys[i]
   val list=choices[key]
   val back={sourceProperties(id,i)}
   fun save(value:Int)=sourceWork(back){
    require(key in sourceDefaults)
    if(key=="minuteShift")db.timeOffset(id,corrections[value])
    else db.exec("UPDATE sources SET $key=? WHERE id=?",when(key){"reader"->readerIds.getOrNull(value-1)?:-1;"archiveLimit"->dayOptions[value];else->value},id)
   }
   when{
    list!=null->menu(title(key),list.mapIndexed{n,v->(if(n==index(key))"✓  " else "○  ")+v},index(key),back){save(it)}
    key in values->save(1-index(key))
    key=="epgSources"->epgPicker(id,back)
    key=="refresh"->syncSources(listOf(id),back)
    key=="connections"->AlertDialog.Builder(this@sourceProperties).setTitle(title(key)).setMessage(tr("Mundi reproduce un canal a la vez. El proveedor puede aplicar otros límites.|Mundi plays one channel at a time. Provider limits may differ.|Mundi lit une chaîne à la fois. Les limites du fournisseur peuvent varier.|يعرض موندي قناة واحدة في كل مرة. قد تختلف حدود المزود.")).setPositiveButton("OK"){_,_->back()}.setOnCancelListener{back()}.show()
    key=="file"->pick(id)
    else->editSecret(id,key,title(key),back)
   }
  }
 }
}
