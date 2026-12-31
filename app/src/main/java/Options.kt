package com.mundi.iptvplayer

import java.util.Locale

private val trCache=LangCache{HashMap<String,String>()}
fun tr(labels:String):String{
 val table=trCache.get()
 synchronized(table){
  table[labels]?.let{return it}
  val value=labels.split('|').getOrElse(AppLocale.index(Locale.getDefault())){labels}
  table[labels]=value
  return value
 }
}
val settingsTitle get()=tr("Ajustes|Settings|Réglages|الإعدادات")
val numberTitle get()=tr("Número de canal|Channel number|Numéro de chaîne|رقم القناة")
val categoryTitle get()=tr("Categoría|Category|Catégorie|الفئة")
private val sectionsCache=LangCache{listOf("Catálogo|Catalog|Catalogue|المكتبة","Imagen|Picture|Image|الصورة","Reproducción|Playback|Lecture|التشغيل","Guía|Guide|Guide|الدليل","Mando|Remote|Télécommande|التحكم","Privacidad|Privacy|Confidentialité|الخصوصية").map(::tr)}
val sections get()=sectionsCache.get()
val off get()=tr("Desactivado|Off|Désactivé|إيقاف")
val auto get()=tr("Automático|Auto|Auto|تلقائي")
private val cornersCache=LangCache{listOf(off,"↖","↗","↙","↘")}
val corners get()=cornersCache.get()
internal val catalogSizes=(14..28 step 2).toList()
val sizes=listOf(12,16,20,24,30,36)
val zapDelays=listOf(0,200,400,600,800,1200,500,1000)+(2..15).map{it*1000}
val ccMargins=listOf(0,4,8,12,16,20,25)
val screenInsets=listOf(0,4,8,12,16,24,32)
val guideHours=listOf(1,2,3,4)
val volumeSteps=listOf(1,2,5,10,20)
private val toggleCache=LangCache{listOf(off,tr("Activado|On|Activé|تشغيل"))}
val toggle get()=toggleCache.get()
private val languagesCache=LangCache{listOf(auto,"Español","English","Français","العربية","Deutsch","Italiano","Português")}
val languages get()=languagesCache.get()
val codes=listOf(null,"es","en","fr","ar","de","it","pt")
val systemKey get()=tr("Dejar al sistema|System behavior|Comportement système|سلوك النظام")
private val remoteActionsCache=LangCache{listOf(systemKey,"CH +","CH −",words[45],words[6],
 tr("Abrir menú|Open menu|Ouvrir le menu|فتح القائمة"),words[2],words[7],settingsTitle,
 tr("Pausar o reanudar|Pause or resume|Pause ou reprise|إيقاف مؤقت أو متابعة"),words[0],"− 10 s","+ 10 s","🔇 / 🔊","🔊 +","🔊 −","↺ "+words[0],"PiP","▦ "+words[7],
 words[4],words[3],"− 20 s","+ 20 s",tr("Programa actual|Now playing|Programme actuel|البرنامج الحالي"),
 "HUD · "+words[7],tr("Búsqueda por voz|Voice search|Recherche vocale|بحث صوتي"),
 "★ ± "+words[2],categoryTitle,words[18],words[36],words[34]+" · "+words[6],words[34]+" · CC",words[34]+" · "+words[32],
 tr("Temporizador|Sleep timer|Minuterie|مؤقت النوم"),tr("Cambiar lector|Switch player|Changer de lecteur|تغيير المشغل"),
 tr("Acciones rápidas|Quick actions|Actions rapides|إجراءات سريعة"),words[12]+" · "+words[5],
 tr("Brillo|Brightness|Luminosité|السطوع"),tr("Volumen|Volume|Volume|الصوت"),
 tr("Buscar posición|Seek|Position de lecture|موضع التشغيل"),tr("Propiedades del canal|Channel properties|Propriétés de chaîne|خصائص القناة"),
 tr("Salir|Exit|Quitter|خروج"),words[5],tr("Datos de emisión|Stream details|Détails du flux|تفاصيل البث"),
 tr("Desde el principio|From beginning|Depuis le début|من البداية"),
 tr("Cambiar proveedor|Switch provider|Changer de fournisseur|تغيير المزود"),
 tr("Recién empezados|Just started|Vient de commencer|بدأ للتو"),
 tr("Categoría anterior|Previous category|Groupe précédent|الفئة السابقة"),
 tr("Archivo reciente|Recent catch-up|Replay récent|الأرشيف الأخير"),
 tr("Otra fuente del canal|Alternate source|Autre source de la chaîne|مصدر آخر للقناة"))}
val remoteActions get()=remoteActionsCache.get()
// Los índices originales 0..8 se conservan en las copias de seguridad.
private val shortNamesCache=LangCache{listOf("CH +","CH −","Menu","◀◀","▶▶",tr("Rojo|Red|Rouge|أحمر"),tr("Verde|Green|Vert|أخضر"),tr("Amarillo|Yellow|Jaune|أصفر"),tr("Azul|Blue|Bleu|أزرق"),"OK","←","→","↑","↓","VOL −","VOL +","⌕ "+words[4],"⌫","Mute","PgUp","PgDown","▶ / Ⅱ","Back")}
val shortNames get()=shortNamesCache.get()
val heldKeys=listOf(9,10,11,12,13,2,5,6,7,8,0,1,3,4,16,17,18,19,20,21,22,14,15)
private val keyNamesCache=LangCache{shortNames+heldKeys.map{tr("Pulsación larga|Long press|Appui long|ضغط مطول")+" · "+shortNames[it]}}
val keyNames get()=keyNamesCache.get()
val remoteOrder=listOf(9,10,11,12,13,5,6,7,8,14,15,16,17,18,2,0,1,19,20,21,22,3,4)+heldKeys.indices.map{shortNames.size+it}
// VOL −, VOL + and Mute (14, 15, 18) stay with the system: they move the volume of the phone or TV.
val remoteDefaults=listOf(1,2,5,0,0,24,18,19,9,10,2,1,10,10,0,0,25,3,0,2,1,9,0,5,21,43,19,20,5)+List(heldKeys.size-6){0}
val sleepTimes=listOf(0,15,30,45,60,90,120,180)
val corrections=(-24..28).map{it*30}
val seekSteps=listOf(5,10,15,30,60,120)
val heights=listOf(Int.MAX_VALUE,360,480,576,720,1080,1440,2160)
val bufferSeconds=listOf(0,4,8,12,20,30,60)
val aspectModes=listOf(0,3,4,1,2)
val speeds=listOf(.5f,.75f,1f,1.25f,1.5f,1.75f,2f)
val retryCounts=(0..30).toList()
// Keep indices from earlier releases and encrypted backups stable.
private val storedRetries=listOf(0,1,2,3,5,8)+(retryCounts-listOf(0,1,2,3,5,8))
val bannerSeconds=listOf(3,1,2,4,5,7,10,15)

val panelWidths=listOf(45,55,62,70,80,100)
val timeouts=listOf(0,2,4,6,8,12,20,7,10,15,30)
val shelfSizes=listOf(25,50,100,200)
val archiveDays=listOf(1,2,3,5,7,14)

data class Option(val group:Int,val key:String,val title:String,val choices:List<String>,val default:Int=0)
const val FAST=3
const val CLASSIC=4
const val ADAPTIVE=5
const val RESILIENT=6
const val NEXTLIB=7
const val MPV=8
const val TIVI=9
const val OTTN=10
const val EXTERNAL=11
private val readerNamesCache=LangCache{listOf("Media3 · ExoPlayer","Android · MediaPlayer","VLC · LibVLC","Mundi Fast","Mundi Classic",auto+" · Mundi","Mundi Live+","NextLib · FFmpeg","MPV · libmpv","TiVi","OttN",externalPlayerTitle)}
val readerNames get()=readerNamesCache.get()
val externalPlayerTitle get()=tr("Reproductor externo|External player|Lecteur externe|مشغل خارجي")
fun liteHidesReader(reader:Int)=reader==2 || reader==MPV
val readerIds=(0..EXTERNAL).filter{!BuildConfig.LITE || !liteHidesReader(it)}
fun dialogReader(engine:Int)=engine==1 || engine==2 || engine==MPV
fun media3Reader(engine:Int)=engine==0 || engine==FAST || engine==CLASSIC || engine==ADAPTIVE || engine==RESILIENT || engine==NEXTLIB || engine==TIVI || engine==OTTN
fun externalReader(engine:Int)=engine==EXTERNAL
private val enginesCache=LangCache{readerIds.map{readerNames[it]}}
val engines get()=enginesCache.get()
fun storedChoice(key:String,index:Int)=when(key){
 "engine"->readerIds[index]
 "retries"->storedRetries.indexOf(index)
 else->index
}
fun profileFallback(reader:Int)=if(reader==ADAPTIVE)CLASSIC else null
val audioOffsets=listOf(0,-1000,-500,-250,-100,-50,50,100,250,500,1000)
private val optionsCache=LangCache{buildList {

 fun addOption(group:Int,key:String,title:String,choices:List<String> =toggle,default:Int=0){
  add(Option(group,key,tr(title),choices,default))
 }
 val periods=listOf(tr("Intervalo general|General interval|Intervalle général|الفاصل العام"),off)+updateHours.drop(1).map{"$it h"}
 addOption(0,"syncChannels","Actualizar canales y M3U|Refresh channels and M3U|Actualiser les chaînes et M3U|تحديث القنوات وM3U",periods)
 addOption(0,"syncLibrary","Actualizar VOD Xtream|Refresh Xtream VOD|Actualiser la VOD Xtream|تحديث مكتبة Xtream",periods)
 addOption(3,"syncGuide","Actualizar guía XMLTV|Refresh XMLTV guide|Actualiser le guide XMLTV|تحديث دليل XMLTV",periods)
 addOption(0,"navPosition","Barra de inicio|Home bar|Barre d’accueil|شريط البداية",listOf(auto,tr("Izquierda|Left|Gauche|اليسار"),tr("Abajo|Bottom|Bas|أسفل")))
 addOption(0,"columnsHome","Botones por fila inferior|Bottom buttons per row|Boutons par ligne en bas|أزرار السطر السفلي",(3..8).map(Int::toString),2)
 addOption(0,"hints","Mostrar consejos de mando|Remote hints|Aide télécommande|تلميحات التحكم")
 addOption(1,"focusLight","Borde luminoso de foco|Focus highlight|Contour lumineux|إطار مضيء")
 addOption(1,"catalogZoom","Zoom de catálogo|Catalog zoom|Zoom du catalogue|تكبير الفهرس",listOf("100%","85%","115%","130%"))
 addOption(0,"grid","Columnas|Columns|Colonnes|الأعمدة",(1..10).map(Int::toString)+auto)
 addOption(0,"sort","Orden|Sort|Tri|الترتيب",listOf("A → Z","Z → A",words[5],words[18],words[2],words[3],numberTitle,"M3U",tr("Frecuencia de uso|Most played|Fréquence de lecture|الأكثر مشاهدة")),7)
 addOption(0,"numbers","Numeración|Numbering|Numérotation|الترقيم",toggle,1)
 addOption(0,"groups",words[18],toggle,1)
 addOption(0,"onlineLogos","Logos de GitHub · Mundi|GitHub logos · Mundi|Logos GitHub · Mundi|شعارات GitHub · Mundi",
  listOf(off,tr("Solo si falta el logo|Only if missing|Si le logo manque|عند غياب الشعار فقط"),tr("Prioritario|First choice|Prioritaire|أولوية")),1)
 addOption(0,"logos","Logotipos|Logos|Logos|شعارات",listOf("—",tr("Solo lista IPTV|IPTV list only|Liste IPTV seulement|قائمة IPTV فقط"),"XMLTV → IPTV",tr("Solo carpeta|Folder only|Dossier uniquement|المجلد فقط"),tr("Carpeta|Folder|Dossier|المجلد")+" → IPTV → XMLTV"),1)
 addOption(0,"providerName","Nombre del proveedor|Provider name|Nom du fournisseur|اسم المزود",listOf("—","IPTV · TV","TV · IPTV"),0)
 addOption(0,"sources",words[5],toggle,1)
 addOption(0,"page","Filas por página|Rows per page|Lignes par page|صفوف الصفحة",shelfSizes.map(Int::toString),2)
 addOption(0,"start","Inicio|Start screen|Accueil|البداية",listOf(words[0],words[1],words[2],words[3],words[42]))
 addOption(0,"wrap","Zapping circular|Wrap zapping|Zapping en boucle|التنقل الدائري",toggle,1)
 addOption(0,"reverse","Invertir CH +/−|Reverse CH +/−|Inverser CH +/−|عكس القنوات")
 addOption(0,"compact","Lista compacta|Compact list|Liste compacte|قائمة مضغوطة",toggle,1)
 addOption(1,"theme","Tema|Theme|Thème|المظهر",listOf("Noche|Night|Nuit|ليل","Negro|Black|Noir|أسود","Día|Day|Jour|نهار","Océano|Ocean|Océan|محيط","Grafito|Graphite|Graphite|غرافيت","Ciruela|Plum|Prune|برقوق","Ámbar|Amber|Ambre|كهرماني").map(::tr))
 addOption(1,"accent","Color|Color|Couleur|اللون",listOf("🟢","🔵","🟡","🟣","🟠"))
 addOption(1,"width","Ancho de menú|Menu width|Largeur du menu|عرض القائمة",panelWidths.map{"$it%"},2)
 addOption(1,"opacity","Opacidad|Opacity|Opacité|التعتيم",listOf("100%","90%","80%","70%"))
 addOption(1,"density","Espaciado|Spacing|Espacement|التباعد",listOf("S","M","L"),1)
 addOption(1,"animation","Animaciones|Animations|Animations|الحركة")
 addOption(1,"aspect",words[36],listOf("Fit","Fill","Zoom","↔","↕"))
 addOption(1,"max","Resolución máxima|Max resolution|Résolution maximale|دقة قصوى",listOf(auto)+heights.drop(1).map{"${it}p"})
 addOption(1,"hud","Duración de controles|Controls timeout|Durée des commandes|مدة التحكم",timeouts.map{"$it s"},3)
 addOption(2,"engine","Lector interno|Internal player|Lecteur interne|المشغل الداخلي",engines,if(BuildConfig.LITE)0 else 2)
 addOption(2,"rememberEngine","Recordar lector por canal|Remember player per channel|Mémoriser par chaîne|تذكر مشغل القناة",toggle,1)
 if(!BuildConfig.LITE)addOption(2,"vlcQuality","Calidad VLC|VLC quality|Qualité VLC|جودة VLC",listOf(auto,tr("Velocidad|Speed|Vitesse|السرعة"),tr("Calidad|Quality|Qualité|الجودة")))
 if(!BuildConfig.LITE)addOption(2,"vlcDelay","Sincronización de audio VLC|VLC audio delay|Décalage audio VLC|تأخير صوت VLC",audioOffsets.map{"$it ms"})
 addOption(2,"streamFormat","Formato en directo|Live format|Format en direct|صيغة البث المباشر",listOf("Original","HLS (m3u8)"))
 addOption(2,"buffer","Búfer|Buffer|Tampon|المخزن المؤقت",listOf(auto)+bufferSeconds.drop(1).map{"$it s"})
 addOption(2,"fixedReader","Priorizar lector global sobre canal y proveedor|Override channel and provider player|Priorité au lecteur global|أولوية المشغل العام",toggle,1)
 addOption(2,"listenOff","Audio con pantalla apagada · Media3|Screen-off audio · Media3|Écran éteint · Media3|صوت مع إطفاء الشاشة · Media3")
 addOption(2,"askResume","Preguntar antes de reanudar|Ask before resuming|Demander avant la reprise|السؤال قبل المتابعة")
 addOption(2,"focusPreview","Vista previa al recorrer canales|Preview on channel focus|Aperçu au défilement|معاينة عند التنقل")
 addOption(2,"previewReader","Lector de vista previa|Preview player|Lecteur d’aperçu|مشغل المعاينة",listOf(0,FAST,CLASSIC,RESILIENT).map{readerNames[it]})
 addOption(2,"forceWide","Corregir a 16∶9 · Media3|Force 16∶9 · Media3|Forcer 16∶9 · Media3|ضبط 16∶9 · Media3")
 addOption(2,"cropLines","Recorte por borde · Media3|Lines per edge · Media3|Lignes par bord · Media3|قص الحواف · Media3",listOf(off,"1","2","4","8","16"))
 addOption(2,"grain","Grano · Media3|Grain · Media3|Grain · Media3|تحبب · Media3",listOf(off,"1","2","3"))
 addOption(2,"autoCrop","Detectar bandas negras · Media3|Detect black bars · Media3|Détecter les bandes noires · Media3|كشف الأشرطة السوداء · Media3")
 addOption(2,"screenMode","Resolución al ajustar frecuencia|Resolution when matching frame rate|Résolution lors du changement de fréquence|الدقة عند مطابقة التردد",listOf(tr("Mantener|Keep|Conserver|الحفاظ"),"720p","1080p","2160p"))
 addOption(2,"frameRate","Ajustar frecuencia de pantalla|Match frame rate|Adapter la fréquence|مطابقة معدل الإطارات")
 addOption(2,"startLimit","Espera inicial|Startup timeout|Délai de démarrage|مهلة بدء التشغيل",listOf("5 s","8 s","12 s","20 s"),1)
 addOption(2,"retries","Reintentos|Retries|Tentatives|المحاولات",retryCounts.map(Int::toString),3)
 addOption(2,"audioLang",words[6],languages)
 addOption(2,"cc","CC",languages+off)
 addOption(2,"speed",words[35]+" · VOD",speeds.map{"× $it"},2)
 addOption(2,"resume",words[42]+" · VOD",toggle,1)
 addOption(2,"step","Salto|Seek step|Saut|القفز",seekSteps.map{"$it s"},1)
 addOption(2,"keep","Pantalla activa|Keep awake|Écran actif|إبقاء الشاشة",toggle,1)
 addOption(2,"sleep","Temporizador|Sleep timer|Minuterie|مؤقت النوم",listOf(off)+sleepTimes.drop(1).map{"$it min"})
 addOption(2,"mono","Solo audio|Audio only|Audio seul|الصوت فقط")
 addOption(2,"autoLevel","Nivelar volumen en directo (PCM)|Level live volume (PCM)|Égaliser le volume en direct (PCM)|تسوية صوت البث المباشر (PCM)")
 addOption(2,"levelNotice","Aviso del nivelador de volumen|Volume leveling notice|Avis de correction du volume|تنبيه تسوية الصوت",toggle,1)
 addOption(2,"clean","Audio compatible sin efectos|Compatibility audio without effects|Audio compatible sans effets|صوت متوافق بلا تأثيرات")
 addOption(2,"software","Preferir vídeo por software|Prefer software video|Préférer le décodage logiciel|تفضيل فك الفيديو البرمجي")
 addOption(2,"fallback","Decodificador alternativo|Decoder fallback|Décodeur de secours|فك بديل",toggle,1)
 addOption(1,"corner","Reloj en vídeo|Video clock|Horloge vidéo|ساعة الفيديو",corners)
 addOption(1,"dateGreg","Fecha junto al reloj|Date beside the clock|Date à côté de l’horloge|التاريخ بجانب الساعة")
 addOption(1,"dateHijri","Fecha árabe (hégira)|Hijri date|Date hégirienne|التاريخ الهجري")
 addOption(1,"hijriShift","Corregir la hégira|Hijri correction|Correction hégirienne|تصحيح الهجري",listOf("-2","-1","0","+1","+2"),2)
 addOption(1,"seconds","Mostrar segundos|Show seconds|Secondes|الثواني")
 addOption(1,"clockSize","Tamaño del reloj|Clock size|Taille de l’horloge|حجم الساعة",sizes.map{"$it sp"},1)
 addOption(1,"inset","Margen de pantalla|Screen inset|Marge écran|هامش الشاشة",screenInsets.map{"$it dp"})
 addOption(1,"ccStyle","Estilo de subtítulos|Caption style|Style des sous-titres|نمط الترجمة",listOf(auto,"⚪","🟡","🔵","⚪ / ⬛"))
 addOption(1,"ccSize","Tamaño de subtítulos|Caption size|Taille des sous-titres|حجم الترجمة",listOf(auto)+sizes.map{"$it sp"})
 addOption(1,"ccMargin","Margen inferior CC|Caption bottom margin|Marge basse CC|الهامش السفلي",ccMargins.map{"$it%"},2)
 addOption(2,"vodBuffer","Búfer VOD|VOD buffer|Tampon VOD|مخزن الفيديو",listOf(auto)+bufferSeconds.drop(1).map{"$it s"})
 addOption(2,"previewSound","Audio en vista previa|Preview audio|Son aperçu|صوت المعاينة",toggle,1)
 addOption(2,"volumeStep","Paso de volumen|Volume increment|Pas du volume|خطوة الصوت",volumeSteps.map{"$it%"},2)
 addOption(2,"backMode","Atrás en vídeo|Back in video|Retour vidéo|الرجوع",listOf(tr("Detener directo y volver a la lista|Stop live TV and return to list|Arrêter le direct et revenir à la liste|إيقاف البث والعودة للقائمة"),tr("Detener siempre|Always stop|Toujours arrêter|إيقاف دائمًا"),"PiP",tr("Continuar en vista previa|Continue in preview|Continuer en aperçu|متابعة في المعاينة")))
 addOption(0,"zapDelay","Espera al cambiar canal|Zapping delay|Délai de zapping|مهلة التبديل",zapDelays.map{"$it ms"})
 addOption(3,"window","Horas visibles|Visible hours|Heures affichées|الساعات الظاهرة",guideHours.map{"$it h"},1)
 addOption(3,"shift","Corrección horaria|Time shift|Décalage|تصحيح الوقت",corrections.map{"$it min"},24)
 addOption(3,"now","Programa actual|Now playing|En cours|الآن",toggle,1)
 addOption(3,"next","Programa siguiente|Up next|À suivre|التالي")
 addOption(3,"timeSlots","Franjas de 30 min sin EPG|30 min slots without guide data|Créneaux de 30 min sans guide|فترات 30 دقيقة بلا دليل")
 addOption(3,"guidePreview","Vista previa en guía · Media3 TV|Guide preview · Media3 TV|Aperçu du guide · Media3 TV|معاينة الدليل · Media3 TV")
 addOption(3,"pastGuide","Programas anteriores por canal|Past shows per channel|Émissions précédentes par chaîne|البرامج السابقة لكل قناة",listOf("0","5","10","25","50","100"),3)
 addOption(3,"nextGuide","Siguientes en Directo|Upcoming in Live|À suivre en direct|التالي في البث المباشر",(1..8).map(Int::toString),3)
 addOption(3,"guideOpacity","Opacidad de la guía|Guide opacity|Opacité du guide|عتامة الدليل",listOf("100%","90%","80%","70%"))
 addOption(3,"days","Catch-up",archiveDays.map{"$it d"})
 addOption(3,"clock","Reloj|Clock|Horloge|الساعة",listOf("24 h","12 h"))
 keyNames.forEachIndexed{i,name->addOption(4,"key$i",name,remoteActions,remoteDefaults[i])}
 ('A'..'Z').forEach{addOption(4,"letter$it",it.toString(),remoteActions)}
 addOption(4,"systemDigits","0–9 · "+systemKey)
 addOption(5,"history",words[3],toggle,1)
 addOption(5,"confirm","Confirmar salida|Confirm exit|Confirmer la sortie|تأكيد الخروج",toggle,1)
 addOption(1,"bold","Negrita|Bold text|Gras|خط عريض",toggle,0)
 addOption(1,"shadow","Sombra de texto|Text shadow|Ombre du texte|ظل النص",listOf(off,"50%","100%","150%","200%"),0)
 addOption(1,"textColor","Color del texto|Text color|Couleur du texte|لون النص",listOf(auto,"◯","🟡","🟢","🔵"),0)
 addOption(0,"plain","Lista sin categorías|Plain channel list|Liste sans catégories|قائمة بلا فئات",toggle,0)
 addOption(0,"adult","Ocultar contenido adulto|Hide adult content|Masquer le contenu adulte|إخفاء محتوى البالغين",toggle,0)
 addOption(0,"favFirst","Favoritos primero|Favorites first|Favoris en premier|المفضلة أولا",toggle,0)
 addOption(0,"unique","Agrupar nombres repetidos|Fold duplicate names|Regrouper les doublons|دمج المكرر",toggle,0)
 addOption(0,"noCountry","Quitar prefijo de país|Remove country prefix|Retirer le préfixe du pays|إزالة بادئة البلد",toggle,0)
 addOption(0,"description","Mostrar descripción|Show description|Afficher la description|عرض الوصف",toggle,1)
 addOption(0,"upcoming","Próximos programas|Upcoming shows|Programmes suivants|البرامج التالية",listOf("1","2","3","4"),0)
 addOption(0,"cyclic","Categorías cíclicas|Cyclic categories|Catégories en boucle|التنقل الدائري",toggle,0)
 addOption(0,"pageKeys","Izquierda y derecha por páginas|Left and right page scrolling|Gauche et droite par page|تصفح الصفحات",toggle,0)
 addOption(0,"preview","Vista previa de vídeo|Video preview|Aperçu vidéo|معاينة الفيديو",toggle,1)
 addOption(0,"listRight","Lista a la derecha|Lists on right|Listes à droite|القائمة على اليمين",toggle,0)
 addOption(0,"gap","Separar elementos|Space between items|Espacer les éléments|تباعد العناصر",toggle,1)
 addOption(0,"cards","Formato de lista|List layout|Présentation des listes|عرض القائمة",listOf(auto,tr("Simple|Simple|Simple|بسيط"),"Compact","Compact II","XL","L","M","S","XS"),0)
 addOption(0,"channelText","Tamaño del nombre de canal|Channel name size|Taille du nom de chaîne|حجم اسم القناة",catalogSizes.map{"$it sp"},3)
 addOption(0,"categoryText","Tamaño del nombre de categoría|Category name size|Taille du nom de catégorie|حجم اسم الفئة",catalogSizes.map{"$it sp"},2)
 addOption(0,"cardWidth","Anchura de tarjetas|Card width|Largeur des cartes|عرض البطاقات",cardWidthPercents.map{"$it %"},CARD_WIDTH_DEFAULT_INDEX)
 addOption(0,"favNumbers","Numerar favoritos por posición|Number favorites by position|Numéroter les favoris par position|ترقيم المفضلة",toggle,0)
 addOption(0,"position","Numerar por posición|Number by position|Numéroter par position|ترقيم حسب الترتيب",toggle,0)
 addOption(1,"quality","Calidad de emisión|Stream quality|Qualité du flux|جودة البث",listOf(off,"SD / HD / FHD","1920 × 1080"),0)
 addOption(1,"hideBuffer","Ocultar carga|Hide buffering status|Masquer le chargement|إخفاء التحميل",toggle,0)
 addOption(1,"black","Fondo negro al cambiar|Black screen on switch|Écran noir au changement|شاشة سوداء عند التبديل",toggle,1)
 addOption(1,"keepHud","Mantener controles con menú|Keep HUD with menu|Garder les commandes|إبقاء عناصر التحكم",toggle,0)
 addOption(1,"bannerType","Franja del canal|Channel banner|Bandeau de chaîne|شريط القناة",listOf(
  "Barra|Bar|Barre|شريط","Compacto|Compact|Compact|مدمج","Grande|Large|Grand|كبير","Línea|Line|Ligne|سطر",
  "Placa|Badge|Vignette|بطاقة","Unificado|Unified|Unifié|موحد","Arriba y abajo|Top and bottom|Haut et bas|أعلى وأسفل").map(::tr))
 addOption(1,"bannerTime","Duración de la franja|Banner duration|Durée du bandeau|مدة الشريط",bannerSeconds.map{"$it s"})
 addOption(2,"swipes","Deslizar para brillo y volumen|Swipe for brightness and volume|Glisser pour luminosité et volume|السحب للسطوع والصوت")
 addOption(2,"pinch","Zoom con dos dedos|Pinch to zoom|Zoom à deux doigts|تكبير بإصبعين")
 addOption(2,"zones","Doble toque lateral para cambiar canal|Double tap sides to change channel|Double toucher latéral pour zapper|نقر جانبي مزدوج لتغيير القناة")
 addOption(1,"hudStyle","Posición del panel de información|Information panel position|Position des informations|موضع المعلومات",listOf("↓","↑","↖","↗","↙","↘"),0)
 addOption(1,"menuStyle","Diseño del menú de vídeo|Player menu layout|Style du menu vidéo|مظهر قائمة الفيديو",listOf("☰","▦ ↑","▦ •","▦ ↓","▬ ↑","▬ ↓"),0)
 addOption(1,"timeout","Ocultar menú de vídeo|Hide player menu|Masquer le menu vidéo|إخفاء قائمة الفيديو",timeouts.map{if(it==0)off else "$it s"},0)
 addOption(2,"retryWait","Espera para reintentar|Retry delay|Délai avant reprise|مهلة المحاولة",listOf(auto,"0.5 s","1 s","2 s","5 s"),0)
 addOption(2,"stall","Límite de carga|Buffering timeout|Limite du chargement|مهلة التحميل",listOf("10 s","20 s","30 s","60 s"),1)
 addOption(2,"skipBroken","Omitir canales fallidos|Skip broken channels|Ignorer les chaînes en erreur|تخطي القنوات المعطلة",listOf(off,"5 min","15 min","30 min","60 min"),0)
 addOption(2,"softAudio","Preferir audio por software|Prefer software audio|Privilégier le décodage audio logiciel|تفضيل فك الصوت البرمجي",toggle,0)
 addOption(2,"bitrate","Elegir por bitrate|Bitrate selection|Sélection par débit|اختيار معدل البث",listOf(auto,"Min","Max"),0)
 addOption(2,"scale","Escala del vídeo|Video scale|Échelle vidéo|حجم الفيديو",listOf("100%","105%","110%","120%","125%","150%"),0)
 addOption(2,"pipHome","PiP al ir a Inicio|PiP on Home|PiP à l’accueil|نافذة عند الرجوع للرئيسية",toggle,0)
 addOption(2,"tap","Doble toque para pausa en VOD|Double tap to pause VOD|Double toucher pour pause VOD|نقر مزدوج لإيقاف الفيديو عند الطلب",toggle,0)
 addOption(3,"missing","Texto si no hay guía|Missing guide label|Texte si guide absent|نص عند غياب الدليل",toggle,0)
 addOption(3,"retention","Días de guía pasada|Past guide days|Jours de guide conservés|أيام الدليل السابقة",listOf(auto,"1","2","3","7","14","30"),0)
 addOption(5,"navBar","Ocultar barra de navegación|Hide navigation bar|Masquer la barre de navigation|إخفاء شريط التنقل",toggle,0)
 addOption(5,"portrait","Vertical en teléfono|Phone portrait mode|Mode portrait sur téléphone|الوضع العمودي للهاتف",toggle,0)
 addOption(5,"showIp","Mostrar IP local|Show local IP|Afficher IP locale|عرض العنوان المحلي",toggle,0)
 addOption(0,"mergeGroups","Combinar categorías del mismo nombre|Merge categories by name|Fusionner les catégories de même nom|دمج الفئات المتطابقة")
 addOption(5,"preferHD","Ocultar SD si hay mejor calidad|Hide SD when better quality exists|Masquer SD si meilleure qualité disponible|إخفاء SD عند توفر جودة أعلى")
 addOption(5,"hideDelayed","Ocultar canales con desfase horario|Hide time-shifted channels|Masquer les chaînes décalées|إخفاء القنوات المؤخرة")
 addOption(5,"hideEvents","Ocultar eventos sin guía actual o futura|Hide events without current or future guide|Masquer les événements sans guide actuel ou futur|إخفاء الأحداث بلا دليل حالي أو قادم")
 addOption(5,"hideSD","Ocultar canales marcados SD|Hide channels marked SD|Masquer les chaînes SD|إخفاء قنوات SD",toggle,0)
 addOption(5,"fileLimit","Límite M3U|M3U size limit|Taille limite M3U|حد حجم القائمة",listOf(auto,"10 MB","25 MB","50 MB","100 MB","150 MB","250 MB"),0)
 addOption(5,"moduleLive","TV en directo|Live TV|Direct|مباشر",toggle,1)
 addOption(5,"moduleGuide","Guía en inicio|Guide on home|Guide à l’accueil|الدليل في الرئيسية",toggle,1)
 addOption(5,"moduleVod","Mediateca en inicio|Library on home|Médiathèque à l’accueil|المكتبة في الرئيسية",toggle,1)
 addOption(5,"moduleFav","Favoritos en inicio|Favorites on home|Favoris à l’accueil|المفضلة في الرئيسية",toggle,1)
 addOption(5,"moduleRecent","Historial en inicio|History on home|Historique à l’accueil|السجل في الرئيسية",toggle,1)
 addOption(5,"moduleResume","Continuar en inicio|Resume on home|Reprendre à l’accueil|متابعة في الرئيسية",toggle,0)
}}
val options get()=optionsCache.get()
private val byKeyCache=LangCache{options.associateBy{it.key}}
val byKey get()=byKeyCache.get()
fun choice(key:String,value:Int?):Int{
 val o=byKey.getValue(key)
 if(key=="retries")return storedRetries.getOrNull(value?:-1)?:o.default
 if(key=="engine")return readerIds.indexOf(value).takeIf{it>=0}?:o.default
 return value?.takeIf{it in o.choices.indices}?:o.default
}
fun sortOrder(index:Int)=when(index){
 1->"m.title COLLATE NOCASE DESC"
 2->"s.label COLLATE NOCASE,m.title COLLATE NOCASE"
 3->"genre COLLATE NOCASE,m.title COLLATE NOCASE"
 4->"fav DESC,m.title COLLATE NOCASE"
 5->"seen DESC"
 6->"channelNo IS NULL,channelNo,m.title COLLATE NOCASE"
 8->"m.plays DESC,m.seen DESC"
 7->"m.src,coalesce(m.ordinal,m.id)"
 else->"m.title COLLATE NOCASE"
}

fun matchingSettings(query:String):List<Option>{
 val words=query.trim().split(Regex("\\s+")).filter{it.isNotBlank()}
 if(words.isEmpty())return emptyList()
 return options.filter{option->
  val label=sections[option.group]+" "+option.title
  words.all{label.contains(it,ignoreCase=true)}
 }
}
