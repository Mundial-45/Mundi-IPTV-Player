package com.mundi.iptvplayer

import java.util.Locale

private val localeIndex=when(Locale.getDefault().language){"en"->1;"fr"->2;"ar"->3;else->0}
fun tr(labels:String)=labels.split('|').getOrElse(localeIndex){labels}
val settingsTitle=tr("Ajustes|Settings|Réglages|الإعدادات")
val numberTitle=tr("Número de canal|Channel number|Numéro de chaîne|رقم القناة")
val categoryTitle=tr("Categoría|Category|Catégorie|الفئة")
val sections=listOf("Catálogo|Catalog|Catalogue|المكتبة","Imagen|Picture|Image|الصورة","Reproducción|Playback|Lecture|التشغيل","Guía|Guide|Guide|الدليل","Mando|Remote|Télécommande|التحكم","Privacidad|Privacy|Confidentialité|الخصوصية").map(::tr)
val off=tr("Desactivado|Off|Désactivé|إيقاف")
val auto=tr("Automático|Auto|Auto|تلقائي")
val corners=listOf(off,"↖","↗","↙","↘")
val sizes=listOf(12,16,20,24,30,36)
val zapDelays=listOf(0,200,400,600,800,1200)
val ccMargins=listOf(0,4,8,12,16,20,25)
val screenInsets=listOf(0,4,8,12,16,24,32)
val guideHours=listOf(1,2,3,4)
val volumeSteps=listOf(1,2,5,10,20)
val toggle=listOf(off,tr("Activado|On|Activé|تشغيل"))
val languages=listOf(auto,"Español","English","Français","العربية","Deutsch","Italiano","Português")
val codes=listOf(null,"es","en","fr","ar","de","it","pt")
val remoteActions=listOf(auto,"CH +","CH −",words[45],words[6],words[32],words[2],words[7],settingsTitle,"▶ / Ⅱ",words[0],"− 10 s","+ 10 s","🔇 / 🔊","🔊 +","🔊 −","↺ "+words[0],"PiP","▦ "+words[7])
val keyNames=listOf("CH +","CH −","Menu","◀◀","▶▶","🔴","🟢","🟡","🔵")
val sleepTimes=listOf(0,15,30,45,60,90,120,180)
val corrections=(-24..28).map{it*30}
val seekSteps=listOf(5,10,15,30,60,120)
val heights=listOf(Int.MAX_VALUE,360,480,576,720,1080,1440,2160)
val bufferSeconds=listOf(0,4,8,12,20,30,60)
val aspectModes=listOf(0,3,4,1,2)
val speeds=listOf(.5f,.75f,1f,1.25f,1.5f,1.75f,2f)
val retryCounts=listOf(0,1,2,3,5,8)
val panelWidths=listOf(45,55,62,70,80,100)
val timeouts=listOf(0,2,4,6,8,12,20)
val shelfSizes=listOf(25,50,100,200)
val archiveDays=listOf(1,2,3,5,7,14)

data class Option(val group:Int,val key:String,val title:String,val choices:List<String>,val default:Int=0)
val options=buildList {
 fun addOption(group:Int,key:String,title:String,choices:List<String> =toggle,default:Int=0){
  add(Option(group,key,tr(title),choices,default))
 }
 addOption(0,"grid","Columnas|Columns|Colonnes|الأعمدة",listOf("1","2","3","4","5"))
 addOption(0,"sort","Orden|Sort|Tri|الترتيب",listOf("A → Z","Z → A",words[5],words[18],words[2],words[3],numberTitle,"M3U"),7)
 addOption(0,"numbers","Numeración|Numbering|Numérotation|الترقيم",toggle,1)
 addOption(0,"groups",words[18],toggle,1)
 addOption(0,"sources",words[5],toggle,1)
 addOption(0,"page","Filas por página|Rows per page|Lignes par page|صفوف الصفحة",shelfSizes.map(Int::toString),2)
 addOption(0,"start","Inicio|Start screen|Accueil|البداية",listOf(words[0],words[1],words[2],words[3],words[42]))
 addOption(0,"wrap","Zapping circular|Wrap zapping|Zapping en boucle|التنقل الدائري",toggle,1)
 addOption(0,"reverse","Invertir CH +/−|Reverse CH +/−|Inverser CH +/−|عكس القنوات")
 addOption(0,"compact","Lista compacta|Compact list|Liste compacte|قائمة مضغوطة",toggle,1)
 addOption(1,"theme","Tema|Theme|Thème|المظهر",listOf("🌙","⬛","☀","🌊"))
 addOption(1,"accent","Color|Color|Couleur|اللون",listOf("🟢","🔵","🟡","🟣","🟠"))
 addOption(1,"width","Ancho de menú|Menu width|Largeur du menu|عرض القائمة",panelWidths.map{"$it%"},2)
 addOption(1,"opacity","Opacidad|Opacity|Opacité|التعتيم",listOf("100%","90%","80%","70%"))
 addOption(1,"density","Espaciado|Spacing|Espacement|التباعد",listOf("S","M","L"),1)
 addOption(1,"animation","Animaciones|Animations|Animations|الحركة")
 addOption(1,"aspect",words[36],listOf("Fit","Fill","Zoom","↔","↕"))
 addOption(1,"max","Resolución máxima|Max resolution|Résolution maximale|دقة قصوى",listOf(auto)+heights.drop(1).map{"${it}p"})
 addOption(1,"hud","Duración de controles|Controls timeout|Durée des commandes|مدة التحكم",timeouts.map{"$it s"},3)
 addOption(2,"buffer","Búfer|Buffer|Tampon|المخزن المؤقت",listOf(auto)+bufferSeconds.drop(1).map{"$it s"})
 addOption(2,"retries","Reintentos|Retries|Tentatives|المحاولات",retryCounts.map(Int::toString),3)
 addOption(2,"audioLang",words[6],languages)
 addOption(2,"cc","CC",languages+off)
 addOption(2,"speed",words[35]+" · VOD",speeds.map{"× $it"},2)
 addOption(2,"resume",words[42]+" · VOD",toggle,1)
 addOption(2,"step","Salto|Seek step|Saut|القفز",seekSteps.map{"$it s"},1)
 addOption(2,"keep","Pantalla activa|Keep awake|Écran actif|إبقاء الشاشة",toggle,1)
 addOption(2,"sleep","Temporizador|Sleep timer|Minuterie|مؤقت النوم",listOf(off)+sleepTimes.drop(1).map{"$it min"})
 addOption(2,"mono","Solo audio|Audio only|Audio seul|الصوت فقط")
 addOption(2,"clean","Audio compatible sin efectos|Compatibility audio without effects|Audio compatible sans effets|صوت متوافق بلا تأثيرات")
 addOption(2,"software","Preferir vídeo por software|Prefer software video|Préférer le décodage logiciel|تفضيل فك الفيديو البرمجي")
 addOption(2,"fallback","Decodificador alternativo|Decoder fallback|Décodeur de secours|فك بديل",toggle,1)
 addOption(1,"corner","Reloj en vídeo|Video clock|Horloge vidéo|ساعة الفيديو",corners)
 addOption(1,"seconds","Mostrar segundos|Show seconds|Secondes|الثواني")
 addOption(1,"clockSize","Tamaño del reloj|Clock size|Taille de l’horloge|حجم الساعة",sizes.map{"$it sp"},1)
 addOption(1,"inset","Margen de pantalla|Screen inset|Marge écran|هامش الشاشة",screenInsets.map{"$it dp"})
 addOption(1,"ccStyle","Estilo de subtítulos|Caption style|Style des sous-titres|نمط الترجمة",listOf(auto,"⚪","🟡","🔵","⚪ / ⬛"))
 addOption(1,"ccSize","Tamaño de subtítulos|Caption size|Taille des sous-titres|حجم الترجمة",listOf(auto)+sizes.map{"$it sp"})
 addOption(1,"ccMargin","Margen inferior CC|Caption bottom margin|Marge basse CC|الهامش السفلي",ccMargins.map{"$it%"},2)
 addOption(2,"vodBuffer","Búfer VOD|VOD buffer|Tampon VOD|مخزن الفيديو",listOf(auto)+bufferSeconds.drop(1).map{"$it s"})
 addOption(2,"previewSound","Audio en vista previa|Preview audio|Son aperçu|صوت المعاينة",toggle,1)
 addOption(2,"volumeStep","Paso de volumen|Volume increment|Pas du volume|خطوة الصوت",volumeSteps.map{"$it%"},2)
 addOption(2,"backMode","Atrás en vídeo|Back in video|Retour vidéo|الرجوع",listOf(words[0],"■","PiP"))
 addOption(0,"zapDelay","Espera al cambiar canal|Zapping delay|Délai de zapping|مهلة التبديل",zapDelays.map{"$it ms"})
 addOption(3,"window","Horas visibles|Visible hours|Heures affichées|الساعات الظاهرة",guideHours.map{"$it h"},1)
 addOption(3,"shift","Corrección horaria|Time shift|Décalage|تصحيح الوقت",corrections.map{"$it min"},24)
 addOption(3,"now","Programa actual|Now playing|En cours|الآن",toggle,1)
 addOption(3,"next","Programa siguiente|Up next|À suivre|التالي")
 addOption(3,"days","Catch-up",archiveDays.map{"$it d"})
 addOption(3,"clock","Reloj|Clock|Horloge|الساعة",listOf("24 h","12 h"))
 keyNames.forEachIndexed{i,name->addOption(4,"key$i",name,remoteActions)}
 addOption(5,"history",words[3],toggle,1)
 addOption(5,"confirm","Confirmar salida|Confirm exit|Confirmer la sortie|تأكيد الخروج",toggle,1)
}
val byKey=options.associateBy{it.key}
fun choice(key:String,value:Int?):Int{
 val o=byKey.getValue(key)
 return value?.takeIf{it in o.choices.indices}?:o.default
}
fun sortOrder(index:Int)=when(index){
 1->"m.title COLLATE NOCASE DESC"
 2->"s.label COLLATE NOCASE,m.title COLLATE NOCASE"
 3->"genre COLLATE NOCASE,m.title COLLATE NOCASE"
 4->"fav DESC,m.title COLLATE NOCASE"
 5->"seen DESC"
 6->"channelNo IS NULL,channelNo,m.title COLLATE NOCASE"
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
