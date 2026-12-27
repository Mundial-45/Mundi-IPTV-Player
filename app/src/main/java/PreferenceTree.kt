package com.mundi.iptvplayer

import android.app.AlertDialog
import kotlinx.coroutines.*

data class Page(val title:String,val rows:List<String>)
private val pagesCache=LangCache{buildMap<String,Page>{
 fun page(id:String,title:String,rows:String){put(id,Page(tr(title),rows.split(" ")))}
 page("root",settingsTitle,"#5 @style @lists @interface @player @media @guide @advanced !info")
 page("style","Estilo visual|Visual style|Style visuel|النمط المرئي","!language clock !wallpaper theme #44 shadow focusLight catalogZoom bold textColor accent animation opacity inset density")
 page("lists","Ajustes de listas|List settings|Réglages des listes|إعدادات القوائم","preview focusPreview previewReader channelText categoryText cardWidth @description adult @categories @layout @sort @channels pageKeys")
 page("description","Descripción del elemento|Item description|Description de l’élément|وصف العنصر","description opacity upcoming now next groups sources")
 page("categories",words[18],"plain mergeGroups moduleFav moduleRecent moduleResume adult cyclic")
 page("layout","Presentación de listas|List presentation|Présentation des listes|عرض القوائم","cards compact grid cyclic listRight width cardWidth gap page")
 page("sort","Ordenación|Sort order|Tri|الترتيب","sort favFirst !restoreOrder")
 page("channels","Canales|Channels|Chaînes|القنوات","logos onlineLogos !folder providerName numbers larger now position favNumbers unique noCountry wrap reverse")
 page("interface","Interfaz del reproductor|Player interface|Interface du lecteur|واجهة المشغل","@clock hudStyle @hud hideBuffer quality black")
 page("clock","Reloj durante el vídeo|Clock during playback|Horloge en lecture|ساعة الفيديو","corner seconds clockSize clock")
 page("hud","Menú y controles en pantalla|Player menu and HUD|Menu et commandes|قائمة وأدوات المشغل","bannerType bannerTime keepHud hud quality menuStyle timeout")
 page("player","Reproductor|Player|Lecteur|المشغل","engine fixedReader frameRate screenMode listenOff startLimit zapDelay @network @codecs #6 volumeStep @remote tap swipes pinch zones sleep @subtitles audioLang @scale keep mono backMode")
 page("network","Red|Network|Réseau|الشبكة","buffer retries skipBroken stall retryWait vodBuffer")
 page("codecs","Preferencias de códecs|Codec preferences|Préférences de codecs|برامج فك الترميز","engine rememberEngine software softAudio clean fallback max bitrate"+if(BuildConfig.LITE)"" else " vlcQuality vlcDelay")
 page("remote",sections[4],remoteOrder.joinToString(" "){"key$it"}+" systemDigits @letters !resetRemote")
 page("letters","Teclado A–Z|Keyboard A–Z|Clavier A–Z|لوحة المفاتيح A–Z",('A'..'Z').joinToString(" "){"letter$it"})
 page("subtitles","Subtítulos|Subtitles|Sous-titres|الترجمة","cc ccStyle ccSize ccMargin")
 page("scale","Escala de vídeo|Video scale|Échelle vidéo|حجم الفيديو","aspect scale forceWide autoCrop cropLines grain !phone")
 page("media","Mediateca|Media library|Médiathèque|مكتبة الوسائط","syncLibrary resume askResume speed step vodBuffer previewSound !resume")
 page("guide",words[7],"!epgSources #50 syncGuide !reload !last #5 missing retention days pastGuide nextGuide timeSlots guidePreview guideOpacity shift window now next !clear")
 page("advanced","Ajustes avanzados|Extended settings|Réglages avancés|إعدادات متقدمة","#48 @manage @provider #33 !parent @backup pipHome @system @home @privacy !update #52")
 page("manage","Gestionar canales|Manage channels|Gérer les chaînes|إدارة القنوات","@categories @channels #17 !unused")
 page("provider","Ajustes de proveedor|Provider settings|Réglages du fournisseur|إعدادات المزود","mergeGroups hideSD preferHD hideDelayed hideEvents unique !removeAffix !renameAffix fileLimit #5 #50 syncChannels syncLibrary syncGuide !refresh !reload")
 page("backup","Copia y restauración|Backup and restore|Sauvegarde et restauration|النسخ والاستعادة","#46 #47")
 page("system","Sistema|System|Système|النظام","shift navBar !agent !info !update !resetAll")
 page("home","Pantalla principal|Main screen|Écran principal|الرئيسية","navPosition columnsHome hints !shortcut !refresh @modules start showIp portrait")
 page("modules","Módulos habilitados|Enabled modules|Modules actifs|الوحدات النشطة","moduleLive moduleGuide moduleVod moduleFav moduleRecent moduleResume moduleSources")
 page("privacy",sections[5],"history confirm !recent !resume")
}}
val pages get()=pagesCache.get()
private val actionsCache=LangCache{mapOf(
 "resetAll" to tr("Restablecer ajustes del perfil|Reset profile settings|Réinitialiser les paramètres du profil|إعادة ضبط إعدادات الملف"),
 "folder" to tr("Elegir carpeta de logotipos|Choose logo folder|Choisir le dossier de logos|اختيار مجلد الشعارات"),
 "shortcut" to tr("Acceso a otra aplicación|App shortcut|Raccourci application|اختصار تطبيق"),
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
  "resetRemote"->AlertDialog.Builder(this).setTitle(actions.getValue(key)+"?")
   .setPositiveButton("OK"){_,_->
    val edit=prefs.edit().remove("opt.systemDigits")
    ('A'..'Z').forEach{edit.remove("opt.letter$it")}
    keyNames.indices.forEach{edit.remove("opt.key$it")}
    edit.apply()
   }.setNegativeButton(android.R.string.cancel,null).setOnDismissListener{back()}.show()
  "resetAll"->resetPreferences(back)
  "folder"->pickLogoTree()
  "shortcut"->selectShortcut(back)
  "language"->chooseLanguage(back)
  "wallpaper"->chooseBackground(back)
  "removeAffix","renameAffix","agent"->editValue(key,back)
  "info"->diagnostics()
  "update"->checkAppUpdate(back)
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
