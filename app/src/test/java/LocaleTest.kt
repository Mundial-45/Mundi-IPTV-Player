package com.mundi.iptvplayer

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class LocaleTest {
 private fun withLocale(tag:String,block:()->Unit){
  val previous=Locale.getDefault()
  try{
   Locale.setDefault(Locale.forLanguageTag(tag))
   block()
  }finally{Locale.setDefault(previous)}
 }

 @Test fun supportedTagsAndPreferenceKey(){
  assertEquals("users",AppLocale.PREFS)
  assertEquals("locale",AppLocale.KEY)
  assertEquals(listOf("","es","en","fr","ar"),AppLocale.tags)
  assertEquals(listOf("es","en","fr","ar"),AppLocale.supported)
 }

 @Test fun normalizeKeepsSupportedCodes(){
  assertEquals("es",AppLocale.normalize("es"))
  assertEquals("en",AppLocale.normalize("EN"))
  assertEquals("fr",AppLocale.normalize(" fr "))
  assertEquals("ar",AppLocale.normalize("ar"))
  assertEquals("",AppLocale.normalize(""))
  assertEquals("",AppLocale.normalize(null))
  assertEquals("",AppLocale.normalize("de"))
  assertEquals("",AppLocale.normalize("fr-FR"))
 }

 @Test fun resolveUsesSavedLanguageThenSystem(){
  val french=Locale.forLanguageTag("fr")
  val spanish=Locale.forLanguageTag("es")
  val german=Locale.forLanguageTag("de")
  assertEquals("es",AppLocale.resolve("es",french).language)
  assertEquals("en",AppLocale.resolve("en",french).language)
  assertEquals("fr",AppLocale.resolve("fr",spanish).language)
  assertEquals("ar",AppLocale.resolve("ar",spanish).language)
  assertEquals("fr",AppLocale.resolve("",french).language)
  assertEquals("es",AppLocale.resolve("",spanish).language)
  assertEquals("en",AppLocale.resolve("",Locale.forLanguageTag("en")).language)
  assertEquals("ar",AppLocale.resolve("",Locale.forLanguageTag("ar")).language)
  assertEquals("es",AppLocale.resolve("",german).language)
  assertEquals("fr",AppLocale.resolve("de",french).language)
 }

 @Test fun localeIndexMatchesTranslationColumns(){
  assertEquals(0,AppLocale.index(Locale.forLanguageTag("es")))
  assertEquals(1,AppLocale.index(Locale.forLanguageTag("en")))
  assertEquals(2,AppLocale.index(Locale.forLanguageTag("fr")))
  assertEquals(3,AppLocale.index(Locale.forLanguageTag("ar")))
  assertEquals(0,AppLocale.index(Locale.forLanguageTag("de")))
 }

 @Test fun rtlOnlyForArabicUi(){
  assertTrue(AppLocale.rtl(Locale.forLanguageTag("ar")))
  assertFalse(AppLocale.rtl(Locale.forLanguageTag("es")))
  assertFalse(AppLocale.rtl(Locale.forLanguageTag("en")))
  assertFalse(AppLocale.rtl(Locale.forLanguageTag("fr")))
  assertTrue(AppLocale.rtl("ar",Locale.forLanguageTag("fr")))
  assertFalse(AppLocale.rtl("es",Locale.forLanguageTag("ar")))
  assertTrue(AppLocale.rtl("",Locale.forLanguageTag("ar")))
  assertFalse(AppLocale.rtl("",Locale.forLanguageTag("fr")))
 }

 @Test fun translationsFollowSelectedLanguage(){
  withLocale("es"){
   assertEquals("Directo",words[0])
   assertEquals("Ajustes",settingsTitle)
   assertEquals("Desactivado",off)
   assertEquals(0,AppLocale.index(Locale.getDefault()))
  }
  withLocale("en"){
   assertEquals("Live",words[0])
   assertEquals("Settings",settingsTitle)
   assertEquals("Off",off)
  }
  withLocale("fr"){
   assertEquals("Direct",words[0])
   assertEquals("Réglages",settingsTitle)
   assertEquals("Désactivé",off)
  }
  withLocale("ar"){
   assertEquals("مباشر",words[0])
   assertEquals("الإعدادات",settingsTitle)
   assertTrue(AppLocale.rtl(Locale.getDefault()))
  }
 }

 @Test fun updateStringsFollowSelectedLanguage(){
  withLocale("es"){
   assertEquals("Actualizar aplicación",updateTitle)
   assertTrue(updateActionLabel().contains("v"+BuildConfig.VERSION_NAME))
   assertTrue(actions.getValue("update").contains("Full") || actions.getValue("update").contains("Lite"))
  }
  withLocale("en"){assertEquals("Update app",updateTitle)}
  withLocale("fr"){assertEquals("Mettre à jour l’application",updateTitle)}
  withLocale("ar"){
   assertEquals("تحديث التطبيق",updateTitle)
   assertTrue(AppLocale.rtl(Locale.getDefault()))
  }
 }

 @Test fun switchingLocaleUpdatesStringsWithoutRestart(){
  withLocale("fr"){
   assertEquals("Direct",words[0])
   Locale.setDefault(Locale.forLanguageTag("es"))
   assertEquals("Directo",words[0])
   assertEquals("Ajustes",tr("Ajustes|Settings|Réglages|الإعدادات"))
   Locale.setDefault(Locale.forLanguageTag("en"))
   assertEquals("Live",words[0])
   Locale.setDefault(Locale.forLanguageTag("ar"))
   assertEquals("مباشر",words[0])
   assertTrue(AppLocale.rtl(Locale.getDefault()))
  }
 }

 @Test fun persistedChoiceSurvivesReloadMapping(){
  val stored=linkedMapOf<String,String>()
  fun save(code:String){stored[AppLocale.KEY]=AppLocale.normalize(code)}
  fun load()=AppLocale.normalize(stored[AppLocale.KEY])
  save("es")
  assertEquals("es",AppLocale.resolve(load(),Locale.forLanguageTag("fr")).language)
  save("ar")
  assertEquals("ar",AppLocale.resolve(load(),Locale.forLanguageTag("fr")).language)
  assertTrue(AppLocale.rtl(load(),Locale.forLanguageTag("fr")))
  save("")
  assertEquals("fr",AppLocale.resolve(load(),Locale.forLanguageTag("fr")).language)
  assertFalse(AppLocale.rtl(load(),Locale.forLanguageTag("fr")))
 }

 @Test fun cachedTablesReuseWithinSameLanguage(){
  withLocale("es"){
   val firstWords=words
   val firstTr=tr("Ajustes|Settings|Réglages|الإعدادات")
   val firstOptions=options
   val firstByKey=byKey
   val firstPages=pages
   val firstActions=actions
   val firstRemote=remoteActions
   repeat(40){
    assertSame(firstWords,words)
    assertSame(firstTr,tr("Ajustes|Settings|Réglages|الإعدادات"))
    assertSame(firstOptions,options)
    assertSame(firstByKey,byKey)
    assertSame(firstPages,pages)
    assertSame(firstActions,actions)
    assertSame(firstRemote,remoteActions)
    assertEquals(1,choice("theme",1))
    assertEquals("Directo",words[0])
   }
  }
 }

 @Test fun cacheInvalidatesWhenLanguageChanges(){
  withLocale("es"){
   val spanishWords=words
   val spanishOptions=options
   val spanishByKey=byKey
   val spanishPages=pages
   assertEquals("Directo",spanishWords[0])
   Locale.setDefault(Locale.forLanguageTag("en"))
   assertNotSame(spanishWords,words)
   assertNotSame(spanishOptions,options)
   assertNotSame(spanishByKey,byKey)
   assertNotSame(spanishPages,pages)
   assertEquals("Live",words[0])
   assertEquals("Settings",settingsTitle)
   assertSame(words,words)
   assertSame(options,options)
   Locale.setDefault(Locale.forLanguageTag("fr"))
   assertEquals("Direct",words[0])
   assertEquals("Réglages",settingsTitle)
   Locale.setDefault(Locale.forLanguageTag("ar"))
   assertEquals("مباشر",words[0])
   assertEquals("الإعدادات",settingsTitle)
   assertTrue(AppLocale.rtl(Locale.getDefault()))
   AppLocale.apply(Locale.forLanguageTag("es"))
   assertEquals("Directo",words[0])
   assertEquals("Ajustes",settingsTitle)
   assertFalse(AppLocale.rtl(Locale.getDefault()))
  }
 }

 @Test fun savedLanguageStaysInMemoryUntilChanged(){
  try{
   AppLocale.rememberSaved("fr")
   assertEquals("fr",AppLocale.cachedSaved())
   assertEquals("fr",AppLocale.resolve(AppLocale.cachedSaved(),Locale.forLanguageTag("es")).language)
   AppLocale.rememberSaved("ar")
   assertEquals("ar",AppLocale.cachedSaved())
   assertTrue(AppLocale.rtl(AppLocale.cachedSaved(),Locale.forLanguageTag("fr")))
   AppLocale.rememberSaved("")
   assertEquals("",AppLocale.cachedSaved())
   assertEquals("fr",AppLocale.resolve(AppLocale.cachedSaved(),Locale.forLanguageTag("fr")).language)
   assertFalse(AppLocale.rtl(AppLocale.cachedSaved(),Locale.forLanguageTag("fr")))
  }finally{AppLocale.rememberSaved(null)}
 }
}
