package com.mundi.iptvplayer

private val markup=Regex("""(?i)\[/?(?:color(?:[ =][^\]\r\n]*)?|b|i|u|s|cr|br|light|uppercase|lowercase)\]|</?(?:font|b|i|u|strong|em|span|br|p)\b[^>]*>""")
private val breaks=Regex("""(?i)\[(?:cr|br)\]|</?(?:br|p)\b[^>]*>""")
private val spaces=Regex("""[\s\u00a0\u200b\ufeff]+""")
internal fun cleanEpg(raw:String):String{
 val text=if('[' in raw || '<' in raw)markup.replace(breaks.replace(raw," "),"") else raw
 return spaces.replace(text.replace("&nbsp;"," ")," ").trim()
}
