package com.mundi.iptvplayer

import kotlin.math.*

/*
 * Prayer times ported from the Athan app (Mundial-45/athan: prayer-times.js and app.js).
 * The results must stay equal to that app; AthanTimesTest compares them.
 */
internal class AthanMethod(val key:String,val label:String,val fajr:Double,val isha:Double,val ishaMinutes:Int=0)

internal val athanMethods=listOf(
 AthanMethod("france","Muslims of France 12°/12°",12.0,12.0),
 AthanMethod("mwl","Liga Islámica Mundial",18.0,17.0),
 AthanMethod("ministry","Argelia / Turquía 18°/17°",18.0,17.0),
 AthanMethod("isna","ISNA 15°/15°",15.0,15.0),
 AthanMethod("ummqura","Umm al-Qura",18.5,0.0,90),
 AthanMethod("egypt","Egipto",19.5,17.5),
 AthanMethod("karachi","Karachi 18°/18°",18.0,18.0),
 AthanMethod("kuwait","Kuwait",18.0,17.5),
 AthanMethod("tehran","Teherán",17.7,14.0),
 AthanMethod("russia","Rusia",16.0,15.0),
 AthanMethod("france15","Francia 15°/15°",15.0,15.0),
 AthanMethod("paris","Grande Mosquée de Paris 18°/17°",18.0,17.0),
 AthanMethod("fajr14","14°/14°",14.0,14.0),
 AthanMethod("morocco","Marruecos (Habous)",19.0,17.0),
 AthanMethod("tunisia","Túnez 18°/18°",18.0,18.0),
 AthanMethod("diyanet","Diyanet",18.0,17.0),
 AthanMethod("dubai","Dubái 18,2°",18.2,18.2),
 AthanMethod("qatar","Qatar",18.0,0.0,90),
 AthanMethod("gulf","Golfo",19.5,0.0,90),
 AthanMethod("ummqura2","Umm al-Qura Ramadán",18.5,0.0,120),
 AthanMethod("jakim","JAKIM 20°/18°",20.0,18.0),
 AthanMethod("singapore","MUIS 20°/18°",20.0,18.0),
 AthanMethod("indonesia","Kemenag 20°/18°",20.0,18.0),
 AthanMethod("jafari","Jafari 16°/14°",16.0,14.0),
 AthanMethod("a12_90","12° + 90 min",12.0,0.0,90))

private val countryMethods=mapOf("FR" to "france","BE" to "france","MA" to "morocco","DZ" to "ministry","TN" to "tunisia","TR" to "diyanet",
 "SA" to "ummqura","YE" to "ummqura","AE" to "dubai","QA" to "qatar","BH" to "gulf","OM" to "gulf","KW" to "kuwait",
 "EG" to "egypt","SD" to "egypt","SY" to "egypt","IQ" to "egypt","JO" to "egypt","LB" to "egypt","PS" to "egypt","LY" to "egypt",
 "PK" to "karachi","IN" to "karachi","BD" to "karachi","AF" to "karachi","MY" to "jakim","BN" to "jakim","SG" to "singapore","ID" to "indonesia",
 "IR" to "tehran","RU" to "russia","US" to "isna","CA" to "isna")
internal fun athanMethodFor(country:String)=countryMethods[country.uppercase()]?:"mwl"
internal fun athanMethod(key:String)=athanMethods.firstOrNull{it.key==key}?:athanMethods[1]

internal val athanPrayers=listOf("fajr","dhuhr","asr","maghrib","isha")
// Order used by the mosque sheet and the Habous tables.
private val sheetOrder=listOf("fajr","sunrise","dhuhr","asr","maghrib","isha")

private fun rad(d:Double)=d*PI/180
private fun deg(r:Double)=r*180/PI
private fun sind(d:Double)=sin(rad(d))
private fun cosd(d:Double)=cos(rad(d))
private fun tand(d:Double)=tan(rad(d))
private fun fix(a:Double,m:Double):Double{val v=a-m*floor(a/m);return if(v<0)v+m else v}

private fun julian(year:Int,month:Int,day:Int):Double{
 var y=year;var m=month
 if(m<=2){y-=1;m+=12}
 val a=floor(y/100.0);val b=2-a+floor(a/4)
 return floor(365.25*(y+4716))+floor(30.6001*(m+1))+day+b-1524.5
}

/** Declination in degrees and equation of time in hours. */
private fun sun(jd:Double):Pair<Double,Double>{
 val jc=(jd-2451545.0)/36525
 val gml=fix(280.46646+jc*(36000.76983+jc*0.0003032),360.0)
 val gma=357.52911+jc*(35999.05029-0.0001537*jc)
 val ecc=0.016708634-jc*(0.000042037+0.0000001267*jc)
 val ctr=sind(gma)*(1.914602-jc*(0.004817+0.000014*jc))+sind(2*gma)*(0.019993-0.000101*jc)+sind(3*gma)*0.000289
 val om=125.04-1934.136*jc
 val app=gml+ctr-0.00569-0.00478*sind(om)
 val me=23+(26+(21.448-jc*(46.815+jc*(0.00059-jc*0.001813)))/60)/60
 val oc=me+0.00256*cosd(om)
 val decl=deg(asin(sind(oc)*sind(app)))
 val vy=tand(oc/2)*tand(oc/2)
 val eqt=4*deg(vy*sind(2*gml)-2*ecc*sind(gma)+4*ecc*vy*sind(gma)*cosd(2*gml)-0.5*vy*vy*sind(4*gml)-1.25*ecc*ecc*sind(2*gma))
 return decl to eqt/60
}

/** Local decimal hours, standard Asr and angle-based high latitude rule, as the Athan app does by default. */
internal fun computePrayers(lat:Double,lng:Double,tz:Double,year:Int,month:Int,day:Int,method:AthanMethod):Map<String,Double>{
 val jd=julian(year,month,day)-lng/(15*24)
 fun pos(t:Double)=sun(jd+t/24)
 fun midDay(t:Double)=fix(12-pos(t).second,24.0)
 fun angleTime(angle:Double,t:Double,before:Boolean):Double{
  val decl=pos(t).first
  val arg=(-sind(angle)-sind(decl)*sind(lat))/(cosd(decl)*cosd(lat))
  if(arg< -1 || arg>1)return Double.NaN
  return midDay(t)+(if(before)-1 else 1)*deg(acos(arg))/15
 }
 fun asrTime(t:Double):Double{
  val decl=pos(t).first
  return angleTime(-deg(atan(1/(1+tand(abs(lat-decl))))),t,false)
 }
 val guess=mutableMapOf("fajr" to 5.0,"sunrise" to 6.0,"dhuhr" to 12.0,"asr" to 13.0,"sunset" to 18.0,"isha" to 18.0)
 var r=mutableMapOf<String,Double>()
 repeat(2){
  r=mutableMapOf("fajr" to angleTime(method.fajr,guess.getValue("fajr"),true),
   "sunrise" to angleTime(0.833,guess.getValue("sunrise"),true),
   "dhuhr" to midDay(guess.getValue("dhuhr")),
   "asr" to asrTime(guess.getValue("asr")),
   "sunset" to angleTime(0.833,guess.getValue("sunset"),false),
   "isha" to if(method.ishaMinutes>0)Double.NaN else angleTime(method.isha,guess.getValue("isha"),false))
  for((k,v) in r)if(!v.isNaN())guess[k]=v
 }
 val shift=tz-lng/15
 for(k in r.keys.toList())r[k]=r.getValue(k)+shift
 r["dhuhr"]=midDay(guess.getValue("dhuhr"))+shift
 val sunrise=r.getValue("sunrise");val sunset=r.getValue("sunset")
 if(!sunrise.isNaN() && !sunset.isNaN()){
  val night=fix(sunrise-sunset,24.0)
  val pf=method.fajr/60*night
  val fajr=r.getValue("fajr")
  if(fajr.isNaN() || fix(sunrise-fajr,24.0)>pf)r["fajr"]=sunrise-pf
  if(method.ishaMinutes==0){
   val pi=method.isha/60*night
   val isha=r.getValue("isha")
   if(isha.isNaN() || fix(isha-sunset,24.0)>pi)r["isha"]=sunset+pi
  }
 }
 if(method.ishaMinutes>0 && !sunset.isNaN())r["isha"]=sunset+(1+method.ishaMinutes)/60.0
 r["maghrib"]=sunset+1/60.0
 return r
}

internal fun isMurillo(lat:Double,lng:Double)=abs(lat-42.40278)<0.04 && abs(lng+2.32444)<0.04

/** The mosque sheet holds minutes of winter time (UTC+1) for each day of 2026. 29 February uses the 28th. */
internal fun mosquePrayers(sheet:List<String>,month:Int,day:Int,tz:Double):Map<String,Double>{
 val before=intArrayOf(0,31,59,90,120,151,181,212,243,273,304,334)
 val index=before[month-1]+(if(month==2)minOf(day,28) else day)-1
 val minutes=sheet[index].split(',').map{it.trim().toInt()}
 return sheetOrder.mapIndexed{i,k->k to (minutes[i]+(tz-1)*60)/60}.toMap()
}

/** Habous minutes are GMT; far from the official city they only correct the calculation. */
internal fun habousPrayers(own:Map<String,Double>,reference:Map<String,Double>?,official:List<Int>,tz:Double):Map<String,Double> =
 sheetOrder.mapIndexed{i,k->
  val h=official[i]/60.0+tz
  k to if(reference==null)h else own.getValue(k)+(h-reference.getValue(k))
 }.toMap()
