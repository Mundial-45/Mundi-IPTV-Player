package com.mundi.iptvplayer

/** Default category/channel card width as a percent of the catalog body. */
internal val cardWidthPercents=listOf(30,35,40,45,50,60,75,100)
internal const val CARD_WIDTH_DEFAULT_INDEX=2

internal fun cardWidthPercent(choiceIndex:Int)=cardWidthPercents.getOrElse(choiceIndex){cardWidthPercents[CARD_WIDTH_DEFAULT_INDEX]}

/**
 * Pixel width of a category or channel card.
 * Landscape/TV honours [percent]. Narrow portrait phones keep a readable floor so a 40 % card is not a thin strip.
 */
internal fun catalogCardWidthPx(availablePx:Int,percent:Int,portrait:Boolean,minPortraitPx:Int):Int{
 val avail=availablePx.coerceAtLeast(1)
 val wanted=(avail*percent.coerceIn(1,100)/100).coerceAtLeast(1)
 if(!portrait)return wanted.coerceAtMost(avail)
 val floor=minPortraitPx.coerceIn(1,avail)
 return wanted.coerceAtLeast(floor).coerceAtMost(avail)
}

/** Next index when moving [delta] through a circular list. Empty lists stay at 0. */
internal fun wrapIndex(position:Int,delta:Int,count:Int):Int{
 if(count<=0)return 0
 val start=position.coerceIn(0,count-1)
 return ((start+delta)%count+count)%count
}

/** Target index only when Up/Down would leave the list; otherwise null so the widget moves normally. */
internal fun wrapTarget(position:Int,delta:Int,count:Int):Int?{
 if(count<=1)return null
 val index=position.coerceAtLeast(0)
 if(delta>0 && index>=count-1)return 0
 if(delta<0 && index<=0)return count-1
 return null
}

internal fun groupedCatalog(mode:Int,plain:Boolean,shelfCount:Int)=mode in 0..1 && !plain && shelfCount>0

internal fun categoriesOnly(grouped:Boolean,inside:Boolean)=grouped && !inside
