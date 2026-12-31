package com.mundi.iptvplayer

import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/* Dates beside the corner clock: Gregorian and/or Hijri, each switched on its own. */
private val hijriMonths=listOf("محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة")

internal fun hijriText(day:Int,month:Int,year:Int)="$day ${hijriMonths[month-1]} $year"

/** A TextClock pattern keeps words between quotes as they are. */
internal fun clockLiteral(text:String)="'"+text.replace("'","''")+"'"

private fun utcDay(y:Int,m:Int,d:Int)=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{clear();set(y,m-1,d,12,0)}.timeInMillis

private fun ummAlQura(millis:Long):Triple<Int,Int,Int>{
 val c=android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"),Locale.ROOT).apply{
  calculationType=android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
  timeInMillis=millis
 }
 return Triple(c.get(android.icu.util.Calendar.DAY_OF_MONTH),c.get(android.icu.util.Calendar.MONTH)+1,c.get(android.icu.util.Calendar.YEAR))
}

/** Morocco's announced months (habous/hijri.json of the Athan app), as that app reads them. */
private fun moroccoHijri(file:File,today:Long):Triple<Int,Int,Int>?{
 val months=org.json.JSONArray(file.readText())
 for(i in months.length()-1 downTo 0){
  val row=months.getJSONArray(i)
  val (y,m,d)=row.getString(0).split('-').map{it.toInt()}
  val start=utcDay(y,m,d)
  if(start>today)continue
  val day=((today-start)/86400000L).toInt()+1
  if(!row.isNull(3) && day<=row.getInt(3))return Triple(day,row.getInt(1),row.getInt(2))
  // Past the last announced month: Umm al-Qura, moved by as much as that month started apart.
  for(k in intArrayOf(0,1,-1,2,-2)){
   val first=ummAlQura(start+k*86400000L)
   if(first.first==1 && first.second==row.getInt(1))return ummAlQura(today+k*86400000L)
  }
  return null
 }
 return null
}

/** Saudi announced dates from AlAdhan (HJCoSA), saved by month. */
private fun saudiHijri(file:File,day:Int):Triple<Int,Int,Int>{
 val h=org.json.JSONObject(file.readText()).getJSONArray("data").getJSONObject(day-1).getJSONObject("hijri")
 return Triple(h.getString("day").toInt(),h.getJSONObject("month").getInt("number"),h.getString("year").toInt())
}

private var hijriBusy=false
private var hijriTried=0L

/** Fetches the announced dates again after a week, or after 6 hours around the change of month. */
private fun refreshHijri(dir:File,morocco:Boolean,year:Int,month:Int,hijriDay:Int){
 val now=System.currentTimeMillis()
 if(hijriBusy || now-hijriTried<600_000L)return
 val file=File(dir,if(morocco)"hijri.json" else "hijri-%d-%02d.json".format(Locale.ROOT,year,month))
 val maxAge=(if(hijriDay>=28 || hijriDay<=2)6 else 7*24)*3600_000L
 if(file.exists() && now-file.lastModified()<maxAge)return
 hijriBusy=true;hijriTried=now
 Thread({
  runCatching{
   val text=Athan.get(if(morocco)"https://raw.githubusercontent.com/Mundial-45/athan/main/habous/hijri.json"
    else "https://api.aladhan.com/v1/gToHCalendar/$month/$year?calendarMethod=HJCoSA")
   dir.mkdirs()
   file.writeText(text)
  }
  hijriBusy=false
 },"hijri").start()
}

/** The same date the Athan app shows: Morocco's own announcements, elsewhere the Saudi ones. */
private fun Main.hijriToday():String{
 val now=Calendar.getInstance()
 val year=now.get(Calendar.YEAR);val month=now.get(Calendar.MONTH)+1;val day=now.get(Calendar.DAY_OF_MONTH)
 val today=utcDay(year,month,day)
 val morocco=Athan.place(this)?.zone=="Africa/Casablanca"
 val dir=File(filesDir,"habous")
 val announced=runCatching{
  if(morocco)moroccoHijri(File(dir,"hijri.json"),today)
  else saudiHijri(File(dir,"hijri-%d-%02d.json".format(Locale.ROOT,year,month)),day)
 }.getOrNull()
 val date=announced?:ummAlQura(today)
 refreshHijri(dir,morocco,year,month,date.first)
 return hijriText(date.first,date.second,date.third)
}

/** The part added to the clock pattern; empty when both dates are off. */
internal fun Main.clockDates():String{
 val parts=mutableListOf<String>()
 if(enabled("dateGreg"))parts+=java.text.SimpleDateFormat("EEE d MMM",AppLocale.current(this)).format(java.util.Date())
 if(enabled("dateHijri"))parts+=runCatching{hijriToday()}.getOrDefault("")
 // Isolated so that Arabic words do not reorder the time beside them.
 return parts.filter{it.isNotEmpty()}.joinToString(""){"  ·  "+clockLiteral("\u2068"+it+"\u2069")}
}

/** TextClock repaints every minute; rebuild the pattern when the day changes. */
internal fun Main.watchClockDate(){
 var day=-1
 clockView.addTextChangedListener(object:android.text.TextWatcher{
  override fun afterTextChanged(s:android.text.Editable?){
   val today=Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
   if(today==day)return
   val first=day<0
   day=today
   if(!first)clockView.post{overlay()}
  }
  override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
  override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
 })
}
