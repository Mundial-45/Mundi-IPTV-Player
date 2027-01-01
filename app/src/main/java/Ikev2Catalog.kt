package com.mundi.iptvplayer

/** One FastVPN city and the hostnames taken from its public OpenVPN profile. */
data class VpnLocation(val cc:String,val city:String,val hosts:List<String>)

private val remoteLine=Regex("""(?im)^\s*remote\s+(\S+)\s+\d+""")
private val hostName=Regex("""(?i)^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$""")
private val profileName=Regex("""(?i)^(?:.*/)?NCVPN-([A-Z]{2})-(.+)-(?:UDP|TCP)\.ovpn$""")

/** Hostnames only. OpenVPN profiles are not used to connect. */
fun parseOvpnHosts(text:String):List<String>{
 val seen=LinkedHashSet<String>()
 for(match in remoteLine.findAll(text)){
  val host=match.groupValues[1].trim().lowercase()
  if(validVpnHost(host))seen+=host
 }
 return seen.toList()
}

fun validVpnHost(host:String):Boolean{
 val name=host.trim()
 if(name.length>253 || !hostName.matches(name))return false
 // A bare address is not a FastVPN hostname.
 return name.any{it.isLetter()}
}

fun parseProfileName(path:String):Pair<String,String>?{
 val match=profileName.matchEntire(path.trim()) ?: return null
 return match.groupValues[1].uppercase() to match.groupValues[2].trim()
}

/** Reads the bundled catalog JSON: locations with cc, city and hosts. */
fun parseCatalogJson(text:String):List<VpnLocation>{
 val locations=mutableListOf<VpnLocation>()
 val block=Regex(""""cc"\s*:\s*"([^"]+)"\s*,\s*"city"\s*:\s*"([^"]+)"\s*,\s*"hosts"\s*:\s*\[(.*?)]""",RegexOption.DOT_MATCHES_ALL)
 val host=Regex(""""([^"]+)"""")
 for(match in block.findAll(text)){
  val hosts=host.findAll(match.groupValues[3]).map{it.groupValues[1].lowercase()}.filter(::validVpnHost).distinct().toList()
  if(hosts.isNotEmpty())locations+=VpnLocation(match.groupValues[1].uppercase(),match.groupValues[2],hosts)
 }
 return locations
}

fun catalogCountries(locations:List<VpnLocation>)=locations.map{it.cc}.distinct().sorted()
fun catalogCities(locations:List<VpnLocation>,cc:String)=locations.filter{it.cc==cc}
