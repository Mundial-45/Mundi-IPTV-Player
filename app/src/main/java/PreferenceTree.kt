package com.mundi.iptvplayer

import android.app.AlertDialog
import kotlinx.coroutines.*

data class Page(val title:String,val rows:List<String>)
private val pagesCache=LangCache{buildMap<String,Page>{
 fun page(id:String,title:String,rows:String){put(id,Page(tr(title),rows.split(" ")))}
 page("root",settingsTitle,"#5 @style @lists @player @interface @network @guide @media @privacy @system !athan")
 page("style","Apariencia|Appearance|Apparence|المظهر","@home theme accent !wallpaper #44 shadow focusLight catalogZoom bold textColor animation opacity inset density")
 page("lists","Canales y categorías|Channels and categories|Chaînes et catégories|القنوات والفئات","@logos @channels @categories @layout @sort @description @provider @manage channelText categoryText cardWidth preview focusPreview previewReader previewSound pageKeys")
 page("description","Descripción del elemento|Item description|Description de l’élément|وصف العنصر","description upcoming now next groups sources")
 page("categories",words[18],"plain mergeGroups cyclic")
 page("layout","Presentación de listas|List presentation|Présentation des listes|عرض القوائم","cards compact grid listRight width gap page")
 page("sort","Ordenación|Sort order|Tri|الترتيب","sort favFirst !restoreOrder")
 page("channels","Canales|Channels|Chaînes|القنوات","providerName numbers position favNumbers unique noCountry wrap reverse")
 page("interface","Interfaz del reproductor|Player interface|Interface du lecteur|واجهة المشغل","@clock hudStyle @hud hideBuffer quality black")
 page("clock","Reloj durante el vídeo|Clock during playback|Horloge en lecture|ساعة الفيديو","corner seconds clockSize clock dateGreg dateHijri hijriShift")
 page("hud","Menú y controles en pantalla|Player menu and HUD|Menu et commandes|قائمة وأدوات المشغل","bannerType bannerTime keepHud hud menuStyle timeout")
 page("player","Reproductor|Player|Lecteur|المشغل","engine fixedReader @audio @subtitles @codecs @scale frameRate screenMode zapDelay sleep keep pipHome backMode")
 page("network","Red y conexión|Network and connection|Réseau et connexion|الشبكة والاتصال","streamFormat buffer vodBuffer startLimit retries retryWait stall skipBroken !agent")
 page("codecs","Preferencias de códecs|Codec preferences|Préférences de codecs|برامج فك الترميز","rememberEngine software fallback max bitrate"+if(BuildConfig.LITE)"" else " vlcQuality")
 page("audio",words[6],"#6 autoLevel levelNotice audioLang volumeStep listenOff mono softAudio clean"+if(BuildConfig.LITE)"" else " vlcDelay")
 page("remote","Mando y gestos|Remote and gestures|Télécommande et gestes|الريموت والإيماءات","tap swipes pinch zones "+remoteOrder.joinToString(" "){"key$it"}+" systemDigits @letters !resetRemote")
 page("letters","Teclado A–Z|Keyboard A–Z|Clavier A–Z|لوحة المفاتيح A–Z",('A'..'Z').joinToString(" "){"letter$it"})
 page("subtitles","Subtítulos|Subtitles|Sous-titres|الترجمة","cc ccStyle ccSize ccMargin")
 page("scale","Escala de vídeo|Video scale|Échelle vidéo|حجم الفيديو","aspect scale forceWide autoCrop cropLines grain !phone")
 page("media","Películas y series|Movies and series|Films et séries|الأفلام والمسلسلات","syncLibrary resume askResume speed step")
 page("guide","Guía EPG|TV guide (EPG)|Guide TV (EPG)|دليل البرامج EPG","!epgSources #50 syncGuide !reload !last missing retention days pastGuide nextGuide timeSlots guidePreview guideOpacity shift window !clear")
 page("logos","Logotipos|Logos|Logos|الشعارات","logos onlineLogos !folder !exportList")
 page("manage","Gestionar canales|Manage channels|Gérer les chaînes|إدارة القنوات","#17 !unused")
 page("provider","Ajustes de proveedor|Provider settings|Réglages du fournisseur|إعدادات المزود","hideSD preferHD hideDelayed hideEvents !removeAffix !renameAffix fileLimit syncChannels !refresh")
 page("backup","Copia de seguridad|Backup and restore|Sauvegarde et restauration|النسخ والاستعادة","#46 #47")
 page("system","Sistema|System|Système|النظام","@backup @remote !freebox !language navBar confirm !update #52 !info !resetAll")
 page("home","Pantalla de inicio|Home screen|Écran d’accueil|الشاشة الرئيسية","navPosition columnsHome hints @modules start #33 showIp portrait")
 page("modules","Módulos habilitados|Enabled modules|Modules actifs|الوحدات النشطة","moduleLive moduleGuide moduleVod moduleFav moduleRecent moduleResume")
 page("privacy","Perfiles y privacidad|Profiles and privacy|Profils et confidentialité|الملفات والخصوصية","#48 !parent adult history !recent !resume")
}}
val pages get()=pagesCache.get()
private val actionsCache=LangCache{mapOf(
 "resetAll" to tr("Restablecer ajustes del perfil|Reset profile settings|Réinitialiser les paramètres du profil|إعادة ضبط إعدادات الملف"),
 "folder" to tr("Elegir carpeta de logotipos|Choose logo folder|Choisir le dossier de logos|اختيار مجلد الشعارات"),
 "language" to tr("Idioma de la aplicación|App language|Langue de l’application|لغة التطبيق"),
 "resetRemote" to tr("Restablecer mando|Reset remote|Réinitialiser la télécommande|إعادة ضبط التحكم"),
 "wallpaper" to tr("Imagen de fondo|Wallpaper|Image de fond|صورة الخلفية"),
 "removeAffix" to tr("Ocultar por prefijo o sufijo|Hide by prefix or suffix|Masquer par préfixe ou suffixe|إخفاء حسب البادئة أو اللاحقة"),
 "renameAffix" to tr("Quitar prefijo o sufijo|Strip prefix or suffix|Retirer préfixe ou suffixe|إزالة البادئة أو اللاحقة"),
 "agent" to "HTTP User-Agent",
 "info" to diagnosticsTitle,"parent" to parentTitle,
 "restoreOrder" to tr("Restaurar orden original|Restore original order|Rétablir l’ordre|استعادة الترتيب"),
 "phone" to tr("Ajuste para teléfono|Phone preset|Préréglage téléphone|إعداد الهاتف"),
 "last" to tr("Última carga XMLTV|Last XMLTV import|Dernier import XMLTV|آخر تحميل XMLTV"),
 "epgSources" to epgTitle,
 "reload" to (words[12]+" XMLTV"),"clear" to (words[14]+" XMLTV"),
 "refresh" to (words[12]+" · "+words[5]),
 "unused" to tr("Limpiar datos huérfanos|Clean orphaned data|Nettoyer les données orphelines|مسح البيانات اليتيمة"),
 "recent" to (words[14]+" · "+words[3]),"resume" to (words[14]+" · "+words[42]),
 "freebox" to "Mi Freebox",
 "athan" to athanTitle,
 "exportList" to tr("Descargar lista M3U|Download M3U list|Télécharger la liste M3U|تنزيل قائمة M3U"),
 "update" to updateActionLabel())}
val actions get()=actionsCache.get()
fun Main.settings(selected:Int=0){
 if(restricted()){parental{settings(selected)};return}
 showPage("root",selected)
}
fun Main.showPage(id:String,selected:Int=0,back:(()->Unit)?=null){
 val page=pages.getValue(id)
 fun again(i:Int){showPage(id,i,back)}
 val names=page.rows.map{key->
  val name=key.drop(1)
  when(key.first()){
   '@'->"▤   "+pages.getValue(name).title+"   ›"
   '#'->w[name.toInt()]+if(name=="33")"   "+if(prefs.getBoolean("auto",false))"✓" else "○" else "   ›"
   '!'->actions.getValue(name)
   else->{
    val entry=byKey.getValue(key)
    if(entry.choices==toggle)(if(enabled(key))"✓" else "○")+"   "+entry.title
    else entry.title+"\n"+entry.choices[opt(key)]
   }
  }
 }
 menu(page.title,names,selected,back){i->
  val key=page.rows[i]
  when(key.first()){
   '@'->showPage(key.drop(1),0){again(i)}
   '#'->{navigate(key.drop(1).toInt());if(key=="#33")again(i)}
   '!'->action(key.drop(1)){again(i)}
   else->{
    val entry=byKey.getValue(key)
    val active=opt(key)
    fun save(n:Int){
     prefs.edit().putInt("opt.$key",storedChoice(key,n)).apply()
     applyOptions(setOf(key))
     again(i)
    }
    if(entry.choices==toggle)save(1-active)
    else menu(entry.title,entry.choices.mapIndexed{n,v->(if(n==active)"✓   " else "○   ")+v},active,{again(i)}){save(it)}
   }
  }
 }
}
private fun Main.action(key:String,back:()->Unit){
 when(key){
  "epgSources"->chooseEpg(back)
  "athan"->athanSettings(back)
  "resetRemote"->AlertDialog.Builder(this).setTitle(actions.getValue(key)+"?")
   .setPositiveButton("OK"){_,_->
    val edit=prefs.edit().remove("opt.systemDigits")
    ('A'..'Z').forEach{edit.remove("opt.letter$it")}
    keyNames.indices.forEach{edit.remove("opt.key$it")}
    edit.apply()
   }.setNegativeButton(android.R.string.cancel,null).setOnDismissListener{back()}.show()
  "resetAll"->resetPreferences(back)
  "folder"->pickLogoTree()
  "exportList"->exportList(back)
  "language"->chooseLanguage(back)
  "wallpaper"->chooseBackground(back)
  "removeAffix","renameAffix","agent"->editValue(key,back)
  "info"->diagnostics()
  "update"->checkAppUpdate(back)
  "freebox"->startActivity(android.content.Intent(this,FreeboxActivity::class.java))
  "parent"->parental()
  "restoreOrder","phone"->{
   val edit=prefs.edit()
   if(key=="restoreOrder")edit.putInt("opt.sort",7).putInt("opt.favFirst",0)
   else edit.putInt("opt.scale",0).putInt("opt.aspect",0)
   edit.apply()
   applyOptions(if(key=="phone")setOf("scale","aspect") else setOf("sort"))
   back()
  }
  "last"->{
   val stamp=prefs.getLong("xmlStamp",0L)
   message(if(stamp>0)java.text.DateFormat.getDateTimeInstance().format(java.util.Date(stamp)) else w[41])
   back()
  }
  "refresh"->scope.launch{
   val ids=withContext(Dispatchers.IO){db.rows("SELECT id FROM sources WHERE enabled=1 AND direct=0").map{it[0]}}
   syncSources(ids,back)
  }
  "reload"->work{
   val requests=db.rows("SELECT id,label,addr,agent,ref,direct,xml FROM sources WHERE enabled=1")
   var count=0
   for(s in requests){
    if(key=="reload" && db.hasGuide(s[0])){db.reloadGuides(s[0]);count++}
   }
   if(count==0)throw SourceError(Issue.EMPTY)
  }
  else->AlertDialog.Builder(this).setTitle(actions.getValue(key)+"?").setPositiveButton("OK"){_,_->
   work{
    when(key){
     "clear"->{db.exec("DELETE FROM guide");prefs.edit().remove("xmlStamp").apply()}
     "unused"->db.exec("DELETE FROM guide WHERE NOT EXISTS (SELECT 1 FROM sources s WHERE s.id=guide.src)")
     "recent"->{db.exec("UPDATE marks SET seen=0");db.exec("UPDATE media SET seen=0,plays=0");prefs.edit().remove("last").apply()}
     "resume"->{db.exec("UPDATE marks SET pos=0");db.exec("UPDATE media SET pos=0")}
    }
   }
   back()
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.setOnCancelListener{back()}.show()
 }
}
