package com.mundi.iptvplayer

internal enum class LogoSource { COLLECTION, FOLDER, PROVIDER }

/** Existing onlineLogos preferences 0 and 1 retain their previous meanings. */
internal fun logoOrder(mode:Int,online:Int):List<LogoSource> = buildList {
 if(mode==0)return@buildList
 if(mode!=3 && online==2)add(LogoSource.COLLECTION)
 if(mode>=3)add(LogoSource.FOLDER)
 if(mode==3)return@buildList
 add(LogoSource.PROVIDER)
 if(online==1)add(LogoSource.COLLECTION)
}
