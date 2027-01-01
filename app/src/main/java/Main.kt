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
 private var playerKey:PlayerReuseKey?=null
 private var playerListener:Player.Listener?=null
 private var analyticsListener:androidx.media3.exoplayer.analytics.AnalyticsListener?=null
 val systemPlayback by lazy{SystemPlayback(this)}
 var previewJob:Job?=null
 var listening=false
 // What the error record says about the channel on screen.
 internal var logName=""
 internal var logKind=""
 private var openedAt=0L
 private var pictureJob:Job?=null
 private var pictureRepairs=0
 private var pictureId=""
 private var playingLive=false
 private var justReturned=false
 private var wasStopped=false
 lateinit var clockView:TextClock
 internal lateinit var levelNotice:LevelNotice
 var volumePercent=100
 var muted=false
 var pendingZap:Job?=null
 var pendingId=""
 lateinit var video:PlayerView
 private lateinit var channelCurtain:View
 lateinit var panel:LinearLayout
 var wallpaperImage:android.graphics.Bitmap?=null
 lateinit var tabs:ViewGroup
 lateinit var qualityView:TextView
 val brokenUntil=mutableMapOf<String,Long>()
 internal lateinit var catalogGuide:LiveGuide
 private var returningToGroup=false
 internal var catalogInside=false
 internal var rememberedChannel:String?=null
 internal var rememberedGroup:Shelf?=null
 internal var rememberedPage=0
 internal var playerBar:View?=null
 internal var playerBarVisible=false
 internal var playerStrip:ViewGroup?=null
 internal var autoTuneJob:Job?=null
 private fun updateGuide(index:Int=list.selectedItemPosition.coerceAtLeast(0)){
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
 private fun newVideoView():PlayerView{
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
 private fun renewVideoView(){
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
 fun refresh(){
  updateModules()
  logos.noteGuideStamp(prefs.getLong("xmlStamp",0L))
  fetching?.cancel()
  val pane=if(panel.isShown)catalogPane() else NavPane.CHANNELS
  val tabIndex=tabs.findFocusedTabIndex()
  fetching=scope.launch{
   val flat=enabled("plain")
   val shelves=if(mode in 0..1 && !flat)withContext(Dispatchers.IO){db.shelves(mode==1,limitSql(),enabled("mergeGroups"))}else emptyList()
   showShelves(shelves)
   val grouped=groupedCatalog(mode,flat,shelves.size)
   if(categoriesOnly(grouped,catalogInside)){
    if(list.visibility==View.VISIBLE && items.isNotEmpty() && pane==NavPane.CHANNELS){
     rememberedChannel=items.getOrNull(list.selectedItemPosition)?.firstOrNull()
     rememberedGroup=selectedShelf
     rememberedPage=page
    }
    items=emptyList()
    list.adapter=null
    list.visibility=View.GONE
    rail.visibility=View.VISIBLE
    catalogGuide.close()
    catalogGuide.view.visibility=View.GONE
    status.maxLines=1
    status.ellipsize=android.text.TextUtils.TruncateAt.END
    status.text="◉  Mundi   ·   "+w[mode]+"   ·   "+w[18]
    stylePanel()
    overlay()
    applyCatalogCardWidths()
    if(panel.isShown)focusGroup()
    return@launch
   }
   list.visibility=View.VISIBLE
   if(grouped)rail.visibility=View.GONE
   val shelf=selectedShelf
   val filter=when(mode){
    0,1->if(flat)"movie=$mode" else "movie=$mode AND ${shelf?.condition?:"0"}";2->"fav=1";3->"seen>0";42->"movie=1 AND pos>0"
    4->"(m.title LIKE ? OR genre LIKE ? OR EXISTS(SELECT 1 FROM guide g WHERE g.src=m.src AND g.epg=m.epg AND g.title LIKE ?))"
    18->"genre=?";else->"1"
   }
   val args=when(mode){0,1->if(flat)emptyArray() else shelf?.args?:emptyArray();4->Array(3){"%$search%"};18->arrayOf(genre);else->emptyArray()}
   stylePanel()
   overlay()
   val cards=opt("cards")
   val cols=when{
    cards in 1..3->1
    cards>=4->(resources.configuration.screenWidthDp/listOf(320,230,180,140,110)[cards-4]).coerceIn(1,10)
    opt("grid")==10->(resources.configuration.screenWidthDp/260).coerceIn(1,10)
    else->1+opt("grid")
   }
   list.numColumns=cols
   val spaced=enabled("gap")
   rail.dividerHeight=dp(if(spaced)5 else 3)
   list.horizontalSpacing=if(spaced)dp(6) else 0
   val size=shelfSizes[opt("page")]
   val now=guideTime()
   val order=if(mode==3 || mode==42)"seen DESC" else (if(enabled("favFirst"))"fav DESC," else "")+"CASE WHEN s.alphabetic=1 THEN m.title END COLLATE NOCASE,"+sortOrder(opt("sort"))
   val fold=if(enabled("unique"))"GROUP BY m.title COLLATE NOCASE HAVING m.id=min(m.id)" else ""
   val upcoming=1+opt("upcoming")
   val localIp=if(enabled("showIp"))withContext(Dispatchers.IO){localAddress()} else ""
   val data=withContext(Dispatchers.IO){db.rows("""SELECT m.id,m.title,genre,fav,m.src,m.epg,
    activeGuide.title,label,channelNo,
    (SELECT group_concat(title,' → ') FROM (SELECT title FROM guide g WHERE g.src=m.src AND g.epg=m.epg AND beginAt>$now ORDER BY beginAt LIMIT $upcoming)),activeGuide.beginAt,activeGuide.finish
    FROM media m JOIN sources s ON m.src=s.id LEFT JOIN guide activeGuide ON activeGuide.rowid=(
     SELECT h.rowid FROM guide h WHERE h.src=m.src AND h.epg=m.epg AND h.epg<>'' AND h.beginAt<=$now AND h.finish>$now ORDER BY h.beginAt DESC LIMIT 1)
    WHERE enabled=1 AND hidden=${if(mode==17)1 else 0} AND $filter ${limitSql()}
    $fold ORDER BY $order,m.id LIMIT ${size+1} OFFSET ${page*size}""",*args)}
   val itemsBefore=items
   items=data.take(size)
   val compact=cols==1 && (cards in 2..3 || (cards==0 && prefs.getInt("opt.compact",1)==1))
   val byPosition=enabled("position") || (mode==2 && prefs.getInt("opt.favNumbers",0)==1)
   val affix=prefs.getString("renameAffix","").orEmpty()
   val timeFormat=java.text.SimpleDateFormat(if(opt("clock")==0)"HH:mm" else "hh:mm a",uiLocale())
   val shift=corrections[opt("shift")]*60000L
   val labels=items.mapIndexed{i,row->
    val num=if(enabled("numbers"))row[8].takeUnless{byPosition}.orEmpty().ifEmpty{(page*size+i+1).toString()}+"   " else ""
    val extra=buildList{
     if(shelf==null && enabled("groups"))add(row[2])
     val range=if(mode==0 && row[10].isNotBlank())timeFormat.format(java.util.Date(row[10].toLong()+shift))+" – "+timeFormat.format(java.util.Date(row[11].toLong()+shift))+"   " else ""
     if(enabled("now"))add(range+cleanEpg(row[6]).ifBlank{if(enabled("missing"))"— XMLTV" else ""})
     if(enabled("next") && row[9].isNotEmpty())add("→ "+cleanEpg(row[9]))
     if((shelf==null || shelf.source=="0") && enabled("sources") && opt("providerName")==0)add(row[7])
    }.filter(String::isNotEmpty)
    val title=trimChannel(if(enabled("noCountry"))stripCountry(row[1]) else row[1],affix)
    num+(if(row[3]=="1")"★  " else "")+channelLabel(title,row[7],opt("providerName"))+if(extra.isEmpty() || !enabled("description"))"" else "\n"+timeMark()+extra.joinToString("  ·  ")
   }.toMutableList()
   if(enabled("animation"))list.startAnimation(android.view.animation.AlphaAnimation(.45f,1f).apply{duration=150})
   if(page>0) labels.add("‹ "+w[19])
   if(data.size>size) labels.add(w[20]+" ›")
   status.maxLines=1
   status.ellipsize=android.text.TextUtils.TruncateAt.END
   status.setPadding(0,0,0,dp(8))
   status.text="◉  Mundi  $localIp /   "+w[mode]+"   ·   "+if(labels.isEmpty())w[41] else
    (shelf?.name?.plus("   ") ?: "")+if(page>0 || data.size>size)"  "+(page+1) else ""
   val focusId=itemsBefore.getOrNull(list.selectedItemPosition)?.firstOrNull()?:rememberedChannel?.takeIf{catalogInside && shelf==rememberedGroup}?:current
   list.verticalSpacing=dp(if(spaced && !compact)5 else 3)
   list.adapter=object:ArrayAdapter<String>(this@Main,android.R.layout.simple_list_item_1,labels){
    override fun getView(i:Int,v:View?,parent:ViewGroup):View{
     val entry=items.getOrNull(i)
     val cell=v as? ChannelCard?:ChannelCard(this@Main)
     val line=labels.getOrNull(i)?:return View(this@Main)
     val begin=entry?.get(10)?.toLongOrNull()
     val end=entry?.get(11)?.toLongOrNull()
     val progress=if(mode==0 && enabled("now") && begin!=null && end!=null && end>begin)
      ((now-begin)*1000/(end-begin)).toInt().coerceIn(0,1000) else null
     cell.bind(logoId(entry?.get(0),entry?.get(1)),line.substringBefore('\n'),line.substringAfter('\n',""),progress,
      pad=dp(if(cards==3)1 else if(compact)3 else listOf(3,10,17)[opt("density")]))
     cell.background=card(entry?.get(0)==current)
     cell.isActivated=list.hasFocus()
     return cell
    }
   }
   logos.warm(items.map{it[0]})
   applyCatalogCardWidths()
   if(items.isNotEmpty() && panel.isShown){
    val restored=items.indexOfFirst{it[0]==focusId}
    if(restored>=0)list.centerSelection(restored)
    val paneNow=catalogPane()
    val restore=when{
     catalogInside && pane==NavPane.CATEGORIES->NavPane.CHANNELS
     !catalogInside && pane==NavPane.CHANNELS && rail.count>0->NavPane.CATEGORIES
     paneNow==NavPane.NONE || paneNow==NavPane.GUIDE->pane
     else->paneNow
    }
    restoreCatalogFocus(restore,tabIndex)
    updateGuide(restored.coerceAtLeast(0))
   }else{
    if(panel.isShown){
     val paneNow=catalogPane()
     restoreCatalogFocus(if(paneNow==NavPane.NONE || paneNow==NavPane.GUIDE)pane else paneNow,tabIndex)
    }
    updateGuide()
   }
  }
 }
 fun context(row:Row){
  val id=row[0]
  // Channels are hidden in the M3U list itself, so that entry (3) is not offered.
  val labels=listOf("★ "+w[2],w[7],w[15],if(mode==17)w[9]+" ↩" else w[16],w[37],w[49]+" XMLTV",numberTitle,categoryTitle,numberTitle+" ↺",lockChannel,lockGenre,androidLabel,vlcLabel,engineTitle,guideTimeTitle,guideSourceTitle)
  val shown=labels.indices.filter{it!=3}
  menu(row[1],shown.map{labels[it]}){picked->
   when(val it=shown[picked]){
    14->chooseGuideShift(id)
    15->chooseGuideSource(id)
    0->work{db.exec("UPDATE media SET fav=1-fav WHERE id=?",id)}
    1->guide(row)
    11->androidPlayback(id)
    12->vlcPlayback(id)
    13->chooseEngine(id)
    9,10->toggleLock(row,it==10)
    6->form(numberTitle,listOf("1 – 99999")){fields->
     val n=fields[0].toIntOrNull()
     if(n==null || n !in 1..99999)message(w[22])
     else work{db.exec("UPDATE media SET channelNo=? WHERE id=?",n,id)}
    }
    7->form(categoryTitle,listOf(categoryTitle)){fields->work{db.exec("UPDATE media SET genre=?,customGenre=1 WHERE id=?",fields[0],id)}}
    8->work{db.exec("UPDATE media SET channelNo=NULL WHERE id=?",id)}
    2->form(w[15],listOf(w[11])){work{db.exec("UPDATE media SET title=? WHERE id=?",it[0],id)}}
    5->form(w[49],listOf("tvg-id")){work{
     db.exec("UPDATE media SET epg=?,customEpg=1 WHERE id=?",it[0],id)
     val src=db.rows("SELECT src FROM media WHERE id=?",id).single()[0]
     // Only listed channels are stored, so a new id needs its programmes loaded.
     if(it[0].isNotBlank() && db.hasGuide(src) && db.rows("SELECT 1 FROM guide WHERE src=? AND epg=? LIMIT 1",src,it[0]).isEmpty())db.reloadGuides(src)
    }}
    4->scope.launch{
     if(restricted()){message("🔒");return@launch}
     val url=withContext(Dispatchers.IO){db.open(db.rows("SELECT addr FROM media WHERE id=?",id).first()[0])}
     runCatching{startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url),"video/*"),w[37]))}.onFailure{message(w[22])}
    }
   }
  }
 }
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
 private fun handleFile(requestCode:Int,uri:Uri){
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
 fun tone(i:Int)=if(i<7)presets[i] else Tone(List(10){prefs.getInt("eq$it",0)},prefs.getInt("ratio",2).toDouble(),prefs.getInt("balance",0))
 fun audio(){
  if(player!=null && cleanAudio){
   message(tr("Efectos omitidos en modo compatible|Effects bypassed in compatibility mode|Effets désactivés en mode compatible|التأثيرات معطلة في وضع التوافق"))
   return
  }
  menu("PCM · "+w[6],listOf("Normal")+w.subList(24,31)){i->
   fun applyTone(){
    val next=tone(i)
    val dsp=activeDsp
    val wasNeutral=(dsp?.tone ?: presets.first())==presets.first()
    dsp?.tone=next
    val id=current
    if(id.isEmpty())prefs.edit().putInt("tone",i).apply()
    else scope.launch(Dispatchers.IO){db.exec("UPDATE media SET tone=? WHERE id=?",i,id)}
    if((activeReader==TIVI || activeReader==OTTN) && player!=null && wasNeutral!=(next==presets.first())){
     val id=current
     if(id.isNotEmpty())play(id,forcedEngine=activeReader)
    }else if(dsp!=null && player!=null && !cleanAudio && wasNeutral!=(next==presets.first())) reconfigureDsp()
   }
   if(i!=7)applyTone() else {
    val b=box()
    val sliders=(0..11).map{n->
     val key=when(n){10->"balance";11->"ratio";else->"eq$n"}
     val offset=when(n){10->100;11->-1;else->12}
     val t=TextView(this)
     b.addView(t)
     val name=when(n){10->w[31];11->"DRC";else->"${(31.25*(1 shl n)).toInt()} Hz"}
     val bar=SeekBar(this).apply{
      max=if(n==11)7 else 2*offset
      isFocusable=true
      progress=prefs.getInt(key,if(n==11)2 else 0)+offset
      t.text="$name    ${progress-offset}"
      setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
       override fun onProgressChanged(s:SeekBar,p:Int,user:Boolean){t.text="$name    ${p-offset}"}
       override fun onStartTrackingTouch(s:SeekBar){}
       override fun onStopTrackingTouch(s:SeekBar){}
      })
      b.addView(this)
     }
     val save = {edit:SharedPreferences.Editor->edit.putInt(key,bar.progress-offset)}
     save
    }
    AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(b)}).setPositiveButton(w[21]){_,_->
     val edit=prefs.edit()
     sliders.forEach{it(edit)}
     edit.apply()
     applyTone()
    }.show()
   }
  }
 }
 // Player menu lives in PlayerBarUi.controls() as a VLC-style bottom bar.
 /** A phone keeps its status bar in the menus and lists; video and TV use the whole screen. */
 private fun statusBar(wanted:Boolean){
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
 private var firstFrameRendered=false
 private var firstFrameJob:Job?=null
 private var readyForFrameAt=0L
 private var archiveMark:Mark?=null
 private var archiveUrl:String?=null
 private var pausedArchive:Triple<String,Mark?,Long>?=null
 var inArchive=false
 var watch:Job?=null
 var activeReader=0
 var decoderName=""
 var lastMpvAbi=""
 var lastVlcAbi=""
 var tiviTunnelAllowed=true
 var tiviTunnelingActive=false
  private val streamClient by lazy{
  okhttp3.OkHttpClient.Builder()
   .followRedirects(true)
   .followSslRedirects(true)
   .connectionPool(okhttp3.ConnectionPool(8,5,java.util.concurrent.TimeUnit.MINUTES))
   .connectTimeout(6,java.util.concurrent.TimeUnit.SECONDS)
   .readTimeout(15,java.util.concurrent.TimeUnit.SECONDS)
   .build()
 }
 private fun reconfigureDsp(){
  val p=player?:return
  val live=!movie && !inArchive
  val pos=p.currentPosition
  val playing=p.playWhenReady
  p.stop()
  p.prepare()
  if(!live && pos>0)p.seekTo(pos)
  if(playing)p.play()
 }
 private var tsConnection:TsDelivery?=null
 private fun httpFactory(agent:String,referer:String,live:Boolean,fast:Boolean,fresh:Boolean,delivery:TsDelivery?):HttpDataSource.Factory{
  // Discard any keep-alive connection associated with a failed live session.
  // Segments within the new stream still share their own connection pool.
  val client=if(fresh)streamClient.newBuilder()
   .connectionPool(okhttp3.ConnectionPool(2,30,java.util.concurrent.TimeUnit.SECONDS)).build() else streamClient
  val http:HttpDataSource.Factory=if(live || fast)
   androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(delivery?.calls(client)?:client).setUserAgent(agent)
  else DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setUserAgent(agent)
  if(referer.isNotBlank())http.setDefaultRequestProperties(mapOf("Referer" to referer))
  return http
 }
 private fun liveExtractors()=DefaultExtractorsFactory()
  .setTsExtractorFlags(tsExtractorFlags())
  .setTsExtractorTimestampSearchBytes(tsTimestampSearchBytes())
  .setConstantBitrateSeekingEnabled(true)
 private fun liveItem(link:String)=MediaItem.Builder().setUri(link).apply{
  if(hlsHint(link))setMimeType(MimeTypes.APPLICATION_M3U8)
  setLiveConfiguration(
   MediaItem.LiveConfiguration.Builder()
    .setMinPlaybackSpeed(1f)
    .setMaxPlaybackSpeed(1f)
    .build()
  )
 }.build()
 private fun mediaSourceFor(link:String,http:HttpDataSource.Factory,extractors:DefaultExtractorsFactory,delivery:TsDelivery?):MediaSource{
  val data=DefaultDataSource.Factory(this,http)
  if(delivery!=null)data.setTransferListener(delivery)
  val item=liveItem(link)
  return if(hlsHint(link)) HlsMediaSource.Factory(data).setAllowChunklessPreparation(true).createMediaSource(item)
  else DefaultMediaSourceFactory(data,extractors).createMediaSource(item)
 }
 fun startupMillis()=listOf(5000L,8000L,12000L,20000L)[opt("startLimit")]
 internal var barZoom=1f
 internal var barJob:Job?=null
 private var readyAt=0L
 private fun switchOnFailure(id:String):Boolean{
  if(current!=id || isFinishing || isDestroyed)return false
  val source=activeReader
  val target=profileFallback(source)?:return false
  message(readerNames[source]+" → "+readerNames[target])
  release()
  reviveVideoSurface(true)
  play(id,forcedEngine=target)
  return true
 }
 fun beginPlaybackSession():Long {
  playSession+=1
  return playSession
 }
 fun sessionActive(session:Long)=playbackSessionActive(session,playSession)
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 fun reviveVideoSurface(force:Boolean=false){
  val surface=video.videoSurfaceView
  val invalid=surface==null || surface.width==0 || surface.height==0 || surface.visibility!=View.VISIBLE
  if(force || surfaceResetNeeded(false,false,false,invalid)){
   surface?.visibility=View.INVISIBLE
   surface?.visibility=View.VISIBLE
  }else surface?.visibility=View.VISIBLE
  video.visibility=View.VISIBLE
  video.setShowBuffering(if(enabled("hideBuffer"))PlayerView.SHOW_BUFFERING_NEVER else PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
 }
 // Sound without picture leaves no error behind: count the frames that reach the screen.
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 private fun watchPicture(){
  pictureJob?.cancel()
  if(pictureId!=current){pictureId=current;pictureRepairs=0}
  pictureJob=scope.launch{
   var seen:ExoPlayer?=null
   var frames=0
   var bad=0
   while(true){
    delay(3000)
    val p=player
    if(p==null || listening){seen=null;bad=0;continue}
    val count=p.videoDecoderCounters?.let{it.ensureUpdated();it.renderedOutputBufferCount}?:0
    val advanced=if(p===seen)count>frames else count>0
    seen=p
    frames=count
    val surface=video.videoSurfaceView as? android.view.SurfaceView
    val surfaceReady=video.player===p && surface!=null && surface.isShown && surface.width>0 && surface.holder.surface.isValid
    val groups=p.currentTracks.groups.filter{it.type==C.TRACK_TYPE_VIDEO}
    val facts=arrayOf(logName,readerNames[activeReader],"pista de vídeo "+when{groups.isEmpty()->"no";groups.any{it.isSelected}->"sí";else->"sin elegir"},
     if(advanced)"imágenes sí" else "imágenes no",if(surfaceReady)"pantalla sí" else "pantalla no")
    if(justReturned){justReturned=false;ErrorLog.add("VUELTA",*facts)}
    val playing=p.isPlaying
    bad=if(playing && groups.isNotEmpty() && !(advanced && surfaceReady))bad+1 else 0
    val repair=pictureRepair(playing,groups.isNotEmpty(),advanced,surfaceReady,bad,pictureRepairs)
    if(repair==0)continue
    ErrorLog.add("SIN VIDEO",*facts)
    pictureRepairs+=1
    bad=0
    // A film or catch-up keeps its player, so the position is not lost.
    if(repair==1 || !playingLive)rebindVideoSurface(p)
    else{
     val id=current
     release()
     reviveVideoSurface(true)
     openedAt=SystemClock.elapsedRealtime()
     play(id)
     return@launch
    }
   }
  }
 }
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 fun rebindVideoSurface(p:ExoPlayer){
  if(player!==p)return
  try{p.clearVideoSurface()}catch(_:Exception){}
  video.player=null
  reviveVideoSurface()
  video.videoSurfaceView?.visibility=View.INVISIBLE
  video.videoSurfaceView?.visibility=View.VISIBLE
  video.player=p
 }
 var vlcClosing:Job?=null
 var mpvClosing:Job?=null
 var mpvSessionId=0L
 private var vpnHeld:Job?=null
 private var vpnWatch:android.net.ConnectivityManager.NetworkCallback?=null
 /** Stops whatever plays and runs [retry] once the VPN carries Mundi and the screen is visible. */
 private fun holdForVpn(retry:()->Unit){
  vpnHeld?.cancel()
  playbackJob?.cancel()
  val reader=alternative
  alternative=null
  reader?.dismiss()
  release()
  message(tr("Sin VPN: esperando conexión|No VPN: waiting for it|Pas de VPN : en attente|لا يوجد VPN: في الانتظار"))
  VpnGate.ensure(this)
  vpnHeld=scope.launch{
   while(!VpnGate.ready(this@Main) || wasStopped){delay(500);if(!wasStopped)VpnGate.ensure(this@Main)}
   vpnHeld=null
   retry()
  }
 }
 private fun checkVpn(){
  val switched=runCatching{Ikev2Vpn.takeNotice()}.getOrDefault("")
  if(switched.isNotBlank())message(if(switched==Ikev2Vpn.recoverText())switched else tr("VPN: servidor|VPN: server|VPN : serveur|VPN: الخادم")+" "+switched)
  if(isDestroyed || !VpnGate.required(this) || VpnGate.overVpn(this))return
  if(current.isBlank() || (player==null && alternative==null))return
  val id=current
  val archive=if(inArchive)archiveUrl else null
  val mark=archiveMark
  val position=if(inArchive)player?.currentPosition else null
  holdForVpn{if(archive!=null)play(id,archive,resumeAt=position,mark=mark) else play(id)}
 }
 private fun watchVpn(){
  val callback=object:android.net.ConnectivityManager.NetworkCallback(){
   override fun onAvailable(network:android.net.Network){runOnUiThread{checkVpn()}}
   override fun onLost(network:android.net.Network){runOnUiThread{checkVpn()}}
  }
  vpnWatch=callback
  runCatching{getSystemService(android.net.ConnectivityManager::class.java).registerDefaultNetworkCallback(callback)}
 }
 fun switchingReader(){
  panel.visibility=View.INVISIBLE
  alternative?.let{
   alternative=null
   val reader=it as? ReaderDialog
   if(reader?.engine==2 || reader?.engine==MPV)reader.beforeSwitch() else it.dismiss()
  }
 }
 fun play(id:String,archive:String?=null,attempt:Int=0,preferSoftware:Boolean=false,resumeAt:Long?=null,forcedEngine:Int?=null,previewOnly:Boolean=false,mark:Mark?=null,decoderPass:Int=0){
  if(!previewOnly)vpnHeld?.cancel()
  if(!VpnGate.ready(this)){
   if(!previewOnly)holdForVpn{play(id,archive,attempt,preferSoftware,resumeAt,forcedEngine,previewOnly,mark,decoderPass)}
   return
  }
  pausedArchive=null
  previewJob?.cancel()
  firstFrameJob?.cancel()
  val retryingChannel=id==current && retryChannel!=null
  // Read before it is cleared: an output that never showed a picture must not be kept for the next channel.
  val pictureShown=firstFrameRendered
  val reopen=id!=current || attempt>0 || decoderPass>0 || archive!=null || previewOnly || player?.playerError!=null
  val session=if(reopen)beginPlaybackSession() else playSession
  if(reopen){
   firstFrameRendered=false
   readyForFrameAt=0L
   openedAt=SystemClock.elapsedRealtime()
  }
  clearNotice()
  if(id!=current && !previewOnly){
   channelCurtain.visibility=View.VISIBLE
   clearBanner()
   alternative?.window?.apply{
    setWindowAnimations(0)
    attributes=attributes.apply{alpha=0f}
   }
  }
  if(alternative!=null)switchingReader()
  watch?.cancel()
  reconnect?.cancel()
  pendingZap?.cancel()
  pendingId=""
  playbackJob?.cancel()
  playbackJob=scope.launch{
   try{
    withTimeoutOrNull(RELEASE_WAIT_MS){vlcClosing?.join()}
    withTimeoutOrNull(RELEASE_WAIT_MS){mpvClosing?.join()}
    withTimeoutOrNull(RELEASE_WAIT_MS){androidClosing?.join()}
    if(!sessionActive(session))return@launch
    val info=withContext(Dispatchers.IO){
     val r=db.rows("""SELECT m.addr,agent,ref,movie,pos,tone,s.reader,m.title FROM media m JOIN sources s ON s.id=m.src
      WHERE m.id=? AND enabled=1 AND hidden=0 ${limitSql()}""",id).first()
     r.take(3).map{db.open(it)}+r.drop(3)
    }
    if(!sessionActive(session))return@launch
    if(attempt>0 || decoderPass>0){
     while(sessionActive(session) && readerBusy())delay(250)
     if(!sessionActive(session) || pendingId.isNotEmpty())return@launch
    }
    val engine=if(archive!=null)0 else if(attempt>0 || decoderPass>0)forcedEngine?:activeReader else if(enabled("fixedReader") && forcedEngine==null && prefs.contains("opt.engine"))readerIds[opt("engine")] else resolveReader(forcedEngine,prefs.getInt("reader.$id",-1),info[6].toInt(),readerIds[opt("engine")])
    if(id!=current){
     tiviTunnelAllowed=true
    }
    if(externalReader(engine)){
     if(id!=current && !previewOnly){
      video.setKeepContentOnPlayerReset(false)
      video.player=null
     }
     release()
     playbackJob=null
     externalPlayback(id)
     return@launch
    }
    if(dialogReader(engine)){
      if(id!=current && !previewOnly){
       video.setKeepContentOnPlayerReset(false)
       video.player=null
      }
      release()
      reviveVideoSurface(true)
      playbackJob=null
      when(engine){
       1->androidPlayback(id,attempt)
       2->vlcPlayback(id,attempt)
       else->mpvPlayback(id,attempt)
      }
      return@launch
    }
    if(engine==activeReader && attempt==0 && id==current && player!=null && video.player===player && !inArchive && archive==null && player?.playerError==null && player?.playbackState==Player.STATE_READY){
     channelCurtain.visibility=View.GONE
     full()
     if(!movie)channelBanner(video.parent as FrameLayout,id)
     player?.play()
     monitor(player!!,id,null,0,preferSoftware,session,decoderPass)
     return@launch
    }
    val resume=resumeAt?:if(info[3]=="1" && archive==null)resumePoint(info[4].toLong()) else 0L
    val fast=engine==FAST || engine==ADAPTIVE
    val wasBrowsing=previewOnly || attempt>0 && panel.visibility==View.VISIBLE
    val movieItem=info[3]=="1"
    val liveItem=!movieItem && archive==null
    val manager=getSystemService(ActivityManager::class.java)
    val ram=ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
    val low=BuildConfig.TCL || manager.isLowRamDevice || ram.totalMem<=2147483648L
    val selectedBuffer=bufferSeconds[if(movieItem && opt("vodBuffer")!=0)opt("vodBuffer") else opt("buffer")]
    val buffer=if(liveItem)liveBufferSeconds(selectedBuffer,low) else selectedBuffer.takeIf{it>0}?:if(low)8 else 12
    val toneChoice=tone(info[5].toInt().takeIf{it>=0}?:prefs.getInt("tone",0))
    val automatic=liveItem && enabled("autoLevel")
    val trim=if(liveItem)channelTrim(id) else 0
    val clean=tiviDspBypass(engine,toneChoice==presets.first() && !automatic && trim==0,enabled("clean") || (attempt>0 && !(liveItem && fastZapReader(engine) && decoderPass==0)))
    val passPrefer=preferSoftware || decoderPassPreferSoftware(engine,enabled("softAudio"),decoderPass,preferSoftware)
    val nextKey=PlayerReuseKey(engine,clean,passPrefer,enabled("software"),enabled("softAudio"),true,opt("buffer"),opt("vodBuffer"),opt("step"),movieItem,enabled("listenOff"),liveItem,archive!=null)
    val reuse=canReuseLivePlayer(playerKey,nextKey,attempt,player!=null && video.player===player,player?.playerError!=null)
    val agent=info[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
    val link=archive?:if(info[3]=="0" && opt("streamFormat")==1)hlsForm(info[0]) else info[0]
    logName=cleanLabel(info[7])
    logKind=streamKind(link)
    playingLive=!movie && archive==null
    val delivery=if(fastZapReader(engine) && liveItem && !hlsHint(link) && link.startsWith("http",true))
     TsDelivery(link.substringBefore('?').endsWith(".ts",true) || link.contains("output=ts",true)) else null
    val http=httpFactory(agent,info[2],liveItem,fast,liveItem && fastZapReader(engine) && (attempt>0 || decoderPass>0 || retryingChannel),delivery)
    val extractors=liveExtractors()
    val factory=DefaultMediaSourceFactory(DefaultDataSource.Factory(this@Main,http),extractors)
    if(!reuse){
     val surface=video.videoSurfaceView as? android.view.SurfaceView
     val keepOutput=keepNextLibOutput(activeReader,engine,id!=current,
      liveItem && !movie && !inArchive && !previewOnly,
      pictureShown && player?.isPlaying==true && video.player===player && player?.videoFormat!=null,
      attempt,decoderPass,surface?.holder?.surface?.isValid==true && surface.isShown)
     if(keepOutput)tsConnection?.abort()
     if(id!=current && !previewOnly){
      video.setKeepContentOnPlayerReset(false)
      video.player=null
     }
     release(keepOutput)
     reviveVideoSurface(!keepOutput && (id!=current || decoderPass>0 || attempt>0))
    }else{
     playerListener?.let{player?.removeListener(it)}
     analyticsListener?.let{player?.removeAnalyticsListener(it)}
     playerListener=null
     analyticsListener=null
     watch?.cancel()
     reconnect?.cancel()
     readyAt=0L
     decoderName=""
    }
    tsConnection=delivery
    activeReader=engine
    decoderName=""
    if(current!=id){previous=current;current=id}
    inArchive=archive!=null
    archiveMark=mark
    archiveUrl=archive
    movie=movieItem
    cleanAudio=clean
    val p=if(reuse){
     val existing=player!!
     activeDsp?.tone=toneChoice
     existing
    }else{
     val dsp=if(clean)null else Dsp(liveItem).also{it.tone=toneChoice;it.automatic=automatic;it.trimDb=trim;activeDsp=it}
     val renderer=when {
      engine==TIVI -> TiviRender(this@Main,dsp)
      clean -> io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory(this@Main)
      else -> NextRender(this@Main,dsp!!)
     }
     renderer.setEnableDecoderFallback(media3DecoderFallback(enabled("fallback"),attempt))
     if(android.os.Build.VERSION.SDK_INT<29)renderer.forceDisableMediaCodecAsynchronousQueueing()
     val audioSoft=enabled("softAudio") || decoderPassSoftwareCodecs(decoderPass)
     val videoSoft=!tiviHardwareVideoOnly(engine) && (passPrefer || enabled("software") || decoderPassSoftwareCodecs(decoderPass))
     renderer.setExtensionRendererMode(media3ExtensionRendererMode(engine,enabled("softAudio"),videoSoft,decoderPassForceHardware(engine,enabled("softAudio"),decoderPass) || tiviHardwareVideoOnly(engine)))
     if(tiviHardwareVideoOnly(engine) || videoSoft || audioSoft){
      renderer.setMediaCodecSelector(MediaCodecSelector{mime,secure,tunnel->
       val codecs=MediaCodecSelector.DEFAULT.getDecoderInfos(mime,secure,tunnel)
       when {
        tiviHardwareVideoOnly(engine) && mime.startsWith("video/") -> codecs.sortedBy{it.softwareOnly}
        (videoSoft && mime.startsWith("video/")) || (audioSoft && mime.startsWith("audio/")) -> codecs.sortedByDescending{it.softwareOnly}
        else -> codecs
       }
      })
     }
     val step=seekSteps[opt("step")]*1000L
     val plan=loadPlan(liveItem,fast,engine,buffer,low,quickTune=(delivery!=null || hlsHint(link)) && attempt==0 && decoderPass==0 && !retryingChannel)
     val load=DefaultLoadControl.Builder()
      .setBufferDurationsMs(plan.minBufferMs,plan.maxBufferMs,plan.bufferForPlaybackMs,plan.bufferForPlaybackAfterRebufferMs)
      .setTargetBufferBytes(plan.targetBufferBytes)
      .setPrioritizeTimeOverSizeThresholds(true)
     if(plan.live)load.setBackBuffer(0,false)
     val selector=DefaultTrackSelector(this@Main)
     val tv=packageManager.hasSystemFeature("android.software.leanback")
     tiviTunnelingActive=tiviTunnelingWanted(engine,tv,clean,tiviTunnelAllowed)
     selector.parameters=selector.buildUponParameters().setTunnelingEnabled(tiviTunnelingActive).build()
     val created=ExoPlayer.Builder(this@Main,renderer)
      .setTrackSelector(selector)
      .setSeekBackIncrementMs(step).setSeekForwardIncrementMs(step).setMediaSourceFactory(factory)
      .setLoadControl(load.build()).build()
     player=created
     playerKey=nextKey
     if(enabled("listenOff"))created.setWakeMode(C.WAKE_MODE_NETWORK)
     reviveVideoSurface()
     video.player=created
     created
    }
    systemPlayback.start(!movie && archive==null,engine)
    watchPicture()
    readyAt=0L
    val analytics=object:androidx.media3.exoplayer.analytics.AnalyticsListener{
     override fun onAudioDecoderInitialized(eventTime:androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,decoderName:String,initializedTimestampMs:Long,initializationDurationMs:Long){
      if(player===p)this@Main.decoderName=decoderName
     }
    }
    analyticsListener=analytics
    p.addAnalyticsListener(analytics)
    configurePlayer()
    if(stereoOnly(engine,packageManager.hasSystemFeature("android.software.leanback"),clean,enabled("clean"),attempt)){
     val selector=p.trackSelector as? DefaultTrackSelector
     if(selector!=null){
      selector.parameters=selector.buildUponParameters()
       .setMaxAudioChannelCount(2)
       .setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC,MimeTypes.AUDIO_MPEG)
       .setTunnelingEnabled(tiviTunnelingActive)
       .build()
     }else p.trackSelectionParameters=p.trackSelectionParameters.buildUpon()
      .setMaxAudioChannelCount(2)
      .setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC,MimeTypes.AUDIO_MPEG)
      .build()
    }
    if(wasBrowsing)browse() else full()
    val fallbackAllowed=attempt==0 && !movie && archive==null && profileFallback(engine)!=null
    val listener=object:Player.Listener{
     val edge=LiveEdge()
     override fun onIsPlayingChanged(isPlaying:Boolean){
      if(player===p)systemPlayback.update(isPlaying,!movie && archive==null)
     }
     override fun onRenderedFirstFrame(){
      if(player!==p || !sessionActive(session))return
      channelCurtain.visibility=View.GONE
      if(!firstFrameRendered && openedAt>0)ErrorLog.add("Abierto",logName,readerNames[activeReader],logKind,"${SystemClock.elapsedRealtime()-openedAt} ms",
       p.videoFormat?.let{"${it.sampleMimeType} ${it.width}x${it.height}"}.orEmpty())
      firstFrameRendered=true
      firstFrameJob?.cancel()
      firstFrameJob=null
      if(enabled("autoCrop"))measureBars()
     }
     override fun onVideoSizeChanged(size:VideoSize){
      if(player===p)pictureEffects()
      if(player===p && panel.visibility==View.GONE)matchRefresh(p.videoFormat?.frameRate?:-1f)
     }
     var triedHls=hlsHint(link)
     var started=false
     override fun onPlayerError(error:PlaybackException){
      if(player!==p || !sessionActive(session))return
      if(error.errorCode==PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && edge.rejoin(!movie && archive==null,engine)){
       readyAt=0L
       p.seekToDefaultPosition()
       p.prepare()
       return
      }
      if(error.errorCode==PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && allowHlsContainerFallback(link,started,triedHls)){
       triedHls=true
       p.setMediaItem(liveItem(link).buildUpon().setMimeType(MimeTypes.APPLICATION_M3U8).build())
       p.prepare()
       p.play()
       return
      }
      if(!movie && archive==null && readerBusy()){
       recover(p,id,null,attempt,preferSoftware,errorCode(error),decoderPass)
       return
      }
      if(engine==TIVI && tiviTunnelAllowed && tunnelingInitFailure(error.errorCode) &&
         tiviTunnelingActive){
       tiviTunnelAllowed=false
       watch?.cancel()
       reconnect?.cancel()
       firstFrameJob?.cancel()
       release()
       reviveVideoSurface(true)
       play(id,archive,attempt,false,resumeAt,engine,previewOnly,mark,0)
       return
      }
      val nextPass=if(engine==TIVI)null else nextDecoderPass(decoderPass,error.errorCode)
      if(nextPass!=null){
       watch?.cancel()
       reconnect?.cancel()
       firstFrameJob?.cancel()
       release()
       reviveVideoSurface(true)
       play(id,archive,attempt,decoderPassPreferSoftware(engine,enabled("softAudio"),nextPass,preferSoftware),resumeAt,engine,previewOnly,mark,nextPass)
       return
      }
      if(!started && fallbackAllowed && switchOnFailure(id))return
      val decoder=decoderOrSinkFailure(error.errorCode)
      recover(p,id,archive,attempt,preferSoftware || decoder,errorCode(error),decoderPass)
     }
     override fun onPlaybackStateChanged(state:Int){
      if(player!==p || !sessionActive(session))return
      if(state==Player.STATE_BUFFERING && started && delivery!=null && p.playWhenReady &&
         opt("retries")>0 && opt("retryWait")==0 && !triedHls){
       val since=SystemClock.elapsedRealtime()
       scope.launch{
        if(!delivery.starved(p.totalBufferedDuration))delay(650)
        if(player===p && sessionActive(session) && p.playWhenReady && p.playbackState==Player.STATE_BUFFERING &&
           p.playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE && (delivery.starved(p.totalBufferedDuration) || delivery.stalledSince(since)))
         recover(p,id,null,attempt,preferSoftware,"BUFFER",decoderPass)
       }
      }
      if(state==Player.STATE_ENDED && !movie && archive==null && p.playWhenReady){
       recover(p,id,null,attempt,preferSoftware,"LIVE · EOF",decoderPass)
      }
      if(state==Player.STATE_READY){
       if(p.playWhenReady && readyAt==0L)readyAt=SystemClock.elapsedRealtime()
       if(readyForFrameAt==0L)readyForFrameAt=SystemClock.elapsedRealtime()
       if(panel.visibility==View.GONE)matchRefresh(p.videoFormat?.frameRate?:-1f)
       armFirstFrameWatch(p,id,archive,attempt,passPrefer,session,decoderPass,engine,mark,previewOnly)
      }
      if(state==Player.STATE_READY && !started){
       started=true
       if(!movie && archive==null && panel.visibility==View.GONE)channelBanner(video.parent as FrameLayout,id)
       brokenUntil.remove(id)
       showQuality()
       if(mark!=null && enabled("history"))scope.launch(Dispatchers.IO){db.changeMark(mark,"seen",System.currentTimeMillis())}
       if(!movie && enabled("history"))prefs.edit().putString("last",id).apply()
       if(enabled("history"))scope.launch(Dispatchers.IO){db.exec("UPDATE media SET seen=?,plays=plays+1 WHERE id=?",System.currentTimeMillis(),id)}
      }
     }
    }
    playerListener=listener
    p.addListener(listener)
    if(reuse){
     p.stop()
     p.setMediaSource(mediaSourceFor(link,http,extractors,delivery),true)
    }else{
     p.setMediaSource(mediaSourceFor(link,http,extractors,delivery))
     if(resume>0)p.seekTo(resume)
    }
    if(!sessionActive(session)){
     if(player===p)release()
     return@launch
    }
    p.prepare()
    p.play()
    monitor(p,id,archive,attempt,passPrefer,session,decoderPass)
   }catch(e:CancellationException){
    if(sessionActive(session) && player!=null && video.player==null)release()
    throw e
   }
   catch(e:Exception){if(video.player==null){release();browse()};message(w[22]+" · "+e.javaClass.simpleName)}
  }
 }
 private fun armFirstFrameWatch(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,session:Long,decoderPass:Int,engine:Int,mark:Mark?,previewOnly:Boolean){
  if(firstFrameRendered || listening || enabled("mono") || movie || archive!=null || p.videoFormat==null)return
  firstFrameJob?.cancel()
  firstFrameJob=scope.launch{
   delay(FIRST_FRAME_TIMEOUT_MS)
   if(!sessionActive(session) || player!==p || firstFrameRendered)return@launch
   if(p.playbackState!=Player.STATE_READY)return@launch
   rebindVideoSurface(p)
   delay(1500)
   if(!sessionActive(session) || player!==p || firstFrameRendered)return@launch
   if(readerBusy()){
    recover(p,id,archive,attempt,software,"VIDEO",decoderPass)
    return@launch
   }
   if(engine==TIVI && tiviTunnelingActive){
    tiviTunnelAllowed=false
    release()
    reviveVideoSurface(true)
    play(id,archive,attempt,false,null,TIVI,previewOnly,mark,0)
    return@launch
   }
   val nextPass=if(engine==TIVI)null else nextDecoderPass(decoderPass,4001)
   if(nextPass!=null){
    release()
    reviveVideoSurface(true)
    play(id,archive,attempt,decoderPassPreferSoftware(engine,enabled("softAudio"),nextPass,software),null,engine,previewOnly,mark,nextPass)
   }else recover(p,id,archive,attempt,true,"VIDEO",decoderPass)
  }
 }
 private fun monitor(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,session:Long=playSession,decoderPass:Int=0){
  watch?.cancel()
  watch=scope.launch{
   val start=SystemClock.elapsedRealtime()
   var ready=false
   var ticks=0
   val check=FrameWatch(listOf(10,20,30,60)[opt("stall")],(LIVE_FREEZE_MS/LIVE_FREEZE_TICK_MS).toInt())
   val freeze=FreezeWatch()
   val audioWatch=FreezeWatch(12000L)
   val gainGate=GainNoticeGate()
   val loading=BufferProgress(listOf(10L,20L,30L,60L)[opt("stall")]*1000L)
   val nextLive=fastZapReader(activeReader) && !movie && archive==null
   var hadAudio=false
   while(player===p && sessionActive(session)){
    delay(LIVE_FREEZE_TICK_MS)
    if(player!==p || !sessionActive(session))break
    ticks++
    if(ticks%2==0)showQuality()
    val gain=activeDsp?.reportedGain?:0.0
    val visible=panel.visibility==View.GONE && gain>0 && p.isPlaying && p.volume>0f && !readerBusy() && enabled("levelNotice")
    gainGate.read(if(visible)gain else 0.0,SystemClock.elapsedRealtime())?.let{levelNotice.show(it)}
    val buffering=p.playbackState==Player.STATE_BUFFERING
    if(p.playbackState==Player.STATE_READY)ready=true
    if(nextLive){
     val now=SystemClock.elapsedRealtime()
     // Preserve an earned reset when a stable channel enters buffering.
     if(!p.isPlaying && retriesUsed(1,readyAt,now)!=0)readyAt=0L
     else if(p.isPlaying && readyAt==0L)readyAt=now
    }
    if(!ready && buffering && p.playWhenReady && !movie && archive==null && attempt==0 &&
       SystemClock.elapsedRealtime()-start>=startupMillis()){
     if(readerBusy() || !switchOnFailure(id))recover(p,id,archive,attempt,software,"START",decoderPass)
     break
    }
    if(ready && firstFrameTimedOut(true,p.videoFormat!=null && !listening && !enabled("mono"),firstFrameRendered,SystemClock.elapsedRealtime()-(readyForFrameAt.takeIf{it>0}?:start))){
     rebindVideoSurface(p)
    }
    val counters=p.videoDecoderCounters
    counters?.ensureUpdated()
    val frames=counters?.renderedOutputBufferCount?:0
    val video=p.videoFormat!=null && !listening && !enabled("mono")
    val active=p.playWhenReady && p.playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
     (buffering || p.playbackState==Player.STATE_READY)
    if(nextLive){
     if(loading.expired(SystemClock.elapsedRealtime(),active && buffering,p.totalBufferedDuration)){
      recover(p,id,null,attempt,software,"BUFFER",decoderPass)
      break
     }
     val audio=p.audioDecoderCounters
     audio?.ensureUpdated()
     val rendered=audio?.renderedOutputBufferCount?:0
     if(rendered>0 && p.audioFormat!=null)hadAudio=true
     val expected=p.isPlaying && p.volume>0 && hadAudio && !listening && !p.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
     if(audioWatch.tick(SystemClock.elapsedRealtime(),expected,false,rendered.toLong())){
      recover(p,id,null,attempt,software,"AUDIO",decoderPass)
      break
     }
    }
    if(check.tick(active && !(nextLive && buffering),buffering,video,frames)){
     recover(p,id,archive,attempt,software || !buffering,if(buffering)"BUFFER" else "VIDEO",decoderPass)
     break
    }
    if(!movie && archive==null &&
       freeze.tick(SystemClock.elapsedRealtime(),active && ready && !buffering && video,false,freezeProgressToken(frames.toLong(),p.currentPosition))){
     recover(p,id,archive,attempt,software,"VIDEO",decoderPass)
     break
    }
   }
  }
 }
 private fun recover(p:ExoPlayer,id:String,archive:String?,attempt:Int,software:Boolean,reason:String,decoderPass:Int=0){
  if(player!==p || reconnect?.isActive==true)return
  watch?.cancel()
  firstFrameJob?.cancel()
  val limit=retryCounts[opt("retries")]
  val used=if(!movie && archive==null && (activeReader==RESILIENT || fastZapReader(activeReader)))retriesUsed(attempt,readyAt,SystemClock.elapsedRealtime()) else attempt
  val live=!movie && archive==null
  val engine=activeReader
  val reset=restartDefaultDecoder(engine,live,reason)
  if(live){
   p.pause()
   // Cancel outstanding segment reads before the backoff, even with an open menu.
   // Keep the player object for controls until the replacement is ready to start.
   if(fastZapReader(engine)){tsConnection?.abort();p.stop()}
   liveError(id,activeReader,reason,used,limit)
  }
  if(used>=limit){
   if(live)markBroken(id)
   else {release();browse();message(w[22]+" · "+reason)}
   return
  }
  if(!live)message("↻ "+(used+1)+"/"+limit+" · "+reason)
  reconnect=scope.launch{
   delay(recoveryWait(engine,live,used,opt("retryWait")))
   while(live && player===p && readerBusy())delay(250)
   if(player===p && pendingId.isEmpty() && (live || p.playWhenReady)){
    val pos=if(movie || archive!=null)p.currentPosition else null
    reconnect=null
    val pass=if(reset)0 else if(software)decoderPass.coerceAtLeast(1) else decoderPass
    play(id,archive,used+1,software && !reset,pos,forcedEngine=engine,mark=archiveMark,decoderPass=pass)
   }else if(player===p)monitor(p,id,archive,used,software,decoderPass=decoderPass)
  }
 }
 var historyDown=false
 var bannerHeader:View?=null
 var bannerView:View?=null
 var notice:TextView?=null
 var retryChannel:(()->Unit)?=null
 var bannerJob:Job?=null
 fun clearBanner(){
  bannerJob?.cancel()
  bannerJob=null
  bannerView?.let{(it.parent as? ViewGroup)?.removeView(it)}
  bannerView=null
  bannerHeader?.let{(it.parent as? ViewGroup)?.removeView(it)}
  bannerHeader=null
 }
 @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
 fun release(keepOutput:Boolean=false){
  levelNotice.clear()
  barJob?.cancel()
  barZoom=1f
  systemPlayback.close()
  if(!keepOutput)restoreDisplay()
  clearNotice()
  clearBanner()
  liveWindow?.dismiss()
  hidePlayerBar()
  watch?.cancel()
  firstFrameJob?.cancel()
  firstFrameJob=null
  firstFrameRendered=false
  readyForFrameAt=0L
  pendingZap?.cancel()
  pendingId=""
  clockView.visibility=View.GONE
  qualityView.visibility=View.GONE
  reconnect?.cancel()
  playerListener?.let{player?.removeListener(it)}
  analyticsListener?.let{player?.removeAnalyticsListener(it)}
  playerListener=null
  analyticsListener=null
  activeDsp=null
  playerKey=null
  tsConnection?.abort()
  tsConnection=null
  val p=player
  if(p!=null){
   try{p.clearVideoSurface()}catch(_:Exception){}
  }
  video.player=null
  video.videoSurfaceView?.visibility=View.VISIBLE
  if(p==null)return
  val savedMark=archiveMark
  if(savedMark!=null && enabled("resume") && p.playbackState!=Player.STATE_IDLE){
   val pos=if(p.playbackState==Player.STATE_ENDED)0L else p.currentPosition
   scope.launch(Dispatchers.IO){db.changeMark(savedMark,"pos",pos)}
  }
  archiveMark=null
  archiveUrl=null
  if(movie){
   val id=current
   val pos=if(p.playbackState==Player.STATE_ENDED)0L else p.currentPosition
   scope.launch(Dispatchers.IO){db.exec("UPDATE media SET pos=? WHERE id=?",pos,id)}
  }
  video.keepScreenOn=false
  video.player=null
  p.release()
  player=null
 }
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
 private val handset by lazy { Handset(this) }
 override fun onWindowFocusChanged(hasFocus:Boolean){
  super.onWindowFocusChanged(hasFocus)
  if(!hasFocus)handset.cancel()
 }
 private fun backToGroups():Boolean{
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
 private var consumingBack=false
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
