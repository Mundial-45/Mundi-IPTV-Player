package com.mundi.iptvplayer

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

internal data class EpisodeName(val show:String,val season:Int,val episode:Int)
internal data class EpisodeInfo(val title:String,val summary:String,val still:String)

private val numbered=listOf(Regex("""(?i)^(.*?)[ ._\-]*\bS(\d{1,2})[ ._\-]*E(\d{1,4})"""),Regex("""(?i)^(.*?)[ ._\-]*\b(\d{1,2})x(\d{1,3})\b"""))

/** Series, season and episode from a file name such as "Name - S04E01.mp4"; [folder] names it when the file does not. */
internal fun episodeName(file:String,folder:String):EpisodeName?{
 val stem=file.substringBeforeLast('.')
 val match=numbered.firstNotNullOfOrNull{it.find(stem)} ?: return null
 fun tidy(text:String)=text.replace('.',' ').replace('_',' ').trim(' ','-')
 val show=tidy(match.groupValues[1]).ifEmpty{tidy(folder.replace(Regex("""(?i)[ ._\-]*\b(T|S|Temporada|Season|Saison)[ ._]*\d+.*$"""),""))}
 if(show.isEmpty())return null
 return EpisodeName(show,match.groupValues[2].toInt(),match.groupValues[3].toInt())
}

internal class WrongKey:Exception("TMDB key")

/**
 * Titles, summaries and pictures from TMDB, kept on the device. Only the series name and season number
 * are sent. This product uses the TMDB API but is not endorsed or certified by TMDB.
 */
internal class FreeboxInfo(private val dir:File,private val profile:String){
 private fun file(folder:String):File{
  val hash=java.security.MessageDigest.getInstance("SHA-1").digest("$profile|$folder".toByteArray())
  return File(dir,hash.joinToString(""){"%02x".format(it)}+".json")
 }

 fun load(folder:String):Map<Int,EpisodeInfo> =runCatching{
  val list=JSONObject(file(folder).readText()).getJSONArray("episodes")
  (0 until list.length()).associate{
   val item=list.getJSONObject(it)
   item.getInt("episode_number") to EpisodeInfo(item.optString("name"),item.optString("overview"),item.optString("still_path").takeIf{path->path.startsWith("/")}.orEmpty())
  }
 }.getOrDefault(emptyMap())

 fun poster(folder:String)=runCatching{JSONObject(file(folder).readText()).optString("poster_path")}.getOrDefault("").takeIf{it.startsWith("/")}

 /** Downloads the season once. Does nothing when TMDB does not know the series. */
 fun fetch(folder:String,name:EpisodeName,key:String,language:String){
  if(file(folder).exists())return
  val query="language="+URLEncoder.encode(language,"UTF-8")
  val found=JSONObject(String(api("search/tv?$query&query="+URLEncoder.encode(name.show,"UTF-8"),key))).getJSONArray("results")
  if(found.length()==0)return
  val season=api("tv/${found.getJSONObject(0).getInt("id")}/season/${name.season}?$query",key)
  dir.mkdirs()
  file(folder).writeBytes(season)
 }

 fun picture(path:String)=download(URL("https://image.tmdb.org/t/p/w300$path"),null)

 private fun api(request:String,key:String):ByteArray{
  // A long value is a "read access token", a short one the classic API key.
  val token=key.length>40
  val address="https://api.themoviedb.org/3/$request"+if(token)"" else "&api_key="+URLEncoder.encode(key,"UTF-8")
  return download(URL(address),if(token)key else null)
 }

 private fun download(url:URL,token:String?):ByteArray{
  val connection=url.openConnection() as HttpURLConnection
  connection.connectTimeout=8000
  connection.readTimeout=10000
  if(token!=null)connection.setRequestProperty("Authorization","Bearer $token")
  try{
   if(connection.responseCode==401)throw WrongKey()
   // The address may hold the key, so it is left out of the error.
   if(connection.responseCode!=200)throw java.io.IOException("TMDB ${connection.responseCode}")
   return connection.inputStream.use{it.readBytes()}
  }finally{connection.disconnect()}
 }
}
