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
 KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER->9
 KEYCODE_LAST_CHANNEL->17
 else->remoteCodes.indexOf(code)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Handset(private val main:Main){
 private var down:KeyEvent?=null
 private val timeout=ViewConfiguration.getLongPressTimeout().toLong()
 private var fired=false
 private val hold=Runnable{
  val event=down?:return@Runnable
  if(!active() || !main.hasWindowFocus())return@Runnable
  fired=true
  main.runRemote(main.opt("key"+(shortNames.size+heldKeys.indexOf(buttonIndex(event.keyCode)))))
 }
 private fun active()=main.player!=null && main.panel.visibility==View.GONE && !main.isInPictureInPictureMode
 fun cancel(){
  if(down!=null)main.video.removeCallbacks(hold)
  down=null
 }
 fun handle(e:KeyEvent,pass:(KeyEvent)->Boolean):Boolean{
  val i=buttonIndex(e.keyCode)
  if(i<0 || !active())return false
  val action=main.opt("key$i")
  val longIndex=heldKeys.indexOf(i)
  val wait=longIndex>=0 && main.opt("key"+(shortNames.size+longIndex))!=0
  if(!wait && action==0)return false
  if(e.action==ACTION_DOWN){
   if(e.repeatCount>0){
    if(action==14 || action==15)main.runRemote(action)
    return true
   }
   cancel()
   if(!wait)main.runRemote(action)
   else{
    down=KeyEvent(e)
    fired=false
    main.video.postDelayed(hold,timeout)
   }
  }else if(e.action==ACTION_UP && down?.keyCode==e.keyCode){
   val first=down!!
   if(!e.isCanceled && !fired){
    if(e.eventTime-first.downTime>=timeout)hold.run()
    else if(action==0){pass(first);pass(e)}
    else main.runRemote(action)
   }
   cancel()
  }
  return true
 }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.runRemote(action:Int){
 val p=player?:return
 val id=current
 when(action){
  1->zap(1)
  2->zap(-1)
  3->if(previous.isNotEmpty())play(previous) else message(w[41])
  4->audio()
  5->controls()
  6,10,20->{browse();select(when(action){6->2;10->0;else->3})}
  7,23,24,40,44->scope.launch{
   if(action==24)video.showController()
   val now=guideTime()
   val row=withContext(Dispatchers.IO){
    db.rows("SELECT id,title,genre,fav,src,epg FROM media WHERE id=?",id).firstOrNull()
   }?:return@launch message(w[41])
   if(current!=id)return@launch
   if(action==7)return@launch guide(row)
   if(action==40)return@launch context(row)
   if(action==44 && (movie || inArchive) && p.isCurrentMediaItemSeekable){p.seekTo(0);return@launch}
   val show=withContext(Dispatchers.IO){
    db.rows("SELECT title,details,beginAt FROM guide WHERE src=? AND epg=? AND beginAt<=? AND finish>? ORDER BY beginAt DESC LIMIT 1",row[4],row[5],now.toString(),now.toString()).firstOrNull()
   }
   if(player!==p)return@launch
   when(action){
    24->message(listOfNotNull(row[1],show?.first()).joinToString(" · "))
    23->AlertDialog.Builder(this@runRemote).setTitle(row[1]).setMessage(show?.take(2)?.joinToString("\n")?:w[41]).setPositiveButton("OK",null).show()
    else->{
     val start=show?.get(2)?.toLongOrNull()
     val offset=p.currentLiveOffset
     val pos=if(start!=null && offset!=C.TIME_UNSET)p.currentPosition+offset-(now-start) else -1
     if(pos>=0 && p.isCurrentMediaItemSeekable)p.seekTo(pos) else message(w[41])
    }
   }
  }
  8->settings()
  9->if(p.playWhenReady)p.pause() else p.play()
  11,12,21,22,39->{
   if(!p.isCurrentMediaItemSeekable)return message(w[41])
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
   val groups=withContext(Dispatchers.IO){db.shelves(false,limitSql())}
   if(groups.isEmpty())return@launch message(w[41])
   fun open(group:Shelf){
    if(enabled("plain")){
     scope.launch{
      val channels=withContext(Dispatchers.IO){db.rows("""SELECT m.id,m.title FROM media m JOIN sources s ON m.src=s.id
       WHERE m.src=? AND (s.flatList=1 OR m.genre=?) AND m.movie=0 AND m.hidden=0 AND s.enabled=1 ${limitSql()} ORDER BY m.ordinal,m.id""",group.source,group.category)}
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
    else->menu(w[18],groups.map{it.provider+" · "+it.name}){open(groups[it])}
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
   val config=withContext(Dispatchers.IO){
    db.rows("SELECT m.replay,s.minuteShift,s.archiveLimit FROM media m JOIN sources s ON s.id=m.src WHERE m.id=? AND s.archiveMode<>1",id).firstOrNull()
   }?:return@launch message(w[41])
   if(config[0].isBlank())return@launch message(w[41])
   val offset=config[1].toLong()*60000L
   val days=config[2].toInt().takeIf{it>0}?:archiveDays[opt("days")]
   val shows=withContext(Dispatchers.IO){db.rows("""SELECT g.title,g.beginAt,g.finish FROM guide g JOIN media m ON m.src=g.src AND m.epg=g.epg
    WHERE m.id=? AND g.finish<=? AND g.beginAt>=? ORDER BY g.finish DESC LIMIT 100""",id,now.toString(),(now-days*86400000L).toString())}
   if(shows.isEmpty())return@launch message(w[41])
   menu(remoteActions[action],shows.map{it[0]}){n->
    val show=shows[n]
    runCatching{replay(db.open(config[0]),show[1].toLong()-offset,show[2].toLong()-offset,guideTime())}
     .onSuccess{play(id,it)}.onFailure{message(w[41])}
   }
  }
  29,33->{
   val key=if(action==29)"aspect" else "sleep"
   val option=byKey.getValue(key)
   menu(option.title,option.choices,opt(key)){prefs.edit().putInt("opt.$key",it).apply();applyOptions(setOf(key))}
  }
  in 30..32->{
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

private fun Main.slider(title:String,initial:Int,applyValue:(Int)->Unit){
 val bar=SeekBar(this).apply{max=100;progress=initial}
 AlertDialog.Builder(this).setTitle(title).setView(bar).setPositiveButton("OK"){_,_->applyValue(bar.progress)}
  .setNegativeButton(android.R.string.cancel,null).show()
}
