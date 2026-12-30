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

private const val FOLDER_TAG="freebox:"
private const val RESUME="@resume"
internal fun View.isFolderTab()=(tag as? String)?.startsWith(FOLDER_TAG)==true

/** Saved Freebox folders sit in the menu, just before Settings. */
internal fun Main.refreshFreeboxTabs(){
 val saved=getSharedPreferences("freebox$profile",0)
 val stored=saved.getString("shortcuts",null)
 val paths=if(restricted() || stored==null)emptyList() else runCatching{db.open(stored)}.getOrDefault("")
  .split('\n').filter{it.startsWith("/")}.sortedWith(compareBy(naturalOrder){it.substringAfterLast('/')})
 // "Continue watching" comes first, once something has been played.
 val entries=if(!restricted() && saved.getString("progress",null)!=null)listOf(RESUME)+paths else paths
 val old=(0 until tabs.childCount).map{tabs.getChildAt(it)}.filter{it.isFolderTab()}
 if(old.map{it.tag}==entries.map{FOLDER_TAG+it})return
 old.forEach{tabs.removeView(it)}
 entries.forEach{path->
  val name=if(path==RESUME)tr("Seguir viendo|Continue watching|Reprendre|متابعة المشاهدة") else path.substringAfterLast('/')
  val cell=tab((if(path==RESUME)"▶ " else "★ ")+name){
   val intent=Intent(this,FreeboxActivity::class.java)
   startActivity(if(path==RESUME)intent.putExtra("resume",true) else intent.putExtra("folder",path))
  }
  cell.tag=FOLDER_TAG+path
  cell.contentDescription=name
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
}
