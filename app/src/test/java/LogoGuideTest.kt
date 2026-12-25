package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoGuideTest {
 @Test fun iptvModeTriesGuideLogoAfterListLogo(){
  assertEquals(listOf("lista","guia"),preferredLogoUrls(1,"lista","guia"))
  assertEquals(listOf("guia"),preferredLogoUrls(1,"","guia"))
  assertEquals(listOf("lista"),preferredLogoUrls(1,"lista",""))
 }

 @Test fun xmltvModeKeepsGuideLogoFirst(){
  assertEquals(listOf("guia","lista"),preferredLogoUrls(2,"lista","guia"))
  assertEquals(listOf("lista"),preferredLogoUrls(2,"lista",""))
 }

 @Test fun folderThenRemoteKeepsListThenGuide(){
  assertEquals(listOf("lista","guia"),preferredLogoUrls(4,"lista","guia"))
 }

 @Test fun blankGuideLogoAcceptsWinningIcon(){
  assertTrue(shouldStoreGuideLogo(null,"https://example.invalid/amc.png"))
  assertTrue(shouldStoreGuideLogo("","https://example.invalid/amc.png"))
  assertFalse(shouldStoreGuideLogo("https://example.invalid/old.png","https://example.invalid/amc.png"))
  assertFalse(shouldStoreGuideLogo(null,""))
 }
}
