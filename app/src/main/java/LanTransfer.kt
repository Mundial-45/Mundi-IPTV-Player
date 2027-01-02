package com.mundi.iptvplayer

import java.io.*
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * One file from one device to another, encrypted with a code shown on the sending screen.
 * The sender gives a salt, the receiver proves it knows the code, then the file goes in sealed pieces.
 */
private const val PIECE=256*1024
private const val LIMIT=1L shl 30
private const val LETTERS="ABCDEFGHJKMNPQRSTUVWXYZ23456789"

internal fun transferCode()=SecureRandom().let{random->String(CharArray(8){LETTERS[random.nextInt(LETTERS.length)]})}
internal fun cleanCode(typed:String)=typed.uppercase().filter{it in LETTERS}

private fun key(code:String,salt:ByteArray)=
 SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(code.toCharArray(),salt,200_000,256)).encoded,"AES")
private fun proof(key:SecretKeySpec)=Mac.getInstance("HmacSHA256").run{init(SecretKeySpec(key.encoded,"HmacSHA256"));doFinal("mundi-get".toByteArray())}
private fun seal(mode:Int,key:SecretKeySpec,index:Long,last:Boolean,data:ByteArray)=Cipher.getInstance("AES/GCM/NoPadding").run{
 init(mode,key,GCMParameterSpec(128,java.nio.ByteBuffer.allocate(12).putInt(0).putLong(index).array()))
 updateAAD(byteArrayOf(if(last)1 else 0))
 doFinal(data)
}

/** False when the other side does not know the code; nothing of the file is sent then. */
internal fun sendSealed(input:InputStream,output:OutputStream,code:String,file:File):Boolean{
 val from=DataInputStream(input)
 val to=DataOutputStream(BufferedOutputStream(output))
 val salt=ByteArray(16).also{SecureRandom().nextBytes(it)}
 to.write(salt);to.flush()
 val key=key(code,salt)
 val answer=ByteArray(32).also{from.readFully(it)}
 if(!MessageDigest.isEqual(answer,proof(key))){to.writeBoolean(false);to.flush();return false}
 to.writeBoolean(true)
 var left=file.length()
 var index=0L
 file.inputStream().use{source->
  val data=DataInputStream(source)
  do{
   val piece=ByteArray(minOf(left,PIECE.toLong()).toInt()).also{data.readFully(it)}
   left-=piece.size
   val sealed=seal(Cipher.ENCRYPT_MODE,key,index++,left==0L,piece)
   to.writeBoolean(left==0L);to.writeInt(sealed.size);to.write(sealed)
  }while(left>0)
 }
 to.flush()
 // Wait until the receiver has everything before the connection is closed.
 from.read()
 return true
}

internal class WrongCode:IOException("code")

internal fun receiveSealed(input:InputStream,output:OutputStream,code:String,into:File){
 val from=DataInputStream(BufferedInputStream(input))
 val salt=ByteArray(16).also{from.readFully(it)}
 val key=key(code,salt)
 output.write(proof(key));output.flush()
 if(!from.readBoolean())throw WrongCode()
 var index=0L
 var total=0L
 into.outputStream().use{target->
  do{
   val last=from.readBoolean()
   val size=from.readInt()
   if(size !in 16..PIECE+16)throw IOException("size")
   val piece=seal(Cipher.DECRYPT_MODE,key,index++,last,ByteArray(size).also{from.readFully(it)})
   total+=piece.size
   if(total>LIMIT)throw IOException("size")
   target.write(piece)
  }while(!last)
 }
 output.write(1);output.flush()
}
