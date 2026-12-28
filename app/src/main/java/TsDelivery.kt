package com.mundi.iptvplayer

import android.os.SystemClock
import androidx.media3.datasource.*

internal fun tsStarved(continuous:Boolean,lastByte:Long,now:Long,buffered:Long)=
 continuous && lastByte>0 && now-lastByte>=1000L && buffered in 0L..150L

// Called by the loader. Do not retain source URLs or HTTP headers.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class TsDelivery(private val direct:Boolean):TransferListener{
 @Volatile private var call:okhttp3.Call?=null
 fun calls(client:okhttp3.OkHttpClient)=object:okhttp3.Call.Factory{
  override fun newCall(request:okhttp3.Request)=client.newCall(request).also{call=it}
 }
 fun abort(){call?.cancel();call=null}
 fun stalledSince(start:Long)= (direct || continuous) && lastByte<=start && SystemClock.elapsedRealtime()-start>=600L
 @Volatile private var lastByte=0L
 @Volatile private var continuous=false
 override fun onTransferInitializing(source:DataSource,dataSpec:DataSpec,isNetwork:Boolean){}
 override fun onTransferStart(source:DataSource,dataSpec:DataSpec,isNetwork:Boolean){
  val type=source.responseHeaders.entries.firstOrNull{it.key.equals("Content-Type",true)}?.value?.firstOrNull().orEmpty()
  continuous=isNetwork && (dataSpec.uri.path?.endsWith(".ts",true)==true ||
   dataSpec.uri.getQueryParameter("output").equals("ts",true) || type.startsWith("video/mp2t",true))
  lastByte=0L
 }
 override fun onBytesTransferred(source:DataSource,dataSpec:DataSpec,isNetwork:Boolean,bytesTransferred:Int){
  if(continuous && bytesTransferred>0)lastByte=SystemClock.elapsedRealtime()
 }
 override fun onTransferEnd(source:DataSource,dataSpec:DataSpec,isNetwork:Boolean){continuous=false}
 fun starved(buffered:Long)=tsStarved(continuous,lastByte,SystemClock.elapsedRealtime(),buffered)
}
