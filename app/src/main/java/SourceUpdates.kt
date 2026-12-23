package com.mundi.iptvplayer

import kotlinx.coroutines.*

internal enum class Feed(val key:String){
 CHANNELS("syncChannels"),LIBRARY("syncLibrary"),GUIDE("syncGuide")
}

internal val updateHours=listOf(0,1,3,6,12,18,24,48,72,168)
internal fun intervalHours(index:Int,general:Int)=updateHours.getOrNull(index-1)?:general
internal fun feedFor(address:String)=if("/player_api.php?username=" in address && address.endsWith("&catalog=vod"))Feed.LIBRARY else Feed.CHANNELS
internal fun waitForFeed(hours:Int,last:Long,now:Long):Long?{
 if(hours<=0)return null
 if(last<=0 || last>now)return 0
 return (hours*3600000L-(now-last)).coerceAtLeast(0)
}

internal fun Main.schedule(){
 updating?.cancel()
 val general=prefs.getInt("hours",0)
 val periods=Feed.entries.associateWith{intervalHours(opt(it.key),general)}
 updating=scope.launch{
  while(isActive){
   val now=System.currentTimeMillis()
   val waits=periods.mapNotNull{(feed,hours)->
    val last=prefs.getLong("last."+feed.key,prefs.getLong("sync",0L))
    waitForFeed(hours,last,now)?.let{feed to it}
   }
   if(waits.isEmpty())return@launch
   val due=waits.filter{it.second==0L}.map{it.first}
   if(due.isEmpty()){
    delay(waits.minOf{it.second})
    continue
   }
   val errors=withContext(Dispatchers.IO){
    var failures=0
    fun attempt(block:()->Unit){
     ensureActive()
     try{block()}catch(e:CancellationException){throw e}catch(_:Exception){failures++}
    }
    attempt{
     for(row in db.rows("SELECT id,label,addr,agent,ref,direct FROM sources WHERE enabled=1")){
      val id=row[0]
      if(row[5]=="0" && due.any{it!=Feed.GUIDE})attempt{
       val url=db.open(row[2])
       if(feedFor(url) in due)db.load(row[1],url,db.open(row[3]),db.open(row[4]),id)
      }
      if(Feed.GUIDE in due)attempt{if(db.hasGuide(id))db.reloadGuides(id)}
     }
    }
    failures
   }
   val stamp=System.currentTimeMillis()
   prefs.edit().apply{due.forEach{putLong("last."+it.key,stamp)}}.apply()
   if(errors>0)message(w[22]+" × "+errors)
   refresh()
  }
 }
}
