package com.mundi.iptvplayer

import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView

internal fun View.blockDpadFocus(){
 isFocusable=false
 isFocusableInTouchMode=false
 if(this is ViewGroup)descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
}

internal fun View.keepClicksWithoutDpadFocus(){
 isClickable=true
 isFocusable=false
 isFocusableInTouchMode=false
}

internal fun View.allowChildFocusOnly(){
 isFocusable=false
 isFocusableInTouchMode=false
 if(this is ViewGroup)descendantFocusability=ViewGroup.FOCUS_AFTER_DESCENDANTS
}

internal fun AbsListView.keepListFocus(){
 isFocusable=true
 isFocusableInTouchMode=false
 descendantFocusability=ViewGroup.FOCUS_BLOCK_DESCENDANTS
}

internal fun AbsListView.markFocusVisible(){
 val active=hasFocus()
 for(i in 0 until childCount){
  val child=getChildAt(i)
  if(child.isActivated!=active)child.isActivated=active
 }
}

internal fun AbsListView.bindFocusVisibility(){
 keepListFocus()
 setOnFocusChangeListener{_,_->markFocusVisible()}
}

internal fun ViewGroup.findFocusedTabIndex():Int{
 for(i in 0 until childCount)if(getChildAt(i).hasFocus())return i
 return -1
}

internal fun ViewGroup.focusVisibleTab(preferred:Int=0):Boolean{
 val start=preferred.coerceIn(0,(childCount-1).coerceAtLeast(0))
 val order=(start until childCount)+(0 until start)
 for(i in order){
  val child=getChildAt(i)
  if(child.visibility==View.VISIBLE && child.isEnabled && child.isFocusable){
   child.requestFocus()
   return child.hasFocus()
  }
 }
 return false
}

internal fun Main.catalogPane()=when{
 tabs.findFocus()!=null->NavPane.SIDEBAR
 rail.hasFocus()->NavPane.CATEGORIES
 list.hasFocus()->NavPane.CHANNELS
 catalogGuide.listHasFocus()->NavPane.GUIDE
 catalogGuide.view.hasFocus() || catalogGuide.view.findFocus()!=null->NavPane.GUIDE
 else->NavPane.NONE
}

internal fun Main.restoreCatalogFocus(pane:NavPane=catalogPane(),tabIndex:Int=tabs.findFocusedTabIndex()){
 val target=restoreNavPane(pane,rail.isShown && rail.count>0,items.isNotEmpty())
 when(target){
  NavPane.SIDEBAR->if(!tabs.focusVisibleTab(tabIndex.coerceAtLeast(0)))list.requestFocus()
  NavPane.CATEGORIES->focusGroup()
  NavPane.GUIDE->if(!catalogGuide.enterList() && items.isNotEmpty()){
   list.requestFocus()
   list.markFocusVisible()
  }else if(rail.isShown && rail.count>0)focusGroup()
  else->{
   if(items.isNotEmpty() && list.isShown){
    list.requestFocus()
    list.markFocusVisible()
    list.post{list.markFocusVisible()}
   }else if(rail.isShown && rail.count>0)focusGroup()
   else tabs.focusVisibleTab(0)
  }
 }
}

internal fun Main.sidebarTowardStart()=resources.configuration.layoutDirection!=View.LAYOUT_DIRECTION_RTL
internal fun Main.catalogStartKey()=if(sidebarTowardStart())android.view.KeyEvent.KEYCODE_DPAD_LEFT else android.view.KeyEvent.KEYCODE_DPAD_RIGHT
internal fun Main.catalogEndKey()=if(sidebarTowardStart())android.view.KeyEvent.KEYCODE_DPAD_RIGHT else android.view.KeyEvent.KEYCODE_DPAD_LEFT

// Restore after layout so font size, grid columns and the guide's width are final.
internal fun AbsListView.centerSelection(position:Int){
 if(position !in 0 until count)return
 val original=adapter
 // In touch mode GridView keeps its selected position at -1. Android's
 // LAYOUT_SPECIFIC then requests row -1 if setSelectionFromTop is used.
 if(this !is android.widget.GridView || !isInTouchMode)setSelection(position)
 val observer=viewTreeObserver
 observer.addOnPreDrawListener(object:android.view.ViewTreeObserver.OnPreDrawListener{
  override fun onPreDraw():Boolean{
   if(observer.isAlive)observer.removeOnPreDrawListener(this)
   else viewTreeObserver.removeOnPreDrawListener(this)
   if(!isShown || adapter!==original || position !in 0 until count)return true
   if(this@centerSelection is android.widget.GridView && (isInTouchMode || selectedItemPosition<0)){
    centerTouchGrid(position,original)
    return true
   }
   val row=getChildAt(position-firstVisiblePosition)
   val top=(height-paddingTop-paddingBottom-(row?.height?:getChildAt(0)?.height?:0)).coerceAtLeast(0)/2
   if(row==null || kotlin.math.abs(row.top-paddingTop-top)>1){
    setSelectionFromTop(position,top)
    return false
   }
   return true
  }
 })
}

private fun android.widget.GridView.centerTouchGrid(position:Int,original:android.widget.ListAdapter?){
 if(!isShown || adapter!==original || position !in 0 until count || childCount==0)return
 val first=getChildAt(0)?:return
 val columns=numColumns.coerceAtLeast(1)
 val row=getChildAt(position-firstVisiblePosition)
 val stride=first.height+verticalSpacing
 val target=row?.top?:first.top+(position/columns-firstVisiblePosition/columns)*stride
 val offset=target-paddingTop-(height-paddingTop-paddingBottom-(row?:first).height)/2
 if(offset==0)return
 val start=firstVisiblePosition
 val y=first.top
 val limit=(height-paddingTop-paddingBottom-1).coerceAtLeast(1)
 scrollListBy(offset.coerceIn(-limit,limit))
 if(row==null && (start!=firstVisiblePosition || y!=getChildAt(0)?.top)){
  postOnAnimation{if(isInTouchMode)centerTouchGrid(position,original)}
 }
}
