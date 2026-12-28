package com.mundi.iptvplayer

/** Compact upcoming-program cap used by the live/catalog guide pane. */
internal const val LIVE_UPCOMING_MAX=8

internal fun upcomingGuideLimit(choiceIndex:Int)=(choiceIndex+1).coerceIn(1,LIVE_UPCOMING_MAX)

internal fun compactUpcomingPadDp(short:Boolean)=if(short)2 else 4
internal fun compactUpcomingGapDp()=1
internal fun compactUpcomingTitleLines()=1
internal fun compactUpcomingHeadingPadDp(short:Boolean)=if(short)4 else 6

internal enum class NavPane { SIDEBAR, CATEGORIES, CHANNELS, HEADER, GUIDE, NONE }

internal fun restoreNavPane(current:NavPane,categoriesVisible:Boolean,channelsAvailable:Boolean,headerAvailable:Boolean=false)=when(current){
 NavPane.SIDEBAR->NavPane.SIDEBAR
 NavPane.HEADER->if(headerAvailable)NavPane.HEADER else if(channelsAvailable)NavPane.CHANNELS else if(categoriesVisible)NavPane.CATEGORIES else NavPane.SIDEBAR
 NavPane.CATEGORIES->if(categoriesVisible)NavPane.CATEGORIES else if(channelsAvailable)NavPane.CHANNELS else NavPane.SIDEBAR
 NavPane.CHANNELS->if(channelsAvailable)NavPane.CHANNELS else if(categoriesVisible)NavPane.CATEGORIES else NavPane.SIDEBAR
 else->if(channelsAvailable)NavPane.CHANNELS else if(categoriesVisible)NavPane.CATEGORIES else if(headerAvailable)NavPane.HEADER else NavPane.SIDEBAR
}

/** Horizontal D-pad routing for the catalog. Null keeps the key inside the current pane. */
internal fun catalogHorizontalTarget(
 pane:NavPane,
 toStart:Boolean,
 firstColumn:Boolean,
 categoriesVisible:Boolean,
 sidebarVisible:Boolean
):NavPane?=when(pane){
 NavPane.CHANNELS->when{
  toStart && firstColumn->when{
   categoriesVisible->NavPane.CATEGORIES
   sidebarVisible->NavPane.SIDEBAR
   else->null
  }
  !toStart->NavPane.GUIDE
  else->null
 }
 NavPane.GUIDE->if(toStart)NavPane.CHANNELS else null
 NavPane.CATEGORIES->when{
  toStart && sidebarVisible->NavPane.SIDEBAR
  !toStart->NavPane.CHANNELS
  else->null
 }
 NavPane.SIDEBAR->if(!toStart) when{
  categoriesVisible->NavPane.CATEGORIES
  else->NavPane.CHANNELS
 } else null
 else->null
}

internal fun livePanelHorizontalTarget(pane:NavPane,toStart:Boolean,choosing:Boolean,history:Boolean):NavPane?=when{
 history->null
 pane==NavPane.CHANNELS && toStart->NavPane.CATEGORIES
 pane==NavPane.CHANNELS && !toStart->NavPane.GUIDE
 pane==NavPane.CATEGORIES && toStart->NavPane.SIDEBAR
 pane==NavPane.CATEGORIES && !toStart->NavPane.CHANNELS
 pane==NavPane.HEADER && toStart->NavPane.HEADER
 pane==NavPane.GUIDE && toStart->NavPane.CHANNELS
 pane==NavPane.GUIDE || pane==NavPane.NONE->if(choosing)NavPane.CATEGORIES else NavPane.CHANNELS
 else->null
}

internal fun livePanelRestorePane(choosing:Boolean,channelsAvailable:Boolean)=
 restoreNavPane(if(choosing)NavPane.CATEGORIES else NavPane.CHANNELS,true,channelsAvailable || choosing,true)

internal fun focusFill(focused:Boolean,selected:Boolean,activated:Boolean)=focused || (activated && selected)
