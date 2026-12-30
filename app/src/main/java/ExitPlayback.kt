package com.mundi.iptvplayer

// Do not let a delayed channel selection or a retry reopen the stream after Back.
internal fun Main.cancelPendingTune(){
 pendingZap?.cancel()
 pendingId=""
 previewJob?.cancel()
 tune?.cancel()
 digits=""
 reconnect?.cancel()
}

internal fun Main.stopToCatalog(){
 beginPlaybackSession()
 cancelPendingTune()
 playbackJob?.cancel()
 release()
 browse()
}

internal fun stopOnBack(mode:Int,live:Boolean,preview:Boolean)=
 mode==1 || (live && (mode==0 || mode==3 && !preview))
