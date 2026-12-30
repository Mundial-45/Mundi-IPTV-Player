package com.mundi.iptvplayer

import kotlin.math.*

// One envelope for both channels preserves the stereo image. No lookahead or added frames.
internal class VolumeLeveler(rate:Int){
 private val block=max(1,rate/50)
 private val recovery=1-exp(-1.0/(max(1,rate)*.12))
 @Volatile var reportedGain=0.0
  private set
 private var energy=0.0
 private var count=0
 private var current=1.0
 private var step=0.0
 private var limit=1.0
 private var previousDb=0
 private var trim=1.0
 fun scale(l:Double,r:Double,automatic:Boolean,db:Int):Double{
  if(previousDb!=db){
   previousDb=db
   trim=10.0.pow(db.coerceIn(-12,12)/20.0)
  }
  energy+=(l*l+r*r)*.5
  current+=step
  if(++count==block){
   val rms=sqrt(energy/block)
   reportedGain=if(automatic && rms>=165)current else 0.0
   // Below -46 dBFS, decay toward unity rather than raising background noise.
   val desired=if(!automatic || rms<165)1.0 else (4100.0/rms).coerceIn(.20,3.98)
   val speed=when{
    !automatic -> 1.0
    rms<165 -> .1
    desired<current -> .32
    else -> .035
   }
   step=(desired-current)*speed/block
   energy=0.0
   count=0
  }
  val gain=current*trim
  val peak=max(abs(l),abs(r))*gain
  limit=min(limit+(1-limit)*recovery,31000.0/max(peak,1.0))
  return gain*limit
 }
}
