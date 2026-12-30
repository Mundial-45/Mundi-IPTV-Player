package com.mundi.iptvplayer

import android.app.AlertDialog
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.*
import android.view.KeyEvent.*
import android.widget.SeekBar
import androidx.media3.common.*
import kotlinx.coroutines.*

val remoteCodes=listOf(KEYCODE_CHANNEL_UP,KEYCODE_CHANNEL_DOWN,KEYCODE_MENU,KEYCODE_MEDIA_REWIND,
 KEYCODE_MEDIA_FAST_FORWARD,KEYCODE_PROG_RED,KEYCODE_PROG_GREEN,KEYCODE_PROG_YELLOW,KEYCODE_PROG_BLUE,
 KEYCODE_DPAD_CENTER,KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,
 KEYCODE_VOLUME_DOWN,KEYCODE_VOLUME_UP,KEYCODE_SEARCH,KEYCODE_DEL,KEYCODE_VOLUME_MUTE,KEYCODE_PAGE_UP,
 KEYCODE_PAGE_DOWN,KEYCODE_MEDIA_PLAY_PAUSE,KEYCODE_BACK)

fun buttonIndex(code:Int)=when(code){
 KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER,KEYCODE_BUTTON_A,KEYCODE_BUTTON_SELECT->9
 KEYCODE_LAST_CHANNEL->17
 else->remoteCodes.indexOf(code)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Handset(private val main:Main,private val dialog:ReaderDialog?=null){
 private fun send(action:Int){
  if(dialog==null)main.runRemote(action) else dialog.perform(action)
 }
 private val timer=android.os.Handler(android.os.Looper.getMainLooper())
 private var down:KeyEvent?=null
 private val timeout=ViewConfiguration.getLongPressTimeout().toLong()
 private var fired=false
 private val hold=Runnable{
  val event=down?:return@Runnable
  if(!active() || !(dialog?.window?.decorView?.hasWindowFocus()?:main.hasWindowFocus()))return@Runnable
  fired=true
  val action=main.opt("key"+(shortNames.size+heldKeys.indexOf(buttonIndex(event.keyCode))))
  if(buttonIndex(event.keyCode)==13 && action==20){
   main.livePanel(true)
  }else if(buttonIndex(event.keyCode)==9 && action==5){
   main.clearBanner()
   if(dialog!=null)dialog.toggleBar() else main.controls()
  }else send(action)
 }
 private fun active()=if(dialog!=null)dialog.isShowing && main.alternative===dialog else main.player!=null && main.panel.visibility==View.GONE && !main.isInPictureInPictureMode
 fun cancel(){
  if(down!=null)timer.removeCallbacks(hold)
  down=null
 }
 // The OK press that opened the toolbar belongs to playback until its key-up.
 fun toolbarKey(event:KeyEvent,strip:ViewGroup?,dispatch:(KeyEvent)->Boolean):Boolean{
  val button=buttonIndex(event.keyCode)
  if(button !in 9..13)return false
  if(down?.let{buttonIndex(it.keyCode)}==button && fired){
   if(event.action==ACTION_UP)cancel()
   return true
  }
  cancel()
  if(strip!=null && button in 10..11){
   if(event.action==ACTION_DOWN && strip.childCount>0){
    val index=strip.indexOfChild(strip.focusedChild)
    val right=event.keyCode==KEYCODE_DPAD_RIGHT
    val rtl=strip.layoutDirection==View.LAYOUT_DIRECTION_RTL
    val step=if(right!=rtl)1 else -1
    val next=if(index<0)0 else (index+step).coerceIn(0,strip.childCount-1)
    strip.getChildAt(next).requestFocus()
   }
  }else dispatch(event)
  return true
 }
 fun handle(e:KeyEvent,pass:(KeyEvent)->Boolean):Boolean{
  val i=buttonIndex(e.keyCode)
  if(!active())return false
  if(main.isLive() && e.keyCode in listOf(KEYCODE_MEDIA_PLAY,KEYCODE_MEDIA_PAUSE,KEYCODE_MEDIA_PLAY_PAUSE,KEYCODE_MEDIA_FAST_FORWARD,KEYCODE_MEDIA_REWIND)
    && (i<0 || main.opt("key$i")==0 && main.opt("key"+(shortNames.size+heldKeys.indexOf(i)))==0))return true
  if(e.action==ACTION_DOWN && e.repeatCount==0 && i!=13)main.historyDown=false
  if(e.keyCode in KEYCODE_A..KEYCODE_Z && e.hasNoModifiers()){
   val letter=main.opt("letter"+('A'+(e.keyCode-KEYCODE_A)))
   if(letter==0)return false
   if(e.action==ACTION_DOWN && e.repeatCount==0)send(letter)
   return true
  }
  if(i<0)return false
  val action=if(i==13 && main.historyDown)20 else main.opt("key$i")
  val longIndex=heldKeys.indexOf(i)
  val wait=longIndex>=0 && main.opt("key"+(shortNames.size+longIndex))!=0
  if(!wait && action==0)return false
  if(e.action==ACTION_DOWN){
   if(e.repeatCount>0){
    if(!wait && (action==14 || action==15))send(action)
    return true
   }
   cancel()
   if(!wait)send(action)
   else{
    down=KeyEvent(e)
    fired=false
    timer.postDelayed(hold,timeout)
   }
  }else if(e.action==ACTION_UP && down?.let{buttonIndex(it.keyCode)}==i){
   val first=down!!
   if(!e.isCanceled && !fired){
    if(e.eventTime-first.eventTime>=timeout)hold.run()
    else if(action==0){pass(first);pass(e)}
    else if(i==13 && main.historyDown)main.livePanel(true) else send(action)
   }
   cancel()
  }
  return true
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.runRemote(action:Int){
 if(isLive() && transportAction(action))return
 val p=player
 val id=current
 when(action){
  1->zap(1,activeReader)
  2->zap(-1,activeReader)
  3->if(previous.isNotEmpty())play(previous) else message(w[41])
  4->audio()
  5->controls()
  10->livePanel()
  6,20->{browse();select(if(action==6)2 else 3)}
  7,23,24,40,44->scope.launch{
   if(action==24 && video.useController)video.showController()
   val now=guideTime()
   val row=withContext(Dispatchers.IO){
    db.rows("SELECT id,title,genre,fav,src,epg FROM media WHERE id=?",id).firstOrNull()
   }?:return@launch message(w[41])
   if(current!=id)return@launch
   if(action==7)return@launch guide(row)
   if(action==40)return@launch context(row)
   if(action==44 && p!=null && (movie || inArchive) && p.isCurrentMediaItemSeekable){p.seekTo(0);return@launch}
   val show=withContext(Dispatchers.IO){
    db.rows("SELECT title,details,beginAt FROM guide WHERE src=? AND epg=? AND beginAt<=? AND finish>? ORDER BY beginAt DESC LIMIT 1",row[4],row[5],now.toString(),now.toString()).firstOrNull()
   }
   if(player!==p)return@launch
   when(action){
    24->message(listOfNotNull(row[1],show?.first()).joinToString(" · "))
    23->AlertDialog.Builder(this@runRemote).setTitle(row[1]).setMessage(show?.take(2)?.joinToString("\n")?:w[41]).setPositiveButton("OK",null).show()
    else->{
     val start=show?.get(2)?.toLongOrNull()
     if(p==null)return@launch message(w[41])
     val offset=p.currentLiveOffset
     val pos=if(start!=null && offset!=C.TIME_UNSET)p.currentPosition+offset-(now-start) else -1
     if(pos>=0 && p.isCurrentMediaItemSeekable)p.seekTo(pos) else message(w[41])
    }
   }
  }
  8->settings()
  9->if(p?.playWhenReady==true)p.pause() else p?.play()
  11,12,21,22,39->{
   if(p==null || !p.isCurrentMediaItemSeekable)return message(w[41])
   if(action==39){
    val duration=p.duration
    if(duration<=0)return message(w[41])
    slider(remoteActions[action],(p.currentPosition*100/duration).toInt()){if(player===p)p.seekTo(duration*it/100)}
   }else p.seekTo((p.currentPosition+when(action){11->-10000;12->10000;21->-20000;else->20000}).coerceAtLeast(0))
  }
  16->if(inArchive)play(id) else playerAction(16)
  in 13..18->playerAction(action)
  19->{browse();navigate(4)}
  25->runCatching{startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
   .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM),901)}.onFailure{message(w[41])}
  26->work{db.exec("UPDATE media SET fav=1-fav WHERE id=?",id)}
  27->form(categoryTitle,listOf(categoryTitle)){fields->work{db.exec("UPDATE media SET genre=?,customGenre=1 WHERE id=?",fields[0],id)}}
  28,45,47->scope.launch{
   val groups=withContext(Dispatchers.IO){db.shelves(false,limitSql(),action!=45 && enabled("mergeGroups"))}
   if(groups.isEmpty())return@launch message(w[41])
   fun open(group:Shelf){
    if(enabled("plain") || action==45 && enabled("mergeGroups")){
     scope.launch{
      val channels=withContext(Dispatchers.IO){db.rows("""SELECT m.id,m.title FROM media m JOIN sources s ON m.src=s.id
       WHERE ${group.condition} AND m.movie=0 AND m.hidden=0 AND s.enabled=1 ${limitSql()} ORDER BY m.ordinal,m.id""",*group.args)}
      if(channels.isNotEmpty())menu(group.name,channels.map{it[1]}){play(channels[it][0])} else message(w[41])
     }
    }else{browse();mode=0;selectedShelf=group;page=0;refresh()}
   }
   when(action){
    47->open(groups[(groups.indexOf(selectedShelf).coerceAtLeast(0)+groups.size-1)%groups.size])
    45->{
     val providers=groups.distinctBy{it.source}
     menu(remoteActions[action],providers.map{it.provider}){open(providers[it])}
    }
    else->menu(w[18],groups.map{if(it.provider.isBlank())it.name else it.provider+" · "+it.name}){open(groups[it])}
   }
  }
  46,49->scope.launch{
   val now=guideTime()
   val where=if(action==46)"m.movie=0 AND EXISTS (SELECT 1 FROM guide g WHERE g.epg=m.epg AND g.src=m.src AND g.beginAt BETWEEN ${now-600000} AND $now AND g.finish>$now)"
    else "m.id<>? AND m.title=(SELECT title FROM media WHERE id=?) COLLATE NOCASE AND m.movie=(SELECT movie FROM media WHERE id=?)"
   val args=if(action==46)emptyArray() else arrayOf(id,id,id)
   val rows=withContext(Dispatchers.IO){db.rows("""SELECT m.id,m.title,s.label FROM media m JOIN sources s ON s.id=m.src
    WHERE m.hidden=0 AND s.enabled=1 AND $where ${limitSql()} ORDER BY m.ordinal,m.id LIMIT 200""",*args)}
   if(rows.isEmpty())message(w[41]) else menu(remoteActions[action],rows.map{it[1]+" · "+it[2]}){play(rows[it][0])}
  }
  48->scope.launch{
   val now=guideTime()
   val days=archiveDays[opt("days")]
   val shows=withContext(Dispatchers.IO){
    db.rows("""SELECT m.id,m.title,m.genre,m.fav,m.src,m.epg,g.beginAt,g.finish,g.title,g.details
     FROM guide g JOIN media m ON m.src=g.src AND m.epg=g.epg JOIN sources s ON s.id=m.src
     WHERE m.id=? AND s.archiveMode<>1 AND length(m.replay)>0 AND g.finish<=$now
     AND g.beginAt>$now-86400000*(CASE WHEN s.archiveLimit>0 THEN s.archiveLimit ELSE $days END)
     AND m.hidden=0 AND s.enabled=1 ${limitSql()} ORDER BY g.finish DESC LIMIT 100""",id)
     .map{Programme(it.take(6),it.drop(6))}
   }
   if(shows.isEmpty())return@launch message(w[41])
   menu(remoteActions[action],shows.map{it.title+" · "+programLabel(it)}){showProgramme(shows[it])}
  }
  29,33->{
   val key=if(action==29)"aspect" else "sleep"
   val option=byKey.getValue(key)
   menu(option.title,option.choices,opt(key)){prefs.edit().putInt("opt.$key",it).apply();applyOptions(setOf(key))}
  }
  in 30..32->{
   if(p==null)return message(w[41])
   val type=listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_TEXT,C.TRACK_TYPE_VIDEO)[action-30]
   val tracks=p.currentTracks.groups.filter{it.type==type}.flatMap{g->(0 until g.length).filter{g.isTrackSupported(it)}.map{g to it}}
   val base=if(action==31)listOf(auto,off) else listOf(auto)
   menu(remoteActions[action],base+tracks.map{(g,n)->val f=g.getTrackFormat(n);listOfNotNull(f.language,f.label,f.sampleMimeType,if(f.height>0)"${f.height}p" else null).joinToString(" ")}){k->
    if(player!==p)return@menu
    val b=p.trackSelectionParameters.buildUpon().clearOverridesOfType(type).setTrackTypeDisabled(type,action==31 && k==1)
    if(k>=base.size){val (g,n)=tracks[k-base.size];b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup,n))}
    p.trackSelectionParameters=b.build()
   }
  }
  34->chooseEngine(id)
  35->wheel()
  36->if(restricted())message("🔒") else work{
   val s=db.rows("SELECT id,label,addr,agent,ref FROM sources WHERE direct=0 AND id=(SELECT src FROM media WHERE id=?)",id).firstOrNull()?:throw SourceError(Issue.EMPTY)
   db.load(s[1],db.open(s[2]),db.open(s[3]),db.open(s[4]),s[0])
  }
  37->slider(remoteActions[action],(window.attributes.screenBrightness*100).toInt().let{if(it<0)50 else it}){
   window.attributes=window.attributes.apply{screenBrightness=it.coerceAtLeast(1)/100f}
  }
  38->slider(remoteActions[action],volumePercent){volumePercent=it;muted=false;overlay()}
  41->finish()
  42->navigate(5)
  43->diagnostics()
 }
}

fun Main.slider(title:String,initial:Int,applyValue:(Int)->Unit){
 val bar=SeekBar(this).apply{max=100;progress=initial}
 AlertDialog.Builder(this).setTitle(title).setView(bar).setPositiveButton("OK"){_,_->applyValue(bar.progress)}
  .setNegativeButton(android.R.string.cancel,null).show()
}

fun jumpMillis(action:Int)=when(action){11->-10000L;12->10000L;21->-20000L;else->20000L}

// Each fullscreen dialog owns its input window and cancels pending holds on focus loss.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class ReaderDialog(private val host:Main,val engine:Int):
 android.app.Dialog(host,android.R.style.Theme_Material_NoActionBar_Fullscreen){
 private val keys=Handset(host,this)
 var playing:()->Boolean={false}
 var live=false
 var spinner:android.view.View?=null
 var beforeSwitch:()->Unit={dismiss()}
 // Detach native outputs before Android removes their SurfaceView.
 override fun onBackPressed(){
  if(!toolbarVisible())host.cancelPendingTune()
  if(toolbarVisible())toggleBar()
  else if(engine==2 || engine==MPV)beforeSwitch()
  else super.onBackPressed()
 }
 var toggleBar:()->Unit={}
 var resolution:()->String={""}
 var toolbarStrip:ViewGroup?=null
 var toolbarVisible:()->Boolean={false}
 var readerAction:(Int)->Unit={}
 override fun onWindowFocusChanged(focused:Boolean){
  super.onWindowFocusChanged(focused)
  if(!focused)keys.cancel()
 }
 override fun onStop(){
  keys.cancel()
  super.onStop()
 }
 override fun dispatchKeyEvent(event:KeyEvent):Boolean{
  val code=event.keyCode
  if(toolbarVisible() && code==KEYCODE_BACK){
   if(event.action==ACTION_UP && !event.isCanceled)toggleBar()
   return true
  }
  if(code==KEYCODE_INFO){if(event.action==ACTION_UP)perform(24);return true}
  if(toolbarVisible() && keys.toolbarKey(event,toolbarStrip){super.dispatchKeyEvent(it)})return true
  if(code in KEYCODE_0..KEYCODE_9 && !host.enabled("systemDigits")){
   if(event.action==ACTION_DOWN)host.dispatchKeyEvent(event)
   return true
  }
  if(keys.handle(event){super.dispatchKeyEvent(it)})return true
  return super.dispatchKeyEvent(event)
 }
 fun perform(action:Int){
  with(host){
   if(live && transportAction(action))return
   when(action){
    1,2->zap(if(action==1)1 else -1,engine)
    3->if(previous.isNotEmpty())play(previous,forcedEngine=engine) else message(w[41])
    5->perform(35)
    24->host.runRemote(23)
    6,19,20,25,28,45,47->{dismiss();runRemote(action)}
    9,11,12,16,21,22,29,30,31,32,39,44->readerAction(action)
    13,14,15,38->{
     val audio=getSystemService(android.media.AudioManager::class.java)
     val stream=android.media.AudioManager.STREAM_MUSIC
     if(action==38){
      val max=audio.getStreamMaxVolume(stream).coerceAtLeast(1)
      slider(remoteActions[action],audio.getStreamVolume(stream)*100/max){audio.setStreamVolume(stream,it*max/100,android.media.AudioManager.FLAG_SHOW_UI)}
     }else audio.adjustStreamVolume(stream,when(action){13->android.media.AudioManager.ADJUST_TOGGLE_MUTE;14->android.media.AudioManager.ADJUST_RAISE;else->android.media.AudioManager.ADJUST_LOWER},android.media.AudioManager.FLAG_SHOW_UI)
    }
    35->{
     val actions=listOf(1,2,9,10,6,18,34,8).filterNot{live && transportAction(it)}
     menu(quickTitle,actions.map{remoteActions[it]}){perform(actions[it])}
    }
    4,17->message(w[41])
    else->runRemote(action)
   }
  }
 }
}
