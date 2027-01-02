package com.mundi.iptvplayer

import kotlin.math.*

// One envelope for both channels preserves the stereo image. No lookahead or added frames.
internal class VolumeLeveler(rate:Int){
 private val block=max(1,rate/50)
 private val recovery=1-exp(-1.0/(max(1,rate)*.12))
 @Volatile var reportedGain=0.0
  private set
 private var energy=0.0
 private var loudness=0.0
 private var blocks=0
 private var quiet=0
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
   val mean=energy/block
   val rms=sqrt(mean)
   val heard=rms>=165
   reportedGain=if(automatic && heard)current else 0.0
   if(heard){
    quiet=0
    blocks++
    // The loudness of the channel, over the last three seconds or so.
    loudness+=(mean-loudness)/min(blocks,150)
   }else quiet++
   val desired=when{
    !automatic -> 1.0
    // Pauses keep the gain; only a long silence returns it to unity, so noise is not raised.
    !heard -> if(quiet>50)1.0 else current
    else -> (4100.0/sqrt(loudness)).coerceIn(.20,3.98)
   }
   // Quick while a channel is new, then slow, so that the sound keeps its own dynamics.
   val speed=when{
    !automatic -> 1.0
    !heard -> .04
    blocks<=100 -> .08
    desired<current -> .02
    else -> .007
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
