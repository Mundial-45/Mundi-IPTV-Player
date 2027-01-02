package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

typealias Row=List<String>
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class Main:Activity() {
 val w get()=words
 val users by lazy{getSharedPreferences("users",0)}
 val profile by lazy{users.getString("active","").orEmpty()}
 val db:Library by lazy{Library(applicationContext,profile).apply{
  setWriteAheadLoggingEnabled(true)
  guidePart={runOnUiThread{if(!isFinishing && !isDestroyed)refresh()}}
 }}
 val prefs by lazy{getSharedPreferences("ui"+profile,0)}
 internal val logos by lazy{ChannelLogos(this)}
 val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
 var activeDsp:Dsp?=null
 internal var playerKey:PlayerReuseKey?=null
 internal var playerListener:Player.Listener?=null
 internal var analyticsListener:androidx.media3.exoplayer.analytics.AnalyticsListener?=null
 val systemPlayback by lazy{SystemPlayback(this)}
 var previewJob:Job?=null
 var listening=false
 // What the error record says about the channel on screen.
 internal var logName=""
 internal var logKind=""
 internal var openedAt=0L
 internal var pictureJob:Job?=null
 internal var pictureRepairs=0
 internal var pictureId=""
 internal var playingLive=false
 internal var justReturned=false
 internal var wasStopped=false
 lateinit var clockView:TextClock
 internal lateinit var levelNotice:LevelNotice
 var volumePercent=100
 var muted=false
 var pendingZap:Job?=null
 var pendingId=""
 lateinit var video:PlayerView
 internal lateinit var channelCurtain:View
 lateinit var panel:LinearLayout
 var wallpaperImage:android.graphics.Bitmap?=null
 lateinit var tabs:ViewGroup
 lateinit var qualityView:TextView
 val brokenUntil=mutableMapOf<String,Long>()
 internal lateinit var catalogGuide:LiveGuide
 internal var returningToGroup=false
 internal var catalogInside=false
 internal var rememberedChannel:String?=null
 internal var rememberedGroup:Shelf?=null
 internal var rememberedPage=0
 internal var playerBar:View?=null
 internal var playerBarVisible=false
 internal var playerStrip:ViewGroup?=null
 internal var autoTuneJob:Job?=null
 internal fun updateGuide(index:Int=list.selectedItemPosition.coerceAtLeast(0)){
  val show=mode==0 && catalogInside && list.isShown && panel.width>=dp(600) && panel.isShown
  catalogGuide.view.visibility=if(show)View.VISIBLE else View.GONE
  applyCatalogCardWidths()
  if(show)catalogGuide.show(items.getOrNull(index)) else catalogGuide.close()
 }
 internal fun applyCatalogCardWidths(){
  val parent=list.parent as? View ?: panel
  val available=(parent.width.takeIf{it>0}?:panel.width).coerceAtLeast(dp(240))
  val portrait=resources.configuration.screenHeightDp>resources.configuration.screenWidthDp
  val card=catalogCardWidthPx(available,cardWidthPercent(opt("cardWidth")),portrait,dp(220))
  fun size(view:View,width:Int,weight:Float){
   val lp=view.layoutParams as LinearLayout.LayoutParams
   lp.width=if(weight>0f)0 else width
   lp.weight=weight
   view.layoutParams=lp
  }
  if(rail.visibility==View.VISIBLE)size(rail,card,0f)
  if(list.visibility==View.VISIBLE){
   if(catalogGuide.view.visibility==View.VISIBLE)size(list,card,0f) else size(list,0,1f)
  }
  if(catalogGuide.view.visibility==View.VISIBLE)size(catalogGuide.view,0,1f)
 }
 internal fun focusGroup(){
  val index=(0 until rail.count).firstOrNull{rail.getItemAtPosition(it)==selectedShelf}?:0
  rail.requestFocus()
  rail.centerSelection(index)
  rail.markFocusVisible()
 }
 lateinit var rail:ListView
 var selectedShelf:Shelf?=null
 lateinit var list:GridView
 lateinit var status:TextView
 var player:ExoPlayer?=null
 var liveWindow:Dialog?=null
 var alternative:Dialog?=null
 internal var quranJob:Job?=null
 var vlcPlayer:org.videolan.libvlc.MediaPlayer?=null
 var cleanAudio=false
 var current=""
 var previous=""
 var page=0
 var mode=0
 var search=""
 var genre=""
 var items=listOf<Row>()
 var fetching:Job?=null
 var reconnect:Job?=null
 var fileGuide=""
 
 @Volatile var unlocked=false
 var timer:Job?=null
 var movie=false
 
 val mint=Color.rgb(41,227,191)
 fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 fun box(vertical:Boolean=true)=LinearLayout(this).apply{orientation=if(vertical)LinearLayout.VERTICAL else LinearLayout.HORIZONTAL}
 fun button(label:String,action:()->Unit)=Button(this).apply{
  text=label
  textSize=14f
  isAllCaps=false
  setOnClickListener{action()}
 }
 fun menu(title:String,options:List<String>,selected:Int=0,back:(()->Unit)?=null,action:(Int)->Unit){
  if(BuildConfig.LITE && vlcLabel in options){
   val indices=options.indices.filter{options[it]!=vlcLabel}
   menu(title,indices.map{options[it]},indices.indexOf(selected).coerceAtLeast(0),back){action(indices[it])}
   return
  }
  val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar)
  val playerMenu=title.contains(" fps · ")
  val menuMode=if(playerMenu)opt("menuStyle") else 0
  if(playerMenu && video.useController && enabled("keepHud")){video.controllerShowTimeoutMs=0;video.showController()}
  if(playerMenu)dialog.setOnDismissListener{video.controllerShowTimeoutMs=timeouts[opt("hud")]*1000}

  val mobile=resources.configuration.screenWidthDp<600
  val preferences=title.startsWith(propertiesTitle) || pages.values.any{it.title==title} || byKey.values.any{it.title==title}
  val handsetPage=title==sections[4] || title in keyNames
  val sheet=box().apply{
   background=android.graphics.drawable.GradientDrawable().apply{
    setColor(if(handsetPage)Color.rgb(49,49,57) else if(preferences)Color.rgb(21,52,63) else Color.rgb(13,28,48))
    cornerRadius=if(mobile)dp(9).toFloat() else 0f
   }
   setPadding(dp(10),dp(10),dp(10),dp(10))
  }
  val header=box(false).apply{gravity=Gravity.CENTER_VERTICAL}
  sheet.addView(header)
  header.addView(tab(if(resources.configuration.layoutDirection==View.LAYOUT_DIRECTION_RTL)"→" else "←"){dialog.cancel()}.apply{
   contentDescription=getString(android.R.string.cancel)
   layoutParams=LinearLayout.LayoutParams(dp(48),dp(48))
   setPadding(0,0,0,0)
  })
  header.addView(TextView(this).apply{
   text=title
   setTextColor(mint)
   textSize=19f
   maxLines=3
   setPadding(dp(12),dp(8),dp(8),dp(16))
   accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
  },LinearLayout.LayoutParams(0,-2,1f))
  if(pages.values.any{it.title==title} || title in sections){
   header.addView(tab(w[4]){dialog.dismiss();searchSettings()}.apply{
    setPadding(dp(8),0,dp(8),0)
    layoutParams=LinearLayout.LayoutParams(-2,dp(48))
   })
  }
  val choices=GridView(this).apply{
   numColumns=if(menuMode==0)1 else if(menuMode<=3)2 else 3
   verticalSpacing=dp(2)
   horizontalSpacing=dp(2)
   adapter=object:ArrayAdapter<String>(this@Main,android.R.layout.simple_list_item_1,options){
    override fun getView(i:Int,v:View?,parent:ViewGroup):View=((v as? TextView)?:TextView(this@Main)).apply{
     val line=options[i]
     text=android.text.SpannableString(line).apply{
      val start=line.indexOf('\n')+1
      if(start>0)setSpan(android.text.style.RelativeSizeSpan(.78f),start,length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
     }
     gravity=Gravity.CENTER_VERTICAL
     minHeight=dp(48)
     textSize=prefs.getInt("size",16).toFloat()
     setPadding(dp(12),dp(8),dp(12),dp(8))
     paintCell(this,false)
     if(preferences){
      setTextColor(if(handsetPage && line.startsWith("✓"))0xff91e4aa.toInt() else Color.WHITE)
      background=android.graphics.drawable.StateListDrawable().apply{
       for(state in listOf(android.R.attr.state_pressed,android.R.attr.state_selected,android.R.attr.state_focused))
        addState(intArrayOf(state),android.graphics.drawable.ColorDrawable(0xff954d12.toInt()))
       addState(intArrayOf(),android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
      }
     }
    }
   }
   setOnItemClickListener{_,_,i,_->dialog.dismiss();action(i)}
  }
  sheet.addView(choices,LinearLayout.LayoutParams(-1,if(mobile)-2 else 0,1f))
  dialog.setContentView(sheet)
  dialog.setCanceledOnTouchOutside(true)
  dialog.setOnCancelListener{back?.invoke()}
  dialog.window?.apply{
   setGravity(when(menuMode){1,4->Gravity.TOP;2->Gravity.CENTER;3,5->Gravity.BOTTOM;else->if(mobile)Gravity.CENTER else Gravity.END})
   setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
   setDimAmount(.32f)
   addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
   setLayout(minOf(dp(if(menuMode>0)720 else 420),resources.displayMetrics.widthPixels-if(mobile)dp(32) else 0),if(mobile || menuMode>0)-2 else -1)
  }
  dialog.show()
  if(playerMenu && opt("timeout")!=0){
   val task=Runnable{if(dialog.isShowing)dialog.dismiss()}
   fun restart(){choices.removeCallbacks(task);choices.postDelayed(task,timeouts[opt("timeout")]*1000L)}
   dialog.setOnKeyListener{_,_,_->restart();false}
   choices.setOnTouchListener{_,_->restart();false}
   restart()
  }
  choices.requestFocus()
  choices.setSelection(selected)
 }
 fun message(t:String)=Toast.makeText(this,t,Toast.LENGTH_SHORT).show()
 fun work(block:()->Unit){
  message(w[40])
  scope.launch {
   try{withContext(Dispatchers.IO){block()};refresh();message("✓")}
   catch(e:Exception){message(if(e is SourceError)importReason(e) else w[22]+" · "+e.javaClass.simpleName)}
  }
 }
 override fun attachBaseContext(newBase:Context){
  super.attachBaseContext(AppLocale.wrap(newBase))
  AppLocale.bind(this)
 }
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 internal fun newVideoView():PlayerView{
  val video=layoutInflater.inflate(R.layout.live_player,null) as PlayerView
  video.setKeepContentOnPlayerReset(false)
  video.setShutterBackgroundColor(Color.BLACK)
  // Cover the SurfaceView before the channel list closes, even during the DB lookup.
  channelCurtain=View(this).apply{
   tag="channel-curtain"
   setBackgroundColor(Color.BLACK)
   visibility=View.GONE
   importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
  }
  val output=requireNotNull(video.videoSurfaceView)
  val content=output.parent as ViewGroup
  content.addView(channelCurtain,content.indexOfChild(output)+1,ViewGroup.LayoutParams(-1,-1))
  video.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
  video.videoSurfaceView?.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->pictureEffects()}
  video.useController=false
  video.blockDpadFocus()
  video.setOnLongClickListener{if(isLive())controls() else wheel();true}
  video.setOnClickListener{if(isLive() && panel.visibility==View.GONE)livePanel()}
  return video
 }
 // After the background, the old screen can stay black although frames are still sent to it.
 // A new one is the same fresh start the app gets when it is opened.
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 internal fun renewVideoView(){
  val old=video
  val parent=old.parent as? ViewGroup?:return
  val at=parent.indexOfChild(old)
  val params=old.layoutParams
  val shape=old.resizeMode
  val focused=old.hasFocus()
  old.player=null
  parent.removeViewAt(at)
  video=newVideoView()
  video.resizeMode=shape
  parent.addView(video,at,params)
  videoAppearance()
  overlay()
  if(focused)video.requestFocus()
 }
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  AppLocale.bind(this)
  ErrorLog.init(this)
  watchVpn()
  runCatching{if(Ikev2Vpn.active(this))askIkev2Permission()}.onFailure{ErrorLog.add("VPN","start",ErrorLog.cause(it))}
  // The volume buttons always mean media volume, also before anything is playing.
  volumeControlStream=android.media.AudioManager.STREAM_MUSIC
  statusBar(true)
  prefs.edit().remove("opt.sleep").apply()
  if(!BuildConfig.LITE && !prefs.contains("vlcDefault21")){
   prefs.edit().putBoolean("vlcDefault21",true).putInt("opt.engine",2).apply()
  }
  mode=listOf(0,1,2,3,42)[opt("start")]
  val root=FrameLayout(this)
  video=newVideoView()
  root.setBackgroundColor(Color.BLACK)
  root.addView(video)
  panel=box()
  panel.setBackgroundColor(Color.rgb(8,20,39))
  panel.setPadding(dp(12),dp(10),dp(12),dp(10))
  root.addView(panel)
  clockView=TextClock(this).apply{
   visibility=View.GONE
   setTextColor(Color.WHITE)
   setBackgroundColor(Color.TRANSPARENT)
   typeface=android.graphics.Typeface.DEFAULT_BOLD
   setShadowLayer(dp(2).coerceAtLeast(1).toFloat(),0f,dp(1).toFloat(),Color.BLACK)
   setPadding(dp(8),dp(3),dp(8),dp(3))
  }
  qualityView=TextView(this).apply{
   visibility=View.GONE
   setTextColor(Color.WHITE)
   setPadding(dp(9),dp(5),dp(9),dp(5))
   setBackgroundColor(0xB0091925.toInt())
  }
  root.addView(qualityView,FrameLayout.LayoutParams(-2,-2))
  root.addView(clockView,FrameLayout.LayoutParams(-2,-2))
  watchClockDate()
  levelNotice=LevelNotice(this,root)
  status=TextView(this).apply{textSize=18f;setTextColor(mint);text="◉   Mundi IPTV Player"}
  panel.addView(status)
  val wide=leftBar()
  tabs=box(wide)
  val body=box(false).apply{setPadding(0,dp(8),0,0)}
  panel.addView(body,LinearLayout.LayoutParams(-1,0,1f))
  installTabs(body)
  rail=ListView(this).apply{divider=null;dividerHeight=dp(5);isVerticalScrollBarEnabled=false;bindFocusVisibility()}
  body.addView(rail,LinearLayout.LayoutParams(0,-1,.34f).apply{marginEnd=dp(8)})
  list=GridView(this).apply{horizontalSpacing=dp(6);verticalSpacing=dp(5);bindFocusVisibility();visibility=View.GONE}
  body.addView(list,LinearLayout.LayoutParams(0,-1,.66f))
  catalogGuide=LiveGuide(this,true)
  body.addView(catalogGuide.view,LinearLayout.LayoutParams(0,-1,.61f).apply{marginStart=dp(8)})
  catalogGuide.view.visibility=View.GONE
  panel.addOnLayoutChangeListener{_,l,_,r,_,oldL,_,oldR,_->if(r-l!=oldR-oldL){applyCatalogCardWidths();updateGuide()}}
  list.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
   override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){updateGuide(position);previewOnFocus(position)}
   override fun onNothingSelected(parent:AdapterView<*>?)=Unit
  }
  tabs.addView(tab(w[0]){select(0)})
  tabs.addView(tab("★ "+w[2]){select(2)})
  tabs.addView(tab("▦ "+w[7]){timetable()})
  tabs.addView(tab(w[1]){select(1)})
  tabs.addView(tab(w[4]){navigate(4)})
  tabs.addView(tab(w[3]){select(3)})
  tabs.addView(tab(w[42]){select(42)})
  tabs.addView(tab("⚙ "+settingsTitle){settings()})
  if(wide){
   for(i in 0 until tabs.childCount){
    val cell=tabs.getChildAt(i) as TextView
    cell.layoutParams=LinearLayout.LayoutParams(-1,dp(49)).apply{bottomMargin=dp(4)}
    showNavIcon(cell,i)
   }
  }
  finishTabs()
  refreshFreeboxTabs()
  updateModules()
  list.setOnItemClickListener{_,_,i,_->if(i<items.size) play(items[i][0]) else turn(i)}
  list.setOnItemLongClickListener{_,_,i,_->if(i<items.size) context(items[i]);true}
  setContentView(root)
  window.decorView.layoutDirection=if(AppLocale.rtl(uiLocale()))View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
  applySystem()
  backgroundImage()
  refresh()
  logos.prefetch()
  schedule()
  restoreAlerts()
  restoreAutoTunes()
  consumeAutoTuneIntent(intent)
  scope.launch{
   if(withContext(Dispatchers.IO){db.rows("SELECT id FROM sources LIMIT 1").isEmpty()}) {if(!restricted())add()}
   else if(prefs.getBoolean("auto",false)) prefs.getString("last",null)?.let{play(it)}
  }
 }
 fun navigate(i:Int){
    if(restricted() && i in listOf(5,17,46,47,48)){parental();return}
    when(i){
     4->form(w[i],listOf(w[i])){search=it[0];select(4)}
     5->sources()
     6->audio()
     32->controls()
     33->{val on=!prefs.getBoolean("auto",false);prefs.edit().putBoolean("auto",on).apply();message(if(on)"✓" else "×")}
     48->profiles()
     50->menu(w[50],listOf(w[51],"6 h","12 h","18 h","24 h","48 h")){
      prefs.edit().putInt("hours",listOf(0,6,12,18,24,48)[it]).apply()
      schedule()
     }
     52->scope.launch{
      message(w[40])
      val versions=runCatching{withContext(Dispatchers.IO){releases()}}.getOrElse{message(w[22]);return@launch}
      val installed=packageManager.getPackageInfo(packageName,0).versionName
      menu("Mundi $installed",versions.map{it.tag+if(it.tag=="v$installed")" ✓" else ""}){v->
       val release=versions[v]
       AlertDialog.Builder(this@Main).setTitle(release.tag).setMessage(release.notes).setPositiveButton("GitHub ↗"){_,_->
        runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(release.link)))}.onFailure{message(w[22])}
       }.show()
      }
     }
     46,47->backupPicker(i)
     44->menu(w[i],listOf("14","18","22","26")){prefs.edit().putInt("size",14+4*it).apply();refresh()}
     else->select(i)
    }
 }
 fun profiles(){
  val names=users.all.keys.filter{it.startsWith("id-")}.sorted()
  val ids=listOf("")+names
  menu(w[48],ids.map{(if(it==profile)"✓ " else "")+users.getString(it,"Mundi")}+("+ "+w[8])){i->
   fun switch(id:String){
    release()
    users.edit().putString("active",id).apply()
    recreate()
   }
   if(i<ids.size)switch(ids[i])
   else form(w[48],listOf(w[11])){fields->
    if(fields[0].isNotBlank()){
     val id="id-"+java.util.UUID.randomUUID()
     users.edit().putString(id,fields[0]).apply()
     switch(id)
    }
   }
  }
 }
 var updating:Job?=null
 fun select(m:Int){if(mode!=m)selectedShelf=null;catalogInside=false;mode=m;page=0;refresh()}
 fun turn(i:Int){page+=if(i==items.size && page>0)-1 else 1;refresh()}
 fun guide(row:Row)=channelGuide(row)
 internal var pendingAlert:(()->Unit)?=null
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==904){
   val action=pendingAlert
   pendingAlert=null
   if(grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED)action?.invoke() else message(w[22]+" · "+guideSections[5])
  }
 }
 fun form(title:String,hints:List<String>,done:(List<String>)->Unit){
  val b=box()
  val fields=hints.map{h->EditText(this).apply{
   hint=h
   setSingleLine()
   if(h==w[38])inputType=129
   b.addView(this)
   if(h=="URL")b.addView(urlVisibility(this))
  }}
  AlertDialog.Builder(this).setTitle(title).setView(ScrollView(this).apply{addView(b)})
   .setPositiveButton(w[21]){_,_->done(fields.map{it.text.toString().trim()})}.show()
 }
 fun pick(id:String=""){
  fileGuide=id
  runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1)}.onFailure{message(w[22])}
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==OpenVpn.CONSENT || requestCode==OpenVpn.SYSTEM_CONSENT){if(resultCode==RESULT_OK)vpnSetUp();return}
  if(requestCode==LAN_CONSENT){recreate();return}
  if(requestCode==Ikev2Vpn.CONSENT){if(resultCode==RESULT_OK)runCatching{Ikev2Vpn.plan()};return}
  if(requestCode==QR_CAMERA){if(resultCode==RESULT_OK)cameraPlaylist(data);return}
  if(requestCode==QR_IMAGE && resultCode!=RESULT_OK)return
  if(requestCode==901){
   data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let{search=it;browse();select(4)}
   return
  }
  if(resultCode!=RESULT_OK)return
  val uri=data?.data ?: return
  if(restricted()){parental{handleFile(requestCode,uri)};return}
  handleFile(requestCode,uri)
 }
 internal fun handleFile(requestCode:Int,uri:Uri){
  if(requestCode==LOGO_TREE){useLogoTree(uri);return}
  if(requestCode==QR_IMAGE){readQr(uri);return}
  if(requestCode==82){backgroundImage(uri);return}
  if(requestCode in 46..47){transferFile(requestCode,uri);return}
  if(requestCode==EXPORT_LINKS || requestCode==EXPORT_PLAIN){saveList(uri,requestCode==EXPORT_LINKS);return}
  val id=fileGuide
  work{
   contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
   if(id.isBlank())db.load(w[9],uri.toString(),"","") else db.guide(id,uri.toString())
  }
 }
 fun add(){
  menu(w[23],listOf("M3U / M3U8 · URL","M3U · "+w[9],w[10]+" · HLS / DASH / RTSP / RTMP / MP4","Xtream · get.php","Xtream API · "+w[0],"Xtream API · VOD",tr("M3U · Imagen QR|M3U · QR image|M3U · Image QR|M3U · صورة QR"))+cameraChoices()){i->
   when(i){1->pick();6->pickQr();7->scanPlaylist();else->providerForm(i)}
  }
 }
 fun sources(){
  scope.launch{
   val data=withContext(Dispatchers.IO){db.rows("SELECT id,label,enabled,addr,agent,ref,direct FROM sources")}
   menu(w[5],listOf("+ "+w[8])+data.map{(if(it[2]=="1")"✓ " else "× ")+it[1]}){index->
    if(index==0)add() else {
     sourceActions(data[index-1][0])
    }
   }
  }
 }
 // Player menu lives in PlayerBarUi.controls() as a VLC-style bottom bar.
 /** A phone keeps its status bar in the menus and lists; video and TV use the whole screen. */
 internal fun statusBar(wanted:Boolean){
  val television=resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK==android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
  if(wanted && !television)window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
  else window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
 }
 fun full(){
  statusBar(false)
  hidePlayerBar()
  catalogGuide.close()
  panel.visibility=View.GONE
  video.layoutParams=FrameLayout.LayoutParams(-1,-1)
  video.controllerAutoShow=movie || inArchive
  video.useController=movie || inArchive
  if(!video.useController)video.hideController()
  overlay()
  video.isFocusable=true
  video.isFocusableInTouchMode=false
  video.descendantFocusability=ViewGroup.FOCUS_AFTER_DESCENDANTS
  video.requestFocus()
  measureBars()
  matchRefresh(player?.videoFormat?.frameRate?:-1f)
 }
 fun browse(){
  statusBar(true)
  hidePlayerBar()
  restoreDisplay()
  if(retryChannel!=null && player!=null)release()
  clearNotice()
  historyDown=false
  clearBanner()
  video.useController=false
  panel.visibility=View.VISIBLE
  updateGuide()
  val metrics=resources.displayMetrics
  when{
   player==null || !enabled("preview")->{
    video.layoutParams=FrameLayout.LayoutParams(0,0)
    panel.layoutParams=FrameLayout.LayoutParams(-1,-1)
   }
   metrics.heightPixels>metrics.widthPixels->{
    val preview=minOf(metrics.widthPixels*9/16,metrics.heightPixels/3)
    video.layoutParams=FrameLayout.LayoutParams(-1,preview,Gravity.TOP)
    panel.layoutParams=FrameLayout.LayoutParams(-1,-1).apply{topMargin=preview}
   }
   else->{
    val width=metrics.widthPixels*panelWidths[opt("width")]/100
    val right=enabled("listRight")
    video.layoutParams=FrameLayout.LayoutParams(metrics.widthPixels-width,-1,if(right)Gravity.START else Gravity.END)
    panel.layoutParams=FrameLayout.LayoutParams(width,-1,if(right)Gravity.END else Gravity.START)
   }
  }
  overlay()
  video.blockDpadFocus()
  restoreCatalogFocus(if(!catalogInside && rail.isShown)NavPane.CATEGORIES else NavPane.CHANNELS)
  if(list.isShown)list.centerSelection(items.indexOfFirst{it[0]==current})
 }
 var playbackJob:Job?=null
 var playSession=0L
 var androidSessionId=0L
 var vlcSessionId=0L
 var androidClosing:Job?=null
 internal var firstFrameRendered=false
 internal var firstFrameJob:Job?=null
 internal var readyForFrameAt=0L
 internal var archiveMark:Mark?=null
 internal var archiveUrl:String?=null
 internal var pausedArchive:Triple<String,Mark?,Long>?=null
 var inArchive=false
 var watch:Job?=null
 var activeReader=0
 var decoderName=""
 var lastMpvAbi=""
 var lastVlcAbi=""
 var tiviTunnelAllowed=true
 var tiviTunnelingActive=false
 internal val streamClient by lazy{
  okhttp3.OkHttpClient.Builder()
   .followRedirects(true)
   .followSslRedirects(true)
   .connectionPool(okhttp3.ConnectionPool(8,5,java.util.concurrent.TimeUnit.MINUTES))
   .connectTimeout(6,java.util.concurrent.TimeUnit.SECONDS)
   .readTimeout(15,java.util.concurrent.TimeUnit.SECONDS)
   .build()
 }
 internal var tsConnection:TsDelivery?=null
 internal var barZoom=1f
 internal var barJob:Job?=null
 internal var readyAt=0L
 var vlcClosing:Job?=null
 var mpvClosing:Job?=null
 var mpvSessionId=0L
 internal var vpnHeld:Job?=null
 internal var vpnWatch:android.net.ConnectivityManager.NetworkCallback?=null
 var historyDown=false
 var bannerHeader:View?=null
 var bannerView:View?=null
 var notice:TextView?=null
 var retryChannel:(()->Unit)?=null
 var bannerJob:Job?=null
 fun zap(delta:Int,reader:Int?=null){
  if(items.isEmpty())return
  val target=pendingId.ifEmpty{current}
  val active=items.indexOfFirst{it[0]==target}
  val i=zapIndex(items.map{it[0]},active,if(enabled("reverse"))-delta else delta,enabled("wrap"),
   if(opt("skipBroken")>0)brokenUntil else emptyMap(),SystemClock.elapsedRealtime())?:return
  pendingZap?.cancel()
  pendingId=items[i][0]
  pendingZap=scope.launch{
   delay(zapDelays[opt("zapDelay")].toLong())
   val id=pendingId
   pendingId=""
   pendingZap=null
   play(id,forcedEngine=reader)
  }
  list.setSelection(i)
 }
 var digits=""
 var tune:Job?=null
 internal val handset by lazy { Handset(this) }
 override fun onWindowFocusChanged(hasFocus:Boolean){
  super.onWindowFocusChanged(hasFocus)
  if(!hasFocus)handset.cancel()
 }
 internal fun backToGroups():Boolean{
  if(!panel.isShown || playerBarVisible || !catalogInside || mode !in 0..1 || enabled("plain") || catalogGuide.listHasFocus())return false
  catalogInside=false
  refresh()
  return true
 }
 override fun onBackPressed(){
  if(playerBarVisible){hidePlayerBar();return}
  if(panel.visibility==View.INVISIBLE){
   val reader=alternative as? ReaderDialog
   if(reader!=null)reader.onBackPressed()
   else{
    stopToCatalog()
   }
   return
  }
  if(backToGroups())return
  if(panel.visibility==View.GONE){
    val back=opt("backMode")
    if(stopOnBack(back,isLive(),enabled("preview"))){
     stopToCatalog()
     return
    }
    when(back){
     2->if(packageManager.hasSystemFeature("android.software.picture_in_picture") && !isInPictureInPictureMode){
      playerAction(17)
      if(!isInPictureInPictureMode){if(isLive())stopToCatalog() else browse()}
     }else if(isLive())stopToCatalog() else browse()
     else->browse()
    }
   } else if(catalogGuide.listHasFocus()){
    catalogGuide.leaveList()
    if(items.isNotEmpty()){list.requestFocus();list.markFocusVisible()} else focusGroup()
   }
   else if(list.hasFocus() && (rail.count>0 || catalogInside)){
    catalogInside=false
    refresh()
    focusGroup()
   } else if(enabled("confirm")){
    AlertDialog.Builder(this).setTitle(tr("¿Salir de Mundi?|Exit Mundi?|Quitter Mundi ?|خروج؟")).setPositiveButton("OK"){_,_->finish()}.setNegativeButton(android.R.string.cancel,null).show()
   }else super.onBackPressed()
 }
 internal var consumingBack=false
 override fun dispatchKeyEvent(event:KeyEvent):Boolean{
  if(event.keyCode==KeyEvent.KEYCODE_BACK){
   if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0){
    consumingBack=false
    if(panel.visibility==View.GONE && !playerBarVisible && handset.handle(event){super.dispatchKeyEvent(it)})return true
    if(panel.visibility!=View.VISIBLE || playerBarVisible){
     consumingBack=true
     onBackPressed()
    }else consumingBack=backToGroups()
   }
   if(consumingBack){
    if(event.action==KeyEvent.ACTION_UP)consumingBack=false
    return true
   }
  }
  if(playerBarVisible && handset.toolbarKey(event,playerStrip){super.dispatchKeyEvent(it)})return true
  if(event.keyCode==KeyEvent.KEYCODE_DPAD_LEFT && returningToGroup){
   if(event.action==KeyEvent.ACTION_UP || event.repeatCount==0)returningToGroup=false
   if(event.action==KeyEvent.ACTION_UP || event.repeatCount>0)return true
  }
  if(handset.handle(event){super.dispatchKeyEvent(it)})return true
  if(event.action==KeyEvent.ACTION_DOWN && panel.isShown && liveWindow?.isShowing!=true &&
     event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN)){
   val wrapList=when{
    rail.hasFocus()->rail
    list.hasFocus()->list
    else->null
   }
   if(wrapList!=null){
    val wrap=wrapTarget(wrapList.selectedItemPosition,if(event.keyCode==KeyEvent.KEYCODE_DPAD_DOWN)1 else -1,wrapList.count)
    if(wrap!=null){
     wrapList.setSelection(wrap)
     wrapList.post{wrapList.setSelection(wrap);wrapList.markFocusVisible()}
     return true
    }
   }
  }
  if(event.action==KeyEvent.ACTION_DOWN && panel.isShown && liveWindow?.isShowing!=true &&
     event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN)){
   val pane=catalogPane()
   if(pane==NavPane.GUIDE){
    if(event.keyCode==catalogStartKey() || event.keyCode==KeyEvent.KEYCODE_BACK){
     catalogGuide.leaveList()
     if(items.isNotEmpty()){list.requestFocus();list.markFocusVisible()}
    }
    return true
   }
   if(pane==NavPane.NONE){
    restoreCatalogFocus(pane)
    return true
   }
   if(event.repeatCount==0){
    val start=event.keyCode==catalogStartKey()
    val end=event.keyCode==catalogEndKey()
    if(start || end){
     val firstColumn=list.selectedItemPosition.coerceAtLeast(0)%list.numColumns.coerceAtLeast(1)==0
     if(pane==NavPane.SIDEBAR && !leftBar()){
      // Bottom/top bars keep left/right inside the tab strip.
     }else when(catalogHorizontalTarget(pane,start,firstColumn,rail.count>0 && mode in 0..1,leftBar())){
      NavPane.CATEGORIES->{
       if(pane==NavPane.CHANNELS){
        returningToGroup=true
        catalogInside=false
        refresh()
       }
       focusGroup()
       return true
      }
      NavPane.CHANNELS->{
       if(!catalogInside && rail.isShown && rail.count>0){
        catalogInside=true
        refresh()
        return true
       }
       if(items.isNotEmpty()){
        list.requestFocus()
        list.markFocusVisible()
        return true
       }
      }
      NavPane.GUIDE->{
       if(mode==0 && catalogGuide.view.isShown && catalogGuide.enterList())return true
      }
      NavPane.SIDEBAR->{
       tabs.focusVisibleTab(tabs.findFocusedTabIndex().coerceAtLeast(0))
       return true
      }
      else->if(end && pane==NavPane.CHANNELS && !(enabled("pageKeys") && list.count>items.size+(if(page>0)1 else 0)))return true
     }
    }
   }
  }
  if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0){
   if(mode in 0..1 && rail.count>0){
    if(event.keyCode==catalogStartKey() && list.hasFocus() &&
       list.selectedItemPosition.coerceAtLeast(0)%list.numColumns.coerceAtLeast(1)==0){
     returningToGroup=true
     catalogInside=false
     refresh()
     focusGroup()
     return true
    }
    if(event.keyCode==catalogEndKey() && rail.hasFocus()){
     catalogInside=true
     refresh()
     return true
    }
    if(event.keyCode==catalogEndKey() && list.hasFocus() && catalogGuide.view.isShown){
     if(catalogGuide.enterList())return true
    }
   }
   if(list.hasFocus() && enabled("pageKeys") && event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT)){
    if(event.keyCode==KeyEvent.KEYCODE_DPAD_LEFT && page>0){page--;refresh();return true}
    if(event.keyCode==KeyEvent.KEYCODE_DPAD_RIGHT && list.count>items.size+(if(page>0)1 else 0)){page++;refresh();return true}
   }
   if(!enabled("systemDigits") && event.keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9){
    digits=(digits+(event.keyCode-KeyEvent.KEYCODE_0)).takeLast(5)
    status.text=digits
    tune?.cancel()
    tune=scope.launch{
     delay(850)
     val n=digits.toIntOrNull()?:return@launch
     digits=""
     val id=if(enabled("position") || (mode==2 && prefs.getInt("opt.favNumbers",0)==1))items.getOrNull(n-1-page*shelfSizes[opt("page")])?.first() else withContext(Dispatchers.IO){db.rows("SELECT m.id FROM media m JOIN sources s ON m.src=s.id WHERE channelNo=? AND enabled=1 AND hidden=0 ${limitSql()} ORDER BY m.id LIMIT 1",n.toString()).firstOrNull()?.first()}
     val fallback=items.getOrNull(n-1-page*shelfSizes[opt("page")])?.takeIf{it[8].isEmpty()}?.first()
     if(id!=null || fallback!=null)play(id?:fallback!!) else message(w[41])
     refresh()
    }
    return true
   }
  }
  return super.dispatchKeyEvent(event)
 }
 override fun onKeyDown(k:Int,e:KeyEvent):Boolean{
  when(k){
   KeyEvent.KEYCODE_CHANNEL_UP->zap(1)
   KeyEvent.KEYCODE_CHANNEL_DOWN->zap(-1)
   KeyEvent.KEYCODE_LAST_CHANNEL->if(previous.isNotEmpty())play(previous)
   KeyEvent.KEYCODE_INFO->if(player!=null)wheel() else diagnostics()
   KeyEvent.KEYCODE_MENU->if(player!=null)controls() else settings()
   KeyEvent.KEYCODE_BACK->{
    if(e.repeatCount==0)onBackPressed()
   }
   else->return super.onKeyDown(k,e)
  }
  return true
 }
 override fun onNewIntent(intent:Intent){
  super.onNewIntent(intent)
  setIntent(intent)
  consumeAutoTuneIntent(intent)
 }
 override fun onConfigurationChanged(newConfig:android.content.res.Configuration){
  AppLocale.enforce(this)
  super.onConfigurationChanged(newConfig)
  if(panel.isShown)browse() else if(player!=null)full()
 }
 override fun onUserLeaveHint(){
  super.onUserLeaveHint()
  if(enabled("pipHome") && player?.isPlaying==true && panel.visibility==View.GONE && !isInPictureInPictureMode && packageManager.hasSystemFeature("android.software.picture_in_picture"))playerAction(17)
 }
 override fun onStop(){
  super.onStop()
  quranJob?.cancel()
  pictureJob?.cancel()
  wasStopped=true
  catalogGuide.close()
  previewJob?.cancel()
  if(!Athan.showing && systemPlayback.keepAudio()){
   listening=true
   player?.let{it.trackSelectionParameters=it.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO,true).build()}
   return
  }
  alternative?.dismiss()
  if(unlocked && !Athan.showing && !isChangingConfigurations && !isFinishing)lockNow()
  tune?.cancel()
  digits=""
  playbackJob?.cancel()
  if(inArchive && !panel.isShown && !restricted())archiveUrl?.let{pausedArchive=Triple(it,archiveMark,player?.currentPosition?:0L)}
  release()
 }
 override fun onUserInteraction(){
  super.onUserInteraction()
  quranJob?.cancel()
 }
 override fun onStart(){
  super.onStart()
  AppLocale.enforce(this)
  runCatching{Ikev2Vpn.showRecoverNotice(this)}
  // A folder may have just been saved or removed in Mi Freebox.
  if(::tabs.isInitialized)refreshFreeboxTabs()
  // Back from the background the old video output can stay black while the sound plays.
  if(current.isNotBlank())justReturned=true
  if(wasStopped){wasStopped=false;renewVideoView()}
  if(listening){listening=false;configurePlayer();player?.let{rebindVideoSurface(it);watchPicture()}}
  updateGuide()
  if(current.isNotBlank() && player==null && panel.visibility==View.GONE){
   val saved=pausedArchive
   reviveVideoSurface(true)
   openedAt=SystemClock.elapsedRealtime()
   if(saved!=null)play(current,saved.first,resumeAt=saved.third,mark=saved.second) else play(current)
  }
 }
 override fun onDestroy(){
  vpnWatch?.let{runCatching{getSystemService(android.net.ConnectivityManager::class.java).unregisterNetworkCallback(it)}}
  switchingReader()
  alternative?.dismiss()
  release()
  val job=scope.coroutineContext[Job]!!
  job.invokeOnCompletion{db.close()}
  scope.cancel()
  super.onDestroy()
 }
}
