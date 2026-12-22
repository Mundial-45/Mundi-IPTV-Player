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
 switchingReader()
 release()
 if(current!=id){previous=current;current=id}
 inArchive=false
 playbackJob=scope.launch{
  try{
   val details=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.movie FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{it.take(3).map(db::open)+it[3]}
   }?:run{browse();return@launch message(w[41])}
   val dialog=ReaderDialog(this@androidPlayback,1)
   val container=FrameLayout(this@androidPlayback).apply{setBackgroundColor(Color.BLACK)}
   val screen=VideoView(this@androidPlayback)
   screen.tag="native-playback"
   val spinner=ProgressBar(this@androidPlayback)
   container.addView(screen,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   dialog.setContentView(container)
   val controller=MediaController(this@androidPlayback)
   controller.setAnchorView(screen)
   controller.setMediaPlayer(screen)
   screen.setOnClickListener{if(details[3]=="1")dialog.toggleBar() else livePanel()}
   screen.setOnLongClickListener{clearBanner();dialog.toggleBar();true}
   dialog.toggleBar={if(controller.isShowing)controller.hide() else controller.show()}
   dialog.toolbarVisible={controller.isShowing}
   dialog.readerAction={action->
    when(action){
     9->if(screen.isPlaying)screen.pause() else screen.start()
     11,12,21,22,39,44->if(screen.duration>0){
      val duration=screen.duration
      if(action==39)slider(remoteActions[action],(screen.currentPosition*100L/duration).toInt()){
       if(dialog.isShowing)screen.seekTo((duration*it/100L).toInt())
      }else screen.seekTo(if(action==44)0 else (screen.currentPosition+jumpMillis(action)).coerceIn(0,duration.toLong()).toInt())
     }else message(w[41])
     16->play(id,forcedEngine=1)
     else->message(w[41])
    }
   }
   val live=details[3]=="0"
   var started=false
   val timeout=Runnable{
    if(!started && dialog.isShowing && alternative===dialog && !switchOnFailure(id,1)){
     message(w[22]+" · Android")
     dialog.dismiss()
    }
   }
   screen.setOnPreparedListener{
    started=true
    if(details[3]!="1")channelBanner(container,id)
    screen.removeCallbacks(timeout)
    spinner.visibility=View.GONE
    screen.start()
    if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=? WHERE id=?",System.currentTimeMillis(),id)}
   }
   screen.setOnErrorListener{_,what,extra->
    screen.removeCallbacks(timeout)
    if(!dialog.isShowing || alternative!==dialog)return@setOnErrorListener true
    if(live && !started && switchOnFailure(id,1))return@setOnErrorListener true
    message("Android · $what / $extra")
    dialog.dismiss()
    true
   }
   screen.setOnCompletionListener{dialog.dismiss()}
   dialog.setOnDismissListener{
    screen.removeCallbacks(timeout)
    controller.hide()
    screen.stopPlayback()
    if(alternative===dialog){alternative=null;liveWindow?.dismiss();browse()}
   }
   alternative=dialog
   dialog.show()
   screen.requestFocus()
   val headers=mutableMapOf<String,String>()
   headers["User-Agent"]=details[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   if(live && enabled("autoReader"))screen.postDelayed(timeout,startupMillis())
   if(details[2].isNotBlank())headers["Referer"]=details[2]
   screen.setVideoURI(Uri.parse(details[0]),headers)
  }catch(e:CancellationException){throw e}
  catch(e:Exception){alternative?.dismiss();browse();message(w[22]+" · Android")}
 }
}
