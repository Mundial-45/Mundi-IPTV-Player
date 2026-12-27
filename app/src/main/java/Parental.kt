package com.mundi.iptvplayer

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import kotlinx.coroutines.*
import java.security.MessageDigest

val parentTitle get()=tr("Control parental|Parental control|Contrôle parental|الرقابة الأبوية")
val lockChannel get()=tr("Bloquear o liberar canal|Toggle channel lock|Verrouiller ou libérer la chaîne|قفل أو فتح القناة")
val lockGenre get()=tr("Bloquear o liberar categoría|Toggle category lock|Verrouiller ou libérer le groupe|قفل أو فتح الفئة")
val lockedFilter=""" AND NOT EXISTS(SELECT 1 FROM locks l WHERE l.kind='item' AND l.value=m.token)
 AND NOT EXISTS(SELECT 1 FROM locks l WHERE l.kind='group' AND l.value=m.genre)
 AND NOT(lower(m.title||' '||m.genre) LIKE '%adult%' OR m.title||m.genre LIKE '%18+%' OR lower(m.title||m.genre) LIKE '%xxx%')"""
fun Main.restricted()=users.contains("pin") && !unlocked
fun Main.limitSql():String{
 val adult=if(restricted())lockedFilter else if(enabled("adult"))" AND NOT(lower(m.title||' '||m.genre) LIKE '%adult%' OR m.title||m.genre LIKE '%18+%' OR lower(m.title||m.genre) LIKE '%xxx%')" else ""
 val affix=prefs.getString("removeAffix","").orEmpty()
 val pattern=android.database.DatabaseUtils.sqlEscapeString(affix)
 val filter=if(affix.isEmpty())"" else " AND substr(m.title,1,length($pattern))!=$pattern AND substr(m.title,-length($pattern))!=$pattern"
 return " AND instr(m.title,'$CHANNEL_SEPARATOR')=0 AND (s.liveEnabled=1 OR m.movie=1)"+adult+filter+channelFilters(enabled("preferHD"),enabled("hideDelayed"),enabled("hideEvents"),guideTime(),restricted())+if(enabled("hideSD"))" AND upper(' '||m.title||' ') NOT LIKE '% SD %'" else ""
}
fun Main.lockNow(){
 unlocked=false
 playbackJob?.cancel()
 tune?.cancel()
 release()
 current=""
 previous=""
 items=emptyList()
 list.adapter=null
 panel.visibility=android.view.View.VISIBLE
 panel.layoutParams=android.widget.FrameLayout.LayoutParams(-1,-1)
 genre=""
 search=""
 select(0)
}
fun Main.askCode(create:Boolean,done:(String)->Unit){
 val fields=box()
 fun input()=EditText(this).apply{
  hint="PIN · 4–12"
  inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
  isSaveEnabled=false
  fields.addView(this,LinearLayout.LayoutParams(-1,-2))
 }
 val first=input()
 val second=if(create)input() else null
 AlertDialog.Builder(this).setTitle(parentTitle).setView(fields).setPositiveButton("OK"){_,_->
  val value=first.text.toString()
  if(!value.matches(Regex("[0-9]{4,12}")) || (second!=null && value!=second.text.toString()))message(w[22])
  else done(value)
 }.setNegativeButton(android.R.string.cancel,null).show()
}
fun Main.parental(afterUnlock:(()->Unit)?=null){
 if(!users.contains("pin")){
  askCode(true){value->
   scope.launch{
    val encrypted=withContext(Dispatchers.IO){db.seal(value)}
    users.edit().putString("pin",encrypted).apply()
    lockNow()
   }
  }
 }else if(restricted()){
  if(users.getLong("blocked",0)>System.currentTimeMillis()){message("PIN · 60 s");return}
  askCode(false){value->
   scope.launch{
    val stored=users.getString("pin","").orEmpty()
    val ok=withContext(Dispatchers.IO){runCatching{MessageDigest.isEqual(db.open(stored).toByteArray(),value.toByteArray())}.getOrDefault(false)}
    if(ok){
     users.edit().remove("attempts").remove("blocked").apply()
     unlocked=true
     refresh()
     message("🔓")
     afterUnlock?.invoke()
    }else{
     val n=users.getInt("attempts",0)+1
     val edit=users.edit().putInt("attempts",n%5)
     if(n>=5)edit.putLong("blocked",System.currentTimeMillis()+60000)
     edit.apply()
     message(w[22])
    }
   }
  }
 }else menu(parentTitle,listOf("🔒",w[14]+" PIN",w[15]+" PIN")){
  when(it){
   0->lockNow()
   1->{users.edit().remove("pin").apply();unlocked=false;refresh()}
   2->askCode(true){value->scope.launch{
    val encrypted=withContext(Dispatchers.IO){db.seal(value)}
    users.edit().putString("pin",encrypted).apply()
    lockNow()
   }}
  }
 }
}
fun Main.toggleLock(row:Row,group:Boolean){
 if(!unlocked || !users.contains("pin")){parental();return}
 if(group && row[2].isBlank()){message(w[41]);return}
 scope.launch{
  val on=withContext(Dispatchers.IO){
   val kind=if(group)"group" else "item"
   val value=if(group)row[2] else db.rows("SELECT token FROM media WHERE id=?",row[0]).firstOrNull()?.first()?:return@withContext false
   val add=db.rows("SELECT 1 FROM locks WHERE kind=? AND value=?",kind,value).isEmpty()
   db.exec(if(add)"INSERT INTO locks VALUES(?,?)" else "DELETE FROM locks WHERE kind=? AND value=?",kind,value)
   add
  }
  message(if(on)"🔒" else "🔓")
 }
}
