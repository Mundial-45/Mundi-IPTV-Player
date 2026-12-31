package com.mundi.iptvplayer

import android.content.Context
import java.io.File

/**
 * A short record of failures kept on the device, shown under Diagnostics.
 * Only fixed codes, class names and cleaned channel names: never addresses, accounts or passwords,
 * and never the message of an exception, which often carries them.
 */
internal object ErrorLog{
 private const val LIMIT=150
 private var file:File?=null
 private var last=""

 fun init(context:Context){
  if(file!=null)return
  file=File(context.applicationContext.filesDir,"errors.log")
  val next=Thread.getDefaultUncaughtExceptionHandler()
  Thread.setDefaultUncaughtExceptionHandler{thread,error->
   val where=error.stackTrace.take(4).joinToString(" < "){it.className.substringAfterLast('.')+"."+it.methodName+":"+it.lineNumber}
   add("CIERRE",cause(error),where)
   next?.uncaughtException(thread,error)
  }
 }

 @Synchronized fun add(area:String,vararg facts:String){
  val target=file?:return
  val text=(listOf(area)+facts.filter{it.isNotBlank()}).joinToString(" · ")
  // A reader that retries in a loop must not push everything else out.
  if(text==last)return
  last=text
  runCatching{
   val time=java.text.SimpleDateFormat("dd/MM HH:mm:ss",java.util.Locale.ROOT).format(java.util.Date())
   val kept=if(target.exists())target.readLines().takeLast(LIMIT-1) else emptyList()
   target.writeText((kept+"$time · $text").joinToString("\n"))
  }
 }

 @Synchronized fun read():String=runCatching{file!!.readLines().asReversed().joinToString("\n")}.getOrDefault("")

 @Synchronized fun clear(){last="";runCatching{file?.delete()}}

 fun cause(error:Throwable)=generateSequence(error){it.cause}.take(4).joinToString(" ← "){it.javaClass.simpleName}
}

/** A channel name without anything that looks like an address or an account. */
internal fun cleanLabel(text:String):String{
 val words=text.split(Regex("\\s+")).filterNot{
  "://" in it || "@" in it || "=" in it || "/" in it || Regex("""[\w-]+\.[\w-]+\.\w+|\d{1,3}(\.\d{1,3}){3}|\w+\.(com|net|org|tv|me|io|fr|es|ma|xyz)\b""",RegexOption.IGNORE_CASE).containsMatchIn(it)
 }
 return words.joinToString(" ").trim().take(40)
}

internal fun streamKind(link:String)=when{
 hlsHint(link)->"HLS"
 tsHint(link) || link.contains("output=ts",true) || link.contains("extension=ts",true)->"TS"
 else->"otro"
}
