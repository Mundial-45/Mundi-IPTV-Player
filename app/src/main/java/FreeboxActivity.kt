package com.mundi.iptvplayer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.*

private const val PICK_CONFIG=71
private const val ALLOW_VPN=72
private val serverPattern=Regex("""(\d{1,3}\.){3}\d{1,3}""")

@Volatile private var screens=0

/** Videos on the Freebox disk, reached from any network through the built-in tunnel. */
class FreeboxActivity:Activity(){
 private val profile by lazy{getSharedPreferences("users",0).getString("active","").orEmpty()}
 private val db by lazy{Library(applicationContext,profile)}
 private val saved by lazy{getSharedPreferences("freebox$profile",0)}
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
 private var account:FtpAccount?=null
 private var browser:FtpBrowser?=null
 private var streams:EpisodeCache?=null
 private val art by lazy{FreeboxArt(java.io.File(filesDir,"freebox_art"),profile)}
 private var covers:Job?=null
 private var coverPool:FtpPool?=null
 private var resume=false
 private var countdown:View?=null
 private var videos=emptyList<String>()
 private var playing=""
 private var length=0L
 private var ticker:Job?=null
 private var folder="/"
 // Set when opened from a folder in Mundi's menu: Back from it returns there.
 private var start:String?=null
 private var atHome=false
 private var player:ExoPlayer?=null
 private var view:PlayerView?=null
 private var listing:Job?=null
 private var configField:EditText?=null

 private fun read(name:String)=saved.getString(name,null)?.let{runCatching{db.open(it)}.getOrNull()}.orEmpty()

 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  title="Mi Freebox"
  screens++
  start=intent.getStringExtra("folder")
  resume=intent.getBooleanExtra("resume",false)
  if(screens==1)java.io.File(cacheDir,"freebox_ahead").deleteRecursively()
  if(resume)progress().keys.lastOrNull()?.let{start=parentPath(it)}
  folder=start ?: "/"
  if(read("config").isBlank())setup() else connect()
 }

 private fun column()=LinearLayout(this).apply{
  orientation=LinearLayout.VERTICAL
  val pad=(24*resources.displayMetrics.density).toInt()
  setPadding(pad,pad,pad,pad)
 }
 private fun label(text:String)=TextView(this).apply{this.text=text;textSize=18f}
 private fun action(text:String,run:()->Unit)=Button(this).apply{this.text=text;isAllCaps=false;setOnClickListener{run()}}
 private fun field(into:LinearLayout,hint:String,value:String,type:Int=InputType.TYPE_CLASS_TEXT)=EditText(this).apply{
  this.hint=hint
  setText(value)
  setSingleLine()
  inputType=type
  into.addView(this)
 }

 private fun setup(){
  listing?.cancel()
  val box=column()
  box.addView(label("Mi Freebox · "+tr("Configuración (una sola vez)|One-time setup|Configuration (une seule fois)|الإعداد مرة واحدة")))
  val config=EditText(this).apply{
   hint=tr("Archivo WireGuard (.conf)|WireGuard file (.conf)|Fichier WireGuard (.conf)|ملف WireGuard")
   inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
   maxLines=4
   transformationMethod=null
   setText(read("config"))
  }
  configField=config
  box.addView(action(tr("Elegir archivo .conf|Choose .conf file|Choisir le fichier .conf|اختيار ملف")){
   runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),PICK_CONFIG)}
    .onFailure{tell(tr("Este televisor no tiene selector de archivos. Pega el texto.|No file picker on this TV. Paste the text.|Pas de sélecteur de fichiers. Collez le texte.|لا يوجد منتقي ملفات"))}
  })
  box.addView(config)
  val server=field(box,tr("IP de la Freebox (ej. 192.168.1.254)|Freebox IP (e.g. 192.168.1.254)|IP de la Freebox (ex. 192.168.1.254)|عنوان Freebox"),read("host"))
  val port=field(box,"FTP port",read("port").ifBlank{"21"},InputType.TYPE_CLASS_NUMBER)
  val user=field(box,tr("Usuario FTP|FTP user|Utilisateur FTP|مستخدم FTP"),read("user"))
  val password=field(box,tr("Contraseña FTP|FTP password|Mot de passe FTP|كلمة المرور"),read("password"),InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
  box.addView(action(tr("Guardar y conectar|Save and connect|Enregistrer et connecter|حفظ واتصال")){
   val host=server.text.toString().trim()
   val number=port.text.toString().toIntOrNull()
   val text=config.text.toString()
   val valid=serverPattern.matches(host) && number!=null && number in 1..65535 && user.text.isNotBlank() &&
    runCatching{FreeboxTunnel.limited(text,host,packageName)}.isSuccess
   if(!valid)tell(tr("Revisa el archivo, la IP, el puerto y el usuario|Check file, IP, port and user|Vérifiez fichier, IP, port et utilisateur|تحقق من البيانات"))
   else{
    saved.edit().putString("config",db.seal(text)).putString("host",db.seal(host)).putString("port",db.seal(number.toString()))
     .putString("user",db.seal(user.text.toString().trim())).putString("password",db.seal(password.text.toString())).apply()
    connect()
   }
  })
  setContentView(ScrollView(this).apply{addView(box)})
 }

 private fun tell(text:String)=Toast.makeText(this,text,Toast.LENGTH_LONG).show()

 private fun waiting(text:String){
  val box=column()
  box.addView(label(text))
  box.addView(ProgressBar(this))
  setContentView(box)
 }

 private fun failed(text:String){
  val box=column()
  box.addView(label(text))
  box.addView(action(tr("Reintentar|Retry|Réessayer|إعادة المحاولة")){connect()}.also{it.post{it.requestFocus()}})
  box.addView(action(tr("Cambiar datos|Edit settings|Modifier|تعديل")){setup()})
  box.addView(action(tr("Borrar mis datos|Delete my data|Effacer mes données|حذف بياناتي")){
   stopCovers();java.io.File(filesDir,"freebox_art").deleteRecursively()
   FreeboxTunnel.down();saved.edit().clear().apply();setup()
  })
  setContentView(box)
 }

 private fun connect(){
  val permission=VpnService.prepare(this)
  if(permission!=null){
   runCatching{startActivityForResult(permission,ALLOW_VPN)}
    .onFailure{failed(tr("Este televisor no permite crear la VPN|This TV cannot create the VPN|Ce téléviseur ne permet pas le VPN|لا يمكن إنشاء VPN"))}
   return
  }
  waiting(tr("Conectando…|Connecting…|Connexion…|جارٍ الاتصال"))
  listing?.cancel()
  listing=scope.launch{
   try{
    val ready=withContext(Dispatchers.IO){
     val host=read("host")
     FreeboxTunnel.up(this@FreeboxActivity,FreeboxTunnel.limited(read("config"),host,packageName))
     FtpAccount(host,read("port").toInt(),read("user"),read("password"))
    }
    release()
    account=ready
    browser=FtpBrowser(ready)
    if(folder=="/" && start==null)home() else open(folder)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){failed("VPN · "+e.javaClass.simpleName)}
  }
 }

 private fun open(path:String){
  val ready=browser ?: return
  atHome=false
  waiting(path)
  listing?.cancel()
  listing=scope.launch{
   try{
    val entries=withContext(Dispatchers.IO){
     // A tunnel that has just come up can refuse the first connection.
     var tries=0
     var result:List<FtpEntry>?=null
     while(result==null){
      try{result=ready.list(path)}
      catch(e:java.net.SocketException){if(++tries==3)throw e;delay(1500)}
      catch(e:java.net.SocketTimeoutException){if(++tries==2)throw e;delay(3000)}
     }
     result
    }
    folder=path
    show(entries)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){
    // Shown on screen only: the cause and whether the tunnel received anything.
    failed("FTP · "+e.javaClass.simpleName+"\n"+e.message.orEmpty()+"\n"+FreeboxTunnel.traffic())
   }
  }
 }

 private fun shortcuts()=read("shortcuts").split('\n').filter{it.startsWith("/")}
 private fun store(paths:List<String>)=saved.edit().putString("shortcuts",db.seal(paths.joinToString("\n"))).apply()

 /** Entry screen reached from Settings. Saved folders live in Mundi's menu. */
 private fun home(){
  listing?.cancel()
  atHome=true
  folder="/"
  val box=column()
  box.addView(label("Mi Freebox"))
  box.addView(action(tr("Entrar en la Freebox|Open the Freebox|Entrer dans la Freebox|الدخول إلى Freebox")){open("/")}.also{it.post{it.requestFocus()}})
  box.addView(action("⚙  "+tr("Cambiar datos|Edit settings|Modifier|تعديل")){setup()})
  setContentView(box)
 }

 private fun show(entries:List<FtpEntry>){
  val here=folder
  val shown=entries.filter{it.folder || isVideoName(it.name)}
  val videoPaths=shown.filter{!it.folder}.map{childPath(here,it.name)}
  val seen=progress()
  val last=seen.keys.lastOrNull{parentPath(it)==here}
  if(resume){
   resume=false
   val next=last?.let{FreeboxSeries.resume(videoPaths,it,seen[it]==FreeboxSeries.WATCHED)}
   if(next!=null){play(next,shown);return}
  }
  val box=column()
  box.addView(label("Mi Freebox  $here"))
  if(here!="/"){
   val kept=here in shortcuts()
   box.addView(action(if(kept)"☆  "+tr("Quitar de mis accesos|Remove shortcut|Retirer des raccourcis|إزالة الاختصار")
    else "★  "+tr("Guardar esta carpeta|Save this folder|Enregistrer ce dossier|حفظ هذا المجلد")){
    store(if(kept)shortcuts()-here else shortcuts()+here)
    show(entries)
   })
  }
  if(videoPaths.isNotEmpty()){
   val now=marks()
   box.addView(action("⏭  "+tr("Saltar intro y final de esta temporada|Skip intro and ending for this season|Passer intro et fin pour cette saison|تخطي المقدمة والنهاية")+"  ·  ${now.intro} s / ${now.outro} s"){editMarks(entries)})
  }
  box.addView(action("⚙  "+tr("Cambiar datos|Edit settings|Modifier|تعديل")){setup()})
  val density=resources.displayMetrics.density
  val adapter=object:BaseAdapter(){
   override fun getCount()=shown.size
   override fun getItem(position:Int)=shown[position]
   override fun getItemId(position:Int)=position.toLong()
   override fun getView(position:Int,reuse:View?,parent:android.view.ViewGroup):View{
    val row=(reuse as? LinearLayout) ?: LinearLayout(this@FreeboxActivity).apply{
     gravity=android.view.Gravity.CENTER_VERTICAL
     val pad=(6*density).toInt()
     setPadding(pad,pad,pad,pad)
     addView(ImageView(context).apply{scaleType=ImageView.ScaleType.CENTER_CROP},LinearLayout.LayoutParams((112*density).toInt(),(63*density).toInt()))
     addView(TextView(context).apply{textSize=16f;setPadding((12*density).toInt(),0,0,0)},LinearLayout.LayoutParams(0,-2,1f))
    }
    val entry=shown[position]
    val path=childPath(here,entry.name)
    val picture=art.load(path)
    val image=row.getChildAt(0) as ImageView
    if(picture!=null)image.setImageBitmap(picture) else image.setImageResource(R.drawable.nav_library)
    (row.getChildAt(1) as TextView).text=if(entry.folder)"▸  "+entry.name else{
     val at=seen[path]
     val mark=if(path==last)"▶  " else if(at==FreeboxSeries.WATCHED)"✓  " else ""
     val where=if(at!=null && at>0)"   ·   "+(at/60000)+" min" else ""
     mark+entry.name+where+"   ·   "+(entry.size/1048576)+" MB"
    }
    return row
   }
  }
  val list=ListView(this)
  list.adapter=adapter
  list.setOnItemClickListener{_,_,position,_->
   val entry=shown[position]
   val path=childPath(here,entry.name)
   if(entry.folder)open(path) else play(path,shown)
  }
  box.addView(list,LinearLayout.LayoutParams(-1,-1))
  setContentView(box)
  list.requestFocus()
  val at=shown.indexOfFirst{!it.folder && childPath(here,it.name)==last}
  if(at>=0)list.setSelection(at)
  loadCovers(here,entries,shown,adapter)
 }

 /** Fills in the covers one at a time, in the background. */
 private fun loadCovers(here:String,entries:List<FtpEntry>,shown:List<FtpEntry>,adapter:BaseAdapter){
  stopCovers()
  val ready=account ?: return
  val images=entries.filter{!it.folder && isImageName(it.name)}.associateBy{it.name.substringBeforeLast('.').lowercase()}
  val poster=listOf("poster","folder","cover").firstNotNullOfOrNull{images[it]}
  val pool=FtpPool(ready).also{coverPool=it}
  covers=scope.launch(Dispatchers.IO){
   var failures=0
   if(poster!=null)runCatching{art.fromImage(pool,childPath(here,poster.name),here)}
   for(entry in shown.filter{!it.folder}){
    if(!isActive || failures>=3)break
    val path=childPath(here,entry.name)
    if(!art.file(path).exists()){
     try{
      val image=images[entry.name.substringBeforeLast('.').lowercase()]
      if(image!=null)art.fromImage(pool,childPath(here,image.name),path)
      else art.fromVideo(pool,path,{!isActive})
     }catch(e:Exception){
      failures++
     }
     withContext(Dispatchers.Main){adapter.notifyDataSetChanged()}
    }
    // The first episode stands for the season when there is no poster.
    art.copy(path,here)
   }
  }
 }

 private fun stopCovers(){
  covers?.cancel()
  covers=null
  coverPool?.let{old->Thread{old.close()}.start()}
  coverPool=null
 }

 private fun editMarks(entries:List<FtpEntry>){
  val now=marks()
  val box=column()
  fun time(value:Int)=if(value==0)"" else "%d:%02d".format(value/60,value%60)
  box.addView(label(tr("Duración de la intro (ej. 1:30)|Intro length (e.g. 1:30)|Durée de l’intro (ex. 1:30)|مدة المقدمة")))
  val intro=field(box,"0",time(now.intro),InputType.TYPE_CLASS_DATETIME)
  box.addView(label(tr("Duración del final (ej. 2:00)|Ending length (e.g. 2:00)|Durée de la fin (ex. 2:00)|مدة النهاية")))
  val outro=field(box,"0",time(now.outro),InputType.TYPE_CLASS_DATETIME)
  AlertDialog.Builder(this).setView(box)
   .setPositiveButton("OK"){_,_->
    val first=FreeboxSeries.seconds(intro.text.toString())
    val second=FreeboxSeries.seconds(outro.text.toString())
    if(first==null || second==null)tell(tr("Escribe segundos o minutos:segundos|Type seconds or minutes:seconds|Secondes ou minutes:secondes|ثوان أو دقائق:ثوان"))
    else{
     saved.edit().putString("marks",db.seal(FreeboxSeries.writeMarks(read("marks"),folder,SkipMarks(first,second)))).apply()
     show(entries)
    }
   }.setNegativeButton(android.R.string.cancel,null).show()
 }

 private fun progress()=FreeboxSeries.readProgress(read("progress"))
 private fun marks()=FreeboxSeries.readMarks(read("marks"),folder)

 private fun note(path:String,value:Long){
  val map=progress()
  map.remove(path)
  map[path]=value
  saved.edit().putString("progress",db.seal(FreeboxSeries.writeProgress(map))).apply()
 }
 private fun remember(path:String,position:Long,duration:Long){
  if(path.isNotEmpty())FreeboxSeries.keep(position,duration,marks().outro)?.let{note(path,it)}
 }
 private fun keepPlace(){player?.let{remember(playing,it.currentPosition,length)}}

 private fun play(path:String,entries:List<FtpEntry>){
  val ready=account ?: return
  // Leave the server free sessions for the video.
  release()
  stopCovers()
  videos=entries.filter{!it.folder}.map{childPath(folder,it.name)}
  val factory=NextRenderersFactory(this).apply{
   setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
   setEnableDecoderFallback(true)
  }
  // Start and resume sooner than the default, which waits for several seconds of video.
  val buffer=androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(30000,60000,1500,3000).build()
  val exo=ExoPlayer.Builder(this,factory).setLoadControl(buffer)
   .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true).setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(30000).build()
  // A jump lands on the nearest key frame, without reading everything before the exact instant.
  exo.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
  // Minutes of video are fetched ahead to disk, beyond what fits in memory.
  val cache=EpisodeCache(FtpPool(ready),java.io.File(cacheDir,"freebox_ahead/"+System.nanoTime())).also{streams=it}
  val source=ProgressiveMediaSource.Factory(AheadDataSource.Factory(cache))
  // The whole folder is queued, so the next episode follows on its own.
  val items=videos.map{source.createMediaSource(MediaItem.Builder().setMediaId(it).setUri(Uri.Builder().scheme("ftp").authority("freebox").path(it).build()).build())}
  playing=path
  length=0
  exo.setMediaSources(items,videos.indexOf(path),FreeboxSeries.startAt(progress()[path],marks().intro))
  exo.addListener(object:Player.Listener{
   override fun onPositionDiscontinuity(old:Player.PositionInfo,new:Player.PositionInfo,reason:Int){
    if(old.mediaItemIndex==new.mediaItemIndex)return
    // [playing] is empty when the button already marked the episode as seen.
    if(playing.isNotEmpty()){
     if(reason==Player.DISCONTINUITY_REASON_AUTO_TRANSITION)note(playing,FreeboxSeries.WATCHED)
     else remember(playing,old.positionMs,length)
    }
    playing=videos.getOrElse(new.mediaItemIndex){""}
    length=0
    val target=FreeboxSeries.startAt(progress()[playing],marks().intro)
    if(new.positionMs<1500 && target>0)exo.seekTo(target)
   }
   override fun onPlaybackStateChanged(state:Int){
    if(state==Player.STATE_ENDED && playing.isNotEmpty())note(playing,FreeboxSeries.WATCHED)
   }
   override fun onPlayerError(error:PlaybackException){
    stopVideo()
    failed(tr("No se pudo reproducir|Playback failed|Lecture impossible|تعذر التشغيل")+" · "+error.errorCodeName)
   }
  })
  player=exo
  val screen=PlayerView(this)
  screen.player=exo
  screen.keepScreenOn=true
  view=screen
  window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
  val notice=TextView(this).apply{textSize=18f;setTextColor(android.graphics.Color.WHITE);setPadding(24,0,24,0)}
  val cancel=Button(this).apply{text=getString(android.R.string.cancel);isAllCaps=false}
  val card=LinearLayout(this).apply{
   gravity=android.view.Gravity.CENTER_VERTICAL
   setBackgroundColor(0xCC000000.toInt())
   setPadding(12,12,12,12)
   visibility=View.GONE
   addView(notice)
   addView(cancel)
  }
  countdown=card
  setContentView(FrameLayout(this).apply{
   addView(screen,FrameLayout.LayoutParams(-1,-1))
   addView(card,FrameLayout.LayoutParams(-2,-2,android.view.Gravity.BOTTOM or android.view.Gravity.END).apply{setMargins(32,32,32,160)})
  })
  screen.requestFocus()
  exo.prepare()
  exo.play()
  ticker?.cancel()
  ticker=scope.launch{
   var before=-1L
   var item=""
   var ticks=0
   // Seconds left on the "next episode" notice, or -1 while it is hidden.
   var wait=-1
   var dismissed=false
   fun hide(){wait=-1;card.visibility=View.GONE;screen.requestFocus()}
   cancel.setOnClickListener{
    dismissed=true
    exo.pauseAtEndOfMediaItems=marks().outro==0
    hide()
   }
   while(isActive){
    delay(1000)
    if(item!=playing){
     item=playing;before=-1;dismissed=false
     exo.pauseAtEndOfMediaItems=false
     if(wait>=0)hide()
    }
    val position=exo.currentPosition
    val total=exo.duration.coerceAtLeast(0)
    length=total
    val outro=marks().outro
    if(wait<0 && !dismissed && exo.isPlaying && exo.hasNextMediaItem() &&
     (FreeboxSeries.reachedOutro(before,position,total,outro) || outro==0 && total>0 && total-position in 1000..6000)){
     wait=5
     card.visibility=View.VISIBLE
     cancel.requestFocus()
    }
    if(wait>=0 && exo.isPlaying){
     notice.text=tr("Siguiente episodio en|Next episode in|Épisode suivant dans|الحلقة التالية خلال")+" $wait s"
     if(wait==0){
      hide()
      // With no ending set, the video simply runs into the next one.
      if(outro>0){
       note(playing,FreeboxSeries.WATCHED)
       playing=""
       exo.seekToNextMediaItem()
      }
     }else wait--
    }
    before=position
    if(++ticks%10==0)keepPlace()
   }
  }
 }

 // Network work cannot run on the screen thread.
 private fun release(){browser?.let{old->Thread{old.close()}.start()}}

 private fun stopVideo(){
  ticker?.cancel()
  keepPlace()
  playing=""
  countdown=null
  view?.player=null
  view=null
  player?.release()
  streams?.let{old->Thread{old.close()}.start()}
  streams=null
  player=null
  window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
 }

 override fun dispatchKeyEvent(event:KeyEvent):Boolean{
  val screen=view
  // While the notice is up, OK belongs to its Cancel button.
  if(screen!=null && countdown?.visibility!=View.VISIBLE && event.keyCode!=KeyEvent.KEYCODE_BACK && screen.dispatchMediaKeyEvent(event))return true
  return super.dispatchKeyEvent(event)
 }

 @Deprecated("Deprecated in Java") override fun onBackPressed(){
  when{
   player!=null->{stopVideo();open(folder)}
   start!=null && folder==start->finish()
   account!=null && folder!="/"->open(parentPath(folder))
   account!=null && !atHome->home()
   else->finish()
  }
 }

 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==ALLOW_VPN){
   if(resultCode==RESULT_OK)connect()
   else failed(tr("Sin permiso de VPN no se puede conectar|VPN permission is required|L’autorisation VPN est nécessaire|إذن VPN مطلوب"))
  }
  if(requestCode==PICK_CONFIG && resultCode==RESULT_OK){
   val uri=data?.data ?: return
   val text=runCatching{contentResolver.openInputStream(uri)!!.bufferedReader().use{reader->
    val buffer=CharArray(16384);val count=reader.read(buffer);String(buffer,0,count.coerceAtLeast(0))
   }}.getOrNull()
   if(text==null)tell(tr("No se pudo leer el archivo|Could not read the file|Fichier illisible|تعذر قراءة الملف"))
   else configField?.setText(text)
  }
 }

 override fun onStop(){
  keepPlace()
  player?.pause()
  super.onStop()
 }

 override fun onDestroy(){
  stopVideo()
  stopCovers()
  scope.cancel()
  val old=browser
  val closing=isFinishing
  // Say goodbye to the server while the tunnel is still up.
  screens--
  // Another folder may already be open again: only the last screen drops the tunnel.
  Thread{old?.close();if(closing && screens==0)FreeboxTunnel.down()}.start()
  db.close()
  super.onDestroy()
 }
}
