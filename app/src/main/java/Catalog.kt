package com.mundi.iptvplayer

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.*
import android.widget.*

data class Shelf(val source:String,val category:String,val provider:String,val count:Int){
 fun matches(src:String?,genre:String?)=if(source=="0")category==genre?.trim() else source==src && category==genre
 val condition get()=if(source=="0")"s.flatList=0 AND trim(m.genre)=?" else "m.src=? AND (s.flatList=1 OR m.genre=?)"
 val args get()=if(source=="0")arrayOf(category) else arrayOf(source,category)
 val name get()=category.ifBlank{tr("Sin grupo|Ungrouped|Sans groupe|بدون مجموعة")}
}

fun Library.shelves(movie:Boolean,guard:String,merge:Boolean=false):List<Shelf>{
 val source=if(merge)"CASE WHEN s.flatList=0 AND trim(m.genre)<>'' THEN 0 ELSE m.src END" else "m.src"
 val category=if(merge)"CASE WHEN trim(m.genre)='' THEN m.genre ELSE trim(m.genre) END" else "m.genre"
 return rows("""SELECT $source,CASE WHEN s.flatList=1 THEN '' ELSE $category END,min(s.label),count(*) FROM media m JOIN sources s ON m.src=s.id
   WHERE s.enabled=1 AND m.hidden=0 AND m.movie=? $guard
   GROUP BY 1,2 ORDER BY min(m.src),min(coalesce(m.ordinal,m.id))""",if(movie)"1" else "0")
 .map{Shelf(it[0],it[1],if(it[0]=="0")"" else it[2],it[3].toInt())}
}

internal data class CatalogPalette(val background:String,val tile:String,val edge:String,val focus:String)
private val palettes=listOf(
 CatalogPalette("#050D1C","#223956","#557599","#155397"),
 CatalogPalette("#000000","#282D35","#606D7F","#354F80"),
 CatalogPalette("#E3E9F1","#162740","#536C89","#155397"),
 CatalogPalette("#031522","#124357","#468399","#096271"),
 CatalogPalette("#101116","#373942","#717380","#455B81"),
 CatalogPalette("#140D21","#403151","#876CA6","#644595"),
 CatalogPalette("#17120D","#42362B","#93734D","#79511C")
)
internal fun Main.catalogPalette()=palettes[opt("theme")]
fun Main.card(active:Boolean=false):StateListDrawable{
 val palette=catalogPalette()
 fun fill(hex:String,stroke:Boolean=false)=GradientDrawable().apply{
  setColor(Color.parseColor(hex))
  if(stroke)setStroke(dp(if(enabled("focusLight"))3 else 2),mint)
  else setStroke(dp(1),Color.parseColor(palette.edge))
  cornerRadius=dp(7).toFloat()
 }
 return StateListDrawable().apply{
  addState(intArrayOf(android.R.attr.state_pressed),fill("#08726A",true))
  addState(intArrayOf(android.R.attr.state_focused),fill(palette.focus,true))
  addState(intArrayOf(android.R.attr.state_activated,android.R.attr.state_selected),fill(palette.focus,true))
  addState(intArrayOf(android.R.attr.state_selected),fill("#1A4F86"))
  addState(intArrayOf(),fill(if(active)"#08675E" else palette.tile))
 }
}
fun Main.paintCell(view:TextView,active:Boolean){
 view.background=card(active)
 view.paint.isFakeBoldText=enabled("bold")
 val shadow=opt("shadow")
 if(shadow==0)view.setShadowLayer(0f,0f,0f,0) else view.setShadowLayer(shadow*1.5f,1f,1f,Color.BLACK)
 val foreground=listOf(Color.WHITE,Color.LTGRAY,0xffffdb76.toInt(),0xff85eed2.toInt(),0xff9edbff.toInt())[opt("textColor")]
 view.setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_focused),intArrayOf(android.R.attr.state_selected),intArrayOf(android.R.attr.state_pressed),intArrayOf()),
  intArrayOf(Color.WHITE,Color.WHITE,Color.WHITE,foreground)))
}

fun Main.showShelves(data:List<Shelf>){
 if(mode !in 0..1 || data.isEmpty()){
  rail.visibility=View.GONE
  rail.adapter=null
  selectedShelf=null
  return
 }
 rail.visibility=View.VISIBLE
 val keepRail=rail.hasFocus()
 val previous=selectedShelf
 val index=data.indexOfFirst{it.source==previous?.source && it.category==previous.category}.coerceAtLeast(0)
 selectedShelf=data[index]
 if(previous!=null && previous.category!=selectedShelf?.category)page=0
 val multi=data.first().source!=data.last().source
 rail.adapter=object:ArrayAdapter<Shelf>(this,android.R.layout.simple_list_item_1,data){
  override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
   val item=data[i]
   return ((recycled as? TextView)?:TextView(this@showShelves)).apply{
    text=item.name+"   · "+item.count+if(multi && item.provider.isNotEmpty())"\n"+item.provider else ""
    textSize=catalogFont(true)
    minHeight=dp(52)
    gravity=Gravity.CENTER_VERTICAL
    setPadding(dp(10),dp(10),dp(6),dp(10))
    paintCell(this,i==index)
    isActivated=rail.hasFocus()
   }
  }
 }
 rail.setOnKeyListener{_,key,e->
  if(e.action==KeyEvent.ACTION_DOWN){
   val wrap=when(key){
    KeyEvent.KEYCODE_DPAD_UP->wrapTarget(rail.selectedItemPosition, -1, data.size)
    KeyEvent.KEYCODE_DPAD_DOWN->wrapTarget(rail.selectedItemPosition, 1, data.size)
    else->null
   }
   if(wrap!=null){
    rail.setSelection(wrap)
    rail.post{rail.setSelection(wrap);rail.markFocusVisible()}
    return@setOnKeyListener true
   }
  }
  false
 }
 rail.setSelection(index)
 rail.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
  override fun onItemSelected(parent:AdapterView<*>?,v:View?,i:Int,id:Long){
   if(i in data.indices)selectedShelf=data[i]
  }
  override fun onNothingSelected(parent:AdapterView<*>?)=Unit
 }
 rail.setOnItemClickListener{_,_,i,_->
  selectedShelf=data[i]
  page=if(selectedShelf==rememberedGroup)rememberedPage else 0
  catalogInside=true
  refresh()
 }
 if(keepRail){
  rail.requestFocus()
  rail.setSelection(index)
  rail.markFocusVisible()
 }
}

fun Main.tab(label:String,action:()->Unit)=button(label,action).apply{
 setTextColor(Color.WHITE)
 background=card()
 isFocusable=true
 minWidth=0
 minimumWidth=0
 setPadding(dp(15),0,dp(15),0)
 layoutParams=LinearLayout.LayoutParams(-2,dp(42)).apply{marginEnd=dp(5)}
}
