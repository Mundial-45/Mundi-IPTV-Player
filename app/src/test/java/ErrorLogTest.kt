package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorLogTest {
 @Test fun labelsKeepNamesAndDropAddresses(){
  assertEquals("FR| TF1 FHD",cleanLabel("FR| TF1 FHD"))
  assertEquals("Canal",cleanLabel("Canal http://example.invalid/live/user/pass/1.ts"))
  assertEquals("Canal",cleanLabel("Canal 192.168.1.254 user@example.invalid password=abc"))
  assertEquals("TS",streamKind("http://example.invalid/a/b/1.ts"))
  assertEquals("HLS",streamKind("http://example.invalid/1.m3u8"))
 }
}
