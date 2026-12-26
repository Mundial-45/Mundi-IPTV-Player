package com.mundi.iptvplayer

import java.io.File
import kotlin.math.roundToInt

internal const val LOGO_CACHE_FOLDER="logos"
internal const val LOGO_THUMB_MAX=96

internal fun persistentLogoDir(filesDir:File)=File(filesDir,LOGO_CACHE_FOLDER)
internal fun legacyLogoDir(cacheDir:File)=File(cacheDir,LOGO_CACHE_FOLDER)

/** Fit a logo inside [maxSide] while keeping aspect ratio. Already-small images stay unchanged. */
internal fun logoThumbSize(srcW:Int,srcH:Int,maxSide:Int=LOGO_THUMB_MAX):IntArray{
 val width=srcW.coerceAtLeast(1)
 val height=srcH.coerceAtLeast(1)
 val longest=maxOf(width,height)
 if(longest<=maxSide)return intArrayOf(width,height)
 val scale=maxSide.toFloat()/longest
 return intArrayOf((width*scale).roundToInt().coerceAtLeast(1),(height*scale).roundToInt().coerceAtLeast(1))
}

/** Copy leftover cacheDir logos into filesDir, then drop the purgeable folder. */
internal fun migrateLogoCache(legacy:File,persistent:File){
 persistent.mkdirs()
 if(!legacy.isDirectory)return
 legacy.listFiles()?.forEach{file->
  if(!file.isFile)return@forEach
  val target=File(persistent,file.name)
  if(!target.exists())runCatching{file.copyTo(target,overwrite=false)}
 }
 runCatching{legacy.deleteRecursively()}
}
