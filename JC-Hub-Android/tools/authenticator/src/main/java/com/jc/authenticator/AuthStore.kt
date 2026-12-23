package com.jc.authenticator

import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal data class Token(val id:String,val issuer:String,val account:String,val secret:String,val algorithm:String="SHA1",val digits:Int=6,val period:Int=30,val favourite:Boolean=false){
 fun validate():Token{require(id.isNotBlank()&&issuer.length<=120&&account.length in 1..160&&algorithm in setOf("SHA1","SHA256","SHA512")&&digits in setOf(6,8)&&period in 15..120);Totp.decode32(secret).fill(0);return this}
 fun code(now:Long):String{val bytes=Totp.decode32(secret);return try{Totp.code(bytes,now,period,digits,algorithm)}finally{bytes.fill(0)}}
}
internal class AuthStore(path:File){
 private val file=AtomicFile(path)
 private var key:ByteArray?=null;private var salt:ByteArray?=null
 val exists get()=file.baseFile.exists()
 private val magic="JCA1".toByteArray(Charsets.US_ASCII)
 fun lock(){key?.fill(0);key=null;salt=null}
 private fun derive(pass:CharArray,salt:ByteArray):ByteArray{
  val spec=PBEKeySpec(pass,salt,600000,256)
  return try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword();pass.fill('\u0000')}
 }
 fun unlock(pass:CharArray):List<Token>{
  lock()
  if(!exists){require(pass.size>=8){"Use at least eight characters"};val newSalt=ByteArray(16).also(SecureRandom()::nextBytes);key=derive(pass,newSalt);salt=newSalt;save(emptyList());return emptyList()}
  val blob=readBlob()
  val s=blob.copyOfRange(4,20)
  val k=derive(pass,s)
  return unlockBlob(blob,s,k)
 }
 private fun readBlob():ByteArray=file.readFully().also{require(it.size in 49..2_000_000&&it.copyOfRange(0,4).contentEquals(magic)){"Invalid encrypted backup"}}
 fun saltForUnlock():ByteArray=readBlob().copyOfRange(4,20)
 fun keyForBiometrics():ByteArray=requireNotNull(key){"Unlock with master password first"}.copyOf()
 fun unlockWithKey(rawKey:ByteArray,expectedSalt:ByteArray):List<Token>{
  lock()
  require(rawKey.size==32&&expectedSalt.size==16)
  val blob=readBlob()
  val actualSalt=blob.copyOfRange(4,20)
  require(actualSalt.contentEquals(expectedSalt)){"Biometric unlock needs to be enabled again"}
  return unlockBlob(blob,actualSalt,rawKey.copyOf())
 }
 private fun unlockBlob(blob:ByteArray,s:ByteArray,k:ByteArray):List<Token>{
  try{
   val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,SecretKeySpec(k,"AES"),GCMParameterSpec(128,blob.copyOfRange(20,32)));cipher.updateAAD(magic+s)
   val plaintext=cipher.doFinal(blob,32,blob.size-32)
   val tokens=try{val a=JSONArray(plaintext.toString(Charsets.UTF_8));require(a.length()<=1000);(0 until a.length()).map{i->val t=a.getJSONObject(i);Token(t.getString("id"),t.getString("issuer"),t.getString("account"),t.getString("secret"),t.getString("algorithm"),t.getInt("digits"),t.getInt("period"),t.optBoolean("favourite")).validate()}}finally{plaintext.fill(0)}
   require(tokens.map{it.id}.distinct().size==tokens.size)
   key=k;salt=s;return tokens
  }catch(e:Exception){k.fill(0);throw IllegalArgumentException("Incorrect master password or damaged encrypted file")}
 }
 fun save(tokens:List<Token>){
  require(tokens.size<=1000&&tokens.map{it.id}.distinct().size==tokens.size)
  val k=requireNotNull(key);val s=requireNotNull(salt);val nonce=ByteArray(12).also(SecureRandom()::nextBytes)
  val array=JSONArray();tokens.forEach{t->t.validate();array.put(JSONObject().put("id",t.id).put("issuer",t.issuer).put("account",t.account).put("secret",t.secret).put("algorithm",t.algorithm).put("digits",t.digits).put("period",t.period).put("favourite",t.favourite))}
  val plaintext=array.toString().toByteArray()
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(k,"AES"),GCMParameterSpec(128,nonce));cipher.updateAAD(magic+s)
  val data=try{magic+s+nonce+cipher.doFinal(plaintext)}finally{plaintext.fill(0)}
  val stream=file.startWrite();try{stream.write(data);file.finishWrite(stream)}catch(e:Exception){file.failWrite(stream);throw e}
 }
 fun backup()=file.readFully()
 fun restoreNew(backup:ByteArray,pass:CharArray):List<Token>{
  require(!exists){"Restore is only available before creating a store"}
  require(backup.size in 49..2_000_000){"Invalid backup size"}
  val temp=File.createTempFile("verify-auth-", ".jca",file.baseFile.parentFile)
  val verifier=AuthStore(temp)
  try{
   temp.writeBytes(backup);val restored=verifier.unlock(pass)
   val out=file.startWrite();try{out.write(backup);file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e}
   lock();key=verifier.key?.copyOf();salt=verifier.salt?.copyOf()
   return restored
  }finally{verifier.lock();temp.delete();pass.fill('\u0000')}
 }

}
