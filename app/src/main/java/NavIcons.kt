package com.mundi.iptvplayer

import android.text.TextUtils
import android.view.Gravity
import android.widget.TextView

// Same order as the home tabs; the optional external app shortcut comes last.
private val navIcons=listOf(R.drawable.nav_menu,R.drawable.nav_live,R.drawable.nav_favorite,R.drawable.nav_guide,
 R.drawable.nav_library,R.drawable.nav_search,R.drawable.nav_sources,R.drawable.nav_settings,
 R.drawable.nav_history,R.drawable.nav_recent,R.drawable.nav_app)

/** Shows only the icon, and adds the name underneath while the button has focus. */
internal fun Main.showNavIcon(cell:TextView,index:Int){
 val label=cell.contentDescription?:cell.text
 cell.contentDescription=label
 cell.tooltipText=label
 val icon=getDrawable(navIcons.getOrElse(index){R.drawable.nav_app})!!.mutate()
 icon.setTint(cell.currentTextColor)
 icon.setBounds(0,0,dp(24),dp(24))
 cell.setCompoundDrawables(null,icon,null,null)
 cell.compoundDrawablePadding=0
 cell.gravity=Gravity.CENTER
 cell.isSingleLine=true
 cell.ellipsize=TextUtils.TruncateAt.END
 cell.textSize=10f
 cell.includeFontPadding=false
 cell.minHeight=0
 cell.minimumHeight=0
 cell.setPadding(dp(2),dp(4),dp(2),dp(2))
 cell.text=if(cell.hasFocus())label else ""
 val previous=cell.onFocusChangeListener
 cell.setOnFocusChangeListener{view,focused->
  previous?.onFocusChange(view,focused)
  cell.text=if(focused)label else ""
 }
}
