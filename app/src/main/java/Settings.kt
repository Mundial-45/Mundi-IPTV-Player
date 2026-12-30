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
     work{db.exec("UPDATE marks SET seen=0");db.exec("UPDATE media SET seen=0,plays=0")}
    }else work{db.exec("UPDATE marks SET pos=0");db.exec("UPDATE media SET pos=0")}
   }.setNegativeButton(android.R.string.cancel,null).show()
  } else {
   val entry=entries[i]
   val active=opt(entry.key)
   menu(entry.title,entry.choices.mapIndexed{n,label->if(active==n)"✓  $label" else label},active,{section(group,i)}){n->
    prefs.edit().putInt("opt."+entry.key,storedChoice(entry.key,n)).apply()
    applyOptions(setOf(entry.key))
    section(group,i)
   }
  }
 }
}
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.applyOptions(keys:Set<String>){
 if("autoLevel" in keys || "levelNotice" in keys)levelNotice.clear()
 if("autoLevel" in keys)activeDsp?.takeIf{it.live}?.automatic=enabled("autoLevel")
 if(keys.any{it in setOf("hideSD","preferHD","hideEvents","hideDelayed")})page=0
 if(keys.size==1){
  val quality=keys.first()
  if(quality in listOf("hideSD","preferHD") && enabled(quality))prefs.edit().putInt(if(quality=="hideSD")"opt.preferHD" else "opt.hideSD",0).apply()
 }
 if(Feed.entries.any{it.key in keys})schedule()
 if(keys.any{it in listOf("navPosition","columnsHome","hints")}){recreate();return}
 if("logos" in keys || "onlineLogos" in keys)logos.sourceChanged()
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
 if("autoCrop" in keys)measureBars()
 if("frameRate" in keys || "screenMode" in keys){if(enabled("frameRate"))matchRefresh(player?.videoFormat?.frameRate?:-1f) else restoreDisplay()}
 if("history" in keys && !enabled("history"))prefs.edit().remove("last").apply()
 if(keys.any{it=="portrait" || it=="navBar"})applySystem()
 if(keys.any{it in listOf("width","preview","listRight")} && player!=null && panel.visibility==View.VISIBLE)browse()
 if("mergeGroups" in keys)selectedShelf=null
 if("mergeGroups" in keys || "page" in keys || "sort" in keys)page=0
 if(keys.any{it in listOf("buffer","vodBuffer","clean","software","fallback","step","softAudio","stall")})
  message(tr("Se aplicará al abrir otra emisión|Applies to the next stream|Au prochain flux|عند البث التالي"))
 if(keys.any{it in listOf("aspect","forceWide","audioLang","cc","mono","max","speed","keep","hud","bitrate")})configurePlayer()
 if(keys.any{it in listOf("scale","cropLines","grain","forceWide","black","hideBuffer","tap","swipes","pinch","zones","quality","hudStyle")})videoAppearance()
 refresh()
}
fun Main.stylePanel(){
 val light=opt("theme")==2
 val bg=catalogPalette().background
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
 video.resizeMode=if(enabled("forceWide"))androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL else aspectModes[opt("aspect")]
 video.keepScreenOn=enabled("keep")
 val cc=opt("cc")
 val selector=p.trackSelector as? androidx.media3.exoplayer.trackselection.DefaultTrackSelector
 if(selector!=null){
  selector.parameters=selector.buildUponParameters()
   .setForceLowestBitrate(opt("bitrate")==1)
   .setForceHighestSupportedBitrate(opt("bitrate")==2)
   .setMaxVideoSize(Int.MAX_VALUE,heights[opt("max")])
   .setPreferredAudioLanguage(codes[opt("audioLang")])
   .setPreferredTextLanguage(codes.getOrNull(cc))
   .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,cc==languages.size)
   .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO,enabled("mono"))
   .setTunnelingEnabled(tiviTunnelingActive).build()
 }else p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
  .setForceLowestBitrate(opt("bitrate")==1)
  .setForceHighestSupportedBitrate(opt("bitrate")==2)
  .setMaxVideoSize(Int.MAX_VALUE,heights[opt("max")])
  .setPreferredAudioLanguage(codes[opt("audioLang")])
  .setPreferredTextLanguage(codes.getOrNull(cc))
  .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,cc==languages.size)
  .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO,enabled("mono")).build()
 if(movie)p.setPlaybackSpeed(speeds[opt("speed")])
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
