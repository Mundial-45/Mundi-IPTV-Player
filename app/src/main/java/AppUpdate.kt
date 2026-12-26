package com.mundi.iptvplayer

import com.google.gson.JsonParser
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

internal const val UPDATE_DIR="updates"
internal const val FULL_APK="app-universal-release.apk"
internal const val LITE_APK="app-lite-release.apk"
internal const val UPDATE_MAX_AGE_MS=24L*60*60*1000
internal const val LATEST_RELEASE_URL="https://api.github.com/repos/Mundial-45/Mundi-IPTV-Player/releases/latest"

data class UpdateAsset(val name:String,val url:String,val size:Long)
data class LatestUpdate(val tag:String,val version:String,val notes:String,val asset:UpdateAsset)

class UpdateException(val issue:UpdateIssue,cause:Throwable?=null):Exception(issue.name,cause)
enum class UpdateIssue { NETWORK,HTTP,PARSE,DRAFT,ASSET,EMPTY,SIZE,CANCELLED,INSTALL }

fun editionAssetName(lite:Boolean=BuildConfig.LITE)=if(lite)LITE_APK else FULL_APK
fun editionLabel(lite:Boolean=BuildConfig.LITE)=if(lite)"Lite" else "Full"
fun installedVersionLabel(version:String=BuildConfig.VERSION_NAME,lite:Boolean=BuildConfig.LITE)="v$version · ${editionLabel(lite)}"

fun normalizeVersion(tag:String?):String?{
 val raw=tag?.trim().orEmpty().removePrefix("v").removePrefix("V")
 if(raw.isEmpty() || !raw.matches(Regex("""[0-9]+(?:\.[0-9]+)*""")))return null
 return raw
}

fun compareVersions(left:String?,right:String?):Int?{
 val a=normalizeVersion(left)?.split('.')?.map{it.toInt()}?:return null
 val b=normalizeVersion(right)?.split('.')?.map{it.toInt()}?:return null
 val n=maxOf(a.size,b.size)
 for(i in 0 until n){
  val delta=(a.getOrElse(i){0}).compareTo(b.getOrElse(i){0})
  if(delta!=0)return delta
 }
 return 0
}

fun isNewerVersion(remote:String?,installed:String?)= (compareVersions(remote,installed)?:0)>0

fun summarizeReleaseNotes(body:String?,limit:Int=480):String{
 val text=body.orEmpty().replace("\r","").trim()
 if(text.length<=limit)return text
 return text.take(limit).trimEnd()+'…'
}

fun formatUpdateSize(bytes:Long):String{
 if(bytes<=0)return "—"
 val mb=bytes/1048576.0
 return if(mb>=10) "${mb.toInt()} MB" else String.format(java.util.Locale.US,"%.1f MB",mb)
}

fun parseLatestRelease(json:String,lite:Boolean=BuildConfig.LITE):LatestUpdate?{
 val root=try{JsonParser.parseString(json).asJsonObject}catch(e:Exception){throw UpdateException(UpdateIssue.PARSE,e)}
 if(root.get("draft")?.asBoolean==true || root.get("prerelease")?.asBoolean==true)return null
 val tag=root.get("tag_name")?.asString.orEmpty()
 val version=normalizeVersion(tag)?:return null
 val wanted=editionAssetName(lite)
 val assets=root.getAsJsonArray("assets")?:return null
 var chosen:UpdateAsset?=null
 for(element in assets){
  val row=element.asJsonObject
  if(row.get("name")?.asString!=wanted)continue
  val url=row.get("browser_download_url")?.asString.orEmpty()
  if(!url.startsWith("https://"))continue
  chosen=UpdateAsset(wanted,url,row.get("size")?.asLong?:0L)
  break
 }
 val asset=chosen?:return null
 return LatestUpdate(if(tag.startsWith("v"))tag else "v$version",version,root.get("body")?.asString.orEmpty(),asset)
}

fun fetchLatestReleaseJson(
 versionName:String=BuildConfig.VERSION_NAME,
 connect:(URL)->HttpURLConnection={it.openConnection() as HttpURLConnection}
):String{
 val connection=connect(URL(LATEST_RELEASE_URL))
 try{
  connection.connectTimeout=10000
  connection.readTimeout=15000
  connection.instanceFollowRedirects=false
  connection.setRequestProperty("Accept","application/vnd.github+json")
  connection.setRequestProperty("User-Agent","Mundi-IPTV-Player/$versionName")
  val status=connection.responseCode
  if(status !in 200..299)throw UpdateException(UpdateIssue.HTTP)
  return connection.inputStream.bufferedReader().use{it.readText()}
 }catch(e:UpdateException){throw e}
 catch(e:Exception){throw UpdateException(UpdateIssue.NETWORK,e)}
 finally{connection.disconnect()}
}

fun fetchLatestUpdate(lite:Boolean=BuildConfig.LITE,versionName:String=BuildConfig.VERSION_NAME):LatestUpdate{
 val parsed=parseLatestRelease(fetchLatestReleaseJson(versionName),lite)
  ?:throw UpdateException(UpdateIssue.ASSET)
 return parsed
}

internal fun updateDir(cacheDir:File)=File(cacheDir,UPDATE_DIR).apply{mkdirs()}
internal fun cachedUpdateApk(cacheDir:File,lite:Boolean=BuildConfig.LITE)=File(updateDir(cacheDir),editionAssetName(lite))
internal fun cachedUpdateVersionFile(cacheDir:File)=File(updateDir(cacheDir),"version.txt")

fun cachedUpdateVersion(cacheDir:File)=cachedUpdateVersionFile(cacheDir).takeIf{it.isFile}?.readText()?.trim()?.ifBlank{null}

fun readyUpdateApk(cacheDir:File,installed:String,lite:Boolean=BuildConfig.LITE):File?{
 val apk=cachedUpdateApk(cacheDir,lite)
 if(!apk.isFile || apk.length()<=0L)return null
 val cached=cachedUpdateVersion(cacheDir)?:return apk
 return apk.takeIf{isNewerVersion(cached,installed)}
}

fun clearPreviousUpdates(cacheDir:File){
 val dir=File(cacheDir,UPDATE_DIR)
 if(!dir.isDirectory)return
 dir.listFiles()?.forEach{it.delete()}
}

fun cleanupUpdateCache(
 cacheDir:File,
 installedVersion:String,
 now:Long=System.currentTimeMillis(),
 maxAgeMs:Long=UPDATE_MAX_AGE_MS,
 apkVersion:(File)->String?={null}
){
 val dir=File(cacheDir,UPDATE_DIR)
 if(!dir.isDirectory)return
 dir.listFiles()?.forEach{file->
  when{
   file.name.endsWith(".part")->file.delete()
   file.name.endsWith(".apk")->{
    val archived=apkVersion(file)?:cachedUpdateVersion(cacheDir)
    val stale=now-file.lastModified()>maxAgeMs
    val installedNewerOrEqual=archived!=null && (compareVersions(installedVersion,archived)?:-1)>=0
    if(stale || installedNewerOrEqual)file.delete()
   }
  }
 }
 if(dir.listFiles()?.none{it.name.endsWith(".apk")}==true)cachedUpdateVersionFile(cacheDir).delete()
 if(dir.listFiles().isNullOrEmpty())dir.delete()
}

fun downloadUpdateApk(
 asset:UpdateAsset,
 cacheDir:File,
 version:String,
 userAgent:String,
 cancelled:()->Boolean={false},
 connect:(URL)->HttpURLConnection={it.openConnection() as HttpURLConnection},
 progress:(Long,Long)->Unit={_,_->}
):File{
 val dir=updateDir(cacheDir)
 clearPreviousUpdates(cacheDir)
 dir.mkdirs()
 val part=File(dir,asset.name+".part")
 val dest=File(dir,asset.name)
 var current=URL(asset.url)
 val visited=mutableSetOf<String>()
 var connection:HttpURLConnection?=null
 try{
  for(hop in 0..5){
   if(cancelled())throw UpdateException(UpdateIssue.CANCELLED)
   if(current.protocol!="https")throw UpdateException(UpdateIssue.NETWORK)
   visited.add(current.toExternalForm().substringBefore('#'))
   val next=connect(current)
   connection=next
   next.connectTimeout=15000
   next.readTimeout=30000
   next.instanceFollowRedirects=false
   next.setRequestProperty("User-Agent",userAgent)
   next.setRequestProperty("Accept","application/octet-stream")
   val status=next.responseCode
   if(status in 301..303 || status==307 || status==308){
    val location=next.getHeaderField("Location")?.trim().orEmpty()
    next.disconnect()
    connection=null
    if(location.isEmpty())throw UpdateException(UpdateIssue.HTTP)
    val resolved=URL(current,location)
    if(hop==5 || resolved.toExternalForm().substringBefore('#') in visited)throw UpdateException(UpdateIssue.HTTP)
    current=resolved
    continue
   }
   if(status !in 200..299)throw UpdateException(UpdateIssue.HTTP)
   val declared=next.contentLengthLong.takeIf{it>0}?:asset.size
   var downloaded=0L
   next.inputStream.use{input->
    FileOutputStream(part).use{output->
     val buffer=ByteArray(64*1024)
     while(true){
      if(cancelled())throw UpdateException(UpdateIssue.CANCELLED)
      val read=input.read(buffer)
      if(read<0)break
      output.write(buffer,0,read)
      downloaded+=read
      progress(downloaded,declared)
     }
     output.flush()
    }
   }
   next.disconnect()
   connection=null
   if(part.length()<=0L)throw UpdateException(UpdateIssue.EMPTY)
   val expected=when{
    asset.size>0L->asset.size
    declared>0L->declared
    else->0L
   }
   if(expected>0L && part.length()!=expected)throw UpdateException(UpdateIssue.SIZE)
   if(dest.exists())dest.delete()
   if(!part.renameTo(dest)){
    part.copyTo(dest,overwrite=true)
    part.delete()
   }
   if(!dest.isFile || dest.length()<=0L)throw UpdateException(UpdateIssue.EMPTY)
   cachedUpdateVersionFile(cacheDir).writeText(normalizeVersion(version)?:version)
   return dest
  }
  throw UpdateException(UpdateIssue.HTTP)
 }catch(e:UpdateException){
  part.delete()
  if(e.issue!=UpdateIssue.CANCELLED)dest.delete()
  throw e
 }catch(e:Exception){
  part.delete()
  throw UpdateException(UpdateIssue.NETWORK,e)
 }finally{
  connection?.disconnect()
  if(part.exists() && !dest.exists())part.delete()
 }
}
