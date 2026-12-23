package com.jc.authenticator

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Totp {
 fun decode32(text:String):ByteArray {
  val normalized=text.replace(" ","").replace("-","").uppercase(java.util.Locale.ROOT).trimEnd('=')
  require(normalized.length in 16..256){"Enter a valid Base32 setup secret"}
  var bits=0;var value=0;val out=java.io.ByteArrayOutputStream()
  for(c in normalized){
   val digit="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c);require(digit>=0){"Setup secret must use Base32 characters"}
   value=(value shl 5) or digit;bits+=5
   if(bits>=8){bits-=8;out.write((value shr bits) and 255);value=value and ((1 shl bits)-1)}
  }
  require(bits<5&&value==0){"Invalid Base32 padding"}
  return out.toByteArray()
 }
 fun code(secret:ByteArray,seconds:Long,period:Int=30,digits:Int=6,algorithm:String="SHA1"):String{
  require(seconds>=0&&period in 15..120&&digits in setOf(6,8)&&algorithm in setOf("SHA1","SHA256","SHA512"))
  val mac=Mac.getInstance("Hmac"+algorithm)
  mac.init(SecretKeySpec(secret,"Hmac"+algorithm))
  val hash=mac.doFinal(ByteBuffer.allocate(8).putLong(seconds/period).array())
  val offset=hash.last().toInt() and 15
  val value=((hash[offset].toInt() and 127) shl 24) or ((hash[offset+1].toInt() and 255) shl 16) or ((hash[offset+2].toInt() and 255) shl 8) or (hash[offset+3].toInt() and 255)
  return (value % if(digits==6)1000000 else 100000000).toString().padStart(digits,'0')
 }
}
