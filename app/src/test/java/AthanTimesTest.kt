package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

/* Expected values were produced by the Athan app's own JavaScript. */
class AthanTimesTest {
 private fun check(lat:Double,lng:Double,tz:Double,y:Int,m:Int,d:Int,method:String,vararg expected:Double){
  val r=computePrayers(lat,lng,tz,y,m,d,athanMethod(method))
  athanPrayers.forEachIndexed{i,k->assertEquals("$method $k",expected[i],r.getValue(k),0.001)}
 }
 @Test fun matchesTheAthanApp(){
  check(40.4168,-3.7038,1.0,2027,1,1,"mwl",6.999518,13.304532,15.680706,17.996164,19.520959)
  check(48.8566,2.3522,2.0,2027,6,21,"france",4.218028,13.872733,18.161585,21.980634,23.527483)
  check(34.0132,-6.8326,0.0,2027,3,15,"morocco",5.171373,12.604534,16.006711,18.596732,19.885812)
  check(21.4225,39.8262,3.0,2027,9,1,"ummqura",4.766283,12.347125,15.760291,18.638842,20.138842)
  check(59.91,10.75,2.0,2027,6,21,"mwl",2.345983,13.312795,18.006847,22.746731,24.193651)
 }
 @Test fun hijriDateIsKeptAsTextInTheClock(){
  assertEquals("1 رمضان 1448",hijriText(1,9,1448))
  assertEquals("'d''or'",clockLiteral("d'or"))
 }
 @Test fun picksOnlySaudiQuranChannels(){
  assertEquals(true,isSaudiQuran("AR| SAUDI QURAN HD"))
  assertEquals(true,isSaudiQuran("AR-  ISLAM- Saudi Ch. For Quran"))
  assertEquals(false,isSaudiQuran("┃AR┃ SAUDI SUNNAH"))
  assertEquals(false,isSaudiQuran("AR - MISR QURAN KAREEM"))
 }
 @Test fun mosqueSheetFollowsSummerTime(){
  val sheet=java.io.File("src/main/assets/mosque_murillo.txt").readLines()
  assertEquals(365,sheet.size)
  assertEquals(6.366667,mosquePrayers(sheet,3,28,2.0).getValue("fajr"),0.001)
 }
}
