package com.mundi.iptvplayer

internal fun videoInfoHeader(width:Int?,height:Int?,frameRate:Float?,codecs:String?,bitrate:Int?):String{
 val parts=mutableListOf<String>()
 if(width!=null && height!=null && width>0 && height>0)parts+="$width × $height"
 if(frameRate!=null && frameRate>0f)parts+="$frameRate fps"
 codecs?.takeIf{it.isNotBlank()}?.let{parts+=it}
 if(bitrate!=null && bitrate>0)parts+="$bitrate bps"
 return parts.joinToString(" · ").ifBlank{"—"}
}

internal fun playerBarHasUnknownStats(header:String)=header.contains("-1.0 fps") || header.contains("-1 fps") || header.contains("-1 bps")

/** Labels kept on the Media3 bottom bar. Removed actions stay available from the remote, sidebar and settings. */
internal fun playerBarLabels(
 lite:Boolean,
 movie:Boolean,
 audio:String,
 tracks:String,
 format:String,
 favorites:String,
 android:String,
 vlc:String,
 engine:String
):List<String>{
 val items=mutableListOf<String>()
 if(movie){
  items+="▶ / Ⅱ"
  items+="−10 s"
  items+="+10 s"
 }
 items+=audio
 items+=tracks
 items+=format
 items+=favorites
 items+=android
 if(!lite)items+=vlc
 items+=engine
 items+="×"
 return items
}

internal val playerMenuRemovedLabels=listOf(
 "Velocidad","PiP","Canal anterior","CH +","CH -","Ajustes","🔇 / 🔊","🔊 +","🔊 -","↺ Directo","▦ Guía","Acciones rápidas","Diagnóstico"
)
