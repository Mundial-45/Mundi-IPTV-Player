package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class Ikev2DiagTest {
 @Test fun connectedOnlyWhenChildSaAndVpnNetworkExist(){
  assertTrue(vpnReallyConnected(true,true))
  assertFalse(vpnReallyConnected(true,false))
  assertFalse(vpnReallyConnected(false,true))
  assertFalse(vpnReallyConnected(false,false))
 }

 @Test fun statusWordsCoverAuthLookupAndCertificate(){
  assertEquals("auth error",charonStatusWords(3))
  assertEquals("lookup error",charonStatusWords(5))
  assertEquals("unreachable",charonStatusWords(6))
  assertEquals("certificate unavailable",charonStatusWords(7))
  assertEquals("generic error",charonStatusWords(8))
  assertEquals("CHILD_SA up",charonStatusWords(1))
 }

 @Test fun passwordNeverRemainsInCopiedDiagnostics(){
  val raw="username = user@namecheap\npassword = \"s3cret-vpn\"\nEAP failed"
  val clean=redactVpnSecrets(raw,"s3cret-vpn","user@namecheap")
  assertFalse(clean.contains("s3cret-vpn"))
  assertTrue(clean.contains("***"))
 }

 @Test fun tombstoneKeepsAbortSignalAndTopFrames(){
  val tomb="""
   signal 11 (SIGSEGV), code 1 (SEGV_MAPERR)
   Abort message: 'JNI ERROR: invalid use of incomplete class'
   backtrace:
       #00 pc 00000000000a1  /apex/com.android.runtime/lib64/bionic/libc.so (abort+180)
       #01 pc 00000000000b2  /data/app/libandroidbridge.so (charonservice_init+12)
       #02 pc 00000000000c3  /data/app/libcharon.so (charon_init+4)
  """.trimIndent()
  val parsed=parseTombstone(tomb)
  assertEquals("SIGSEGV",parsed.signal)
  assertTrue(parsed.abort.contains("JNI ERROR"))
  assertTrue(parsed.frames.size>=2)
  assertTrue(parsed.frames[0].contains("libc.so"))
  assertTrue(parsed.frames[1].contains("libandroidbridge.so"))
 }
}
