package com.mundi.iptvplayer

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer

private const val BACK_MS=10000L
private const val FORWARD_MS=30000L

private fun clock(ms:Long):String{
 val total=ms.coerceAtLeast(0)/1000
 return if(total>=3600)"%d:%02d:%02d".format(total/3600,total/60%60,total%60) else "%d:%02d".format(total/60,total%60)
}

/** Playback controls kept along the bottom, so the middle of the picture stays clear. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class FreeboxControls(private val host:Activity,private val exo:ExoPlayer,private val title:()->String,private val picture:()->Unit){
 private val density=host.resources.displayMetrics.density
 private fun dp(value:Int)=(value*density).toInt()
 private val name=text()
 private val now=text()
 private val total=text()
 private val bar=SeekBar(host).apply{max=1000;isFocusable=true}
 private lateinit var play:Button
 // Where repeated presses are heading, before the player is asked to jump once.
 private var target:Long?=null
 private var dragging=false
 private var swallowed=0
 val view=LinearLayout(host)

 private val hide=Runnable{if(exo.isPlaying && !dragging)view.visibility=View.GONE else later()}
 private val jumpNow=Runnable{target?.let{exo.seekTo(it)};target=null}
 private val tick=object:Runnable{
  override fun run(){
   refresh()
   view.postDelayed(this,500)
  }
 }

 init{
  view.orientation=LinearLayout.VERTICAL
  view.setPadding(dp(16),dp(20),dp(16),dp(8))
  view.background=GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,intArrayOf(0xE6000000.toInt(),0x00000000))
  view.addView(name)
  view.addView(LinearLayout(host).apply{
   gravity=android.view.Gravity.CENTER_VERTICAL
   addView(now)
   addView(bar,LinearLayout.LayoutParams(0,-2,1f))
   addView(total)
  })
  val row=LinearLayout(host).apply{gravity=android.view.Gravity.CENTER}
  fun key(label:String,run:()->Unit)=Button(host).also{button->
   button.text=label
   button.isAllCaps=false
   button.isSingleLine=true
   button.setPadding(0,0,0,0)
   button.minWidth=0
   button.minimumWidth=0
   button.setOnClickListener{run();later()}
   row.addView(button,LinearLayout.LayoutParams(0,-2,1f))
  }
  key("⏮"){if(exo.hasPreviousMediaItem())exo.seekToPreviousMediaItem()}
  key("−10 s"){jump(-BACK_MS)}
  play=key("⏸"){toggle()}
  key("+30 s"){jump(FORWARD_MS)}
  key("⏭"){if(exo.hasNextMediaItem())exo.seekToNextMediaItem()}
  key("♪"){audio()}
  key("⤢"){picture()}
  view.addView(row)
  bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
   override fun onProgressChanged(seekBar:SeekBar,value:Int,fromUser:Boolean){
    if(fromUser && exo.duration>0){target=exo.duration*value/1000;now.text=clock(target!!);later()}
   }
   override fun onStartTrackingTouch(seekBar:SeekBar){dragging=true}
   override fun onStopTrackingTouch(seekBar:SeekBar){dragging=false;view.post(jumpNow)}
  })
  view.visibility=View.GONE
  view.post(tick)
 }

 private fun text()=TextView(host).apply{setTextColor(Color.WHITE);textSize=15f;setPadding(dp(6),0,dp(6),0)}

 private fun refresh(){
  if(view.visibility!=View.VISIBLE)return
  val length=exo.duration.coerceAtLeast(0)
  val at=target ?: exo.currentPosition
  name.text=title()
  now.text=clock(at)
  total.text=clock(length)
  if(!dragging && length>0)bar.progress=(at*1000/length).toInt()
  play.text=if(exo.playWhenReady)"⏸" else "▶"
 }

 private fun later(){
  view.removeCallbacks(hide)
  view.postDelayed(hide,4000)
 }

 val shown get()=view.visibility==View.VISIBLE

 fun show(focus:View=play){
  if(!shown){view.visibility=View.VISIBLE;focus.requestFocus()}
  refresh()
  later()
 }
 fun dismiss(){view.visibility=View.GONE}
 fun toggleShown(){if(shown)dismiss() else show()}

 fun release(){
  view.removeCallbacks(tick)
  view.removeCallbacks(hide)
  view.removeCallbacks(jumpNow)
 }

 private fun toggle(){
  if(exo.playbackState==Player.STATE_ENDED)exo.seekTo(0)
  exo.playWhenReady=!exo.playWhenReady
 }

 /** Several presses in a row add up and cause a single jump. */
 private fun jump(delta:Long){
  val length=exo.duration
  val wanted=((target ?: exo.currentPosition)+delta).coerceAtLeast(0)
  target=if(length>0)wanted.coerceAtMost(length-1000) else wanted
  view.removeCallbacks(jumpNow)
  view.postDelayed(jumpNow,350)
  refresh()
 }

 private fun audio(){
  val tracks=exo.currentTracks.groups.filter{it.type==C.TRACK_TYPE_AUDIO}
   .flatMap{group->(0 until group.length).filter{group.isTrackSupported(it)}.map{group to it}}
  if(tracks.isEmpty())return
  val names=tracks.mapIndexed{number,(group,index)->
   val format=group.getTrackFormat(index)
   (if(group.isTrackSelected(index))"● " else "")+(format.label ?: format.language?.let{java.util.Locale(it).displayLanguage} ?: "Audio ${number+1}")
  }
  AlertDialog.Builder(host).setTitle("Audio").setItems(names.toTypedArray()){_,chosen->
   val (group,index)=tracks[chosen]
   exo.trackSelectionParameters=exo.trackSelectionParameters.buildUpon()
    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup,index)).build()
  }.show()
 }

 /** Remote keys. Returns true when the key has been used here. */
 fun key(event:KeyEvent):Boolean{
  val code=event.keyCode
  if(event.action!=KeyEvent.ACTION_DOWN){
   if(code==swallowed){swallowed=0;return true}
   return false
  }
  fun used():Boolean{swallowed=code;return true}
  when(code){
   KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_HEADSETHOOK->{toggle();show();return used()}
   KeyEvent.KEYCODE_MEDIA_PLAY->{exo.play();show();return used()}
   KeyEvent.KEYCODE_MEDIA_PAUSE->{exo.pause();show();return used()}
   KeyEvent.KEYCODE_MEDIA_REWIND->{jump(-BACK_MS);show(bar);return used()}
   KeyEvent.KEYCODE_MEDIA_FAST_FORWARD->{jump(FORWARD_MS);show(bar);return used()}
   KeyEvent.KEYCODE_MEDIA_NEXT->{if(exo.hasNextMediaItem())exo.seekToNextMediaItem();return used()}
   KeyEvent.KEYCODE_MEDIA_PREVIOUS->{if(exo.hasPreviousMediaItem())exo.seekToPreviousMediaItem();return used()}
  }
  val left=code==KeyEvent.KEYCODE_DPAD_LEFT
  val right=code==KeyEvent.KEYCODE_DPAD_RIGHT
  if(!shown){
   if(left || right){jump(if(left)-BACK_MS else FORWARD_MS);show(bar);return used()}
   if(code==KeyEvent.KEYCODE_DPAD_CENTER || code==KeyEvent.KEYCODE_ENTER){toggle();show();return used()}
   if(code==KeyEvent.KEYCODE_DPAD_UP || code==KeyEvent.KEYCODE_DPAD_DOWN){show();return used()}
   return false
  }
  later()
  if((left || right) && bar.hasFocus()){jump(if(left)-BACK_MS else FORWARD_MS);return used()}
  return false
 }
}
