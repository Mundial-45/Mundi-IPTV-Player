package com.mundi.iptvplayer

import android.content.Context

/** One gate for playback: IKEv2 when that mode is on, otherwise the OpenVPN app. */
internal object VpnGate{
 fun required(context:Context)=when(Ikev2Store.mode(context)){
  Ikev2Store.MODE_IKEV2->Ikev2Store.configured(context)
  Ikev2Store.MODE_OPENVPN->OpenVpn.enabled(context)
  else->false
 }
 fun ready(context:Context)=when(Ikev2Store.mode(context)){
  Ikev2Store.MODE_IKEV2->Ikev2Vpn.ready(context)
  Ikev2Store.MODE_OPENVPN->OpenVpn.ready(context)
  else->true
 }
 fun ensure(context:Context){
  when(Ikev2Store.mode(context)){
   Ikev2Store.MODE_IKEV2->Ikev2Vpn.ensure(context)
   Ikev2Store.MODE_OPENVPN->OpenVpn.ensure(context)
  }
 }
 fun overVpn(context:Context)=OpenVpn.overVpn(context)
}
