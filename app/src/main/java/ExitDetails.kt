package com.mundi.iptvplayer

import android.app.ActivityManager
import android.content.Context
import android.os.Build

// Keep only exception types and code locations. Messages can contain private stream URLs.
internal fun crashLocation(error:Throwable):String=buildString{
 append("v").append(BuildConfig.VERSION_NAME)
 generateSequence(error){it.cause}.take(4).forEach{cause->
  append("\n").append(cause.javaClass.simpleName)
  cause.stackTrace.filterIndexed{i,f->i==0 || f.className.startsWith("com.mundi.iptvplayer.")}.take(5).forEach{
   append("\n").append(it.className.substringAfterLast('.')).append('.').append(it.methodName).append(':').append(it.lineNumber)
  }
 }
}.take(1200)

internal fun Context.recordLastCrash(){
 val previous=Thread.getDefaultUncaughtExceptionHandler()?:return
 val file=noBackupFilesDir.resolve("last-crash.txt")
 Thread.setDefaultUncaughtExceptionHandler{thread,error->
  try{runCatching{file.writeText(crashLocation(error))}}
  finally{previous.uncaughtException(thread,error)}
 }
}

internal fun Context.exitDetails():String=buildList{
 if(Build.VERSION.SDK_INT>=30)runCatching{
  val exit=getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(packageName,0,8)
   .firstOrNull{it.reason in 4..6}
  if(exit!=null)add("Android · "+java.util.Date(exit.timestamp)+" · "+when(exit.reason){4->"JVM";5->"Native";else->"ANR"})
 }
 runCatching{
  val file=noBackupFilesDir.resolve("last-crash.txt")
  if(file.isFile)add(java.util.Date(file.lastModified()).toString()+" · "+file.readText())
 }
}.joinToString("\n")
