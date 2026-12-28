package com.mundi.iptvplayer

internal val levelTitle get()=tr("Nivelar volumen|Level volume|Égaliser le volume|تسوية الصوت")
internal fun Main.channelTrim(id:String)=prefs.getInt("channelDb.$id",0).coerceIn(-12,12)

internal fun Main.levelMenu(){
 val dsp=activeDsp
 if(dsp==null || !dsp.pcmAvailable){
  message(tr("Requiere PCM con efectos. Prueba NextLib sin audio compatible.|Requires PCM effects. Try NextLib with compatibility audio off.|PCM requis. Essayez NextLib sans audio compatible.|يتطلب PCM مع المؤثرات. جرّب NextLib دون وضع التوافق"))
  return
 }
 val id=current
 val label=tr("Este canal|This channel|Cette chaîne|هذه القناة")
 val auto=opt("autoLevel")
 val db=channelTrim(id)
 menu(levelTitle,listOf(levelTitle+" · "+toggle[auto],"$label · $db dB",equalizerTitle)){i->
  if(activeDsp!==dsp || current!=id)return@menu
  when(i){
   0->{
    prefs.edit().putInt("opt.autoLevel",1-auto).apply()
    dsp.automatic=auto==0
    levelMenu()
   }
   1->menu(label,(-12..12).map{if(it>0)"+$it dB" else "$it dB"},db+12,{levelMenu()}){index->
    val value=index-12
    prefs.edit().apply{if(value==0)remove("channelDb.$id") else putInt("channelDb.$id",value)}.apply()
    if(activeDsp===dsp && current==id)dsp.trimDb=value
   }
   else->audio()
  }
 }
}
