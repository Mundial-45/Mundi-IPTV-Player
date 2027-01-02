package com.mundi.iptvplayer

import java.net.HttpURLConnection
import java.net.URL

/*
 * Tells whether the Freebox itself answers on the local network. Other networks use the same
 * addresses, so the box must give the identifier it gave before, over the tunnel or by hand.
 */
internal fun freeboxUid(answer:String)=Regex(""""uid"\s*:\s*"([A-Za-z0-9]+)"""").find(answer)?.groupValues?.get(1)

internal fun askFreeboxUid(host:String,millis:Int=1500):String?=runCatching{
 val link=URL("http://$host/api_version").openConnection() as HttpURLConnection
 link.connectTimeout=millis
 link.readTimeout=millis
 link.instanceFollowRedirects=false
 try{freeboxUid(link.inputStream.bufferedReader().use{it.readText().take(4000)})}finally{link.disconnect()}
}.getOrNull()
