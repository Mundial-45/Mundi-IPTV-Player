package com.mundi.iptvplayer

import kotlin.math.*

data class Tone(val bands: List<Int>, val ratio: Double=1.0, val balance:Int=0)
val presets = listOf(
 Tone(List(10){0}),
 Tone(listOf(-3,-3,-3,-2,0,2,4,3,1,0),2.5),
 Tone(listOf(-6,-6,-5,-4,0,3,6,5,2,0),4.0),
 Tone(listOf(2,2,0,-1,0,1,2,1,1,2),1.6),
 Tone(listOf(-2,-2,-1,0,0,1,3,3,1,0),2.0),
 Tone(listOf(2,2,1,0,-1,0,0,1,2,2)),
 Tone(listOf(-6,-5,-4,-2,0,2,3,2,0,-2),7.0)
)

// Peaking biquad, transposed direct form II. One state per channel.
private class Peak(rate:Int,hz:Double,db:Int) {
 private val w=2*PI*hz/rate
 private val a=10.0.pow(db/40.0)
 private val alpha=sin(w)/2.8
 private val scale=1/(1+alpha/a)
 private val b0=(1+alpha*a)*scale
 private val b1=-2*cos(w)*scale
 private val b2=(1-alpha*a)*scale
 private val a2=(1-alpha/a)*scale
 private var z1=0.0
 private var z2=0.0
 fun step(x:Double):Double {
  val y=b0*x+z1
  z1=b1*(x-y)+z2
  z2=b2*x-a2*y
  return y
 }
}
class Voice(rate:Int, val tone:Tone) {
 private val safeRate=if(rate>0) rate else 44100
 private val filters=Array(2){
  tone.bands.mapIndexedNotNull { i,g ->
   val hz=31.25*(1 shl i)
   if(g==0 || hz>=safeRate*.48) null else Peak(safeRate,hz,g)
  }.toTypedArray()
 }
 private var envelope=0.0
 private val release=exp(-1.0/(safeRate*.2))
 private var gain=1.0
 private val left=min(1.0,1-tone.balance/100.0)
 private val right=min(1.0,1+tone.balance/100.0)
 var l:Short=0
 var r:Short=0
 private fun filter(c:Int,x:Double):Double {
  var y=x
  for(f in filters[c]) y=f.step(y)
  return y
 }
 fun frame(x:Double,y:Double) {
  val u=filter(0,x)*left
  val v=filter(1,y)*right
  envelope=max(envelope*release,max(abs(u),abs(v)))
  if(tone.ratio>1) {
   val target=if(envelope<4000) 2.0 else 2*(4000+(envelope-4000)/tone.ratio)/envelope
   gain+=(target-gain)*(if(target<gain) .02 else .0003)
  }
  val safe=min(gain,32767.0/max(1.0,max(abs(u),abs(v))))
  l=(u*safe).toInt().toShort()
  r=(v*safe).toInt().toShort()
 }
}
