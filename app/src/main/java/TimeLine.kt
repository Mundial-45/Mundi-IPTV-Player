package com.mundi.iptvplayer

/** Keeps "start – end" in that order when the programme title that follows is in Arabic. */
internal fun timeMark()=if(uiLanguage()=="ar")"" else "\u200E"
