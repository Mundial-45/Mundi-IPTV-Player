package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class Ikev2GuardTest {
 @Test fun crashTurnsIkev2OffButAuthFailureDoesNot(){
  assertTrue(shouldDisableIkev2(Ikev2GuardInput(true,false,true,false)))
  assertTrue(shouldDisableIkev2(Ikev2GuardInput(true,false,false,true)))
  assertFalse(shouldDisableIkev2(Ikev2GuardInput(true,true,false,false)))
  assertFalse(shouldDisableIkev2(Ikev2GuardInput(true,false,false,false)))
  assertFalse(shouldDisableIkev2(Ikev2GuardInput(false,true,true,true)))
  assertTrue(shouldDisableIkev2AfterCrash(true,true))
  assertFalse(shouldDisableIkev2AfterCrash(true,false))
 }

 @Test fun uiProcessNeverLoadsTheVpnServiceClass(){
  val source=listOf(File("src/main/java/Ikev2Vpn.kt"),File("app/src/main/java/Ikev2Vpn.kt")).first{it.isFile}.readText()
  assertFalse(source.contains("CharonVpnService::class"))
  assertFalse(source.contains("import org.strongswan.android.logic.CharonVpnService"))
  assertTrue(source.contains("setClassName"))
 }

 @Test fun builderAdapterDoesNotTouchContextInItsConstructor(){
  val service=read("org/strongswan/android/logic/CharonVpnService.java")
  assertFalse(service.contains("public BuilderAdapter(){reset();}"))
  assertTrue(service.contains("builder=new BuilderAdapter()"))
  assertTrue(service.contains("onCreate()"))
  assertTrue(service.contains("attachBaseContext"))
  assertTrue(service.contains("loadLibrary(\"androidbridge\")"))
  assertFalse(service.contains("loadLibrary(\"strongswan\")"))
  assertTrue(service.contains("STATE_INIT_ERROR"))
  assertFalse(service.contains("private final BuilderAdapter builder=new BuilderAdapter()"))
  val adapter=service.substringAfter("public class BuilderAdapter")
  assertFalse(adapter.contains("public BuilderAdapter()"))
 }

 @Test fun javaGlueKeepsEveryJniMethodStrongSwanLooksUp(){
  val service=read("org/strongswan/android/logic/CharonVpnService.java")
  val builder=service
  val fetcher=read("org/strongswan/android/logic/SimpleFetcher.java")
  val network=read("org/strongswan/android/logic/NetworkManager.java")
  val scheduler=read("org/strongswan/android/logic/Scheduler.java")
  val utils=read("org/strongswan/android/utils/Utils.java")
  for(needed in listOf(
   "getAndroidVersion","getDeviceString","initializeCharon","deinitializeCharon","initiate",
   "updateStatus","updateImcState","addRemediationInstruction","getTrustedCertificates",
   "getUserCertificate","getUserKey"
  )) assertTrue(needed,service.contains(needed))
  assertTrue(service.contains("byte[][] getTrustedCertificates()"))
  assertTrue(service.contains("byte[][] getUserCertificate()"))
  assertTrue(service.contains("PrivateKey getUserKey()"))
  for(needed in listOf("addAddress","addDnsServer","addRoute","setMtu","establish","establishNoDns"))
   assertTrue(needed,builder.contains(needed))
  assertTrue(fetcher.contains("byte[] fetch(String uri, byte[] data, String contentType"))
  assertTrue(network.contains("void Register()"))
  assertTrue(network.contains("void Unregister()"))
  assertTrue(network.contains("boolean isConnected()"))
  assertTrue(network.contains("NetworkManager(Context context)"))
  assertTrue(scheduler.contains("Scheduler(Context context)"))
  assertTrue(scheduler.contains("String allocateId()"))
  assertTrue(scheduler.contains("void scheduleJob(String id, long ms)"))
  assertTrue(scheduler.contains("void Terminate()"))
  assertTrue(utils.contains("isProposalValid"))
  assertTrue(utils.contains("parseInetAddressBytes"))
 }

 private fun read(path:String)=listOf(File("src/main/java/$path"),File("app/src/main/java/$path")).first{it.isFile}.readText()
}
