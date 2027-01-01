package com.mundi.iptvplayer

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

/*
 * A prayer time notice taken from the Athan app: no sound, no calendar, one Close button.
 * The notice is a screen of its own, so whatever was playing stops and comes back after it.
 */
internal val athanTitle get()=tr("Aviso de athan|Prayer time notice|Avis de l’adhan|تنبيه الأذان")
internal fun athanName(key:String)=when(key){
 "fajr"->tr("Fajr|Fajr|Fajr|الفجر")
 "dhuhr"->tr("Dhuhr|Dhuhr|Dhuhr|الظهر")
 "asr"->tr("Asr|Asr|Asr|العصر")
 "maghrib"->tr("Maghrib|Maghrib|Maghrib|المغرب")
 else->tr("Isha|Isha|Isha|العشاء")
}

internal class AthanPlace(val name:String,val lat:Double,val lng:Double,val zone:String,val country:String)

internal object Athan{
 /** True while the notice is on screen: playback must stop even with background audio enabled. */
 @Volatile var showing=false
 /** Set when nobody closed the notice: Saudi Quran is opened instead of the previous channel. */
 @Volatile var openQuran=false
 const val UNANSWERED_MS=60_000L
 private const val TABLES="https://raw.githubusercontent.com/Mundial-45/athan/main/habous/"
 // How long after the hour the notice still appears if the app is opened late.
 private const val LATE_MS=3*60_000L
 private val handler=Handler(Looper.getMainLooper())
 private var front:Activity?=null
 private var sheet:List<String>?=null
 private var fetching=false
 const val COUNTDOWN_MS=5*60_000L
 private var countdown:TextView?=null

 fun settings(context:Context)=context.applicationContext.getSharedPreferences("athan",Context.MODE_PRIVATE)

 fun place(context:Context):AthanPlace?{
  val p=settings(context)
  val zone=p.getString("zone",null)?:return null
  return AthanPlace(p.getString("name","").orEmpty(),p.getString("lat","0")!!.toDouble(),p.getString("lng","0")!!.toDouble(),zone,p.getString("country","").orEmpty())
 }

 fun methodKey(context:Context)=settings(context).getString("method",null)?:athanMethodFor(place(context)?.country.orEmpty())

 private fun offset(zone:String,noon:Long):Double{
  // Morocco went back to GMT on 20/09/2026 and some devices still add an hour.
  if((zone=="Africa/Casablanca" || zone=="Africa/El_Aaiun") && noon>=1789869600000L)return 0.0
  return TimeZone.getTimeZone(zone).getOffset(noon)/3600000.0
 }

 private fun official(context:Context,place:AthanPlace,year:Int,month:Int,day:Int):Triple<List<Int>,Pair<Double,Double>,Boolean>?{
  val dir=File(context.filesDir,"habous")
  return runCatching{
   val cities=JSONArray(File(dir,"villes.json").readText())
   var best:JSONArray?=null;var distance=1e9
   for(i in 0 until cities.length()){
    val v=cities.getJSONArray(i)
    val d=111*hypot(place.lat-v.getDouble(3),(place.lng-v.getDouble(4))*cos(place.lat*PI/180))
    if(d<distance){distance=d;best=v}
   }
   val city=best?:return null
   if(distance>150)return null
   val month2=JSONObject(File(dir,"%d-%02d.json".format(java.util.Locale.ROOT,year,month)).readText())
   val row=month2.getJSONObject("h").getJSONArray(city.getString(0)).getJSONArray(day-1)
   Triple(List(6){row.getInt(it)},city.getDouble(3) to city.getDouble(4),distance<=8)
  }.getOrNull()
 }

 /** Downloads the official Moroccan tables this month and the next, at most once a day. */
 private fun refreshTables(context:Context,place:AthanPlace){
  if(fetching || methodKey(context)!="morocco" || !place.zone.startsWith("Africa/"))return
  val prefs=settings(context)
  val today=(System.currentTimeMillis()/86400000L).toInt()
  if(prefs.getInt("tables",0)==today)return
  fetching=true
  val dir=File(context.filesDir,"habous")
  Thread({
   try{
    dir.mkdirs()
    val now=Calendar.getInstance()
    val months=(0..1).map{
     val c=now.clone() as Calendar
     c.set(Calendar.DAY_OF_MONTH,1);c.add(Calendar.MONTH,it)
     "%d-%02d.json".format(java.util.Locale.ROOT,c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1)
    }
    for((i,name) in (listOf("villes.json")+months).withIndex()){
     runCatching{
      File(dir,name).writeText(get(TABLES+name))
     }.onFailure{if(i<2)throw it}
    }
    prefs.edit().putInt("tables",today).apply()
   }catch(_:Exception){
   }finally{fetching=false}
  },"habous").start()
 }

 fun get(address:String):String{
  val c=URL(address).openConnection() as HttpURLConnection
  c.connectTimeout=10000;c.readTimeout=10000
  try{
   if(c.responseCode!=200)throw java.io.IOException("HTTP")
   return c.inputStream.bufferedReader().use{it.readText()}
  }finally{c.disconnect()}
 }

 /** Epoch time of each prayer of one day in the chosen city, with the person's minute corrections. */
 fun day(context:Context,place:AthanPlace,year:Int,month:Int,day:Int):Map<String,Long>{
  val utc=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{clear();set(year,month-1,day)}.timeInMillis
  val tz=offset(place.zone,utc+12*3600000L)
  val method=athanMethod(methodKey(context))
  var hours=computePrayers(place.lat,place.lng,tz,year,month,day,method)
  if(method.key=="morocco")official(context,place,year,month,day)?.let{(minutes,city,near)->
   val reference=if(near)null else computePrayers(city.first,city.second,tz,year,month,day,method)
   hours=habousPrayers(hours,reference,minutes,tz)
  }
  if(isMurillo(place.lat,place.lng)){
   val table=sheet?:context.assets.open("mosque_murillo.txt").bufferedReader().use{it.readLines()}.also{sheet=it}
   hours=mosquePrayers(table,month,day,tz)
  }
  val prefs=settings(context)
  return athanPrayers.mapNotNull{k->
   val h=hours[k]?.takeIf{!it.isNaN()}?:return@mapNotNull null
   k to utc+((h*60).roundToLong()+prefs.getInt("adj.$k",0)-(tz*60).roundToLong())*60000L
  }.toMap()
 }

 private fun local(place:AthanPlace,now:Long,shift:Int):Calendar =
  Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{
   timeInMillis=now+(offset(place.zone,now)*3600000).toLong()
   add(Calendar.DAY_OF_MONTH,shift)
  }

 fun today(context:Context,place:AthanPlace,now:Long=System.currentTimeMillis()):Map<String,Long>{
  val c=local(place,now,0)
  return day(context,place,c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH))
 }

 fun clock(place:AthanPlace,stamp:Long):String{
  val c=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{timeInMillis=stamp+(offset(place.zone,stamp)*3600000).toLong()}
  return "%02d:%02d".format(java.util.Locale.ROOT,c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE))
 }

 private val tick=object:Runnable{
  override fun run(){
   val activity=front?:return
   runCatching{check(activity)}
   val counting=runCatching{paintCountdown(activity)}.getOrDefault(false)
   handler.postDelayed(this,if(counting)1000 else 5000)
  }
 }

 private fun hideCountdown(){
  countdown?.let{(it.parent as? android.view.ViewGroup)?.removeView(it)}
  countdown=null
 }

 /** The next prayer and its time, while it is five minutes away or less. */
 private fun next(context:Context,now:Long):Pair<String,Long>?{
  if(!settings(context).getBoolean("on",false))return null
  val place=place(context)?:return null
  return (-1..1).flatMap{shift->
   val c=local(place,now,shift)
   day(context,place,c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH)).toList()
  }.filter{it.second>now && it.second-now<=COUNTDOWN_MS}.minByOrNull{it.second}
 }

 /** Top left corner of whatever is on screen, an internal reader included. */
 private fun paintCountdown(activity:Activity):Boolean{
  val now=System.currentTimeMillis()
  val coming=if(showing)null else next(activity,now)
  if(coming==null){hideCountdown();return false}
  val main=activity as? Main
  val window=main?.alternative?.takeIf{it.isShowing}?.window?:activity.window
  val root=window.findViewById<android.view.ViewGroup>(android.R.id.content)?:return false
  fun dp(v:Int)=(v*activity.resources.displayMetrics.density).toInt()
  if(countdown?.parent!==root){
   hideCountdown()
   countdown=TextView(activity).apply{
    setTextColor(Color.WHITE);textSize=16f
    typeface=android.graphics.Typeface.DEFAULT_BOLD
    setPadding(dp(10),dp(5),dp(10),dp(5))
    background=android.graphics.drawable.GradientDrawable().apply{setColor(0xcc2a1a4d.toInt());cornerRadius=dp(8).toFloat()}
    isFocusable=false
   }
   root.addView(countdown,android.widget.FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.LEFT))
  }
  val left=((coming.second-now+999)/1000).toInt()
  countdown?.apply{
   text="🕌 "+athanName(coming.first)+"  "+"%d:%02d".format(java.util.Locale.ROOT,left/60,left%60)
   // Below the video clock when that sits in the same corner.
   val clock=main?.clockView?.takeIf{it.isShown && main.opt("corner")==1}
   val params=layoutParams as android.widget.FrameLayout.LayoutParams
   val top=dp(12)+(clock?.let{it.height+dp(12)}?:0)
   if(params.topMargin!=top || params.leftMargin!=dp(12)){params.setMargins(dp(12),top,0,0);layoutParams=params}
   bringToFront()
  }
  return true
 }

 private fun check(activity:Activity){
  if(showing)return
  val prefs=settings(activity)
  if(!prefs.getBoolean("on",false))return
  val place=place(activity)?:return
  refreshTables(activity,place)
  val now=System.currentTimeMillis()
  // Isha can fall after midnight, so the previous day is looked at too.
  for(shift in -1..0){
   val c=local(place,now,shift)
   for((key,stamp) in day(activity,place,c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH))){
    if(now-stamp !in 0..LATE_MS || prefs.getLong("shown.$key",0L)==stamp)continue
    prefs.edit().putLong("shown.$key",stamp).apply()
    show(activity,key,stamp)
    return
   }
  }
 }

 fun show(activity:Activity,key:String,stamp:Long){
  showing=true
  runCatching{
   activity.startActivity(Intent(activity,AthanActivity::class.java).putExtra("prayer",key).putExtra("time",stamp)
    .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION))
  }.onFailure{showing=false}
 }

 fun watch(app:Application){
  app.registerActivityLifecycleCallbacks(object:Application.ActivityLifecycleCallbacks{
   override fun onActivityResumed(activity:Activity){
    if(activity is AthanActivity)return
    front=activity
    if(openQuran && activity is Main){openQuran=false;activity.playSaudiQuran()}
    handler.removeCallbacks(tick)
    handler.postDelayed(tick,1500)
   }
   override fun onActivityPaused(activity:Activity){
    if(front===activity){front=null;handler.removeCallbacks(tick);hideCountdown()}
   }
   override fun onActivityCreated(activity:Activity,state:Bundle?){}
   override fun onActivityStarted(activity:Activity){}
   override fun onActivityStopped(activity:Activity){}
   override fun onActivitySaveInstanceState(activity:Activity,state:Bundle){}
   override fun onActivityDestroyed(activity:Activity){}
  })
 }
}

class AthanActivity:Activity(){
 private val handler=Handler(Looper.getMainLooper())
 private val unanswered=Runnable{Athan.openQuran=true;finish()}
 override fun onResume(){
  super.onResume()
  handler.postDelayed(unanswered,Athan.UNANSWERED_MS)
 }
 override fun onPause(){
  handler.removeCallbacks(unanswered)
  super.onPause()
 }
 override fun attachBaseContext(base:Context)=super.attachBaseContext(AppLocale.wrap(base))
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  AppLocale.bind(this)
  Athan.showing=true
  window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  val place=Athan.place(this)
  fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
  fun text(value:String,size:Float,color:Int)=TextView(this).apply{
   text=value;textSize=size;setTextColor(color);gravity=Gravity.CENTER;setPadding(dp(16),dp(6),dp(16),dp(6))
  }
  val box=LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
   setBackgroundColor(0xff1a1033.toInt())
  }
  box.addView(text("🕌",48f,Color.WHITE))
  box.addView(text(athanName(intent.getStringExtra("prayer").orEmpty()),40f,Color.WHITE))
  if(place!=null)box.addView(text(Athan.clock(place,intent.getLongExtra("time",0L))+"  ·  "+place.name,18f,0xffc9b8ff.toInt()))
  val close=Button(this).apply{
   text=tr("Cerrar|Close|Fermer|إغلاق");textSize=18f
   setOnClickListener{finish()}
  }
  box.addView(close,LinearLayout.LayoutParams(dp(220),-2).apply{topMargin=dp(28)})
  setContentView(box)
  close.requestFocus()
 }
 override fun onDestroy(){
  if(isFinishing)Athan.showing=false
  super.onDestroy()
 }
}

private fun Main.athanCities(query:String,back:()->Unit){
 scope.launch{
  val found=withContext(Dispatchers.IO){
   runCatching{
    val json=JSONObject(Athan.get("https://geocoding-api.open-meteo.com/v1/search?count=8&format=json&language=es&name="+URLEncoder.encode(query,"UTF-8")))
    val list=json.optJSONArray("results")?:JSONArray()
    List(list.length()){list.getJSONObject(it)}
   }.getOrNull()
  }
  if(found.isNullOrEmpty()){message(tr("No se encontró la ciudad|City not found|Ville introuvable|لم يتم العثور على المدينة"));back();return@launch}
  val names=found.map{listOf(it.getString("name"),it.optString("admin1"),it.optString("country")).filter(String::isNotBlank).joinToString(", ")}
  menu(athanTitle,names,0,back){i->
   val c=found[i]
   Athan.settings(this@athanCities).edit().putString("name",c.getString("name"))
    .putString("lat",c.getDouble("latitude").toString()).putString("lng",c.getDouble("longitude").toString())
    .putString("zone",c.getString("timezone")).putString("country",c.optString("country_code"))
    .remove("method").remove("tables").putBoolean("on",true).apply()
   back()
  }
 }
}

internal fun Main.athanSettings(back:()->Unit){
 val prefs=Athan.settings(this)
 val place=Athan.place(this)
 fun again()=athanSettings(back)
 val cityLabel=tr("Ciudad|City|Ville|المدينة")
 val on=prefs.getBoolean("on",false) && place!=null
 val times=place?.let{p->Athan.today(this,p).entries.joinToString("   "){athanName(it.key)+" "+Athan.clock(p,it.value)}}
 val rows=mutableListOf((if(on)"✓" else "○")+"   "+athanTitle, cityLabel+"\n"+(place?.name?:"—"))
 if(place!=null){
  rows+=tr("Método|Method|Méthode|الطريقة")+"\n"+if(isMurillo(place.lat,place.lng))
   tr("Horario de la mezquita|Mosque timetable|Horaires de la mosquée|توقيت المسجد") else athanMethod(Athan.methodKey(this)).label
  rows+=tr("Ajuste en minutos|Minute correction|Correction en minutes|تعديل بالدقائق")
  rows+=tr("Horas de hoy|Today’s times|Horaires du jour|أوقات اليوم")+"\n"+times
  rows+=tr("Probar el aviso|Test the notice|Tester l’avis|تجربة التنبيه")
 }
 menu(athanTitle,rows,0,back){i->
  when(i){
   0->if(place==null)form(cityLabel,listOf(cityLabel)){athanCities(it[0],::again)}
    else{prefs.edit().putBoolean("on",!on).apply();again()}
   1->form(cityLabel,listOf(cityLabel)){athanCities(it[0],::again)}
   2->if(isMurillo(place!!.lat,place.lng))again() else{
    val current=athanMethods.indexOfFirst{it.key==Athan.methodKey(this)}
    menu(rows[2].substringBefore('\n'),athanMethods.map{it.label},current,::again){
     prefs.edit().putString("method",athanMethods[it].key).remove("tables").apply()
     again()
    }
   }
   3->menu(rows[3],athanPrayers.map{athanName(it)+"   "+"%+d min".format(prefs.getInt("adj.$it",0))},0,::again){n->
    val key=athanPrayers[n]
    val steps=(-15..15).toList()
    menu(athanName(key),steps.map{"%+d min".format(it)},steps.indexOf(prefs.getInt("adj.$key",0)).coerceAtLeast(0),::again){
     prefs.edit().putInt("adj.$key",steps[it]).apply()
     again()
    }
   }
   5->Athan.show(this,"dhuhr",System.currentTimeMillis())
   else->again()
  }
 }
}

internal fun isSaudiQuran(title:String):Boolean{
 val t=title.lowercase()
 return (listOf("saudi","ksa","السعودية").any{it in t}) && listOf("quran","coran","القرآن","القران").any{it in t}
}

/** Tries the Saudi Quran channels one after another until one plays, starting with the last that did. */
internal fun Main.playSaudiQuran(){
 quranJob?.cancel()
 quranJob=scope.launch{
  val found=withContext(Dispatchers.IO){
   db.rows("SELECT m.id,m.title FROM media m JOIN sources s ON s.id=m.src WHERE m.movie=0 AND m.hidden=0 AND s.enabled=1 ${limitSql()} ORDER BY m.src,m.ordinal")
    .filter{isSaudiQuran(it[1])}.map{it[0]}
  }
  val prefs=Athan.settings(this@playSaudiQuran)
  val last=prefs.getString("quran",null)
  val ids=found.sortedByDescending{it==last}.take(12)
  if(ids.isEmpty()){
   message(tr("No hay canal Saudi Quran en la lista|No Saudi Quran channel in the list|Aucune chaîne Saudi Quran dans la liste|لا توجد قناة القرآن السعودية في القائمة"))
   return@launch
  }
  for(id in ids){
   play(id)
   var opened=false
   for(second in 1..15){
    delay(1000)
    if(current==id)opened=true
    // Another channel was chosen meanwhile.
    else if(opened)return@launch
    val dialog=alternative as? ReaderDialog
    val playing=if(dialog!=null)dialog.playing() else player?.isPlaying==true
    if(opened && playing && second>=3){
     prefs.edit().putString("quran",id).apply()
     return@launch
    }
   }
  }
 }
}
