package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.net.Uri
import android.view.*
import android.widget.*
import kotlinx.coroutines.*

val androidLabel=tr("Reproducir con Android|Play with Android|Lire avec Android|تشغيل بواسطة أندرويد")

fun Main.androidPlayback(id:String){
 playbackJob?.cancel()
 release()
 browse()
 current=""
 playbackJob=scope.launch{
  try{
   val details=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.map(db::open)
   }?:return@launch message(w[41])
   val dialog=Dialog(this@androidPlayback,android.R.style.Theme_Material_NoActionBar_Fullscreen)
   val container=FrameLayout(this@androidPlayback).apply{setBackgroundColor(Color.BLACK)}
   val screen=VideoView(this@androidPlayback)
   screen.tag="native-playback"
   val spinner=ProgressBar(this@androidPlayback)
   container.addView(screen,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   dialog.setContentView(container)
   val controller=MediaController(this@androidPlayback)
   controller.setAnchorView(screen)
   screen.setMediaController(controller)
   screen.setOnPreparedListener{
    spinner.visibility=View.GONE
    screen.start()
    if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=? WHERE id=?",System.currentTimeMillis(),id)}
   }
   screen.setOnErrorListener{_,what,extra->
    message("Android · $what / $extra")
    dialog.dismiss()
    true
   }
   screen.setOnCompletionListener{dialog.dismiss()}
   dialog.setOnDismissListener{
    controller.hide()
    screen.stopPlayback()
    if(alternative===dialog)alternative=null
   }
   alternative=dialog
   dialog.show()
   screen.requestFocus()
   val headers=mutableMapOf<String,String>()
   if(details[1].isNotBlank())headers["User-Agent"]=details[1]
   if(details[2].isNotBlank())headers["Referer"]=details[2]
   screen.setVideoURI(Uri.parse(details[0]),headers)
  }catch(e:CancellationException){throw e}
  catch(e:Exception){alternative?.dismiss();message(w[22]+" · Android")}
 }
}
