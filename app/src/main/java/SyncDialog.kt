package com.mundi.iptvplayer

import android.app.AlertDialog
import kotlinx.coroutines.*

/** Updates sources while showing how many entries were read, then confirms the totals. */
internal fun Main.syncSources(ids:List<String>,done:()->Unit){
 val title=tr("Actualizando fuente|Updating source|Mise à jour de la source|تحديث المصدر")
 val entries=tr("entradas leídas|entries read|entrées lues|عناصر مقروءة")
 val dialog=AlertDialog.Builder(this).setTitle(title).setMessage(w[40]).setCancelable(false).create()
 dialog.show()
 scope.launch{
  val result=try{
   val totals=withContext(Dispatchers.IO){
    var total=0
    var movies=0
    var updated=0
    for(id in ids){
     val row=db.rows("SELECT label FROM sources WHERE id=?",id).firstOrNull()?:continue
     val counts=db.load(row[0],db.secret(id,"addr"),db.secret(id,"agent"),db.secret(id,"ref"),id,progress={n->
      runOnUiThread{dialog.setMessage(row[0]+"\n"+n+" "+entries)}
     })
     total+=counts.first
     movies+=counts.second
     updated++
    }
    if(updated==0)throw SourceError(Issue.EMPTY)
    total to movies
   }
   refresh()
   logos.prefetch()
   "✓ "+w[0]+": "+(totals.first-totals.second)+"\nVOD: "+totals.second
  }catch(e:CancellationException){throw e}
  catch(e:Exception){if(e is SourceError)importReason(e) else w[22]+" · "+e.javaClass.simpleName}
  if(isFinishing)return@launch
  dialog.dismiss()
  AlertDialog.Builder(this@syncSources).setMessage(result)
   .setPositiveButton("OK",null).setOnDismissListener{if(!restricted())done()}.show()
 }
}
