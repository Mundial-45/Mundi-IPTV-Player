package com.mundi.iptvplayer

/** What to do about a Media3 channel that is playing. 0 wait, 1 attach the screen again, 2 open the channel again. */
internal fun pictureRepair(playing:Boolean,hasVideo:Boolean,framesAdvanced:Boolean,surfaceReady:Boolean,
 badChecks:Int,repairs:Int):Int{
 if(!playing || !hasVideo || (framesAdvanced && surfaceReady) || badChecks<2 || repairs>=2)return 0
 return if(repairs==0)1 else 2
}
