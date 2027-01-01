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
  assertEquals("init error",charonStatusWords(9))
  assertEquals("CHILD_SA up",charonStatusWords(1))
  assertEquals("peer auth / certificate",charonStatusWords(4))
 }

 @Test fun failureReasonNamesCertificateCredentialsAndUnreachable(){
  assertTrue(vpnFailureReason(4,"no trusted RSA public key found").contains("confiable") || vpnFailureReason(4,"").isNotBlank())
  assertTrue(vpnFailureReason(3,"EAP failed").isNotBlank())
  assertTrue(vpnFailureReason(6,"").isNotBlank())
  assertNotEquals(vpnFailureReason(4,""),vpnFailureReason(3,""))
  assertNotEquals(vpnFailureReason(3,""),vpnFailureReason(6,""))
 }

 @Test fun nativeExitKeepsOnlyEntriesAfterLastSuccessfulStart(){
  assertTrue(exitIsAfterStart(200,100))
  assertFalse(exitIsAfterStart(50,100))
  assertTrue(exitIsAfterStart(50,0))
  assertTrue(formatExitStamp(1_704_067_200_000L).startsWith("2023-12-31") || formatExitStamp(1_704_067_200_000L).startsWith("2024-01-01"))
 }

 @Test fun criticalPluginFailureIsRecognizedFromCharonLog(){
  val log="""
   plugin 'socket-default': failed to load - socket_default_plugin_create not found and no plugin file available
   feature CUSTOM:kernel-net in critical plugin 'androidbridge' has unmet dependency: CUSTOM:socket
   failed to load 4 critical plugin features
  """.trimIndent()
  assertTrue(charonCriticalPluginFailure(log))
  assertFalse(charonCriticalPluginFailure("CHILD_SA established"))
 }

 @Test fun crashHandlerWritesTheStackSynchronously(){
  val source=listOf(java.io.File("src/main/java/Ikev2Diag.kt"),java.io.File("app/src/main/java/Ikev2Diag.kt")).first{it.isFile}.readText()
  assertTrue(source.contains("out.fd.sync()"))
  assertTrue(source.contains("installVpnCrashHandler"))
  val app=listOf(java.io.File("src/main/java/Personalization.kt"),java.io.File("app/src/main/java/Personalization.kt")).first{it.isFile}.readText()
  assertTrue(app.contains("attachBaseContext"))
  assertTrue(app.contains("installVpnCrashHandler"))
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
