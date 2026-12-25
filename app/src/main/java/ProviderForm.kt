package com.mundi.iptvplayer

import android.app.AlertDialog
import android.net.Uri
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.*
import kotlinx.coroutines.*

fun Main.urlVisibility(field:EditText):CheckBox{
 field.inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
 field.isSaveEnabled=false
 field.transformationMethod=PasswordTransformationMethod.getInstance()
 return CheckBox(this).apply{
  text=tr("Mostrar URL|Show URL|Afficher l’URL|إظهار الرابط")
  setOnCheckedChangeListener{_,show->
   val cursor=field.selectionEnd
   field.transformationMethod=if(show)null else PasswordTransformationMethod.getInstance()
   field.setSelection(cursor.coerceIn(0,field.length()))
  }
 }
}

fun Main.providerForm(kind:Int,prefill:String=""){
 val body=box()
 val scroll=ScrollView(this).apply{addView(body)}
 val advanced=box().apply{visibility=View.GONE}
 fun field(label:String,parent:LinearLayout=body)=EditText(this).apply{
  hint=label
  setSingleLine()
  isSaveEnabled=false
  parent.addView(this)
 }
 val name=field(w[11])
 val address=field(if(kind>=3)"URL · https://…:8080" else "URL · https://…")
 body.addView(urlVisibility(address))
 if(prefill.isNotBlank())address.setText(prefill)
 val user=if(kind>=3)field(w[39])else null
 val password=if(kind>=3)field(w[38]).apply{inputType=129}else null
 body.addView(CheckBox(this).apply{
  text=tr("Ajustes avanzados|Advanced settings|Réglages avancés|إعدادات متقدمة")
  setOnCheckedChangeListener{_,visible->advanced.visibility=if(visible)View.VISIBLE else View.GONE}
 })
 body.addView(advanced)
 val automatic=CheckBox(this).apply{text=automaticTitle;isChecked=true}
 if(kind in listOf(0,3,4))advanced.addView(automatic)
 val agent=field("User-Agent",advanced)
 val referer=field("Referer",advanced)
 val feedback=TextView(this).apply{
  textSize=16f
  setTextColor(mint)
  setPadding(dp(8),dp(6),dp(8),dp(6))
  accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
 }
 body.addView(feedback)
 val dialog=AlertDialog.Builder(this).setTitle(when(kind){0->"M3U / M3U8";2->w[10];else->"Xtream"})
  .setView(scroll).setPositiveButton(w[21],null).setNegativeButton(android.R.string.cancel,null).show()
 val save=dialog.getButton(AlertDialog.BUTTON_POSITIVE)
 val cancel=dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
 fun busy(value:Boolean){
  save.isEnabled=!value
  cancel.isEnabled=!value
  dialog.setCancelable(!value)
  for(f in listOfNotNull(name,address,user,password,agent,referer))f.isEnabled=!value
 }
 save.setOnClickListener{
  val label=name.text.toString().trim().ifEmpty{"IPTV"}
  val input=address.text.toString()
  val account=user?.text?.toString()?.trim().orEmpty()
  val secret=password?.text?.toString().orEmpty()
  val ua=agent.text.toString().trim()
  val ref=referer.text.toString().trim()
  val autoGuide=automatic.isChecked
  var sourceId=""
  busy(true)
  feedback.text=w[40]
  scope.launch{
   try{
    val (total,movies)=withContext(Dispatchers.IO){
     val base=sourceAddress(input,kind==2)
     if(kind>=3 && (account.isEmpty() || secret.isEmpty()))throw SourceError(Issue.ACCOUNT)
     if((ua+ref).any{it.isISOControl()})throw SourceError(Issue.HEADER)
     val url=when(kind){
      3->base.trimEnd('/')+"/get.php?username="+Uri.encode(account)+"&password="+Uri.encode(secret)+"&type=m3u_plus&output=ts"
      4,5->Xtream(base,account,secret).api+"&catalog="+if(kind==4)"live" else "vod"
      else->base
     }
     db.load(label,url,ua,ref,direct=kind==2,autoGuide=autoGuide,progress={n->
      runOnUiThread{feedback.text=n.toString()+" "+tr("entradas leídas|entries read|entrées lues|عناصر مقروءة")}
     },created={sourceId=it})
    }
    dialog.dismiss()
    logos.prefetch()
    select(if(total==movies)1 else 0)
    AlertDialog.Builder(this@providerForm).setMessage("✓ "+w[0]+": "+(total-movies)+"\nVOD: "+movies)
     .setPositiveButton("OK",null).show()
    if(total>movies && kind in listOf(0,3,4) && autoGuide)scope.launch{
     try{if(withContext(Dispatchers.IO){db.automaticFeed(sourceId)!=null}){withContext(Dispatchers.IO){db.reloadGuides(sourceId)};refresh()}}
     catch(e:CancellationException){throw e}
     catch(e:Exception){message(epgTitle+" · "+w[22])}
    }
   }catch(e:CancellationException){throw e}
   catch(e:Exception){
    busy(false)
    feedback.text=importReason(e)
    scroll.post{scroll.fullScroll(View.FOCUS_DOWN)}
   }
  }
 }
}
