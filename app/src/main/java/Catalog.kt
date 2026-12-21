package com.mundi.iptvplayer

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.*
import android.widget.*

data class Shelf(val source:String,val category:String,val provider:String,val count:Int){
 val name get()=category.ifBlank{tr("Sin grupo|Ungrouped|Sans groupe|بدون مجموعة")}
}

fun Library.shelves(movie:Boolean,guard:String):List<Shelf> =
 rows("""SELECT m.src,m.genre,s.label,count(*) FROM media m JOIN sources s ON m.src=s.id
   WHERE s.enabled=1 AND m.hidden=0 AND m.movie=? $guard
   GROUP BY m.src,m.genre ORDER BY m.src,min(coalesce(m.ordinal,m.id))""",if(movie)"1" else "0")
 .map{Shelf(it[0],it[1],it[2],it[3].toInt())}

fun Main.card(active:Boolean=false,light:Boolean=false):StateListDrawable{
 fun fill(hex:String)=GradientDrawable().apply{
  setColor(Color.parseColor(hex))
  cornerRadius=dp(7).toFloat()
 }
 return StateListDrawable().apply{
  addState(intArrayOf(android.R.attr.state_pressed),fill("#08726A"))
  addState(intArrayOf(android.R.attr.state_focused),fill("#1762AB"))
  addState(intArrayOf(android.R.attr.state_selected),fill("#1762AB"))
  addState(intArrayOf(),fill(if(active)"#08675E" else if(light)"#E2EBF4" else "#14253D"))
 }
}
fun Main.paintCell(view:TextView,active:Boolean){
 val light=opt("theme")==2
 view.background=card(active,light)
 view.setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_selected),intArrayOf(android.R.attr.state_pressed),intArrayOf()),
  intArrayOf(Color.WHITE,Color.WHITE,if(light && !active)Color.BLACK else Color.WHITE)))
}

fun Main.showShelves(data:List<Shelf>){
 if(mode !in 0..1 || data.isEmpty()){
  rail.visibility=View.GONE
  rail.adapter=null
  selectedShelf=null
  return
 }
 rail.visibility=View.VISIBLE
 val previous=selectedShelf
 val index=data.indexOfFirst{it.source==previous?.source && it.category==previous.category}.coerceAtLeast(0)
 selectedShelf=data[index]
 if(previous!=null && previous.category!=selectedShelf?.category)page=0
 val multi=data.first().source!=data.last().source
 rail.adapter=object:ArrayAdapter<Shelf>(this,android.R.layout.simple_list_item_1,data){
  override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
   val item=data[i]
   return ((recycled as? TextView)?:TextView(this@showShelves)).apply{
    text=item.name+"   · "+item.count+if(multi)"\n"+item.provider else ""
    textSize=(prefs.getInt("size",18)-2).coerceIn(13,20).toFloat()
    minHeight=dp(52)
    gravity=Gravity.CENTER_VERTICAL
    setPadding(dp(10),dp(10),dp(6),dp(10))
    paintCell(this,i==index)
   }
  }
 }
 rail.setSelection(index)
 rail.setOnItemClickListener{_,_,i,_->
  selectedShelf=data[i]
  page=0
  refresh()
 }
}

fun Main.tab(label:String,action:()->Unit)=button(label,action).apply{
 setTextColor(Color.WHITE)
 background=card()
 minWidth=0
 minimumWidth=0
 setPadding(dp(15),0,dp(15),0)
 layoutParams=LinearLayout.LayoutParams(-2,dp(42)).apply{marginEnd=dp(5)}
}
