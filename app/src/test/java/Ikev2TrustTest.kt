package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class Ikev2TrustTest {
 @Test fun bundledRootsMatchOfficialFingerprints(){
  for(ca in bundledFastVpnCas){
   val file=listOf(File("src/main/assets/${ca.asset}"),File("app/src/main/assets/${ca.asset}")).first{it.isFile}
   val der=bundledCaDer(file.readText(),ca.sha256)
   assertNotNull(ca.name,der)
   assertEquals(ca.sha256,sha256Fingerprint(der!!))
   val cert=parsePemCertificate(file.readText())
   assertEquals(ca.name,cert.subjectX500Principal.name.substringAfter("CN=").substringBefore(','))
  }
 }

 @Test fun fingerprintMismatchIsRejected(){
  val file=listOf(File("src/main/assets/ikev2-cas/godaddy-tls-root-r1.crt"),File("app/src/main/assets/ikev2-cas/godaddy-tls-root-r1.crt")).first{it.isFile}
  assertNull(bundledCaDer(file.readText(),"00"))
 }

 @Test fun fastVpnRemoteIdUsesTheServerIdentity(){
  assertEquals("vpn.wlvpn.com",ikeRemoteId("mrs-c05.vpn.wlvpn.com"))
  assertEquals("vpn.wlvpn.com",ikeRemoteId("MAD-A05.vpn.wlvpn.com"))
  assertEquals("vpn.wlvpn.com",ikeRemoteId("vpn.wlvpn.com"))
  assertEquals("vpn.example",ikeRemoteId("vpn.example"))
 }

 @Test fun eapIdentityAddsNamecheapRealm(){
  assertEquals("user@namecheap",eapMsChapV2Identity("user"))
  assertEquals("user@namecheap",eapMsChapV2Identity("user@namecheap"))
  assertEquals("user@namecheap",eapMsChapV2Identity("  user@namecheap  "))
 }

 @Test fun currentWlvpnChainNeedsTheR1Root(){
  val r1=bundledFastVpnCas.single{it.asset.endsWith("godaddy-tls-root-r1.crt")}
  assertEquals("25CF3DA8E9B97ADDBF92543C2B82527C8A4E2CFF2062A6483040D4B64ACE719F",r1.sha256)
 }
}
