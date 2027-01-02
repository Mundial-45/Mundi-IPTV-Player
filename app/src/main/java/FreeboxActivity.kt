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
 // For the meter: when the episode was asked for and how long its first picture took.
 private var askedAt=0L
 private var startup=-1L
 private var coverPool:FtpPool?=null
 private var resume=false
 private var countdown:View?=null
 private var controls:FreeboxControls?=null
 // Minutes until playback stops by itself; 0 means never. Not kept between visits.
 private var sleepMinutes=0
 private var sleepAt=0L
 private var videos=emptyList<String>()
 private var playing=""
 private var length=0L
 private var ticker:Job?=null
 private var folder="/"
 // Folder opened from the first screen, or null while that screen is shown.
 private var entry:String?=null
 private var player:ExoPlayer?=null
 private var resumeAfterNotice=false
 private var view:PlayerView?=null
 private var listing:Job?=null
 private var configField:EditText?=null

 private fun read(name:String)=saved.getString(name,null)?.let{runCatching{db.open(it)}.getOrNull()}.orEmpty()

 override fun attachBaseContext(base:android.content.Context){
  super.attachBaseContext(AppLocale.wrap(base))
  AppLocale.bind(this)
 }
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  AppLocale.bind(this)
  ErrorLog.init(this)
  title="Mi Freebox"
  saved.edit().remove("tmdb").apply()
  // Covers used to be frames of the videos: thrown away once.
  if(!saved.getBoolean("ownArt",false)){
   java.io.File(filesDir,"freebox_art").deleteRecursively()
   saved.edit().putBoolean("ownArt",true).apply()
  }
  screens++
  if(screens==1)java.io.File(cacheDir,"freebox_ahead").deleteRecursively()
  if(read("host").isBlank())setup() else connect()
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
  val home=CheckBox(this).apply{
   text=tr("Conexión directa: estoy en la red de la Freebox (no hace falta .conf)|Direct connection: I am on the Freebox network (no .conf needed)|Connexion directe : je suis sur le réseau Freebox (sans .conf)|اتصال مباشر: أنا على شبكة Freebox (بدون .conf)")
   isChecked=mode()=="direct"
  }
  box.addView(home)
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
    (home.isChecked && text.isBlank() || runCatching{FreeboxTunnel.limited(text,host,packageName)}.isSuccess)
   if(!valid)tell(tr("Revisa el archivo, la IP, el puerto y el usuario|Check file, IP, port and user|Vérifiez fichier, IP, port et utilisateur|تحقق من البيانات"))
   else{
    saved.edit().putString("config",db.seal(text)).putString("host",db.seal(host)).putString("port",db.seal(number.toString()))
     .putString("user",db.seal(user.text.toString().trim())).putString("password",db.seal(password.text.toString())).putString("link",if(home.isChecked)"direct" else if(mode()=="tunnel")"tunnel" else "auto").remove("direct").remove("uid").apply()
    connect()
   }
  })
  setContentView(ScrollView(this).apply{addView(box)})
 }

 /** "auto" asks whether the Freebox is on this network; "direct" and "tunnel" are chosen by hand. */
 private fun mode()=saved.getString("link",null) ?: if(saved.getBoolean("direct",false))"direct" else "auto"
 // True while the current connection goes over the local network, without any VPN.
 private var local=false
 private fun modeLabel()=tr("Conexión|Connection|Connexion|الاتصال")+": "+when(mode()){
  "direct"->tr("directa (en casa)|direct (at home)|directe (à la maison)|مباشر (في المنزل)")
  "tunnel"->tr("siempre por VPN|always through VPN|toujours par VPN|دائما عبر VPN")
  else->tr("automática|automatic|automatique|تلقائي")+if(account==null)"" else if(local)" (LAN)" else " (VPN)"
 }
 private fun nextMode(){
  val order=listOf("auto","direct","tunnel")
  saved.edit().putString("link",order[(order.indexOf(mode())+1)%3]).remove("direct").apply()
  connect()
 }
 private fun link()=if(local)"LAN" else FreeboxTunnel.traffic()

 /** Keeps the box's identifier once the connection to it has worked. */
 private fun learn(){
  if(read("uid").isNotBlank())return
  val host=read("host")
  scope.launch{
   val uid=withContext(Dispatchers.IO){askFreeboxUid(host,3000)} ?: return@launch
   saved.edit().putString("uid",db.seal(uid)).apply()
  }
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
  box.addView(action(modeLabel()){nextMode()})
  box.addView(action(tr("Cambiar datos|Edit settings|Modifier|تعديل")){setup()})
  box.addView(action(tr("Borrar mis datos|Delete my data|Effacer mes données|حذف بياناتي")){
   stopCovers();java.io.File(filesDir,"freebox_art").deleteRecursively()
   FreeboxTunnel.down();saved.edit().clear().apply();setup()
  })
  setContentView(box)
 }

 private fun connect(){
  val chosen=mode()
  val known=read("uid")
  // Without a .conf the automatic mode can still work at home, once the box is known.
  if(chosen!="direct" && read("config").isBlank() && (chosen=="tunnel" || known.isBlank())){setup();return}
  val permission=if(chosen=="direct" || read("config").isBlank())null else VpnService.prepare(this)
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
     // Android allows one VPN. Drop IKEv2 before the Freebox tunnel takes the slot.
     runCatching{Ikev2Vpn.stop(this@FreeboxActivity)}
     OpenVpn.disconnect(this@FreeboxActivity)
     delay(800)
     FreeboxTunnel.down()
     local=chosen=="direct" || chosen=="auto" && known.isNotBlank() && askFreeboxUid(host)==known
     if(!local)FreeboxTunnel.up(this@FreeboxActivity,FreeboxTunnel.limited(read("config"),host,packageName))
     FtpAccount(host,read("port").toInt(),read("user"),read("password"))
    }
    release()
    account=ready
    browser=FtpBrowser(ready)
    if(entry==null)home() else open(folder)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){ErrorLog.add("Mi Freebox","VPN",ErrorLog.cause(e));failed("VPN · "+e.javaClass.simpleName)}
  }
 }

 private fun open(path:String){
  val ready=browser ?: return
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
      // A full server hangs up at once; an old session may free itself shortly.
      catch(e:org.apache.commons.net.ftp.FTPConnectionClosedException){if(++tries==3)throw e;delay(5000)}
     }
     result
    }
    folder=path
    learn()
    show(entries)
   }catch(e:CancellationException){throw e}
   catch(e:Exception){
    // The record keeps the cause and the tunnel bytes; the message stays on screen only.
    ErrorLog.add("Mi Freebox","FTP",ErrorLog.cause(e),link())
    val full=if(e is org.apache.commons.net.ftp.FTPConnectionClosedException)tr("La Freebox ha cerrado la conexión. Puede tener demasiadas sesiones abiertas: espera unos minutos.|The Freebox closed the connection. It may have too many sessions open: wait a few minutes.|La Freebox a fermé la connexion. Attendez quelques minutes.|أغلقت Freebox الاتصال. انتظر بضع دقائق")+"\n" else ""
    failed(full+"FTP · "+e.javaClass.simpleName+"\n"+e.message.orEmpty()+"\n"+link())
   }
  }
 }

 private fun shortcuts()=read("shortcuts").split('\n').filter{it.startsWith("/")}
 private fun store(paths:List<String>)=saved.edit().putString("shortcuts",db.seal(paths.joinToString("\n"))).apply()

 /** First screen of Mi Freebox: continue, saved seasons and the whole disk. */
 private fun home(){
  listing?.cancel()
  stopCovers()
  entry=null
  resume=false
  folder="/"
  val box=column()
  box.addView(label("Mi Freebox"))
  fun enter(path:String){entry=path;folder=path;open(path)}
  val last=progress().keys.lastOrNull()
  var first:View?=null
  if(last!=null)box.addView(action("▶  "+tr("Seguir viendo|Continue watching|Reprendre|متابعة المشاهدة")+"  ·  "+last.substringAfterLast('/')){
   resume=true
   enter(parentPath(last))
  }.also{first=it})
  val paths=shortcuts().sortedWith(compareBy(naturalOrder){it.substringAfterLast('/')})
  val rows=ListView(this)
  rows.adapter=covered(paths,{it},{"★  "+it.substringAfterLast('/')})
  rows.setOnItemClickListener{_,_,position,_->enter(paths[position])}
  rows.setOnItemLongClickListener{_,_,position,_->
   val path=paths[position]
   choose(path.substringAfterLast('/'),listOf(tr("Quitar de mis accesos|Remove shortcut|Retirer des raccourcis|إزالة الاختصار") to {
    store(shortcuts()-path);home()
   }))
   true
  }
  box.addView(action(tr("Explorar el disco|Browse the disk|Parcourir le disque|تصفح القرص")){enter("/")}.also{if(first==null)first=it})
  box.addView(action("⚙  "+tr("Opciones|Options|Options|خيارات")){options(emptyList()){home()}})
  box.addView(rows,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(box)
  first?.requestFocus()
 }

 /** Rows with a cover and a text. */
 private fun <T> covered(items:List<T>,path:(T)->String,text:(T)->String)=object:BaseAdapter(){
  private val density=resources.displayMetrics.density
  override fun getCount()=items.size
  override fun getItem(position:Int):Any?=items[position]
  override fun getItemId(position:Int)=position.toLong()
  override fun getView(position:Int,reuse:View?,parent:android.view.ViewGroup):View{
   val row=(reuse as? LinearLayout) ?: LinearLayout(this@FreeboxActivity).apply{
    gravity=android.view.Gravity.CENTER_VERTICAL
    val pad=(6*density).toInt()
    setPadding(pad,pad,pad,pad)
    addView(ImageView(context).apply{scaleType=ImageView.ScaleType.CENTER_CROP},LinearLayout.LayoutParams((112*density).toInt(),(63*density).toInt()))
    addView(TextView(context).apply{textSize=16f;setPadding((12*density).toInt(),0,0,0)},LinearLayout.LayoutParams(0,-2,1f))
   }
   val item=items[position]
   val picture=art.load(path(item))
   val image=row.getChildAt(0) as ImageView
   if(picture!=null)image.setImageBitmap(picture) else image.setImageResource(R.drawable.nav_library)
   (row.getChildAt(1) as TextView).text=text(item)
   return row
  }
 }

 private fun choose(title:String,items:List<Pair<String,()->Unit>>){
  AlertDialog.Builder(this).setTitle(title)
   .setItems(items.map{it.first}.toTypedArray()){_,index->items[index].second()}
   .setNegativeButton(android.R.string.cancel,null).show()
 }

 private fun flag(on:Boolean)=if(on)tr("sí|on|oui|نعم") else tr("no|off|non|لا")
 private fun aspectName(value:Int)=listOf(tr("ajustada|fit|ajustée|ملائم"),tr("zoom|zoom|zoom|تكبير"),tr("estirada|stretched|étirée|ممدد"))[value.coerceIn(0,2)]

 private fun mark(paths:List<String>,watched:Boolean){
  saved.edit().putString("progress",db.seal(FreeboxSeries.writeProgress(FreeboxSeries.mark(progress(),paths,watched)))).apply()
 }

 /** Season actions when [videos] is not empty, followed by the general settings. */
 private fun options(videos:List<String>,entries:List<FtpEntry> = emptyList(),done:()->Unit){
  val items=mutableListOf<Pair<String,()->Unit>>()
  if(videos.isNotEmpty()){
   val now=marks()
   items+=tr("Saltar intro y final de la temporada|Skip intro and ending for the season|Intro et fin de la saison|المقدمة والنهاية")+"  ("+(if(now.from>0)""+now.from+"-" else "")+now.intro+" s / "+now.outro+" s)" to {editMarks(entries)}
   items+=tr("Marcar todo como visto|Mark all as watched|Tout marquer comme vu|تعليم الكل كمشاهد") to {mark(videos,true);done()}
   items+=tr("Marcar todo como no visto|Mark all as unwatched|Tout marquer comme non vu|تعليم الكل كغير مشاهد") to {mark(videos,false);done()}
  }
  val auto=saved.getBoolean("autonext",true)
  items+=tr("Siguiente episodio automático|Play next automatically|Épisode suivant automatique|التالي تلقائيا")+": "+flag(auto) to {saved.edit().putBoolean("autonext",!auto).apply();done()}
  val aspect=saved.getInt("aspect",0)
  items+=tr("Imagen|Picture|Image|الصورة")+": "+aspectName(aspect) to {saved.edit().putInt("aspect",(aspect+1)%3).apply();done()}
  val reverse=saved.getBoolean("reverse",false)
  items+=tr("Último episodio arriba|Newest episode first|Dernier épisode en haut|الأحدث أولا")+": "+flag(reverse) to {saved.edit().putBoolean("reverse",!reverse).apply();done()}
  items+=tr("Apagar la reproducción en|Stop playback after|Arrêter la lecture dans|إيقاف بعد")+": "+(if(sleepMinutes==0)flag(false) else "$sleepMinutes min") to {
   val steps=listOf(0,30,60,90,120)
   sleepMinutes=steps[(steps.indexOf(sleepMinutes)+1)%steps.size]
   sleepAt=if(sleepMinutes==0)0L else android.os.SystemClock.elapsedRealtime()+sleepMinutes*60000L
   done()
  }
  val meter=saved.getBoolean("meter",false)
  items+=tr("Medidor en pantalla|On-screen meter|Indicateur à l’écran|مقياس على الشاشة")+": "+flag(meter) to {saved.edit().putBoolean("meter",!meter).apply();done()}
  items+=modeLabel() to {nextMode()}
  items+=tr("Cambiar datos de conexión|Edit connection|Modifier la connexion|تعديل الاتصال") to {setup()}
  choose(tr("Opciones|Options|Options|خيارات"),items)
 }

 private fun show(entries:List<FtpEntry>){
  val here=folder
  val listed=entries.filter{it.folder || isVideoName(it.name)}
  // Episodes are always queued in order; only the list can be shown newest first.
  val shown=if(saved.getBoolean("reverse",false))listed.filter{it.folder}+listed.filter{!it.folder}.reversed() else listed
  val videoPaths=listed.filter{!it.folder}.map{childPath(here,it.name)}
  val seen=progress()
  val last=seen.keys.lastOrNull{parentPath(it)==here}
  if(resume){
   resume=false
   val next=last?.let{FreeboxSeries.resume(videoPaths,it,seen[it]==FreeboxSeries.WATCHED)}
   if(next!=null){play(next,listed);return}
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
  box.addView(action("⚙  "+tr("Opciones|Options|Options|خيارات")+"  ·  "+tr("visto, intro, imagen…|watched, intro, picture…|vu, intro, image…|خيارات")){options(videoPaths,entries){show(entries)}})
  val adapter=covered(shown,{childPath(here,it.name)}){item->
   if(item.folder)"▸  "+item.name else{
    val path=childPath(here,item.name)
    val at=seen[path]
    val state=if(at==FreeboxSeries.WATCHED)"✓  " else if(path==last)"▶  " else ""
    val where=if(at!=null && at>0)"   ·   "+(at/60000)+" min" else ""
    state+item.name+where+"   ·   "+(item.size/1048576)+" MB"
   }
  }
  val list=ListView(this)
  list.adapter=adapter
  list.setOnItemClickListener{_,_,position,_->
   val entry=shown[position]
   val path=childPath(here,entry.name)
   if(entry.folder)open(path) else play(path,listed)
  }
  list.setOnItemLongClickListener{_,_,position,_->
   val item=shown[position]
   if(item.folder)return@setOnItemLongClickListener false
   val path=childPath(here,item.name)
   val upTo=videoPaths.take(videoPaths.indexOf(path)+1)
   fun redraw(){val top=list.firstVisiblePosition;show(entries);(window.decorView.findViewWithTag<ListView>("episodes"))?.setSelection(top)}
   choose(item.name,listOf(
    tr("Reproducir|Play|Lire|تشغيل") to {play(path,listed)},
    tr("Ver desde el principio|Play from the start|Depuis le début|من البداية") to {mark(listOf(path),false);play(path,listed)},
    tr("Marcar como visto|Mark as watched|Marquer comme vu|تعليم كمشاهد") to {mark(listOf(path),true);redraw()},
    tr("Marcar como no visto|Mark as unwatched|Marquer comme non vu|تعليم كغير مشاهد") to {mark(listOf(path),false);redraw()},
    tr("Marcar visto hasta aquí|Mark watched up to here|Vu jusqu’ici|مشاهد حتى هنا") to {mark(upTo,true);redraw()}
   ))
   true
  }
  list.tag="episodes"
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
  // An image named like the folder serves as its cover too.
  val poster=listOf("poster","folder","cover",here.trimEnd('/').substringAfterLast('/').lowercase()).firstNotNullOfOrNull{images[it]}
  val pool=FtpPool(ready).also{coverPool=it}
  covers=scope.launch(Dispatchers.IO){
   var failures=0
   fun fetch(image:FtpEntry,path:String){
    if(art.current(path,image.size))return
    art.fromImage(pool,childPath(here,image.name),path)
    art.note(path,image.size)
   }
   if(poster!=null)runCatching{fetch(poster,here)}
   for(entry in shown.filter{!it.folder}){
    if(!isActive || failures>=3)break
    val path=childPath(here,entry.name)
    val image=images[entry.name.substringBeforeLast('.').lowercase()] ?: continue
    try{fetch(image,path)}
    catch(e:Exception){failures++}
    withContext(Dispatchers.Main){adapter.notifyDataSetChanged()}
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
  fun input(title:String,value:Int):EditText{
   box.addView(label(title))
   return field(box,"0",time(value),InputType.TYPE_CLASS_DATETIME)
  }
  val from=input(tr("La intro empieza en (vacío = al principio)|Intro starts at (empty = the beginning)|L’intro commence à (vide = au début)|بداية المقدمة"),now.from)
  val to=input(tr("La intro termina en (ej. 3:20)|Intro ends at (e.g. 3:20)|L’intro finit à (ex. 3:20)|نهاية المقدمة"),now.intro)
  val outro=input(tr("Duración del final (ej. 2:00)|Ending length (e.g. 2:00)|Durée de la fin (ex. 2:00)|مدة النهاية"),now.outro)
  AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(box)})
   .setPositiveButton("OK"){_,_->
    val values=listOf(from,to,outro).map{FreeboxSeries.seconds(it.text.toString())}
    val start=values[0]
    val end=values[1]
    val last=values[2]
    if(start==null || end==null || last==null || start>0 && end<=start)
     tell(tr("Revisa los tiempos: minutos:segundos, y el final de la intro después del inicio|Check the times: minutes:seconds, intro end after its start|Vérifiez les temps : minutes:secondes|تحقق من الأوقات"))
    else{
     saved.edit().putString("marks",db.seal(FreeboxSeries.writeMarks(read("marks"),folder,SkipMarks(end,last,start)))).apply()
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
  val buffer=androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(30000,60000,800,2000).setBackBuffer(30000,true).build()
  val exo=ExoPlayer.Builder(this,factory).setLoadControl(buffer)
   .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true).setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(30000).build()
  // A jump lands on the nearest key frame, without reading everything before the exact instant.
  exo.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
  // The language picked last time applies to the next episodes.
  exo.trackSelectionParameters=exo.trackSelectionParameters.buildUpon()
   .setPreferredAudioLanguage(saved.getString("audio",null))
   .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT,true).build()
  val auto=saved.getBoolean("autonext",true)
  exo.pauseAtEndOfMediaItems=!auto
  // Minutes of video are fetched ahead to disk, beyond what fits in memory.
  val cache=EpisodeCache(FtpPool(ready),java.io.File(cacheDir,"freebox_ahead/"+System.nanoTime())).also{streams=it}
  val source=ProgressiveMediaSource.Factory(AheadDataSource.Factory(cache))
  // The whole folder is queued, so the next episode follows on its own.
  val items=videos.map{source.createMediaSource(MediaItem.Builder().setMediaId(it).setUri(Uri.Builder().scheme("ftp").authority("freebox").path(it).build()).build())}
  playing=path
  length=0
  exo.setMediaSources(items,videos.indexOf(path),FreeboxSeries.startAt(progress()[path],marks().opening))
  exo.addListener(object:Player.Listener{
   override fun onPositionDiscontinuity(old:Player.PositionInfo,new:Player.PositionInfo,reason:Int){
    if(old.mediaItemIndex==new.mediaItemIndex)return
    // [playing] is empty when the button already marked the episode as seen.
    if(playing.isNotEmpty()){
     if(reason==Player.DISCONTINUITY_REASON_AUTO_TRANSITION)note(playing,FreeboxSeries.WATCHED)
     else remember(playing,old.positionMs,length)
    }
    playing=videos.getOrElse(new.mediaItemIndex){""}
    askedAt=android.os.SystemClock.elapsedRealtime();startup=-1
    // The episode left behind must not keep using the connection.
    cache.focus(playing)
    length=0
    val target=FreeboxSeries.startAt(progress()[playing],marks().opening)
    if(new.positionMs<1500 && target>0)exo.seekTo(target)
   }
   override fun onRenderedFirstFrame(){
    if(startup<0)startup=android.os.SystemClock.elapsedRealtime()-askedAt
   }
   override fun onTracksChanged(tracks:androidx.media3.common.Tracks){
    if(tracks.isEmpty)return
    val audio=tracks.groups.firstOrNull{it.type==androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected} ?: return
    val language=(0 until audio.length).firstOrNull{audio.isTrackSelected(it)}?.let{audio.getTrackFormat(it).language} ?: return
    saved.edit().putString("audio",language).apply()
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
  askedAt=android.os.SystemClock.elapsedRealtime()
  startup=-1
  // Phones turn to landscape while watching; a television has no touch screen and stays as it is.
  if(packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN))
   requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
  val screen=PlayerView(this)
  screen.player=exo
  screen.keepScreenOn=true
  screen.useController=false
  screen.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
  val modes=intArrayOf(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,
   androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
   androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL)
  screen.resizeMode=modes[saved.getInt("aspect",0).coerceIn(0,2)]
  val pad=FreeboxControls(this,exo,{playing.substringAfterLast('/')}){
   val next=(saved.getInt("aspect",0)+1)%3
   saved.edit().putInt("aspect",next).apply()
   screen.resizeMode=modes[next]
   tell(tr("Imagen|Picture|Image|الصورة")+": "+aspectName(next))
  }
  controls=pad
  screen.isFocusable=true
  screen.setOnClickListener{pad.toggleShown()}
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
  val gauge=TextView(this).apply{
   textSize=13f
   setTextColor(android.graphics.Color.WHITE)
   setBackgroundColor(0x99000000.toInt())
   setPadding(12,8,12,8)
   visibility=if(saved.getBoolean("meter",false))View.VISIBLE else View.GONE
  }
  setContentView(FrameLayout(this).apply{
   addView(screen,FrameLayout.LayoutParams(-1,-1))
   addView(gauge,FrameLayout.LayoutParams(-2,-2,android.view.Gravity.TOP or android.view.Gravity.START))
   addView(pad.view,FrameLayout.LayoutParams(-1,-2,android.view.Gravity.BOTTOM))
   addView(card,FrameLayout.LayoutParams(-2,-2,android.view.Gravity.BOTTOM or android.view.Gravity.END).apply{setMargins(32,32,32,(170*resources.displayMetrics.density).toInt())})
  })
  screen.requestFocus()
  exo.prepare()
  exo.play()
  ticker?.cancel()
  ticker=scope.launch{
   var before=-1L
   var item=""
   var ticks=0
   var watched=0
   var downloaded=0L
   // Seconds left on the "next episode" notice, or -1 while it is hidden.
   var wait=-1
   var dismissed=false
   fun hide(){wait=-1;card.visibility=View.GONE;screen.requestFocus()}
   cancel.setOnClickListener{
    dismissed=true
    exo.pauseAtEndOfMediaItems=!auto || marks().outro==0
    hide()
   }
   while(isActive){
    delay(1000)
    if(item!=playing){
     item=playing;before=-1;dismissed=false;watched=0;downloaded=cache.meter(playing)?.first ?: 0
     exo.pauseAtEndOfMediaItems=!auto
     if(wait>=0)hide()
    }
    val position=exo.currentPosition
    val total=exo.duration.coerceAtLeast(0)
    length=total
    val outro=marks().outro
    if(auto && wait<0 && !dismissed && exo.isPlaying && exo.hasNextMediaItem() &&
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
    if(FreeboxSeries.reachedIntro(before,position,marks()))exo.seekTo(marks().intro*1000L)
    if(gauge.visibility==View.VISIBLE)cache.meter(playing)?.let{(total,waiting)->
     val speed=(total-downloaded).coerceAtLeast(0)
     downloaded=total
     val first=if(startup<0)"…" else "%.1f s".format(startup/1000.0)
     gauge.text="▼ %.1f MB/s  ·  %d s + %d MB  ·  ⏱ %s".format(speed/1048576.0,exo.totalBufferedDuration/1000,waiting/1048576,first)
    }
    before=position
    if(sleepAt>0 && android.os.SystemClock.elapsedRealtime()>=sleepAt){
     sleepAt=0;sleepMinutes=0
     keepPlace()
     exo.pause()
     view?.keepScreenOn=false
    }
    // Once this episode is running well, fetch the start of the next one.
    if(exo.isPlaying && ++watched==20)videos.getOrNull(videos.indexOf(playing)+1)?.takeIf{playing.isNotEmpty()}?.let{next->
     Thread{runCatching{cache.warm(next)}}.start()
    }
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
  controls?.release()
  controls=null
  view?.player=null
  view=null
  player?.release()
  streams?.let{old->Thread{old.close()}.start()}
  streams=null
  player=null
  requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
  window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
 }

 override fun dispatchKeyEvent(event:KeyEvent):Boolean{
  val screen=view
  // While the notice is up, OK belongs to its Cancel button.
  if(screen!=null && countdown?.visibility!=View.VISIBLE && event.keyCode!=KeyEvent.KEYCODE_BACK && controls?.key(event)==true)return true
  return super.dispatchKeyEvent(event)
 }

 @Deprecated("Deprecated in Java") override fun onBackPressed(){
  when{
   controls?.shown==true->controls?.dismiss()
   player!=null->{stopVideo();open(folder)}
   entry!=null && folder!=entry->open(parentPath(folder))
   entry!=null && account!=null->home()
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
  resumeAfterNotice=Athan.showing && player?.playWhenReady==true
  player?.pause()
  super.onStop()
 }

 override fun onStart(){
  super.onStart()
  // Unanswered notice: leave the video so Saudi Quran can open.
  if(Athan.openQuran){resumeAfterNotice=false;finish();return}
  if(resumeAfterNotice){resumeAfterNotice=false;player?.play()}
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
  Thread{old?.close();if(closing && screens==0){ftpSessions.drain(5000);if(screens==0)FreeboxTunnel.down()}}.start()
  db.close()
  super.onDestroy()
 }
}
