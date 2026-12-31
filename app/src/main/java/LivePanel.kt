package com.mundi.iptvplayer

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.*
import android.widget.*
import kotlinx.coroutines.*

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Main.livePanel(history:Boolean=false){
 if(liveWindow?.isShowing==true)return
 historyDown=history
 clearBanner()
 val reader=(alternative as? ReaderDialog)?.engine?:activeReader
 val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar)
 val narrow=resources.configuration.screenWidthDp<550
 val guide=LiveGuide(this)
 val sheet=box().apply{
  if(history)tag="recent-channels"
  setBackgroundColor(Color.parseColor(catalogPalette().background))
  setPadding(dp(8),dp(10),dp(8),dp(8))
 }
 val header=box(false)
 val title=TextView(this).apply{
  text=w[0]
  textSize=18f
  setTextColor(if(opt("theme")==2)Color.parseColor("#006F59") else mint)
  maxLines=2
  gravity=Gravity.CENTER_VERTICAL
  isFocusable=false
 }
 val close=tab("×"){dialog.dismiss()}.apply{
  contentDescription=getString(android.R.string.cancel)
  tag="live-close"
 }
 header.addView(close,dp(52),dp(48))
 header.addView(title,LinearLayout.LayoutParams(0,-1,1f))
 val groups=tab(w[18]){}.apply{tag="live-groups"}
 if(history)groups.visibility=View.GONE
 if(narrow)sheet.addView(groups,LinearLayout.LayoutParams(-1,dp(44))) else header.addView(groups)
 sheet.addView(header)
 val channels=ListView(this).apply{
  dividerHeight=dp(4)
  tag="live-list"
  bindFocusVisibility()
 }
 sheet.addView(channels,LinearLayout.LayoutParams(-1,0,1f))
 val split=box(false)
 val sidebar=liveSidebar{dialog.dismiss()}
 split.addView(sidebar,LinearLayout.LayoutParams(dp(66),-1))
 split.addView(sheet,LinearLayout.LayoutParams(0,-1,if(narrow).44f else .39f))
 split.addView(guide.view,LinearLayout.LayoutParams(0,-1,if(narrow).56f else .61f))
 dialog.setContentView(split)
 dialog.window?.apply{
  setWindowAnimations(0)
  setBackgroundDrawable(ColorDrawable(0xff081321.toInt()))
  clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
  setLayout(-1,-1)
 }
 dialog.setCanceledOnTouchOutside(true)
 var job:Job?=null
 var all=emptyList<Shelf>()
 var group:Shelf?=null
 var choosing=false
 fun livePane()=when{
  sidebar.hasFocus()->NavPane.SIDEBAR
  close.hasFocus() || groups.hasFocus()->NavPane.HEADER
  channels.hasFocus()->if(choosing)NavPane.CATEGORIES else NavPane.CHANNELS
  guide.view.hasFocus() || guide.view.findFocus()!=null->NavPane.GUIDE
  else->NavPane.NONE
 }
 fun restoreLiveFocus(){
  when(livePanelRestorePane(choosing,channels.count>0)){
   NavPane.CATEGORIES,NavPane.CHANNELS->if(channels.count>0){
    channels.requestFocus()
    channels.markFocusVisible()
   }else if(!history)groups.requestFocus() else close.requestFocus()
   else->close.requestFocus()
  }
 }
 fun rows(labels:List<String>,selected:Int,entries:List<Row> = emptyList(),action:(Int)->Unit){
  channels.onItemSelectedListener=null
  channels.onItemLongClickListener=null
  channels.adapter=object:ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){
   override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
    val cell=recycled as? ChannelCard?:ChannelCard(this@livePanel)
    val entry=entries.getOrNull(i)
    val begin=entry?.get(7)?.toLongOrNull()
    val finish=entry?.get(8)?.toLongOrNull()
    var subtitle=entry?.let{cleanEpg(it[6]).ifBlank{tr("Sin programación|No guide data|Programme indisponible|لا توجد بيانات")}}.orEmpty()
    val progress=if(begin!=null && finish!=null && finish>begin){
     val shift=corrections[opt("shift")]*60000L
     val fmt=java.text.SimpleDateFormat(if(opt("clock")==0)"HH:mm" else "hh:mm a",java.util.Locale.getDefault())
     subtitle=timeMark()+fmt.format(java.util.Date(begin+shift))+" – "+fmt.format(java.util.Date(finish+shift))+"   "+subtitle
     ((guideTime()-begin)*1000/(finish-begin)).toInt().coerceIn(0,1000)
    }else null
    cell.bind(logoId(entry?.get(0),entry?.get(1)),labels[i],subtitle,progress,entries.isEmpty())
    cell.background=card(i==selected)
    cell.isActivated=channels.hasFocus()
    return cell
   }
  }
  channels.setOnItemClickListener{_,_,i,_->action(i)}
  channels.requestFocus()
  val bound=channels.adapter
  channels.post{
   if(dialog.isShowing && channels.adapter===bound && !sidebar.hasFocus() && !guide.view.hasFocus()){
    channels.requestFocus()
    channels.markFocusVisible()
   }
  }
  channels.centerSelection(selected.coerceAtLeast(0))
  channels.markFocusVisible()
 }
 fun load(next:Shelf?){
  job?.cancel()
  choosing=false
  sidebar.visibility=View.GONE
  job=scope.launch{
   val data=withContext(Dispatchers.IO){
    if(all.isEmpty())all=db.shelves(false,limitSql(),enabled("mergeGroups"))
    val playing=db.rows("SELECT src,genre FROM media WHERE id=?",current).firstOrNull()
    val chosen=next?:all.firstOrNull{it.matches(playing?.get(0),playing?.get(1))}
     ?:all.firstOrNull{it.source==playing?.get(0)}?:all.firstOrNull()
    val order=sortOrder(opt("sort"))
    val now=guideTime()
    val filter=if(history)"m.seen>0" else chosen?.condition?:"0"
    val sort=if(history)"m.seen DESC,m.id DESC LIMIT 50" else "CASE WHEN s.alphabetic=1 THEN m.title END COLLATE NOCASE,$order,m.id"
    val args=if(history || chosen==null)emptyArray() else chosen.args
    val entries=if(chosen==null)emptyList() else db.rows("""SELECT m.id,m.title,m.channelNo,m.fav,m.src,m.epg,g.title,g.beginAt,g.finish,m.genre,s.label
     FROM media m JOIN sources s ON m.src=s.id LEFT JOIN guide g ON g.rowid=(
     SELECT h.rowid FROM guide h WHERE h.src=m.src AND h.epg=m.epg AND h.epg<>'' AND h.beginAt<=$now AND h.finish>$now ORDER BY h.beginAt DESC LIMIT 1)
     WHERE $filter AND m.movie=0 AND m.hidden=0 AND s.enabled=1 ${limitSql()}
     ORDER BY $sort""",*args)
    chosen to entries
   }
   if(!dialog.isShowing)return@launch
   group=data.first
   val entries=data.second
   title.text=if(history)w[3]+if(entries.isEmpty())" · "+w[41] else "" else group?.let{w[0]+" · "+it.name}?:w[41]
   val active=entries.indexOfFirst{it[0]==current}.coerceAtLeast(0)
   rows(entries.mapIndexed{i,r->(if(r[3]=="1")"★ " else "")+r[2].ifBlank{(i+1).toString()}+"   "+channelLabel(r[1],r[10],opt("providerName"))},active,entries){i->
    val id=entries[i][0]
    if(id==current)dialog.dismiss()
    if(id==current && retryChannel!=null)retryChannel?.invoke()
    else if(id==current){
     val parent=(alternative?.window?.findViewById<FrameLayout>(android.R.id.content)?.getChildAt(0) as? FrameLayout)?:video.parent as FrameLayout
     channelBanner(parent,id)
    }else{
     mode=0
     selectedShelf=if(history)all.firstOrNull{it.matches(entries[i][4],entries[i][9])} else group
     page=if(history)0 else i/shelfSizes[opt("page")]
     play(id,forcedEngine=reader)
     dialog.dismiss()
     refresh()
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
   sidebar.visibility=View.VISIBLE
   title.text=w[18]
   rows(all.map{if(it.provider.isBlank())it.name else it.provider+" · "+it.name},all.indexOf(group)){load(all[it])}
  }
 }
 dialog.setOnKeyListener{_,code,event->
  if(sidebar.hasFocus()){
   if(code==KeyEvent.KEYCODE_BACK || code==catalogEndKey()){
    if(event.action==KeyEvent.ACTION_UP && !event.isCanceled)restoreLiveFocus()
    return@setOnKeyListener true
   }
   return@setOnKeyListener code==catalogStartKey()
  }
  if(history && event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0 && code!=KeyEvent.KEYCODE_DPAD_DOWN && buttonIndex(code)!=9)historyDown=false
  if(history && code in listOf(KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_CHANNEL_UP,KeyEvent.KEYCODE_CHANNEL_DOWN)){
   if(event.action==KeyEvent.ACTION_UP && !event.isCanceled){
    dialog.dismiss()
    zap(if(code==KeyEvent.KEYCODE_DPAD_LEFT || code==KeyEvent.KEYCODE_CHANNEL_DOWN)-1 else 1,reader)
   }
   true
  }else if(code==KeyEvent.KEYCODE_BACK && guide.listHasFocus()){
   if(event.action==KeyEvent.ACTION_UP){guide.leaveList();restoreLiveFocus()}
   true
  }else if(code==KeyEvent.KEYCODE_BACK && !history && all.isNotEmpty()){
   if(event.action==KeyEvent.ACTION_UP && !event.isCanceled){if(choosing)dialog.dismiss() else groups.performClick()}
   true
  }else if(event.action==KeyEvent.ACTION_DOWN && code in listOf(KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN)){
   val pane=livePane()
   if(pane==NavPane.NONE){
    restoreLiveFocus()
    return@setOnKeyListener true
   }
   if(pane==NavPane.GUIDE){
    if(code==catalogStartKey() || code==KeyEvent.KEYCODE_BACK){
     guide.leaveList()
     restoreLiveFocus()
    }
    return@setOnKeyListener true
   }
   if((code==KeyEvent.KEYCODE_DPAD_UP || code==KeyEvent.KEYCODE_DPAD_DOWN) && pane in listOf(NavPane.CHANNELS,NavPane.CATEGORIES)){
    val wrap=wrapTarget(channels.selectedItemPosition,if(code==KeyEvent.KEYCODE_DPAD_DOWN)1 else -1,channels.count)
    if(wrap!=null){
     channels.setSelection(wrap)
     channels.post{channels.setSelection(wrap);channels.markFocusVisible()}
     return@setOnKeyListener true
    }
   }
   val start=code==catalogStartKey()
   val end=code==catalogEndKey()
   if(event.repeatCount==0 && (start || end)){
    when(livePanelHorizontalTarget(pane,start,choosing,history)){
     NavPane.SIDEBAR->{
      (sidebar.getChildAt(0) as LinearLayout).getChildAt(0)?.requestFocus()
      true
     }
     NavPane.CATEGORIES->{
      if(!choosing)groups.performClick()
      true
     }
     NavPane.CHANNELS->{
      if(choosing)load(group)
      true
     }
     NavPane.GUIDE->{
      if(pane==NavPane.CHANNELS)guide.enterList()
      true
     }
     else->if(end && pane==NavPane.CHANNELS)true else false
    }
   }else if(code==KeyEvent.KEYCODE_DPAD_UP && pane in listOf(NavPane.CHANNELS,NavPane.CATEGORIES) && channels.selectedItemPosition<=0){
    if(event.repeatCount==0){
     if(!history && groups.visibility==View.VISIBLE)groups.requestFocus() else close.requestFocus()
    }
    true
   }else if(code==KeyEvent.KEYCODE_DPAD_DOWN && pane==NavPane.HEADER){
    if(event.repeatCount==0)restoreLiveFocus()
    true
   }else false
  }else false
 }
 dialog.setOnDismissListener{job?.cancel();guide.close();if(liveWindow===dialog)liveWindow=null}
 liveWindow=dialog
 video.hideController()
 video.blockDpadFocus()
 dialog.show()
 load(null)
}
