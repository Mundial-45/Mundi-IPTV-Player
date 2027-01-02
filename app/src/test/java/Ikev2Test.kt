package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class Ikev2Test {
 private val madrid="""
client
remote mad-a02.vpn.wlvpn.com 1194
remote mad-a01.vpn.wlvpn.com 1194
remote mad-a05.vpn.wlvpn.com 1194
remote 203.0.113.9 1194
"""

 @Test fun ovpnProfilesYieldHostnamesOnly(){
  val hosts=parseOvpnHosts(madrid)
  assertEquals(listOf("mad-a02.vpn.wlvpn.com","mad-a01.vpn.wlvpn.com","mad-a05.vpn.wlvpn.com"),hosts)
  assertFalse(hosts.any{it[0].isDigit()})
 }

 @Test fun profileNamesKeepCountryAndCity(){
  assertEquals("ES" to "Madrid",parseProfileName("udp/NCVPN-ES-Madrid-UDP.ovpn"))
  assertEquals("FR" to "Paris",parseProfileName("NCVPN-FR-Paris-TCP.ovpn"))
  assertNull(parseProfileName("readme.txt"))
 }

 @Test fun catalogJsonListsMadridAndParis(){
  val json="""{"locations":[{"cc":"ES","city":"Madrid","hosts":["mad-a05.vpn.wlvpn.com","mad-a01.vpn.wlvpn.com"]},{"cc":"FR","city":"Paris","hosts":["par-b10.vpn.wlvpn.com"]}]}"""
  val locations=parseCatalogJson(json)
  assertEquals(listOf("ES","FR"),catalogCountries(locations))
  assertEquals("Madrid",catalogCities(locations,"ES").single().city)
  assertTrue(locations.single{it.city=="Paris"}.hosts.contains("par-b10.vpn.wlvpn.com"))
  assertTrue(validVpnHost("mad-a05.vpn.wlvpn.com"))
  assertFalse(validVpnHost("not a host"))
 }

 @Test fun bundledCatalogContainsKnownHosts(){
  val file=listOf(File("src/main/assets/fastvpn-hosts.json"),File("app/src/main/assets/fastvpn-hosts.json")).first{it.isFile}
  val locations=parseCatalogJson(file.readText())
  assertTrue(locations.size>=100)
  val madrid=locations.single{it.cc=="ES" && it.city=="Madrid"}
  val paris=locations.single{it.cc=="FR" && it.city=="Paris"}
  assertTrue(madrid.hosts.contains("mad-a05.vpn.wlvpn.com"))
  assertTrue(paris.hosts.contains("par-b10.vpn.wlvpn.com"))
  assertTrue(madrid.hosts.all{it.endsWith(".vpn.wlvpn.com")})
 }

 @Test fun stickyRetryKeepsHostAndPinnedIp(){
  var state=startFailover(listOf("mad-a05.vpn.wlvpn.com","par-b10.vpn.wlvpn.com"),0,true,null)
  state=pinAddress(state,"198.51.100.10")
  assertEquals("198.51.100.10",dialTarget(state))
  state=pinAddress(state,"198.51.100.99")
  assertEquals("198.51.100.10",state.pinnedIp)
  state=onVpnFailure(state,3)
  state=onVpnFailure(state,3)
  assertEquals(0,state.index)
  assertEquals("mad-a05.vpn.wlvpn.com",state.current)
  assertEquals("198.51.100.10",state.pinnedIp)
  assertNull(state.switchedTo)
  assertTrue(pinStillUsable(state.pinnedIp,true))
  assertFalse(pinStillUsable(state.pinnedIp,false))
 }

 @Test fun thirdFailureMovesToNextServerOnly(){
  var state=startFailover(listOf("mad-a05.vpn.wlvpn.com","par-b10.vpn.wlvpn.com"),0,true,null)
  state=pinAddress(state,"198.51.100.10")
  repeat(3){state=onVpnFailure(state,3)}
  assertEquals(1,state.index)
  assertEquals("par-b10.vpn.wlvpn.com",state.current)
  assertEquals("par-b10.vpn.wlvpn.com",state.switchedTo)
  assertNull(state.pinnedIp)
 }

 @Test fun startPolicyReturnsToFirstOrStays(){
  val servers=listOf("mad-a05.vpn.wlvpn.com","par-b10.vpn.wlvpn.com")
  val first=startFailover(servers,1,true,"203.0.113.8")
  assertEquals(0,first.index)
  assertNull(first.pinnedIp)
  val stay=startFailover(servers,1,false,"203.0.113.8")
  assertEquals(1,stay.index)
  assertEquals("203.0.113.8",stay.pinnedIp)
 }

 @Test fun eapSettingsKeepUsernameIdentityAndHostnameRemoteId(){
  val source=listOf(File("src/main/java/org/strongswan/android/logic/CharonVpnService.java"),File("app/src/main/java/org/strongswan/android/logic/CharonVpnService.java")).first{it.isFile}.readText()
  assertTrue(source.contains("type = ikev2-eap"))
  assertTrue(source.contains("local_id"))
  assertTrue(source.contains("escape(user)"))
  assertTrue(source.contains("remote_id"))
  assertTrue(source.contains("escape(remote)"))
  assertTrue(source.contains("getTrustedCertificates"))
  assertTrue(source.contains("AndroidCAStore"))
  assertTrue(source.contains("Ikev2Trust.bundledTrustedCertificates"))
  assertTrue(source.contains("Ikev2Trust.remoteId"))
  assertTrue(source.contains("Ikev2Trust.eapIdentity"))
 }

 @Test fun successClearsFailureCount(){
  var state=startFailover(listOf("mad-a05.vpn.wlvpn.com"),0,true,null)
  state=onVpnFailure(state,3)
  state=onVpnUp(state)
  assertEquals(0,state.failures)
 }
 @Test fun recentConnectionKeepsItsServer(){
  var state=startFailover(listOf("mad-a05.vpn.wlvpn.com","par-b10.vpn.wlvpn.com"),0,false,"203.0.113.8")
  repeat(20){state=onVpnFailure(state,3,stay=true)}
  assertEquals(0,state.index)
  assertEquals("203.0.113.8",state.pinnedIp)
  assertTrue(sticky(1_000L,1_000L+STICKY_MS-1))
  assertFalse(sticky(1_000L,1_000L+STICKY_MS))
  assertFalse(sticky(0L,5L))
 }
}
