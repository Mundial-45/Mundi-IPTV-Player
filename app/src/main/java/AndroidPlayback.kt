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
 reviveVideoSurface(true)
 if(current!=id){previous=current;current=id}
 inArchive=false
 androidSessionId+=1
 val session=androidSessionId
 playbackJob=scope.launch{
  var screen:VideoView?=null
  fun liveSession()=playbackSessionActive(session,androidSessionId)
  try{
   androidClosing?.join()
   vlcClosing?.join()
   mpvClosing?.join()
   if(!liveSession())return@launch
   val details=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.movie,m.pos FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{it.take(3).map(db::open)+it.drop(3)}
   }?:run{browse();return@launch message(w[41])}
   if(!liveSession())return@launch
   val resume=if(details[3]=="1")resumePoint(details[4].toLong()) else 0L
   var finished=false
   val dialog=ReaderDialog(this@androidPlayback,1)
   dialog.live=details[3]=="0"
   val container=FrameLayout(this@androidPlayback).apply{setBackgroundColor(Color.BLACK);keepScreenOn=enabled("keep")}
   val view=VideoView(this@androidPlayback)
   screen=view
   view.tag="native-playback"
   view.keepScreenOn=enabled("keep")
   view.setZOrderMediaOverlay(false)
   val spinner=ProgressBar(this@androidPlayback)
   container.addView(view,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
   bindGestures(view,view,dialog)
   dialog.spinner=spinner
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   dialog.setContentView(container)
   val controller=MediaController(this@androidPlayback)
   controller.setAnchorView(view)
   controller.setMediaPlayer(view)
   view.setOnClickListener{if(details[3]=="1")dialog.toggleBar() else livePanel()}
   view.setOnLongClickListener{clearBanner();dialog.toggleBar();true}
   dialog.toggleBar={if(dialog.live)dialog.perform(35) else if(controller.isShowing)controller.hide() else controller.show()}
   dialog.toolbarVisible={controller.isShowing}
   dialog.readerAction={action->
    if(liveSession()) when(action){
     9->{if(view.isPlaying)view.pause() else view.start();systemPlayback.update(view.isPlaying,dialog.live)}
     11,12,21,22,39,44->if(view.duration>0){
      val duration=view.duration
      if(action==39)slider(remoteActions[action],(view.currentPosition*100L/duration).toInt()){
       if(dialog.isShowing)view.seekTo((duration*it/100L).toInt())
      }else view.seekTo(if(action==44)0 else (view.currentPosition+jumpMillis(action)).coerceIn(0,duration.toLong()).toInt())
     }else message(w[41])
     16->play(id,forcedEngine=1)
     else->message(w[41])
    }
   }
   val live=details[3]=="0"
   val recovery=if(live)LiveRecovery(this@androidPlayback,dialog,id,attempt) else null
   var buffering=false
   var closed=false
   fun closeNative(){
    if(closed)return
    closed=true
    controller.hide()
    runCatching{view.stopPlayback()}
    view.visibility=View.GONE
    if(alternative===dialog){systemPlayback.close();alternative=null;liveWindow?.dismiss();browse()}
    androidClosing=scope.launch{delay(1)}
   }
   view.setOnInfoListener{_,what,_->
    if(!liveSession())return@setOnInfoListener true
    if(what==701)buffering=true
    if(what==702)buffering=false
    false
   }
   view.setOnPreparedListener{
    if(!liveSession() || alternative!==dialog || !dialog.isShowing)return@setOnPreparedListener
    recovery?.ready()
    if(live)channelBanner(container,id)
    spinner.visibility=View.GONE
    view.visibility=View.VISIBLE
    if(resume>0)view.seekTo(resume.toInt())
    view.start()
    systemPlayback.update(true,live)
    if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
   }
   view.setOnErrorListener{_,what,extra->
    if(!liveSession() || !dialog.isShowing || alternative!==dialog)return@setOnErrorListener true
    if(recovery!=null){recovery.fail("Android · $what / $extra");return@setOnErrorListener true}
    message("Android · $what / $extra")
    dialog.dismiss()
    true
   }
   view.setOnCompletionListener{
    if(!liveSession())return@setOnCompletionListener
    if(recovery!=null)recovery.fail("Android · EOF") else {finished=true;dialog.dismiss()}
   }
   dialog.setOnDismissListener{
    val saved=if(finished)0 else view.currentPosition
    if(!live && (finished || saved>0))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",saved,id)}
    closeNative()
   }
   dialog.playing={liveSession() && view.isPlaying}
   systemPlayback.start(live,1)
   alternative=dialog
   dialog.show()
   view.visibility=View.VISIBLE
   view.requestFocus()
   val headers=mutableMapOf<String,String>()
   headers["User-Agent"]=details[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   recovery?.monitor({!view.isPlaying && !buffering},{
    val pos=view.currentPosition.toLong()
    if(pos>0)pos else if(view.isPlaying)1L else 0L
   })
   if(details[2].isNotBlank())headers["Referer"]=details[2]
   if(liveSession())view.setVideoURI(Uri.parse(details[0]),headers)
  }catch(e:CancellationException){
   runCatching{screen?.stopPlayback()}
   if(alternative==null && player==null && !isFinishing)browse()
   throw e
  }
  catch(e:Exception){alternative?.dismiss();browse();message(w[22]+" · Android")}
 }
}
