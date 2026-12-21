package com.mundi.iptvplayer

import java.io.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.*

object Archive {
 private const val MAGIC=0x4d554e31
 private fun cipher(password:String,salt:ByteArray,iv:ByteArray,mode:Int):Cipher{
  require(password.length>=12)
  val spec=PBEKeySpec(password.toCharArray(),salt,210000,256)
  val material=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
  return Cipher.getInstance("AES/GCM/NoPadding").apply{
   init(mode,SecretKeySpec(material.encoded,"AES"),GCMParameterSpec(128,iv))
  }
 }
 fun write(out:OutputStream,password:String,body:(DataOutputStream)->Unit){
  val random=SecureRandom()
  val salt=ByteArray(16).also(random::nextBytes)
  val iv=ByteArray(12).also(random::nextBytes)
  val c=cipher(password,salt,iv,Cipher.ENCRYPT_MODE)
  val stream=DataOutputStream(out.buffered())
  stream.writeInt(MAGIC)
  stream.write(salt)
  stream.write(iv)
  javax.crypto.CipherOutputStream(stream,c).use{encrypted->
   DataOutputStream(java.util.zip.GZIPOutputStream(encrypted)).use(body)
  }
 }
 fun read(input:InputStream,password:String,body:(DataInputStream)->Unit){
  val stream=DataInputStream(input.buffered())
  require(stream.readInt()==MAGIC)
  val salt=ByteArray(16).also(stream::readFully)
  val iv=ByteArray(12).also(stream::readFully)
  val c=cipher(password,salt,iv,Cipher.DECRYPT_MODE)
  val buf=ByteArray(8192)
  val bytes=ByteArrayOutputStream()
  while(true){
   val n=stream.read(buf)
   if(n<0)break
   require(bytes.size()+n<=12*1024*1024)
   bytes.write(buf,0,n)
  }
  val plain=c.doFinal(bytes.toByteArray())
  DataInputStream(java.util.zip.GZIPInputStream(plain.inputStream())).use(body)
 }
}
