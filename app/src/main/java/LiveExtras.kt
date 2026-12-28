package com.mundi.iptvplayer

import android.view.View
import android.widget.*

internal fun resolutionText(width:Int,height:Int)=if(width>0 && height>0)"${width}×${height}" else ""

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.videoResolution():String{
 val reader=alternative as? ReaderDialog
 if(reader!=null)return runCatching{reader.resolution()}.getOrDefault("")
 val size=player?.videoSize?:return ""
 return resolutionText(size.width,size.height)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Main.liveSidebar(closeList:()->Unit):ScrollView{
 val column=box()
 for(i in 0 until tabs.childCount){
  val original=tabs.getChildAt(i) as TextView
  if(original.visibility!=View.VISIBLE)continue
  val title=(original.contentDescription?:original.text).toString()
  val button=tab(title){
   if(i!=tabs.childCount-1){
    closeList()
    switchingReader()
    browse()
   }
   original.performClick()
  }
  showNavIcon(button,i)
  column.addView(button,LinearLayout.LayoutParams(-1,dp(52)).apply{bottomMargin=dp(4)})
 }
 return ScrollView(this).apply{
  tag="live-sidebar"
  setBackgroundColor(android.graphics.Color.parseColor(catalogPalette().background))
  setPadding(dp(3),dp(10),dp(3),dp(6))
  allowChildFocusOnly()
  addView(column)
  visibility=View.GONE
 }
}
