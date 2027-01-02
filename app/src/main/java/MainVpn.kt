@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

// Nothing plays without the VPN when one is chosen.
/** Stops whatever plays and runs [retry] once the VPN carries Mundi and the screen is visible. */
internal fun Main.holdForVpn(retry:()->Unit){
 vpnHeld?.cancel()
 playbackJob?.cancel()
 val reader=alternative
 alternative=null
 reader?.dismiss()
 release()
 message(tr("Sin VPN: esperando conexión|No VPN: waiting for it|Pas de VPN : en attente|لا يوجد VPN: في الانتظار"))
 VpnGate.ensure(this)
 vpnHeld=scope.launch{
  while(!VpnGate.ready(this@holdForVpn) || wasStopped){delay(500);if(!wasStopped)VpnGate.ensure(this@holdForVpn)}
  vpnHeld=null
  retry()
 }
}
internal fun Main.checkVpn(){
 // The crash notice is left for its own window; only start errors are shown here.
 if(runCatching{Ikev2Vpn.notice.isNotBlank() && Ikev2Vpn.notice!=Ikev2Vpn.recoverText()}.getOrDefault(false))message("VPN: "+Ikev2Vpn.takeNotice())
 if(isDestroyed || !VpnGate.required(this) || VpnGate.overVpn(this))return
 if(current.isBlank() || (player==null && alternative==null))return
 val id=current
 val archive=if(inArchive)archiveUrl else null
 val mark=archiveMark
 val position=if(inArchive)player?.currentPosition else null
 holdForVpn{if(archive!=null)play(id,archive,resumeAt=position,mark=mark) else play(id)}
}
internal fun Main.watchVpn(){
 val callback=object:android.net.ConnectivityManager.NetworkCallback(){
  override fun onAvailable(network:android.net.Network){runOnUiThread{checkVpn()}}
  override fun onLost(network:android.net.Network){runOnUiThread{checkVpn()}}
 }
 vpnWatch=callback
 runCatching{getSystemService(android.net.ConnectivityManager::class.java).registerDefaultNetworkCallback(callback)}
}
