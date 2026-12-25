package com.mundi.iptvplayer

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocale {
 const val PREFS="users"
 const val KEY="locale"
 val supported=listOf("es","en","fr","ar")
 val tags=listOf("")+supported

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
  val configuration=Resources.getSystem().configuration
  return if(Build.VERSION.SDK_INT>=24)configuration.locales[0]?:Locale.getDefault()
  else @Suppress("DEPRECATION") configuration.locale?:Locale.getDefault()
 }

 fun saved(context:Context)=normalize(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(KEY,""))

 fun persist(context:Context,code:String){
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(KEY,normalize(code)).commit()
 }

 fun current(context:Context?=null)=resolve(context?.let(::saved).orEmpty(),deviceLocale())

 fun apply(locale:Locale=resolve("",deviceLocale())):Locale{
  Locale.setDefault(locale)
  return locale
 }

 fun wrap(context:Context):Context{
  val locale=apply(resolve(saved(context),deviceLocale()))
  val config=Configuration(context.resources.configuration)
  config.setLocale(locale)
  config.setLayoutDirection(locale)
  if(Build.VERSION.SDK_INT>=24)config.setLocales(LocaleList(locale))
  return context.createConfigurationContext(config)
 }
}

fun uiLanguage()=AppLocale.languageOf(Locale.getDefault())
