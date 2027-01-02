@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mundi.iptvplayer

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.*
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

// The channel and group lists and the menu of one row.
internal fun Main.refresh(){
 updateModules()
 logos.noteGuideStamp(prefs.getLong("xmlStamp",0L))
 fetching?.cancel()
 val pane=if(panel.isShown)catalogPane() else NavPane.CHANNELS
 val tabIndex=tabs.findFocusedTabIndex()
 fetching=scope.launch{
  val flat=enabled("plain")
  val shelves=if(mode in 0..1 && !flat)withContext(Dispatchers.IO){db.shelves(mode==1,limitSql(),enabled("mergeGroups"))}else emptyList()
  showShelves(shelves)
  val grouped=groupedCatalog(mode,flat,shelves.size)
  if(categoriesOnly(grouped,catalogInside)){
   if(list.visibility==View.VISIBLE && items.isNotEmpty() && pane==NavPane.CHANNELS){
    rememberedChannel=items.getOrNull(list.selectedItemPosition)?.firstOrNull()
    rememberedGroup=selectedShelf
    rememberedPage=page
   }
   items=emptyList()
   list.adapter=null
   list.visibility=View.GONE
   rail.visibility=View.VISIBLE
   catalogGuide.close()
   catalogGuide.view.visibility=View.GONE
   status.maxLines=1
   status.ellipsize=android.text.TextUtils.TruncateAt.END
   status.text="◉  Mundi   ·   "+w[mode]+"   ·   "+w[18]
   stylePanel()
   overlay()
   applyCatalogCardWidths()
   if(panel.isShown)focusGroup()
   return@launch
  }
  list.visibility=View.VISIBLE
  if(grouped)rail.visibility=View.GONE
  val shelf=selectedShelf
  val filter=when(mode){
   0,1->if(flat)"movie=$mode" else "movie=$mode AND ${shelf?.condition?:"0"}";2->"fav=1";3->"seen>0";42->"movie=1 AND pos>0"
   4->"(m.title LIKE ? OR genre LIKE ? OR EXISTS(SELECT 1 FROM guide g WHERE g.src=m.src AND g.epg=m.epg AND g.title LIKE ?))"
   18->"genre=?";else->"1"
  }
  val args=when(mode){0,1->if(flat)emptyArray() else shelf?.args?:emptyArray();4->Array(3){"%$search%"};18->arrayOf(genre);else->emptyArray()}
  stylePanel()
  overlay()
  val cards=opt("cards")
  val cols=when{
   cards in 1..3->1
   cards>=4->(resources.configuration.screenWidthDp/listOf(320,230,180,140,110)[cards-4]).coerceIn(1,10)
   opt("grid")==10->(resources.configuration.screenWidthDp/260).coerceIn(1,10)
   else->1+opt("grid")
  }
  list.numColumns=cols
  val spaced=enabled("gap")
  rail.dividerHeight=dp(if(spaced)5 else 3)
  list.horizontalSpacing=if(spaced)dp(6) else 0
  val size=shelfSizes[opt("page")]
  val now=guideTime()
  val order=if(mode==3 || mode==42)"seen DESC" else (if(enabled("favFirst"))"fav DESC," else "")+"CASE WHEN s.alphabetic=1 THEN m.title END COLLATE NOCASE,"+sortOrder(opt("sort"))
  val fold=if(enabled("unique"))"GROUP BY m.title COLLATE NOCASE HAVING m.id=min(m.id)" else ""
  val upcoming=1+opt("upcoming")
  val localIp=if(enabled("showIp"))withContext(Dispatchers.IO){localAddress()} else ""
  val data=withContext(Dispatchers.IO){db.rows("""SELECT m.id,m.title,genre,fav,m.src,m.epg,
   activeGuide.title,label,channelNo,
   (SELECT group_concat(title,' → ') FROM (SELECT title FROM guide g WHERE g.src=m.src AND g.epg=m.epg AND beginAt>$now ORDER BY beginAt LIMIT $upcoming)),activeGuide.beginAt,activeGuide.finish
   FROM media m JOIN sources s ON m.src=s.id LEFT JOIN guide activeGuide ON activeGuide.rowid=(
    SELECT h.rowid FROM guide h WHERE h.src=m.src AND h.epg=m.epg AND h.epg<>'' AND h.beginAt<=$now AND h.finish>$now ORDER BY h.beginAt DESC LIMIT 1)
   WHERE enabled=1 AND hidden=${if(mode==17)1 else 0} AND $filter ${limitSql()}
   $fold ORDER BY $order,m.id LIMIT ${size+1} OFFSET ${page*size}""",*args)}
  val itemsBefore=items
  items=data.take(size)
  val compact=cols==1 && (cards in 2..3 || (cards==0 && prefs.getInt("opt.compact",1)==1))
  val byPosition=enabled("position") || (mode==2 && prefs.getInt("opt.favNumbers",0)==1)
  val affix=prefs.getString("renameAffix","").orEmpty()
  val timeFormat=java.text.SimpleDateFormat(if(opt("clock")==0)"HH:mm" else "hh:mm a",uiLocale())
  val shift=corrections[opt("shift")]*60000L
  val labels=items.mapIndexed{i,row->
   val num=if(enabled("numbers"))row[8].takeUnless{byPosition}.orEmpty().ifEmpty{(page*size+i+1).toString()}+"   " else ""
   val extra=buildList{
    if(shelf==null && enabled("groups"))add(row[2])
    val range=if(mode==0 && row[10].isNotBlank())timeFormat.format(java.util.Date(row[10].toLong()+shift))+" – "+timeFormat.format(java.util.Date(row[11].toLong()+shift))+"   " else ""
    if(enabled("now"))add(range+cleanEpg(row[6]).ifBlank{if(enabled("missing"))"— XMLTV" else ""})
    if(enabled("next") && row[9].isNotEmpty())add("→ "+cleanEpg(row[9]))
    if((shelf==null || shelf.source=="0") && enabled("sources") && opt("providerName")==0)add(row[7])
   }.filter(String::isNotEmpty)
   val title=trimChannel(if(enabled("noCountry"))stripCountry(row[1]) else row[1],affix)
   num+(if(row[3]=="1")"★  " else "")+channelLabel(title,row[7],opt("providerName"))+if(extra.isEmpty() || !enabled("description"))"" else "\n"+timeMark()+extra.joinToString("  ·  ")
  }.toMutableList()
  if(enabled("animation"))list.startAnimation(android.view.animation.AlphaAnimation(.45f,1f).apply{duration=150})
  if(page>0) labels.add("‹ "+w[19])
  if(data.size>size) labels.add(w[20]+" ›")
  status.maxLines=1
  status.ellipsize=android.text.TextUtils.TruncateAt.END
  status.setPadding(0,0,0,dp(8))
  status.text="◉  Mundi  $localIp /   "+w[mode]+"   ·   "+if(labels.isEmpty())w[41] else
   (shelf?.name?.plus("   ") ?: "")+if(page>0 || data.size>size)"  "+(page+1) else ""
  val focusId=itemsBefore.getOrNull(list.selectedItemPosition)?.firstOrNull()?:rememberedChannel?.takeIf{catalogInside && shelf==rememberedGroup}?:current
  list.verticalSpacing=dp(if(spaced && !compact)5 else 3)
  list.adapter=object:ArrayAdapter<String>(this@refresh,android.R.layout.simple_list_item_1,labels){
   override fun getView(i:Int,v:View?,parent:ViewGroup):View{
    val entry=items.getOrNull(i)
    val cell=v as? ChannelCard?:ChannelCard(this@refresh)
    val line=labels.getOrNull(i)?:return View(this@refresh)
    val begin=entry?.get(10)?.toLongOrNull()
    val end=entry?.get(11)?.toLongOrNull()
    val progress=if(mode==0 && enabled("now") && begin!=null && end!=null && end>begin)
     ((now-begin)*1000/(end-begin)).toInt().coerceIn(0,1000) else null
    cell.bind(logoId(entry?.get(0),entry?.get(1)),line.substringBefore('\n'),line.substringAfter('\n',""),progress,
     pad=dp(if(cards==3)1 else if(compact)3 else listOf(3,10,17)[opt("density")]))
    cell.background=card(entry?.get(0)==current)
    cell.isActivated=list.hasFocus()
    return cell
   }
  }
  logos.warm(items.map{it[0]})
  applyCatalogCardWidths()
  if(items.isNotEmpty() && panel.isShown){
   val restored=items.indexOfFirst{it[0]==focusId}
   if(restored>=0)list.centerSelection(restored)
   val paneNow=catalogPane()
   val restore=when{
    catalogInside && pane==NavPane.CATEGORIES->NavPane.CHANNELS
    !catalogInside && pane==NavPane.CHANNELS && rail.count>0->NavPane.CATEGORIES
    paneNow==NavPane.NONE || paneNow==NavPane.GUIDE->pane
    else->paneNow
   }
   restoreCatalogFocus(restore,tabIndex)
   updateGuide(restored.coerceAtLeast(0))
  }else{
   if(panel.isShown){
    val paneNow=catalogPane()
    restoreCatalogFocus(if(paneNow==NavPane.NONE || paneNow==NavPane.GUIDE)pane else paneNow,tabIndex)
   }
   updateGuide()
  }
 }
}
internal fun Main.context(row:Row){
 val id=row[0]
 // Channels are hidden in the M3U list itself, so that entry (3) is not offered.
 val labels=listOf("★ "+w[2],w[7],w[15],if(mode==17)w[9]+" ↩" else w[16],w[37],w[49]+" XMLTV",numberTitle,categoryTitle,numberTitle+" ↺",lockChannel,lockGenre,androidLabel,vlcLabel,engineTitle,guideTimeTitle,guideSourceTitle)
 val shown=labels.indices.filter{it!=3}
 menu(row[1],shown.map{labels[it]}){picked->
  when(val it=shown[picked]){
   14->chooseGuideShift(id)
   15->chooseGuideSource(id)
   0->work{db.exec("UPDATE media SET fav=1-fav WHERE id=?",id)}
   1->guide(row)
   11->androidPlayback(id)
   12->vlcPlayback(id)
   13->chooseEngine(id)
   9,10->toggleLock(row,it==10)
   6->form(numberTitle,listOf("1 – 99999")){fields->
    val n=fields[0].toIntOrNull()
    if(n==null || n !in 1..99999)message(w[22])
    else work{db.exec("UPDATE media SET channelNo=? WHERE id=?",n,id)}
   }
   7->form(categoryTitle,listOf(categoryTitle)){fields->work{db.exec("UPDATE media SET genre=?,customGenre=1 WHERE id=?",fields[0],id)}}
   8->work{db.exec("UPDATE media SET channelNo=NULL WHERE id=?",id)}
   2->form(w[15],listOf(w[11])){work{db.exec("UPDATE media SET title=? WHERE id=?",it[0],id)}}
   5->form(w[49],listOf("tvg-id")){work{
    db.exec("UPDATE media SET epg=?,customEpg=1 WHERE id=?",it[0],id)
    val src=db.rows("SELECT src FROM media WHERE id=?",id).single()[0]
    // Only listed channels are stored, so a new id needs its programmes loaded.
    if(it[0].isNotBlank() && db.hasGuide(src) && db.rows("SELECT 1 FROM guide WHERE src=? AND epg=? LIMIT 1",src,it[0]).isEmpty())db.reloadGuides(src)
   }}
   4->scope.launch{
    if(restricted()){message("🔒");return@launch}
    val url=withContext(Dispatchers.IO){db.open(db.rows("SELECT addr FROM media WHERE id=?",id).first()[0])}
    runCatching{startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url),"video/*"),w[37]))}.onFailure{message(w[22])}
   }
  }
 }
}
