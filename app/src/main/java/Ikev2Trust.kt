package com.mundi.iptvplayer

import android.content.Context
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Extra FastVPN trust anchors and identity helpers.
 * Peer-sent certificates are never trusted unless they chain to Android CAs
 * or to one of these bundled public roots.
 */
internal data class BundledCa(
 val asset:String,
 val name:String,
 val sha256:String
)

internal val bundledFastVpnCas=listOf(
 BundledCa("ikev2-cas/godaddy-tls-root-r1.crt","GoDaddy TLS Root CA - R1","25CF3DA8E9B97ADDBF92543C2B82527C8A4E2CFF2062A6483040D4B64ACE719F"),
 BundledCa("ikev2-cas/godaddy-root-g2.crt","Go Daddy Root Certificate Authority - G2","45140B3247EB9CC8C5B4F0D7B53091F73292089E6E5A63E2749DD3ACA9198EDA"),
 BundledCa("ikev2-cas/starfield-root-g2.crt","Starfield Root Certificate Authority - G2","2CE1CB0BF9D2F9E102993FBE215152C3B2DD0CABDE1C68E5319B839154DBB7F5"),
 BundledCa("ikev2-cas/starfield-tls-root-r1.crt","Starfield TLS Root CA - R1","97366DA00BAF6730A84D1A8CBA5BAD7961C46BCE707E09241CC9C4C7E3C64F10")
)

internal fun sha256Fingerprint(der:ByteArray):String{
 val digest=MessageDigest.getInstance("SHA-256").digest(der)
 return digest.joinToString(""){"%02X".format(it)}
}

internal fun parsePemCertificate(pem:String):X509Certificate{
 val factory=CertificateFactory.getInstance("X.509")
 return factory.generateCertificate(pem.byteInputStream()) as X509Certificate
}

internal fun bundledCaDer(pem:String,expectedSha256:String):ByteArray?{
 val cert=parsePemCertificate(pem)
 val der=cert.encoded ?: return null
 return if(sha256Fingerprint(der).equals(expectedSha256,ignoreCase=true))der else null
}

/** FastVPN presents IDr vpn.wlvpn.com; the certificate SAN includes that name and the wildcard. */
internal fun ikeRemoteId(host:String):String{
 val name=host.trim().lowercase()
 return if(name=="vpn.wlvpn.com" || name.endsWith(".vpn.wlvpn.com"))"vpn.wlvpn.com" else name
}

internal fun eapMsChapV2Identity(user:String):String{
 val name=user.trim()
 if(name.isEmpty())return name
 return if('@' in name)name else "$name@namecheap"
}

internal object Ikev2Trust{
 @JvmStatic fun bundledTrustedCertificates(context:Context):Array<ByteArray>{
  val out=ArrayList<ByteArray>()
  for(ca in bundledFastVpnCas){
   val pem=runCatching{context.assets.open(ca.asset).bufferedReader().use{it.readText()}}.getOrNull() ?: continue
   val der=runCatching{bundledCaDer(pem,ca.sha256)}.getOrNull() ?: continue
   out+=der
  }
  return out.toTypedArray()
 }

 @JvmStatic fun remoteId(host:String)=ikeRemoteId(host)
 @JvmStatic fun eapIdentity(user:String)=eapMsChapV2Identity(user)
}
