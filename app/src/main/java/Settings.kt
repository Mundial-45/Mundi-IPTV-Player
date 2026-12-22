package com.mundi.iptvplayer

import android.app.AlertDialog
import android.graphics.Color
import android.view.*
import androidx.media3.common.*
import kotlinx.coroutines.*

fun Main.opt(key:String):Int=choice(key,prefs.getInt("opt.$key",-1))
fun Main.enabled(key:String)=opt(key)==1
fun Main.guideTime()=System.currentTimeMillis()-corrections[opt("shift")]*60000L
fun Main.section(group:Int,selected:Int=0){
 val entries=options.filter{it.group==group}
 val actions=if(group==5)listOf(w[14]+" · "+w[3],w[14]+" · "+w[42]) else emptyList()
 val reset=tr("Restablecer sección|Reset section|Réinitialiser la section|إعادة ضبط القسم")
 val labels=entries.map{it.title+"   ·   "+it.choices[opt(it.key)]}+actions+reset
 menu(sections[group],labels,selected,{settings(group)}){i->
  if(i>=entries.size){
   AlertDialog.Builder(this).setTitle(labels[i]+"?").setPositiveButton("OK"){_,_->
    if(i==labels.lastIndex){
     val edit=prefs.edit()
     entries.forEach{edit.remove("opt."+it.key)}
     edit.apply()
     applyOptions(entries.map{it.key}.toSet())
    }else if(i==entries.size){
     prefs.edit().remove("last").apply()
     work{db.exec("UPDATE media SET seen=0")}
    }else work{db.exec("UPDATE media SET pos=0")}
   }.setNegativeButton(android.R.string.cancel,null).show()
  } else {
   val entry=entries[i]
   val active=opt(entry.key)
   menu(entry.title,entry.choices.mapIndexed{n,label->if(active==n)"✓  $label" else label},active,{section(group,i)}){n->
    prefs.edit().putInt("opt."+entry.key,n).apply()
    applyOptions(setOf(entry.key))
    section(group,i)
   }
  }
 }
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.applyOptions(keys:Set<String>){
 if("sleep" in keys){
  timer?.cancel()
  val minutes=sleepTimes[opt("sleep")]
  if(minutes>0) timer=scope.launch{
   delay(minutes*60000L)
   prefs.edit().remove("opt.sleep").apply()
   release()
   finish()
  }
 }
 if("history" in keys && !enabled("history"))prefs.edit().remove("last").apply()
 if(keys.any{it=="portrait" || it=="navBar"})applySystem()
 if(keys.any{it in listOf("width","preview","listRight")} && player!=null && panel.visibility==View.VISIBLE)browse()
 if("page" in keys || "sort" in keys)page=0
 if(keys.any{it in listOf("buffer","vodBuffer","clean","software","fallback","step","softAudio","stall")})
  message(tr("Se aplicará al abrir otra emisión|Applies to the next stream|Au prochain flux|عند البث التالي"))
 if(keys.any{it in listOf("aspect","audioLang","cc","mono","max","speed","keep","hud","bitrate")})configurePlayer()
 if(keys.any{it in listOf("scale","black","hideBuffer","tap","quality","hudStyle")})videoAppearance()
 refresh()
}
fun Main.stylePanel(){
 val light=opt("theme")==2
 val bg=listOf("#081427","#000000","#F1F6FC","#073858")[opt("theme")]
 val image=wallpaperImage
 if(image==null)panel.background=android.graphics.drawable.ColorDrawable(Color.parseColor(bg))
 else panel.background=android.graphics.drawable.LayerDrawable(arrayOf(android.graphics.drawable.BitmapDrawable(resources,image),
  android.graphics.drawable.ColorDrawable(Color.parseColor(bg)).apply{alpha=165}))
 panel.background.alpha=255-opt("opacity")*25
 val palette=if(light)listOf("#006F59","#125CA2","#815500","#592593","#973809")
 else listOf("#29E3BF","#6FCBFF","#FFE571","#CE9BFF","#FFA75F")
 status.setTextColor(Color.parseColor(palette[opt("accent")]))
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.configurePlayer(){
 videoAppearance()
 val p=player?:return
 video.controllerShowTimeoutMs=timeouts[opt("hud")]*1000
 video.resizeMode=aspectModes[opt("aspect")]
 video.keepScreenOn=enabled("keep")
 val cc=opt("cc")
 p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
  .setForceLowestBitrate(opt("bitrate")==1)
  .setForceHighestSupportedBitrate(opt("bitrate")==2)
  .setMaxVideoSize(Int.MAX_VALUE,heights[opt("max")])
  .setPreferredAudioLanguage(codes[opt("audioLang")])
  .setPreferredTextLanguage(codes.getOrNull(cc))
  .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,cc==languages.size)
  .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO,enabled("mono")).build()
 if(movie)p.setPlaybackSpeed(speeds[opt("speed")])
}
val remoteCodes=listOf(KeyEvent.KEYCODE_CHANNEL_UP,KeyEvent.KEYCODE_CHANNEL_DOWN,KeyEvent.KEYCODE_MENU,
 KeyEvent.KEYCODE_MEDIA_REWIND,KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,KeyEvent.KEYCODE_PROG_RED,
 KeyEvent.KEYCODE_PROG_GREEN,KeyEvent.KEYCODE_PROG_YELLOW,KeyEvent.KEYCODE_PROG_BLUE)
fun Main.remote(k:Int):Boolean{
 val index=remoteCodes.indexOf(k)
 if(index<0)return false
 val p=player
 when(val action=opt("key$index")){
  0->return false
  1->zap(1)
  2->zap(-1)
  3->if(previous.isNotEmpty())play(previous)
  4->audio()
  5->controls()
  6->{browse();select(2)}
  7->scope.launch{
   val row=withContext(Dispatchers.IO){db.rows("SELECT id,title,genre,fav,src,epg FROM media WHERE id=?",current).firstOrNull()}
   if(row!=null)guide(row) else message(w[41])
  }
  8->settings()
  9->if(p?.isPlaying==true)p.pause() else p?.play()
  10->{browse();select(0)}
  11->p?.seekTo((p.currentPosition-10000).coerceAtLeast(0))
  in 13..18->playerAction(action)
  12->p?.seekTo(p.currentPosition+10000)
 }
 return true
}

fun Main.searchSettings(){
 form(settingsTitle,listOf(w[4])){input->
  val matches=matchingSettings(input.first())
  if(matches.isEmpty()){
   message(w[41])
   settings()
  }else menu(w[4],matches.map{sections[it.group]+"  ›  "+it.title},back={settings()}){index->
   val entry=matches[index]
   val page=pages.entries.first{entry.key in it.value.rows}
   showPage(page.key,page.value.rows.indexOf(entry.key)){settings()}
  }
 }
}
