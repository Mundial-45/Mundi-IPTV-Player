package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test

class FocusNavTest {
 @Test fun upcomingGuideKeepsCompactCap(){
  assertEquals(1,upcomingGuideLimit(0))
  assertEquals(4,upcomingGuideLimit(3))
  assertEquals(8,upcomingGuideLimit(7))
  assertEquals(8,upcomingGuideLimit(30))
  assertEquals(1,upcomingGuideLimit(-4))
  assertEquals(8,LIVE_UPCOMING_MAX)
 }
 @Test fun upcomingBlockStaysCompact(){
  assertEquals(1,compactUpcomingTitleLines())
  assertEquals(1,compactUpcomingGapDp())
  assertTrue(compactUpcomingPadDp(false)<7)
  assertTrue(compactUpcomingPadDp(true)<=compactUpcomingPadDp(false))
  assertTrue(compactUpcomingHeadingPadDp(false)<14)
 }
 @Test fun restoreLostFocusToCurrentPane(){
  assertEquals(NavPane.CHANNELS,restoreNavPane(NavPane.NONE,true,true))
  assertEquals(NavPane.CHANNELS,restoreNavPane(NavPane.GUIDE,true,true))
  assertEquals(NavPane.CATEGORIES,restoreNavPane(NavPane.CATEGORIES,true,true))
  assertEquals(NavPane.SIDEBAR,restoreNavPane(NavPane.SIDEBAR,true,true))
  assertEquals(NavPane.CATEGORIES,restoreNavPane(NavPane.CHANNELS,true,false))
  assertEquals(NavPane.SIDEBAR,restoreNavPane(NavPane.NONE,false,false))
  assertEquals(NavPane.CHANNELS,livePanelRestorePane(false,true))
  assertEquals(NavPane.CATEGORIES,livePanelRestorePane(true,true))
 }
 @Test fun catalogHorizontalRouting(){
  assertEquals(NavPane.CATEGORIES,catalogHorizontalTarget(NavPane.CHANNELS,true,true,true,true))
  assertNull(catalogHorizontalTarget(NavPane.CHANNELS,true,false,true,true))
  assertEquals(NavPane.GUIDE,catalogHorizontalTarget(NavPane.CHANNELS,false,true,true,true))
  assertEquals(NavPane.CHANNELS,catalogHorizontalTarget(NavPane.GUIDE,true,true,true,true))
  assertEquals(NavPane.SIDEBAR,catalogHorizontalTarget(NavPane.CATEGORIES,true,true,true,true))
  assertEquals(NavPane.CHANNELS,catalogHorizontalTarget(NavPane.CATEGORIES,false,true,true,true))
  assertEquals(NavPane.CATEGORIES,catalogHorizontalTarget(NavPane.SIDEBAR,false,true,true,true))
  assertNull(catalogHorizontalTarget(NavPane.SIDEBAR,true,true,true,true))
  assertEquals(NavPane.SIDEBAR,catalogHorizontalTarget(NavPane.CHANNELS,true,true,false,true))
 }
 @Test fun livePanelDoesNotSendFocusToGuide(){
  assertEquals(NavPane.CATEGORIES,livePanelHorizontalTarget(NavPane.CHANNELS,true,false,false))
  assertEquals(NavPane.GUIDE,livePanelHorizontalTarget(NavPane.CHANNELS,false,false,false))
  assertEquals(NavPane.CHANNELS,livePanelHorizontalTarget(NavPane.GUIDE,true,false,false))
  assertEquals(NavPane.CHANNELS,livePanelHorizontalTarget(NavPane.CATEGORIES,false,true,false))
  assertEquals(NavPane.CHANNELS,livePanelHorizontalTarget(NavPane.GUIDE,true,false,false))
  assertEquals(NavPane.CATEGORIES,livePanelHorizontalTarget(NavPane.NONE,false,true,false))
  assertNull(livePanelHorizontalTarget(NavPane.CHANNELS,true,false,true))
 }
 @Test fun focusedFillDiffersFromSelectedOnly(){
  assertTrue(focusFill(focused=true,selected=false,activated=false))
  assertTrue(focusFill(focused=false,selected=true,activated=true))
  assertFalse(focusFill(focused=false,selected=true,activated=false))
  assertFalse(focusFill(focused=false,selected=false,activated=true))
 }
}
