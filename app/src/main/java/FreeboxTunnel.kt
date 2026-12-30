package com.mundi.iptvplayer

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
import java.io.BufferedReader
import java.io.StringReader

/** A WireGuard tunnel that carries only this app's traffic to the Freebox server. */
internal object FreeboxTunnel:Tunnel{
 private var backend:GoBackend?=null
 override fun getName()="mifreebox"
 override fun onStateChange(newState:Tunnel.State)=Unit

 /** Keeps keys and endpoint from the file. Drops its DNS and routes everything but [server]. */
 fun limited(text:String,server:String,app:String):Config{
  val source=Config.parse(BufferedReader(StringReader(text.trim().trimStart('\uFEFF'))))
  val face=Interface.Builder()
   .setKeyPair(source.getInterface().keyPair)
   .addAddresses(source.getInterface().addresses)
   .includeApplication(app)
  source.getInterface().mtu.ifPresent{face.setMtu(it)}
  val original=source.peers.firstOrNull() ?: throw IllegalArgumentException("peer")
  val peer=Peer.Builder()
   .setPublicKey(original.publicKey)
   .addAllowedIp(InetNetwork.parse("$server/32"))
   .setPersistentKeepalive(25)
  original.preSharedKey.ifPresent{peer.setPreSharedKey(it)}
  original.endpoint.ifPresent{peer.setEndpoint(it)}
  return Config.Builder().setInterface(face.build()).addPeer(peer.build()).build()
 }

 @Synchronized fun up(context:Context,config:Config){
  val engine=backend ?: GoBackend(context.applicationContext).also{backend=it}
  engine.setState(this,Tunnel.State.UP,config)
 }

 /** Bytes through the tunnel. Zero received means the Freebox never answered the VPN. */
 @Synchronized fun traffic():String=runCatching{
  val numbers=backend!!.getStatistics(this)
  "VPN ↓ ${numbers.totalRx()} B · ↑ ${numbers.totalTx()} B"
 }.getOrDefault("VPN ?")

 @Synchronized fun down(){
  runCatching{backend?.setState(this,Tunnel.State.DOWN,null)}
 }
}
