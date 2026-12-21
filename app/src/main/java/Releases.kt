package com.mundi.iptvplayer

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray

data class Release(val tag:String,val notes:String,val link:String)
fun releases():List<Release> {
 val connection=URL("https://api.github.com/repos/Mundial-45/Mundi-IPTV-Player/releases?per_page=5").openConnection() as HttpsURLConnection
 try {
  connection.connectTimeout=10000
  connection.readTimeout=10000
  connection.instanceFollowRedirects=false
  connection.setRequestProperty("User-Agent","Mundi-IPTV-Player")
  val data=JSONArray(connection.inputStream.bufferedReader().use{it.readText()})
  return buildList{
   for(i in 0 until data.length()){
    val row=data.getJSONObject(i)
    val tag=row.getString("tag_name")
    if(!tag.matches(Regex("""v[0-9]+\.[0-9]+\.[0-9]+""")))continue
    add(Release(tag,row.optString("body"),"https://github.com/Mundial-45/Mundi-IPTV-Player/releases/tag/$tag"))
   }
  }
 }finally{connection.disconnect()}
}
