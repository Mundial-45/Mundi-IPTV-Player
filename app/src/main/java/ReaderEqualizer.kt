package com.mundi.iptvplayer

import kotlin.math.*

val equalizerTitle get()=tr("Ecualizador|Equalizer|Égaliseur|معادل الصوت")

internal fun Tone.gainAt(hz:Float)=bands[log2(hz.coerceAtLeast(31.25f)/31.25f).roundToInt().coerceIn(bands.indices)]
internal fun Tone.headroom()=-(bands.maxOrNull()?:0).coerceAtLeast(0)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.readerEq(dialog:ReaderDialog,applyBands:(Tone)->Unit){
 menu(equalizerTitle,listOf("Normal")+w.subList(24,31)){choice->
  if(alternative===dialog && dialog.isShowing){
   runCatching{applyBands(tone(choice))}.onFailure{message(w[41])}
  }
 }
}
