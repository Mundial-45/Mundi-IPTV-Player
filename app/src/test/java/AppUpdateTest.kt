package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AppUpdateTest {
 @Test fun semanticVersionComparison(){
  assertEquals(-1,compareVersions("0.1.47","0.1.48"))
  assertEquals(1,compareVersions("0.1.47","0.1.46"))
  assertEquals(0,compareVersions("0.1.47","v0.1.47"))
  assertEquals(-1,compareVersions("v0.1.47","0.2.0"))
  assertEquals(1,compareVersions("0.2.0","0.1.47"))
  assertEquals(0,compareVersions("0.1.47","0.1.47.0"))
  assertTrue(isNewerVersion("0.1.48","0.1.47"))
  assertFalse(isNewerVersion("0.1.47","0.1.47"))
  assertFalse(isNewerVersion("0.1.46","0.1.47"))
  assertNull(compareVersions("latest","0.1.47"))
  assertNull(compareVersions("0.1.47-beta","0.1.47"))
  assertNull(normalizeVersion("v"))
  assertNull(normalizeVersion(""))
  assertEquals("0.1.47",normalizeVersion("v0.1.47"))
 }

 @Test fun fullAndLiteAssetSelection(){
  val json=releaseJson()
  val full=parseLatestRelease(json,lite=false)!!
  val lite=parseLatestRelease(json,lite=true)!!
  assertEquals("0.1.48",full.version)
  assertEquals("app-universal-release.apk",full.asset.name)
  assertEquals(150960622L,full.asset.size)
  assertEquals("app-lite-release.apk",lite.asset.name)
  assertEquals(16851564L,lite.asset.size)
  assertTrue(full.asset.url.startsWith("https://"))
  assertEquals(FULL_APK,editionAssetName(false))
  assertEquals(LITE_APK,editionAssetName(true))
 }

 @Test fun ignoresDraftPrereleaseMissingAndMalformed(){
  assertNull(parseLatestRelease(releaseJson(draft=true),lite=false))
  assertNull(parseLatestRelease(releaseJson(prerelease=true),lite=false))
  assertNull(parseLatestRelease(releaseJson(tag="nightly"),lite=false))
  assertNull(parseLatestRelease(releaseJson(includeFull=false),lite=false))
  assertNull(parseLatestRelease(releaseJson(includeLite=false),lite=true))
  assertNotNull(parseLatestRelease(releaseJson(includeLite=false),lite=false))
  assertNotNull(parseLatestRelease(releaseJson(includeFull=false),lite=true))
  assertTrue(runCatching{parseLatestRelease("{",lite=false)}.exceptionOrNull() is UpdateException)
 }

 @Test fun installedApksAreRemovedWithoutTouchingOtherCache(){
  val root=java.nio.file.Files.createTempDirectory("mundi-update").toFile()
  try{
   val other=File(root,"other.apk").apply{writeText("keep")}
   val dir=updateDir(root)
   for(name in listOf(FULL_APK,LITE_APK)) File(dir,name).writeText("apk")
   cachedUpdateVersionFile(root).writeText("0.1.71")
   repeat(2){cleanupUpdateCache(root,"0.1.71")}
   assertFalse(dir.exists())
   assertEquals("keep",other.readText())
  }finally{root.deleteRecursively()}
 }
 @Test fun cleanupRemovesStaleAndInstalledUpdates(){
  val root=File.createTempFile("mundi-cache","dir").apply{delete();mkdirs()}
  try{
   val dir=File(root,"updates").apply{mkdirs()}
   val apk=File(dir,FULL_APK).apply{writeBytes(ByteArray(16){1})}
   File(dir,"version.txt").writeText("0.1.47")
   File(dir,"old.apk.part").writeText("partial")
   cleanupUpdateCache(root,"0.1.47",apkVersion={ "0.1.47" })
   assertFalse(apk.exists())
   val kept=File(dir,FULL_APK).apply{parentFile?.mkdirs();writeBytes(ByteArray(8){2});setLastModified(System.currentTimeMillis())}
   File(dir,"version.txt").writeText("0.1.48")
   cleanupUpdateCache(root,"0.1.47",apkVersion={"0.1.48"})
   assertTrue(kept.exists())
   kept.setLastModified(System.currentTimeMillis()-UPDATE_MAX_AGE_MS-1000)
   cleanupUpdateCache(root,"0.1.47",now=System.currentTimeMillis(),apkVersion={"0.1.48"})
   assertFalse(kept.exists())
  }finally{root.deleteRecursively()}
 }

 private fun releaseJson(
  tag:String="v0.1.48",
  draft:Boolean=false,
  prerelease:Boolean=false,
  includeFull:Boolean=true,
  includeLite:Boolean=true
):String{
  val assets=buildList{
   if(includeLite)add("""{"name":"app-lite-release.apk","size":16851564,"browser_download_url":"https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.48/app-lite-release.apk"}""")
   if(includeFull)add("""{"name":"app-universal-release.apk","size":150960622,"browser_download_url":"https://github.com/Mundial-45/Mundi-IPTV-Player/releases/download/v0.1.48/app-universal-release.apk"}""")
  }.joinToString(",")
  return """{"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"body":"Fixes","assets":[$assets]}"""
 }
}
