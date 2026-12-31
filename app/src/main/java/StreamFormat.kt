package com.mundi.iptvplayer

/**
 * The HLS form of a live MPEG-TS address, for the usual panel and portal layouts.
 * An address it does not recognise comes back unchanged. The server has to offer HLS.
 */
internal fun hlsForm(link:String):String{
 if(!(link.startsWith("http://",true) || link.startsWith("https://",true)))return link
 val cut=link.indexOfFirst{it=='?' || it=='#'}.let{if(it<0)link.length else it}
 var path=link.substring(0,cut)
 val tail=link.substring(cut).replace(Regex("""(?<=[?&](extension|output|format)=)(ts|mpegts)(?=&|#|$)""",RegexOption.IGNORE_CASE),"m3u8")
 // host/live/user/password/123.ts, or the same without /live/.
 if(Regex("""^https?://[^/]+/(.+/)?[^/]+/[^/]+/\d+\.ts$""",RegexOption.IGNORE_CASE).matches(path))path=path.dropLast(3)+".m3u8"
 return path+tail
}
