package com.mundi.iptvplayer

import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlinx.coroutines.*

val epgTitle get()=tr("Fuentes EPG|EPG sources|Sources EPG|مصادر دليل البرامج")
val automaticTitle get()=tr("EPG automática del proveedor|Automatic provider EPG|EPG automatique du fournisseur|دليل المزود التلقائي")
val sourceEpgTitle get()=tr("EPG de la fuente|Source EPG|EPG de la source|دليل المصدر")

fun Library.automaticUrl(id:String)=if(rows("SELECT direct FROM sources WHERE id=?",id).single()[0]=="0")deriveGuide(secret(id,"addr")) else null
fun Library.automaticFeed(id:String)=if(rows("SELECT epgAuto FROM sources WHERE id=?",id).single()[0]=="1")automaticUrl(id) else null
fun Library.publicFeeds(id:String)=selectedFeeds(rows("SELECT epgMask FROM sources WHERE id=?",id).single()[0].toInt())
fun Library.epgOrder(id:String)=rows("SELECT coalesce(epgOrder,'') FROM sources WHERE id=?",id).single()[0]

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
  val row=withContext(Dispatchers.IO){db.rows("SELECT label,epgAuto,epgMask,coalesce(epgOrder,'') FROM sources WHERE id=?",id).single()}
  val keys=normalizeEpgOrder(row[3]).toMutableList()
  val enabled=keys.associateWith{key->
   if(key==epgAutoKey)row[1]=="1" else row[2].toInt() and (1 shl key.toInt())!=0
  }.toMutableMap()
  fun label(key:String)=if(key==epgAutoKey)sourceEpgTitle else guideFeeds[key.toInt()].first
  val hint=tr("El número indica la prioridad. La primera fuente con programas para un canal se conserva; las siguientes solo completan canales sin guía.|The number is the priority. The first source that provides programmes for a channel is kept; later sources only fill channels that still have no guide.|Le numéro indique la priorité. La première source qui fournit des programmes pour une chaîne est conservée ; les suivantes ne complètent que les chaînes encore sans guide.|الرقم يحدد الأولوية. يُحفظ أول مصدر يوفّر برامج للقناة، والمصادر التالية تكمل فقط القنوات التي بلا دليل.")
  val moveUp=tr("Subir|Move up|Monter|أعلى")
  val moveDown=tr("Bajar|Move down|Descendre|أسفل")
  val body=box()
  body.addView(TextView(this@epgPicker).apply{
   text=hint
   textSize=13f
   setPadding(dp(4),0,dp(4),dp(8))
  })
  val list=box()
  val scroll=ScrollView(this@epgPicker).apply{addView(list);isFillViewport=true}
  body.addView(scroll,LinearLayout.LayoutParams(-1,dp(360)))
  fun paint(focusKey:String?=null,focusTag:String?=null){
   list.removeAllViews()
   keys.forEachIndexed{index,key->
    val line=box(false).apply{
     gravity=Gravity.CENTER_VERTICAL
     setPadding(0,dp(2),0,dp(2))
    }
    line.addView(TextView(this@epgPicker).apply{
     text="${index+1}."
     textSize=16f
     gravity=Gravity.CENTER
     minWidth=dp(28)
    })
    val toggle=Button(this@epgPicker).apply{
     tag="toggle"
     text=if(enabled[key]==true)"✓" else ""
     textSize=15f
     isAllCaps=false
     minWidth=0
     minimumWidth=0
     minHeight=0
     minimumHeight=0
     setPadding(0,0,0,0)
     contentDescription=label(key)
     setOnClickListener{
      enabled[key]=enabled[key]!=true
      paint(key,"toggle")
     }
    }
    // Small fixed buttons, so the name keeps its room on a narrow phone.
    line.addView(toggle,LinearLayout.LayoutParams(dp(36),dp(36)))
    line.addView(TextView(this@epgPicker).apply{
     text=label(key)
     textSize=14f
     setPadding(dp(8),0,dp(8),0)
     maxLines=2
    },LinearLayout.LayoutParams(0,-2,1f))
    fun mover(tag:String,symbol:String,delta:Int,enabledMove:Boolean,description:String)=Button(this@epgPicker).apply{
     this.tag=tag
     text=symbol
     textSize=12f
     isAllCaps=false
     // The button style has its own, wider minimum.
     minWidth=0
     minimumWidth=0
     setPadding(0,0,0,0)
     minHeight=0
     minimumHeight=0
     isEnabled=enabledMove
     isFocusable=enabledMove
     alpha=if(enabledMove)1f else 0.35f
     contentDescription=description
     setOnClickListener{
      val target=index+delta
      if(target !in keys.indices)return@setOnClickListener
      keys.add(target,keys.removeAt(index))
      paint(key,tag)
     }
    }
    line.addView(mover("up","▲",-1,index>0,moveUp),LinearLayout.LayoutParams(dp(36),dp(36)))
    line.addView(mover("down","▼",1,index<keys.lastIndex,moveDown),LinearLayout.LayoutParams(dp(36),dp(36)))
    list.addView(line)
    if(key==focusKey){
     val target=line.findViewWithTag<View>(focusTag)?:toggle
     if(target.isEnabled)target.requestFocus() else toggle.requestFocus()
    }
   }
   if(focusKey==null)list.post{list.getChildAt(0)?.findViewWithTag<View>("toggle")?.requestFocus()}
  }
  paint()
  AlertDialog.Builder(this@epgPicker).setTitle(epgTitle+" · "+row[0]).setView(body)
   .setNegativeButton(android.R.string.cancel){_,_->back()}.setOnCancelListener{back()}
   .setPositiveButton(w[21]){_,_->
    val mask=keys.filter{it!=epgAutoKey && enabled[it]==true}.fold(0){n,key->n or (1 shl key.toInt())}
    val auto=if(enabled[epgAutoKey]==true)1 else 0
    val order=encodeEpgOrder(keys)
    work{
     db.exec("UPDATE sources SET epgAuto=?,epgMask=?,epgOrder=? WHERE id=?",auto,mask,order,id)
     db.reloadGuides(id)
    }
   }.show()
 }
}
