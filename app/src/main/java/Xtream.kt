package com.mundi.iptvplayer

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.Reader
import java.net.URLEncoder
import java.net.URLDecoder

private fun encode(s:String)=URLEncoder.encode(s,"UTF-8").replace("+","%20")
class Xtream(val host:String,val user:String,val password:String){
 val query="username=${encode(user)}&password=${encode(password)}"
 val api="${host.trimEnd('/')}/player_api.php?$query"
 val xml="${host.trimEnd('/')}/xmltv.php?$query"
 companion object {
  fun parse(api:String):Xtream{
   val user=api.substringAfter("?username=").substringBefore('&')
   val pass=api.substringAfter("&password=").substringBefore('&')
   return Xtream(api.substringBefore("/player_api.php"),URLDecoder.decode(user,"UTF-8"),URLDecoder.decode(pass,"UTF-8"))
  }
 }
 fun read(kind:String,request:(String)->Reader,accept:(Entry)->Unit){
  val categories=mutableMapOf<String,String>()
  fun array(action:String,consume:(Map<String,String>)->Unit){
   JsonReader(request("$api&action=$action")).use { json->
    json.beginArray()
    while(json.hasNext()){
     json.beginObject()
     val row=mutableMapOf<String,String>()
     while(json.hasNext()){
      val name=json.nextName()
      when(json.peek()){
       JsonToken.NUMBER,JsonToken.STRING->row[name]=json.nextString()
       else->json.skipValue()
      }
     }
     json.endObject()
     consume(row)
    }
    json.endArray()
   }
  }
  array("get_${kind}_categories"){row->categories[row["category_id"].orEmpty()]=row["category_name"].orEmpty()}
  array("get_${kind}_streams"){row->
   val live=kind=="live"
   val container=if(live)"ts" else row["container_extension"]?:"mp4"
   val id=row["stream_id"]?.toLongOrNull() ?: return@array
   val path=if(live)"live" else "movie"
   val url="${host.trimEnd('/')}/$path/${encode(user)}/${encode(password)}/$id.${encode(container)}"
   accept(Entry(row["name"]?:id.toString(),categories[row["category_id"]].orEmpty(),row["epg_channel_id"].orEmpty(),url,logo=logoUrl(row["stream_icon"].orEmpty(),"")))
  }
 }
}
