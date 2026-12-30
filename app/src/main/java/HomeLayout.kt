package com.mundi.iptvplayer

import android.app.AlertDialog
import android.content.*
import android.view.*
import android.widget.*
import kotlinx.coroutines.*

internal val Main.catalogZoom get()=listOf(1f,.85f,1.15f,1.3f)[opt("catalogZoom")]
internal fun Main.leftBar()=opt("navPosition")==1 || opt("navPosition")==0 && resources.configuration.screenWidthDp>=700
internal fun Main.installTabs(body:LinearLayout){
 if(leftBar()){
  body.addView(ScrollView(this).apply{allowChildFocusOnly();addView(tabs)},LinearLayout.LayoutParams(dp(64),-1).apply{marginEnd=dp(8)})
 }else if(opt("navPosition")==2){
  val grid=GridLayout(this).apply{columnCount=opt("columnsHome")+3}
  tabs=grid
  panel.addView(ScrollView(this).apply{allowChildFocusOnly();addView(grid)},LinearLayout.LayoutParams(-1,dp(104)))
 }else panel.addView(HorizontalScrollView(this).apply{allowChildFocusOnly();isHorizontalScrollBarEnabled=false;addView(tabs)},1)
}
internal fun Main.finishTabs(){
 if(tabs is GridLayout){
  val cols=(tabs as GridLayout).columnCount
  val compact=resources.configuration.screenWidthDp/cols<90
  for(i in 0 until tabs.childCount){
   val cell=tabs.getChildAt(i) as TextView
   cell.contentDescription=cell.text
   cell.tooltipText=cell.text
   cell.isSingleLine=true
   cell.ellipsize=android.text.TextUtils.TruncateAt.END
   cell.textSize=if(compact)20f else 14f
   cell.setPadding(dp(2),0,dp(2),0)
   cell.layoutParams=GridLayout.LayoutParams().apply{
    columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f)
    width=0
    height=dp(48)
    setMargins(dp(2),dp(2),dp(2),dp(2))
   }
   if(compact)showNavIcon(cell,i)
  }
 }
 if(enabled("hints"))panel.addView(TextView(this).apply{
  text=tr("OK · Abrir     Mantener OK · Opciones     ← · Grupo|OK · Open     Hold OK · Options     ← · Group|OK · Ouvrir     Appui long · Options     ← · Groupe|موافق · فتح     ضغط مطول · خيارات     ← · المجموعة")
  setTextColor(mint)
  textSize=13f
 })
}
internal fun Main.resetPreferences(back:()->Unit){
 AlertDialog.Builder(this).setTitle(actions.getValue("resetAll"))
  .setMessage(tr("Se conservan proveedores, favoritos, perfiles, historial y PIN.|Providers, favorites, profiles, history and PIN are kept.|Fournisseurs, favoris, profils, historique et PIN conservés.|سيتم الاحتفاظ بالمصادر والمفضلة والملفات والسجل والرمز"))
  .setPositiveButton("OK"){_,_->
   prefs.edit().clear().apply()
   backgroundFile.delete()
   recreate()
  }.setNegativeButton(android.R.string.cancel){_,_->back()}.show()
}

private const val FREEBOX_TAG="freebox:home"
internal fun View.isFolderTab()=tag==FREEBOX_TAG

/** One "Mi Freebox" entry in the menu, just before Settings, once it has been set up. */
internal fun Main.refreshFreeboxTabs(){
 val wanted=!restricted() && getSharedPreferences("freebox$profile",0).getString("config",null)!=null
 val old=(0 until tabs.childCount).map{tabs.getChildAt(it)}.firstOrNull{it.isFolderTab()}
 if(wanted==(old!=null))return
 if(old!=null){tabs.removeView(old);return}
 val cell=tab("▣ Mi Freebox"){startActivity(Intent(this,FreeboxActivity::class.java))}
 cell.tag=FREEBOX_TAG
 cell.contentDescription="Mi Freebox"
 val grid=tabs as? GridLayout
 if(grid!=null){
  cell.isSingleLine=true
  cell.ellipsize=android.text.TextUtils.TruncateAt.END
  cell.textSize=14f
  cell.setPadding(dp(2),0,dp(2),0)
  cell.layoutParams=GridLayout.LayoutParams().apply{
   columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f)
   width=0
   height=dp(48)
   setMargins(dp(2),dp(2),dp(2),dp(2))
  }
 }else if(leftBar()){
  cell.layoutParams=LinearLayout.LayoutParams(-1,dp(62)).apply{bottomMargin=dp(4)}
  showNavIcon(cell,3,keepName=true)
 }
 tabs.addView(cell,tabs.childCount-1)
}
