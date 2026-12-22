package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.*
import android.widget.*
import kotlinx.coroutines.*

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.livePanel(){
 if(liveWindow?.isShowing==true)return
 clearBanner()
 val reader=(alternative as? ReaderDialog)?.engine?:activeReader
 val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar)
 val narrow=resources.configuration.screenWidthDp<550
 val guide=LiveGuide(this)
 val sheet=box().apply{
  setBackgroundColor(0xff081321.toInt())
  setPadding(dp(8),dp(10),dp(8),dp(8))
 }
 val header=box(false)
 val title=TextView(this).apply{
  text=w[0]
  textSize=18f
  setTextColor(mint)
  maxLines=2
  gravity=Gravity.CENTER_VERTICAL
 }
 header.addView(tab("×"){dialog.dismiss()}.apply{contentDescription=getString(android.R.string.cancel)},dp(52),dp(48))
 header.addView(title,LinearLayout.LayoutParams(0,-1,1f))
 val groups=tab(w[18]){}
 if(narrow)sheet.addView(groups,LinearLayout.LayoutParams(-1,dp(44))) else header.addView(groups)
 sheet.addView(header)
 val channels=ListView(this).apply{dividerHeight=dp(1);tag="live-list"}
 sheet.addView(channels,LinearLayout.LayoutParams(-1,0,1f))
 val split=box(false)
 split.addView(sheet,LinearLayout.LayoutParams(0,-1,if(narrow).44f else .39f))
 split.addView(guide.view,LinearLayout.LayoutParams(0,-1,if(narrow).56f else .61f))
 dialog.setContentView(split)
 dialog.window?.apply{
  setBackgroundDrawable(ColorDrawable(0xff081321.toInt()))
  clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
  setLayout(-1,-1)
 }
 dialog.setCanceledOnTouchOutside(true)
 var job:Job?=null
 var all=emptyList<Shelf>()
 var group:Shelf?=null
 var choosing=false
 fun rows(labels:List<String>,selected:Int,entries:List<Row> = emptyList(),action:(Int)->Unit){
  channels.onItemSelectedListener=null
  channels.onItemLongClickListener=null
  channels.adapter=object:ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){
   override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
    val cell=(recycled as? LinearLayout)?:box().apply{
     gravity=Gravity.CENTER_VERTICAL
     setPadding(dp(10),dp(4),dp(8),dp(4))
     repeat(2){addView(TextView(this@livePanel).apply{
      ellipsize=android.text.TextUtils.TruncateAt.END
      includeFontPadding=false
     },-1,-2)}
    }
    val name=cell.getChildAt(0) as TextView
    val program=cell.getChildAt(1) as TextView
    name.text=labels[i]
    name.maxLines=if(entries.isEmpty())2 else 1
    program.maxLines=1
    program.text=entries.getOrNull(i)?.get(6)?.ifBlank{tr("Sin programación|No guide data|Programme indisponible|لا توجد بيانات")}
    program.visibility=if(entries.isEmpty())View.GONE else View.VISIBLE
    program.setTextColor(0xffd0e6ff.toInt())
    program.textSize=prefs.getInt("size",16)*.82f
    name.setTextColor(Color.WHITE)
    name.textSize=prefs.getInt("size",16).toFloat()
    cell.minimumHeight=dp(48)
    cell.background=card(i==selected)
    if(i!=selected)cell.background.setTintList(android.content.res.ColorStateList(
     arrayOf(intArrayOf(android.R.attr.state_selected),intArrayOf(android.R.attr.state_pressed),intArrayOf()),
     intArrayOf(0xff1762ab.toInt(),0xff08726a.toInt(),0x35081421)))
    return cell
   }
  }
  channels.setOnItemClickListener{_,_,i,_->action(i)}
  channels.requestFocus()
  channels.setSelection(selected.coerceAtLeast(0))
 }
 fun load(next:Shelf?){
  job?.cancel()
  choosing=false
  job=scope.launch{
   val data=withContext(Dispatchers.IO){
    if(all.isEmpty())all=db.shelves(false,limitSql())
    val playing=db.rows("SELECT src,genre FROM media WHERE id=?",current).firstOrNull()
    val chosen=next?:all.firstOrNull{it.source==playing?.get(0) && it.category==playing.get(1)}
     ?:all.firstOrNull{it.source==playing?.get(0)}?:all.firstOrNull()
    val order=sortOrder(opt("sort"))
    val now=guideTime()
    val entries=if(chosen==null)emptyList() else db.rows("""SELECT m.id,m.title,m.channelNo,m.fav,m.src,m.epg,
     (SELECT g.title FROM guide g WHERE g.src=m.src AND g.epg=m.epg AND g.epg<>'' AND g.beginAt<=$now AND g.finish>$now ORDER BY g.beginAt DESC LIMIT 1)
     FROM media m JOIN sources s ON m.src=s.id
     WHERE m.src=? AND (s.flatList=1 OR m.genre=?) AND m.movie=0 AND m.hidden=0 AND s.enabled=1 ${limitSql()}
     ORDER BY CASE WHEN s.alphabetic=1 THEN m.title END COLLATE NOCASE,$order,m.id""",chosen.source,chosen.category)
    chosen to entries
   }
   if(!dialog.isShowing)return@launch
   group=data.first
   val entries=data.second
   title.text=group?.let{w[0]+" · "+it.name}?:w[41]
   val active=entries.indexOfFirst{it[0]==current}.coerceAtLeast(0)
   rows(entries.mapIndexed{i,r->(if(r[3]=="1")"★ " else "")+r[2].ifBlank{(i+1).toString()}+"   "+r[1]},active,entries){i->
    val id=entries[i][0]
    dialog.dismiss()
    if(id==current){
     val parent=(alternative?.window?.findViewById<FrameLayout>(android.R.id.content)?.getChildAt(0) as? FrameLayout)?:video.parent as FrameLayout
     channelBanner(parent,id)
    }else{
     mode=0
     selectedShelf=group
     page=i/shelfSizes[opt("page")]
     refresh()
     play(id,forcedEngine=reader)
    }
   }
   guide.show(entries.getOrNull(active))
   channels.setOnItemLongClickListener{_,_,i,_->guide.show(entries.getOrNull(i));true}
   channels.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
    override fun onItemSelected(parent:AdapterView<*>?,v:View?,i:Int,id:Long){guide.show(entries.getOrNull(i))}
    override fun onNothingSelected(parent:AdapterView<*>?){}
   }
  }
 }
 groups.setOnClickListener{
  if(choosing)load(group)
  else if(all.isNotEmpty()){
   job?.cancel()
   choosing=true
   title.text=w[18]
   rows(all.map{it.provider+" · "+it.name},all.indexOf(group)){load(all[it])}
  }
 }
 dialog.setOnKeyListener{_,code,event->
  if(code==KeyEvent.KEYCODE_BACK && choosing){
   if(event.action==KeyEvent.ACTION_UP)load(group)
   true
  }else if(code==KeyEvent.KEYCODE_DPAD_LEFT && channels.hasFocus()){
   if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0)groups.performClick()
   true
  }else false
 }
 dialog.setOnDismissListener{job?.cancel();guide.close();if(liveWindow===dialog)liveWindow=null}
 liveWindow=dialog
 video.hideController()
 dialog.show()
 load(null)
}
