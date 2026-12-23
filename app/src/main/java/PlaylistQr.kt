package com.mundi.iptvplayer

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.*

internal const val QR_IMAGE=84
internal fun decodePlaylist(width:Int,height:Int,pixels:IntArray):String{
 val image=BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width,height,pixels)))
 val value=QRCodeReader().decode(image,mapOf(DecodeHintType.TRY_HARDER to true)).text
 return sourceAddress(value)
}
internal fun Main.pickQr(){
 val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
 runCatching{startActivityForResult(intent,QR_IMAGE)}.onFailure{message(w[22])}
}
internal fun Main.readQr(uri:Uri){
 scope.launch{
  try{
   val url=withContext(Dispatchers.IO){
    require(uri.scheme=="content")
    val bytes=requireNotNull(contentResolver.openInputStream(uri)).use{LimitedPlaylist(it,6*1024*1024L).readBytes()}
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
    require(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192)
    bounds.inJustDecodeBounds=false
    while(maxOf(bounds.outWidth,bounds.outHeight)>1280*bounds.inSampleSize.coerceAtLeast(1))
     bounds.inSampleSize=bounds.inSampleSize.coerceAtLeast(1)*2
    val image=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds))
    val width=image.width
    val height=image.height
    val pixels=IntArray(width*height)
    try{image.getPixels(pixels,0,width,0,0,width,height)}finally{image.recycle()}
    decodePlaylist(width,height,pixels)
   }
   if(!isFinishing && !isDestroyed && !restricted())providerForm(0,url)
  }catch(e:CancellationException){throw e}
  catch(_:Exception){message(tr("Selecciona una imagen QR con una URL HTTP o HTTPS de una lista M3U|Choose a QR image with an HTTP or HTTPS M3U URL|Choisissez une image QR avec une URL HTTP ou HTTPS de liste M3U|اختر صورة QR لرابط قائمة M3U عبر HTTP أو HTTPS"))}
 }
}

internal const val QR_CAMERA=86
internal fun Main.cameraChoices()=if(packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY))
 listOf(tr("M3U · Escanear QR|M3U · Scan QR|M3U · Scanner un QR|M3U · مسح رمز QR")) else emptyList()

internal fun Main.scanPlaylist(){
 val options=com.journeyapps.barcodescanner.ScanOptions()
  .setDesiredBarcodeFormats("QR_CODE")
  .setPrompt(tr("Centra el QR de la lista|Center the playlist QR code|Centrez le QR de la liste|ضع رمز القائمة في الوسط"))
  .setBarcodeImageEnabled(false).setBeepEnabled(false).setOrientationLocked(false)
 try{startActivityForResult(options.createScanIntent(this),QR_CAMERA)}
 catch(_:android.content.ActivityNotFoundException){message(w[22])}
}

internal fun Main.cameraPlaylist(data:Intent?){
 val url=try{sourceAddress(data?.getStringExtra("SCAN_RESULT").orEmpty())}
 catch(e:SourceError){return message(importReason(e))}
 if(restricted())parental{providerForm(0,url)} else providerForm(0,url)
}
