package com.mundi.iptvplayer

internal const val CHANNEL_SEPARATOR="###"
internal fun isChannelSeparator(title:String)=CHANNEL_SEPARATOR in title

internal fun logoId(id:String?,title:String?)=id?.takeUnless{isChannelSeparator(title.orEmpty())}
