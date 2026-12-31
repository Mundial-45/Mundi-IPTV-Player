package com.mundi.iptvplayer

import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.*

val mpvLabel get()=tr("Reproducir con MPV|Play with MPV|Lire avec MPV|تشغيل بواسطة MPV")
val mpvLiteNotice get()=tr(
 "MPV · libmpv no está en la edición Lite|MPV · libmpv is not in the Lite edition|MPV · libmpv n’est pas dans l’édition Lite|MPV · libmpv غير متوفر في إصدار Lite"
)

internal fun mpvCacheBytes(lowRam:Boolean)=(if(lowRam)12 else 20)*1024*1024
internal fun mpvHeaderFields(referer:String)=
 if(referer.isBlank() || referer.any{it.isISOControl()}) "" else "Referer: $referer"
internal fun mpvNativeAllowed(closed:Boolean,session:Long,currentSession:Long)=
 session>0L && !closed && session==currentSession

fun Main.mpvPlayback(id:String,attempt:Int=0){
 if(BuildConfig.LITE){
  message(mpvLiteNotice)
  play(id,attempt=attempt,forcedEngine=0)
  return
 }
 playbackJob?.cancel()
 switchingReader()
 release()
 reviveVideoSurface(true)
 if(current!=id){previous=current;current=id}
 inArchive=false
 playbackJob=scope.launch{
  var started=false
  var observer:MPVLib.EventObserver?=null
  var closed=false
  var position=0L
  var isMovie=false
  var finished=false
  var paused=false
  var session=0L
  var output:SurfaceView?=null
  var surfaceCallback:SurfaceHolder.Callback?=null
  var pendingUrl:String?=null
  var loaded=false
  var surfaceReady=false
  val main=Handler(Looper.getMainLooper())
  val dialog=ReaderDialog(this@mpvPlayback,MPV)
  fun live()=mpvNativeAllowed(closed,session,mpvSessionId)
  fun close(){
   if(closed)return
   closed=true
   if(alternative===dialog){systemPlayback.close();alternative=null;liveWindow?.dismiss();browse()}
   dialog.setOnDismissListener(null)
   dialog.setCancelable(false)
   if(isMovie && position>0){
    val saved=if(finished)0L else position
    scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",saved,id)}
   }
   val watch=observer
   observer=null
   val view=output
   val callback=surfaceCallback
   surfaceCallback=null
   if(callback!=null)runCatching{view?.holder?.removeCallback(callback)}
   val prior=mpvClosing
   if(started)mpvClosing=scope.launch(Dispatchers.IO+NonCancellable){
    prior?.join()
    try{
     watch?.let{MPVLib.removeObserver(it)}
     runCatching{MPVLib.detachSurface()}
     MPVLib.destroy()
    }catch(_:Exception){}
    started=false
    withContext(Dispatchers.Main.immediate){if(dialog.isShowing)dialog.dismiss()}
   }else{
    if(prior!=null)mpvClosing=scope.launch(Dispatchers.IO+NonCancellable){
     prior.join()
     withContext(Dispatchers.Main.immediate){if(dialog.isShowing)dialog.dismiss()}
    }else if(dialog.isShowing)dialog.dismiss()
   }
  }
  try{
   withContext(Dispatchers.IO){
    mpvClosing?.join()
    vlcClosing?.join()
    androidClosing?.join()
   }
   mpvSessionId+=1
   session=mpvSessionId
   val row=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.movie,m.pos FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{r->r.take(3).map(db::open)+r.drop(3)}
   }?:run{browse();return@launch message(w[41])}
   val uri=Uri.parse(if(row[3]=="0" && opt("streamFormat")==1)hlsForm(row[0]) else row[0])
   require(uri.scheme?.lowercase() in listOf("https","http","rtsp","rtmp","udp","rtp"))
   isMovie=row[3]=="1"
   val resume=if(isMovie)resumePoint(row[4].toLong()) else 0L
   dialog.live=!isMovie
   val container=FrameLayout(this@mpvPlayback).apply{setBackgroundColor(Color.BLACK);keepScreenOn=enabled("keep")}
   val surface=SurfaceView(this@mpvPlayback).apply{tag="mpv-playback"}
   output=surface
   val spinner=ProgressBar(this@mpvPlayback)
   container.addView(surface,FrameLayout.LayoutParams(-1,-1))
   bindGestures(surface,surface,dialog)
   dialog.spinner=spinner
   container.addView(spinner,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
   val manager=getSystemService(android.app.ActivityManager::class.java)
   val ram=android.app.ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
   val low=manager.isLowRamDevice || ram.totalMem<=2147483648L
   val cache=bufferSeconds[opt(if(isMovie && opt("vodBuffer")!=0)"vodBuffer" else "buffer")]
   val ua=row[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   MPVLib.create(applicationContext)
   started=true
   MPVLib.setOptionString("vo","gpu")
   MPVLib.setOptionString("gpu-context","android")
   MPVLib.setOptionString("opengl-es","yes")
   MPVLib.setOptionString("hwdec",mpvHwdec(enabled("software"),attempt))
   MPVLib.setOptionString("hwdec-codecs","h264,hevc,mpeg4,mpeg2video,vp8,vp9")
   MPVLib.setOptionString("ao","audiotrack")
   MPVLib.setOptionString("cache","yes")
   MPVLib.setOptionString("demuxer-max-bytes",mpvCacheBytes(low).toString())
   MPVLib.setOptionString("demuxer-max-back-bytes","0")
   MPVLib.setOptionString("network-timeout","15")
   MPVLib.setOptionString("user-agent",ua)
   MPVLib.setOptionString("video-sync","audio")
   MPVLib.setOptionString("interpolation","no")
   MPVLib.setOptionString("framedrop","no")
   MPVLib.setOptionString("vd-lavc-threads",if(low)"2" else "4")
   val headers=mpvHeaderFields(row[2])
   if(headers.isNotBlank())MPVLib.setOptionString("http-header-fields",headers)
   MPVLib.setOptionString("cache-secs",mpvCacheSeconds(cache,!isMovie,low).toString())
   MPVLib.setOptionString("demuxer-readahead-secs",mpvCacheSeconds(cache,!isMovie,low).toString())
   MPVLib.setOptionString("keep-open","no")
   MPVLib.setOptionString("idle","yes")
   MPVLib.setOptionString("force-window","no")
   MPVLib.init()
   MPVLib.setOptionString("force-window","no")
   MPVLib.observeProperty("pause",MPVLib.MPV_FORMAT_FLAG)
   MPVLib.observeProperty("time-pos",MPVLib.MPV_FORMAT_DOUBLE)
   MPVLib.observeProperty("eof-reached",MPVLib.MPV_FORMAT_FLAG)
   val strip=box(false)
   val bar=HorizontalScrollView(this@mpvPlayback).apply{
    setBackgroundColor(0xbb071421.toInt())
    visibility=View.GONE
    addView(strip)
   }
   container.addView(bar,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
   fun playing()=live() && MPVLib.getPropertyBoolean("pause")!=true && MPVLib.getPropertyBoolean("idle-active")!=true
   fun togglePlayback(){if(live())MPVLib.setPropertyBoolean("pause",playing())}
   fun seek(delta:Long){
    if(!live())return
    val duration=MPVLib.getPropertyDouble("duration")?:0.0
    if(duration>0)MPVLib.command(arrayOf("seek",(delta/1000.0).toString(),"relative")) else message(w[41])
   }
   fun tracks(audio:Boolean){
    if(!live())return
    val count=MPVLib.getPropertyInt("track-list/count")?:0
    val list=(0 until count).mapNotNull{i->
     val type=MPVLib.getPropertyString("track-list/$i/type")?:return@mapNotNull null
     if(audio && type!="audio" || !audio && type!="sub")return@mapNotNull null
     val tid=MPVLib.getPropertyInt("track-list/$i/id")?:return@mapNotNull null
     val name=listOfNotNull(MPVLib.getPropertyString("track-list/$i/lang"),MPVLib.getPropertyString("track-list/$i/title"),"#$tid").first()
     tid to name
    }
    if(list.isEmpty())return message(w[41])
    menu(if(audio)w[6] else "CC",list.map{it.second}){i->
     if(live())MPVLib.setPropertyInt(if(audio)"aid" else "sid",list[i].first)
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
    menu(w[36],listOf("Fit","Fill","Zoom")){mode->
     if(!live())return@menu
     when(mode){
      1->{MPVLib.setPropertyDouble("panscan",1.0);MPVLib.setPropertyString("video-aspect-override","-1")}
      2->{MPVLib.setPropertyDouble("panscan",0.0);MPVLib.setPropertyDouble("video-zoom",0.2)}
      else->{MPVLib.setPropertyDouble("panscan",0.0);MPVLib.setPropertyDouble("video-zoom",0.0);MPVLib.setPropertyString("video-aspect-override","-1")}
     }
    }
   })
   strip.addView(tab(equalizerTitle){
    readerEq(dialog){tone->
     check(live())
     val filters=tone.bands.mapIndexedNotNull{i,gain->
      if(gain==0)null else "equalizer=f=${(31.25*(1 shl i)).toInt()}:t=o:w=1:g=$gain"
     }
     val af=if(filters.isEmpty())"" else "lavfi=[volume=${tone.headroom()}dB,"+filters.joinToString(",")+"]"
     MPVLib.setPropertyString("af",af)
    }
   })
   strip.addView(tab(engineTitle){chooseEngine(id)})
   strip.addView(tab("×"){dialog.dismiss()})
   fun toolbar(){
    bar.visibility=if(bar.isShown)View.GONE else View.VISIBLE
    if(bar.isShown)strip.getChildAt(0).requestFocus()
   }
   surface.setOnClickListener{if(isMovie)toolbar() else livePanel()}
   surface.setOnLongClickListener{clearBanner();toolbar();true}
   dialog.setContentView(container)
   dialog.beforeSwitch={close()}
   dialog.setOnDismissListener{close()}
   dialog.toolbarStrip=strip
   dialog.toolbarVisible={bar.isShown}
   dialog.toggleBar={toolbar()}
   dialog.readerAction={action->
    if(live() || action==16)when(action){
     9->togglePlayback()
     11,12,21,22->seek(jumpMillis(action))
     16->play(id,forcedEngine=MPV)
     29->strip.getChildAt(if(isMovie)5 else 2).performClick()
     30,31->tracks(action==30)
     39->{
      val duration=if(live())MPVLib.getPropertyDouble("duration")?:0.0 else 0.0
      if(duration>0)slider(remoteActions[action],((MPVLib.getPropertyDouble("time-pos")?:0.0)*100/duration).toInt()){
       if(live())MPVLib.command(arrayOf("seek",(duration*it/100.0).toString(),"absolute"))
      }else message(w[41])
     }
     44->if(live() && (MPVLib.getPropertyDouble("duration")?:0.0)>0)MPVLib.command(arrayOf("seek","0","absolute")) else message(w[41])
     else->message(w[41])
    }
   }
   dialog.resolution={if(live())resolutionText(MPVLib.getPropertyInt("width")?:0,MPVLib.getPropertyInt("height")?:0) else ""}
   dialog.playing={playing()}
   systemPlayback.start(!isMovie,MPV)
   alternative=dialog
   dialog.show()
   val recovery=if(isMovie)null else LiveRecovery(this@mpvPlayback,dialog,id,attempt)
   var first=true
   val events=object:MPVLib.EventObserver{
    override fun eventProperty(property:String){}
    override fun eventProperty(property:String,value:Long){}
    override fun eventProperty(property:String,value:Double){
     if(property=="time-pos")main.post{if(live())position=(value*1000).toLong()}
    }
    override fun eventProperty(property:String,value:Boolean){
     main.post{
      if(!live())return@post
      if(property=="pause"){
       paused=value
       systemPlayback.update(!value,!isMovie)
      }
      if(property=="eof-reached" && value){
       if(recovery!=null)recovery.fail("MPV · EOF") else {finished=true;dialog.dismiss()}
      }
     }
    }
    override fun eventProperty(property:String,value:String){}
    override fun event(eventId:Int){
     main.post{
      if(!live())return@post
      when(eventId){
       MPVLib.MPV_EVENT_FILE_LOADED,MPVLib.MPV_EVENT_PLAYBACK_RESTART->{
        systemPlayback.update(true,!isMovie)
        paused=false
        recovery?.ready()
        spinner.visibility=View.GONE
        if(first){
         first=false
         if(resume>0 && live())MPVLib.command(arrayOf("seek",(resume/1000.0).toString(),"absolute"))
         if(isMovie && live())MPVLib.setPropertyDouble("speed",speeds[opt("speed")].toDouble())
         if(enabled("history")){
          if(!isMovie)prefs.edit().putString("last",id).apply()
          scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
         }
         if(!isMovie)channelBanner(container,id)
        }
       }
       MPVLib.MPV_EVENT_END_FILE->if(recovery!=null)recovery.fail("MPV · EOF") else if(!finished && isMovie){finished=true;dialog.dismiss()}
       MPVLib.MPV_EVENT_SHUTDOWN->if(live())close()
      }
     }
    }
   }
   observer=events
   MPVLib.addObserver(events)
   fun startMpv(holder:SurfaceHolder){
    if(!live() || !holder.surface.isValid)return
    MPVLib.attachSurface(holder.surface)
    MPVLib.setOptionString("force-window","yes")
    MPVLib.setPropertyString("vo","gpu")
    surfaceReady=true
    val url=pendingUrl
    if(url!=null && mpvCanLoad(surfaceReady,loaded)){
     loaded=true
     pendingUrl=null
     MPVLib.command(arrayOf("loadfile",url,"replace"))
    }
   }
   val callback=object:SurfaceHolder.Callback{
    override fun surfaceCreated(holder:SurfaceHolder)=startMpv(holder)
    override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
     if(live())MPVLib.setPropertyString("android-surface-size","${width}x$height")
    }
    override fun surfaceDestroyed(holder:SurfaceHolder){
     surfaceReady=false
     if(live()){
      runCatching{MPVLib.setPropertyString("vo","null")}
      runCatching{MPVLib.setOptionString("force-window","no")}
      runCatching{MPVLib.detachSurface()}
     }
    }
   }
   surfaceCallback=callback
   surface.holder.addCallback(callback)
   pendingUrl=row[0]
   if(live() && surface.holder.surface?.isValid==true)startMpv(surface.holder)
   recovery?.monitor({paused},{
    val frames=if(live())MPVLib.getPropertyInt("estimated-frame-number")?.toLong()?:-1L else -1L
    if(frames>0)frames else position
   })
  }catch(e:CancellationException){dialog.dismiss();close();if(alternative==null && player==null && !isFinishing)browse();throw e}
  catch(e:Exception){dialog.dismiss();close();browse();message("MPV · "+w[22])}
  catch(e:LinkageError){
   lastMpvAbi=mpvAbiNotice(BuildConfig.LITE,e.message)
   dialog.dismiss();close();browse();message(lastMpvAbi)
  }
 }
}
