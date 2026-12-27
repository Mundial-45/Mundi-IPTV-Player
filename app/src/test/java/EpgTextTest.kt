package com.mundi.iptvplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class EpgTextTest{
 @Test fun providerLabels(){
  assertEquals("¿Quién da más? T13 E12 Déjalos ir",cleanEpg("¿Quién da más? [COLOR tomato]T13 E12[/COLOR] [COLOR goldenrod]Déjalos ir[/COLOR]"))
 }
 @Test fun preserveInformation(){
  assertEquals("[HD] أخبار 12 Épisode",cleanEpg("[HD] [color=#fff]أخبار[/color][CR]12<br/><b>Épisode</b>"))
 }
}
