package com.mundi.iptvplayer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ExternalLaunch(
 val uri:String,
 val mime:String="video/*",
 val title:String,
 val userAgent:String,
 val referer:String
)

internal fun externalLaunch(uri:String,title:String,userAgent:String,referer:String)=
 ExternalLaunch(uri, "video/*", title, userAgent, referer)

internal fun externalHeaderPairs(userAgent:String,referer:String):Array<String> {
 val pairs=mutableListOf<String>()
 if(userAgent.isNotBlank() && userAgent.none{it.isISOControl()}){
  pairs+="User-Agent"
  pairs+=userAgent
 }
 if(referer.isNotBlank() && referer.none{it.isISOControl()}){
  pairs+="Referer"
  pairs+=referer
 }
 return pairs.toTypedArray()
}

internal fun externalMissingPlayerNotice()=tr(
 "No hay un reproductor de vídeo externo instalado|No external video player is installed|Aucun lecteur vidéo externe n’est installé|لا يوجد مشغل فيديو خارجي مثبت"
)

internal fun externalIntent(launch:ExternalLaunch):Intent {
 val headers=externalHeaderPairs(launch.userAgent,launch.referer)
 return Intent(Intent.ACTION_VIEW).apply{
  setDataAndType(Uri.parse(launch.uri),launch.mime)
  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  putExtra("title",launch.title)
  putExtra("http-user-agent",launch.userAgent)
  putExtra("User-Agent",launch.userAgent)
  if(launch.referer.isNotBlank())putExtra("Referer",launch.referer)
  if(headers.isNotEmpty()){
   putExtra("headers",headers)
   putExtra("httpHeaders",headers)
  }
 }
}

fun Main.externalPlayback(id:String){
 playbackJob?.cancel()
 switchingReader()
 release()
 playbackJob=scope.launch{
  try{
   val row=withContext(Dispatchers.IO){
    db.rows("""SELECT m.addr,s.agent,s.ref,m.title FROM media m JOIN sources s ON m.src=s.id
     WHERE m.id=? AND s.enabled=1 AND m.hidden=0 ${limitSql()}""",id).firstOrNull()?.let{r->r.take(3).map(db::open)+r.drop(3)}
   }?:run{browse();return@launch message(w[41])}
   val uri=row[0]
   require(uri.startsWith("https://") || uri.startsWith("http://") || uri.startsWith("rtsp://") || uri.startsWith("rtmp://"))
   val ua=row[1].ifBlank{prefs.getString("agent","").orEmpty().ifBlank{"Mundi/0.1"}}
   val launch=externalLaunch(uri,row[3],ua,row[2])
   val intent=externalIntent(launch)
   val resolved=packageManager.queryIntentActivities(intent,0)
   if(resolved.isEmpty()){
    browse()
    message(externalMissingPlayerNotice())
    return@launch
   }
   if(current!=id){previous=current;current=id}
   activeReader=EXTERNAL
   try{
    startActivity(intent)
    browse()
   }catch(_:ActivityNotFoundException){
    browse()
    message(externalMissingPlayerNotice())
   }
  }catch(e:Exception){
   browse()
   message(w[22]+" · "+e.javaClass.simpleName)
  }
 }
}
