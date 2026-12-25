package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.net.Uri
import android.view.*
import android.widget.*
import kotlinx.coroutines.*

val androidLabel get()=tr("Reproducir con Android|Play with Android|Lire avec Android|تشغيل بواسطة أندرويد")

fun Main.androidPlayback(id:String,attempt:Int=0){
 playbackJob?.cancel()
 switchingReader()
 release()
 if(current!=id){previous=current;current=id}
 inArchive=false
 playbackJob=scope.launch{
  try{
   val details=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.movie,m.pos FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{it.take(3).map(db::open)+it.drop(3)}
   }?:run{browse();return@launch message(w[41])}
   val resume=if(details[3]=="1")resumePoint(details[4].toLong()) else 0L
   var finished=false
   val dialog=ReaderDialog(this@androidPlayback,1)
   dialog.live=details[3]=="0"
   val container=FrameLayout(this@androidPlayback).apply{setBackgroundColor(Color.BLACK)}
   val screen=VideoView(this@androidPlayback)
   screen.tag="native-playback"
   val spinner=ProgressBar(this@androidPlayback)
   container.addView(screen,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
   bindGestures(screen,screen,dialog)
   dialog.spinner=spinner
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   dialog.setContentView(container)
   val controller=MediaController(this@androidPlayback)
   controller.setAnchorView(screen)
   controller.setMediaPlayer(screen)
   screen.setOnClickListener{if(details[3]=="1")dialog.toggleBar() else livePanel()}
   screen.setOnLongClickListener{clearBanner();dialog.toggleBar();true}
   dialog.toggleBar={if(dialog.live)dialog.perform(35) else if(controller.isShowing)controller.hide() else controller.show()}
   dialog.toolbarVisible={controller.isShowing}
   dialog.readerAction={action->
    when(action){
     9->{if(screen.isPlaying)screen.pause() else screen.start();systemPlayback.update(screen.isPlaying,dialog.live)}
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
   val recovery=if(live)LiveRecovery(this@androidPlayback,dialog,id,attempt) else null
   var buffering=false
   screen.setOnInfoListener{_,what,_->
    if(what==701)buffering=true
    if(what==702)buffering=false
    false
   }
   screen.setOnPreparedListener{
    if(alternative!==dialog || !dialog.isShowing)return@setOnPreparedListener
    recovery?.ready()
    if(live)channelBanner(container,id)
    spinner.visibility=View.GONE
    if(resume>0)screen.seekTo(resume.toInt())
    screen.start()
    systemPlayback.update(true,live)
    if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
   }
   screen.setOnErrorListener{_,what,extra->
    if(!dialog.isShowing || alternative!==dialog)return@setOnErrorListener true
    if(recovery!=null){recovery.fail("Android · $what / $extra");return@setOnErrorListener true}
    message("Android · $what / $extra")
    dialog.dismiss()
    true
   }
   screen.setOnCompletionListener{if(recovery!=null)recovery.fail("Android · EOF") else {finished=true;dialog.dismiss()}}
   dialog.setOnDismissListener{
    controller.hide()
    val saved=if(finished)0 else screen.currentPosition
    if(!live && (finished || saved>0))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",saved,id)}
    screen.stopPlayback()
    if(alternative===dialog){systemPlayback.close();alternative=null;liveWindow?.dismiss();browse()}
   }
   dialog.playing={screen.isPlaying}
   systemPlayback.start(live,1)
   alternative=dialog
   dialog.show()
   screen.requestFocus()
   val headers=mutableMapOf<String,String>()
   headers["User-Agent"]=details[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   recovery?.monitor({!screen.isPlaying && !buffering},{screen.currentPosition.toLong()})
   if(details[2].isNotBlank())headers["Referer"]=details[2]
   screen.setVideoURI(Uri.parse(details[0]),headers)
  }catch(e:CancellationException){if(alternative==null && player==null && !isFinishing)browse();throw e}
  catch(e:Exception){alternative?.dismiss();browse();message(w[22]+" · Android")}
 }
}
