package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.net.Uri
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VLC
import org.videolan.libvlc.util.VLCVideoLayout

val engineTitle get()=tr("Lector interno|Internal player|Lecteur interne|المشغل الداخلي")

val vlcLabel get()=tr("Reproducir con VLC|Play with VLC|Lire avec VLC|تشغيل بواسطة VLC")
fun Main.chooseEngine(id:String){
 val selected=if(enabled("rememberEngine"))readerIds.indexOf(prefs.getInt("reader.$id",-1)) else -1
 menu(engineTitle,engines+tr("Heredar del proveedor|Inherit provider|Hériter du fournisseur|اتبع المزود"),if(selected in engines.indices)selected else engines.size){i->
  val edit=prefs.edit()
  if(i==engines.size || !enabled("rememberEngine"))edit.remove("reader.$id") else edit.putInt("reader.$id",readerIds[i])
  edit.apply()
  if(i==engines.size)play(id) else play(id,forcedEngine=readerIds[i])
 }
}
fun Main.vlcPlayback(id:String,attempt:Int=0){
 playbackJob?.cancel()
 switchingReader()
 release()
 reviveVideoSurface(true)
 if(current!=id){previous=current;current=id}
 inArchive=false
 vlcSessionId+=1
 val session=vlcSessionId
 playbackJob=scope.launch{
  var core:LibVLC?=null
  var reader:VLC?=null
  var closed=false
  var position=0L
  var isMovie=false
  var finished=false
  val dialog=ReaderDialog(this@vlcPlayback,2)
  fun liveSession()=playbackSessionActive(session,vlcSessionId,closed)
  fun close(){
   if(closed)return
   closed=true
   if(alternative===dialog){systemPlayback.close();alternative=null;liveWindow?.dismiss();browse()}
   if(vlcPlayer===reader)vlcPlayer=null
   val p=reader
   val lib=core
   p?.setEventListener(null)
   // Keep the window alive until the native video output has stopped.
   dialog.setOnDismissListener(null)
   dialog.setCancelable(false)
   if(isMovie && position>0){
    val saved=if(finished)0L else position
    scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",saved,id)}
   }
   if(p!=null || lib!=null)vlcClosing=scope.launch(Dispatchers.Main.immediate+NonCancellable){
    runCatching{p?.detachViews()}
    withContext(Dispatchers.IO){
     runCatching{p?.stop()}
     runCatching{p?.release()}
     runCatching{lib?.release()}
    }
    if(dialog.isShowing)dialog.dismiss()
   }else if(dialog.isShowing)dialog.dismiss()
  }
  try{
   vlcClosing?.join()
   mpvClosing?.join()
   androidClosing?.join()
   if(!playbackSessionActive(session,vlcSessionId))return@launch
   val row=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.movie,m.pos FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{r->r.take(3).map(db::open)+r.drop(3)}
   }?:run{browse();return@launch message(w[41])}
   val uri=Uri.parse(if(row[3]=="0" && opt("streamFormat")==1)hlsForm(row[0]) else row[0])
   require(uri.scheme?.lowercase() in listOf("https","http","rtsp","rtmp","udp","rtp"))
   isMovie=row[3]=="1"
   val resume=if(isMovie)resumePoint(row[4].toLong()) else 0L
   dialog.live=!isMovie
   val container=FrameLayout(this@vlcPlayback).apply{setBackgroundColor(Color.BLACK);keepScreenOn=enabled("keep")}
   val output=VLCVideoLayout(this@vlcPlayback)
   val spinner=ProgressBar(this@vlcPlayback)
   container.addView(output,FrameLayout.LayoutParams(-1,-1))
   bindGestures(output,output,dialog)
   dialog.spinner=spinner
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   val manager=getSystemService(android.app.ActivityManager::class.java)
   val ram=android.app.ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
   val low=manager.isLowRamDevice || ram.totalMem<=2147483648L
   val cache=bufferSeconds[opt(if(isMovie && opt("vodBuffer")!=0)"vodBuffer" else "buffer")]
   val cacheMs=vlcCacheMs(cache,!isMovie,low)
   val args=ArrayList(vlcLiveOptions(cacheMs,!isMovie,enabled("software") || attempt>0,opt("vlcQuality")))
   val lib=LibVLC(applicationContext,args)
   core=lib
   val ua=row[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   lib.setUserAgent("Mundi",ua)
   val p=VLC(lib)
   dialog.resolution={if(liveSession())p.currentVideoTrack?.let{resolutionText(it.width,it.height)}.orEmpty() else ""}
   reader=p
   vlcPlayer=p
   val strip=box(false)
   val bar=HorizontalScrollView(this@vlcPlayback).apply{
    setBackgroundColor(0xbb071421.toInt())
    visibility=View.GONE
    addView(strip)
   }
   container.addView(bar,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
   fun togglePlayback(){if(p.isPlaying)p.pause() else p.play()}
   fun seek(delta:Long){if(p.isSeekable)p.setTime((p.time+delta).coerceAtLeast(0)) else message(w[41])}
   fun tracks(audio:Boolean){
    val list=(if(audio)p.audioTracks else p.spuTracks)?.toList().orEmpty()
    if(list.isEmpty())return message(w[41])
    menu(if(audio)w[6] else "CC",list.map{it.name?:"#${it.id}"}){i->
     if(!closed){if(audio)p.setAudioTrack(list[i].id) else p.setSpuTrack(list[i].id)}
    }
   }
   if(isMovie){
   strip.addView(tab("▶ / Ⅱ"){togglePlayback()})
   strip.addView(tab("−10 s"){seek(-10000)})
   strip.addView(tab("+10 s"){seek(10000)})
   }
   strip.addView(tab(w[6]){tracks(true)})
   strip.addView(tab("CC"){tracks(false)})
   strip.addView(tab(w[36]){
    val scales=VLC.ScaleType.values()
    menu(w[36],scales.map{it.name.removePrefix("SURFACE_")}){if(!closed)p.videoScale=scales[it]}
   })
   strip.addView(tab(equalizerTitle){
    readerEq(dialog){tone->
     check(liveSession())
     val eq=if(tone==presets.first())null else VLC.Equalizer.create().apply{
      check(setPreAmp(tone.headroom().toFloat()))
      for(i in 0 until VLC.Equalizer.getBandCount())check(setAmp(i,tone.gainAt(VLC.Equalizer.getBandFrequency(i)).toFloat()))
     }
     check(p.setEqualizer(eq))
    }
   })
   strip.addView(tab(engineTitle){chooseEngine(id)})
   strip.addView(tab("×"){dialog.dismiss()})
   fun toolbar(){
    bar.visibility=if(bar.isShown)View.GONE else View.VISIBLE
    if(bar.isShown)strip.getChildAt(0).requestFocus()
   }
   output.setOnClickListener{if(isMovie)toolbar() else livePanel()}
   output.setOnLongClickListener{clearBanner();toolbar();true}
   dialog.setContentView(container)
   dialog.beforeSwitch={close()}
   dialog.setOnDismissListener{close()}
   dialog.toolbarStrip=strip
   dialog.toolbarVisible={bar.isShown}
   dialog.toggleBar={toolbar()}
   dialog.readerAction={action->
    when(action){
     9->togglePlayback()
     11,12,21,22->seek(jumpMillis(action))
     16->play(id,forcedEngine=2)
     29->strip.getChildAt(if(isMovie)5 else 2).performClick()
     30,31->tracks(action==30)
     39->if(p.isSeekable && p.length>0)slider(remoteActions[action],(p.position*100).toInt()){if(!closed)p.position=it/100f} else message(w[41])
     44->if(p.isSeekable)p.setTime(0) else message(w[41])
     else->message(w[41])
    }
   }
   dialog.playing={p.isPlaying}
   systemPlayback.start(!isMovie,2)
   alternative=dialog
   dialog.show()
   p.attachViews(output,null,true,false)
   val recovery=if(isMovie)null else LiveRecovery(this@vlcPlayback,dialog,id,attempt)
   var paused=false
   recovery?.monitor({paused},{
    val pictures=runCatching{p.media?.stats?.displayedPictures?.toLong()?:-1L}.getOrDefault(-1L)
    if(pictures>0)pictures else position
   })
   var first=true
   p.setEventListener{event->
    if(liveSession())when(event.type){
     VLC.Event.Paused->{paused=true;systemPlayback.update(false,!isMovie)}
     VLC.Event.Playing->{
      systemPlayback.update(true,!isMovie)
      paused=false
      recovery?.ready()
      spinner.visibility=View.GONE
      if(first){
       first=false
       if(resume>0)p.setTime(resume)
       p.setAudioDelay(audioOffsets[opt("vlcDelay")]*1000L)
       if(isMovie)p.rate=speeds[opt("speed")]
       if(enabled("history")){
        if(!isMovie)prefs.edit().putString("last",id).apply()
        scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
       }
       if(!isMovie)channelBanner(container,id)
      }
     }
     VLC.Event.TimeChanged->position=event.timeChanged
     VLC.Event.EndReached->if(recovery!=null)recovery.fail("VLC · EOF") else {finished=true;dialog.dismiss()}
     VLC.Event.EncounteredError->if(recovery!=null)recovery.fail("VLC") else {dialog.dismiss();message("VLC · "+w[22])}
    }
   }
   val media=Media(lib,uri)
   try{
    media.setHWDecoderEnabled(!enabled("software") && attempt==0,false)
    media.addOption(":network-caching=$cacheMs")
    media.addOption(":live-caching=$cacheMs")
    media.addOption(":clock-jitter=0")
    media.addOption(":clock-synchro=0")
    media.addOption(":no-skip-frames")
    media.addOption(":no-drop-late-frames")
    if(row[2].isNotBlank() && !row[2].any{it.isISOControl()})media.addOption(":http-referrer="+row[2])
    p.media=media
   }finally{media.release()}
   p.play()
  }catch(e:CancellationException){dialog.dismiss();close();if(alternative==null && player==null && !isFinishing)browse();throw e}
  catch(e:Exception){dialog.dismiss();close();browse();message("VLC · "+w[22])}
  catch(e:LinkageError){
   lastVlcAbi=vlcAbiNotice(e.message)
   dialog.dismiss();close();browse();message(lastVlcAbi)
  }
 }
}
