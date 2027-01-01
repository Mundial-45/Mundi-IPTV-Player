package com.mundi.iptvplayer

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import android.text.TextUtils
import java.util.Locale

internal class LangCache<T>(private val build:()->T){
 @Volatile private var tag=""
 @Volatile private var value:T?=null
 init{UiCache.track{clear()}}
 fun get():T{
  val now=uiLanguage()
  val hit=value
  if(hit!=null && tag==now)return hit
  synchronized(this){
   val again=value
   if(again!=null && tag==now)return again
   tag=now
   return build().also{value=it}
  }
 }
 fun clear(){synchronized(this){value=null;tag=""}}
}

internal object UiCache {
 private val clearers=mutableListOf<()->Unit>()
 fun track(clear:()->Unit){synchronized(clearers){clearers+=clear}}
 fun invalidate(){synchronized(clearers){clearers.forEach{it()}}}
}

private class LocalizedContext(base:Context,private val localized:Context):ContextWrapper(base){
 override fun getResources():Resources=localized.resources
 override fun getAssets():AssetManager=localized.assets
 override fun getSystemService(name:String):Any?=
  if(name==Context.LAYOUT_INFLATER_SERVICE)localized.getSystemService(name) else super.getSystemService(name)
}

object AppLocale {
 const val PREFS="users"
 const val KEY="locale"
 val supported=listOf("es","en","fr","ar")
 val tags=listOf("")+supported
 @Volatile private var memorySaved:String?=null
 @Volatile internal var prefsReads=0
 @Volatile internal var wrapCreates=0
 @Volatile private var appliedLanguage=""
 @Volatile internal var deviceLocaleOverride:Locale?=null

 fun normalize(code:String?)=code.orEmpty().trim().lowercase().let{if(it in supported)it else ""}

 fun languageOf(locale:Locale):String{
  val language=locale.language.lowercase()
  return if(language in supported)language else "es"
 }

 fun resolve(saved:String?,system:Locale):Locale{
  val code=normalize(saved)
  return Locale.forLanguageTag(if(code.isNotEmpty())code else languageOf(system))
 }

 fun index(locale:Locale)=when(languageOf(locale)){"en"->1;"fr"->2;"ar"->3;else->0}

 fun rtl(locale:Locale)=languageOf(locale)=="ar"

 fun rtl(saved:String?,system:Locale)=rtl(resolve(saved,system))

 fun deviceLocale():Locale{
  deviceLocaleOverride?.let{return it}
  return runCatching{
   val configuration=Resources.getSystem().configuration
   if(Build.VERSION.SDK_INT>=24)configuration.locales[0]?:Locale.getDefault()
   else @Suppress("DEPRECATION") configuration.locale?:Locale.getDefault()
  }.getOrElse{Locale.getDefault()}
 }

 fun rememberSaved(code:String?){
  memorySaved=code?.let(::normalize)
 }

 fun cachedSaved()=memorySaved

 fun saved(context:Context):String{
  memorySaved?.let{return it}
  prefsReads++
  val code=normalize(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(KEY,""))
  memorySaved=code
  return code
 }

 fun persist(context:Context,code:String){
  val next=normalize(code)
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(KEY,next).commit()
  memorySaved=next
 }

 fun current(context:Context?=null)=resolve(context?.let(::saved)?:memorySaved.orEmpty(),deviceLocale())

 fun bind(context:Context):Locale{
  val locale=resolve(saved(context),deviceLocale())
  return apply(locale)
 }

 fun apply(locale:Locale=current()):Locale{
  val language=languageOf(locale)
  val drifted=languageOf(Locale.getDefault())!=language
  if(appliedLanguage!=language || drifted){
   appliedLanguage=language
   UiCache.invalidate()
  }
  Locale.setDefault(locale)
  if(Build.VERSION.SDK_INT>=24)runCatching{LocaleList.setDefault(LocaleList(locale))}
  return locale
 }

 fun matches(context:Context,locale:Locale):Boolean{
  val config=context.resources.configuration
  val current=if(Build.VERSION.SDK_INT>=24)config.locales[0] else @Suppress("DEPRECATION") config.locale
  val direction=TextUtils.getLayoutDirectionFromLocale(locale)
  return current?.language.equals(locale.language,true) && config.layoutDirection==direction
 }

 fun wrap(context:Context):Context{
  val locale=apply(resolve(saved(context),deviceLocale()))
  if(matches(context,locale))return context
  wrapCreates++
  val config=Configuration(context.resources.configuration)
  config.setLocale(locale)
  config.setLayoutDirection(locale)
  if(Build.VERSION.SDK_INT>=24)config.setLocales(LocaleList(locale))
  return LocalizedContext(context,context.createConfigurationContext(config))
 }

 fun enforce(context:Context){
  val locale=bind(context)
  if(matches(context,locale))return
  val config=Configuration(context.resources.configuration)
  config.setLocale(locale)
  config.setLayoutDirection(locale)
  if(Build.VERSION.SDK_INT>=24)config.setLocales(LocaleList(locale))
  @Suppress("DEPRECATION")
  context.resources.updateConfiguration(config,context.resources.displayMetrics)
 }
}

fun uiLanguage()=AppLocale.languageOf(AppLocale.current())
fun uiLocale()=AppLocale.current()
