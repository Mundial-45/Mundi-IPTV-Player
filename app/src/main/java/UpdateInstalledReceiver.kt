package com.mundi.iptvplayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class UpdateInstalledReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action!=Intent.ACTION_MY_PACKAGE_REPLACED)return
  // Android starts the updated Application before delivering this broadcast.
  // Keep the process alive for its cleanup, without racing a second file scan.
  val cleanup=(context.applicationContext as MundiApplication).updateCleanup
  val pending=goAsync()
  cleanup.whenComplete{_,_->pending.finish()}
 }
}
