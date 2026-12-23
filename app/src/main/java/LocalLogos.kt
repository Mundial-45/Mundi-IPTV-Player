package com.mundi.iptvplayer

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as Documents

internal const val LOGO_TREE=85
internal fun logoStem(name:String):String?{
 if(name.substringAfterLast('.',"").lowercase() !in setOf("png","jpg","jpeg","webp"))return null
 return name.substringBeforeLast('.').trim().lowercase().takeIf{it.isNotBlank()}
}

internal class LocalLogos(private val host:Main){
 private var loaded:String?=null
 private val files=HashMap<String,Uri>()
 @Synchronized fun find(epg:String,title:String):Uri?{
  val folder=host.prefs.getString("logoTree",null)?:return null
  if(loaded!=folder){
   files.clear()
   loaded=folder
   val tree=Uri.parse(folder)
   val children=Documents.buildChildDocumentsUriUsingTree(tree,Documents.getTreeDocumentId(tree))
   val columns=arrayOf(Documents.Document.COLUMN_DISPLAY_NAME,Documents.Document.COLUMN_DOCUMENT_ID)
   host.contentResolver.query(children,columns,null,null,null)?.use{c->
    while(c.moveToNext() && files.size<10000){
     val stem=logoStem(c.getString(0).orEmpty())?:continue
     files[stem]=Documents.buildDocumentUriUsingTree(tree,c.getString(1))
    }
   }
  }
  return files[epg.trim().lowercase()]?:files[title.trim().lowercase()]
 }
}

internal fun Main.pickLogoTree(){
 runCatching{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),LOGO_TREE)}
  .onFailure{message(w[22])}
}
internal fun Main.useLogoTree(tree:Uri){
 try{
  contentResolver.takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION)
  prefs.edit().putString("logoTree",tree.toString()).putInt("opt.logos",3).apply()
  logos.resetFolder()
  refresh()
 }catch(_:SecurityException){message(w[22])}
}
