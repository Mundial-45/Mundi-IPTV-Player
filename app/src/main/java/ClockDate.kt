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

/** Morocco announces its own months; elsewhere the Umm al-Qura calendar is used, as in the Athan app. */
private fun Main.hijriToday(shift:Int):String{
 val now=Calendar.getInstance().apply{add(Calendar.DAY_OF_MONTH,shift)}
 if(Athan.place(this)?.zone=="Africa/Casablanca")runCatching{
  val months=org.json.JSONArray(File(filesDir,"habous/hijri.json").readText())
  val today=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{
   clear();set(now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH))
  }.timeInMillis
  for(i in months.length()-1 downTo 0){
   val row=months.getJSONArray(i)
   val (y,m,d)=row.getString(0).split('-').map{it.toInt()}
   val start=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{clear();set(y,m-1,d)}.timeInMillis
   if(start>today)continue
   val day=((today-start)/86400000L).toInt()+1
   if(day<=row.optInt(3,30))return hijriText(day,row.getInt(1),row.getInt(2))
   break
  }
 }
 val c=android.icu.util.IslamicCalendar().apply{
  calculationType=android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
  timeInMillis=now.timeInMillis
 }
 return hijriText(c.get(android.icu.util.Calendar.DAY_OF_MONTH),c.get(android.icu.util.Calendar.MONTH)+1,c.get(android.icu.util.Calendar.YEAR))
}

/** The part added to the clock pattern; empty when both dates are off. */
internal fun Main.clockDates():String{
 val parts=mutableListOf<String>()
 if(enabled("dateGreg"))parts+=java.text.SimpleDateFormat("EEE d MMM",AppLocale.current(this)).format(java.util.Date())
 if(enabled("dateHijri"))parts+=runCatching{hijriToday(opt("hijriShift")-2)}.getOrDefault("")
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
