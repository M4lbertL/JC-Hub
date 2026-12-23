package com.jc.passwords

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal data class Login(val id:String=UUID.randomUUID().toString(),val title:String,val username:String="",val password:String,val website:String="",val folder:String="",val notes:String="",val favourite:Boolean=false,val extra:Map<String,String> = emptyMap())
internal data class GeneratorOptions(val length:Int=20,val upper:Boolean=true,val lower:Boolean=true,val digits:Boolean=true,val symbols:Boolean=true,val readable:Boolean=true,val punctuation:String="!@#$%&*+-_=?")
internal object PasswordGenerator {
 private val random=SecureRandom()
 fun groups(o:GeneratorOptions):List<String> {
  require(o.length in 8..128){"Choose a length from 8 to 128"}
  require(o.punctuation.length<=64&&o.punctuation.all{it in '!'..'~'&&!it.isLetterOrDigit()}){"Symbols must be punctuation without spaces"}
  val ambiguous="O0Il1o|`'\""
  val groups=listOfNotNull(if(o.upper)"ABCDEFGHIJKLMNOPQRSTUVWXYZ"else null,if(o.lower)"abcdefghijklmnopqrstuvwxyz"else null,if(o.digits)"0123456789"else null,if(o.symbols)o.punctuation else null).map{g->g.filter{!o.readable||it !in ambiguous}.toSet().joinToString("")}
  require(groups.isNotEmpty()&&groups.all{it.isNotEmpty()}){"Select at least one nonempty character group"};return groups
 }
 fun generate(o:GeneratorOptions):String {
  val groups=groups(o);val pool=groups.joinToString("")
  // Rejection sampling is uniform across outputs that contain every enabled group.
  repeat(10000){val candidate=CharArray(o.length){pool[random.nextInt(pool.length)]};if(groups.all{g->candidate.any{it in g}})return String(candidate);candidate.fill('\u0000')}
  error("Could not generate a password; try different filters")
 }
}
internal data class VaultContents(val logins:List<Login> = emptyList(),val generator:GeneratorOptions=GeneratorOptions(),val confirmBiometrics:Boolean=true,val autoLockSeconds:Int=60,val accent:String="blue") {
 fun validate():VaultContents {
  require(logins.size<=2000&&logins.map{it.id}.distinct().size==logins.size){"Vault contains too many or duplicate entries"}
  logins.forEach{require(it.id.isNotBlank()&&it.id.length<=80&&it.title.isNotBlank()&&it.title.length<=120&&it.username.length<=512&&it.password.isNotEmpty()&&it.password.length<=4096&&it.website.length<=2048&&it.folder.length<=80&&it.notes.length<=16000&&it.extra.size<=20&&it.extra.all{(k,v)->k.length<=80&&v.length<=64000}){"Check entry fields and their lengths"}}
  require(autoLockSeconds in listOf(30,60,300)&&accent in listOf("blue","cyan","mint","violet","amber"));PasswordGenerator.groups(generator);return this
 }
 fun encode():ByteArray {
  validate();val g=generator
  return JSONObject().put("schema",1).put("confirmBiometrics",confirmBiometrics).put("autoLockSeconds",autoLockSeconds).put("accent",accent).put("entries",JSONArray().apply{logins.forEach{l->put(JSONObject().put("id",l.id).put("title",l.title).put("username",l.username).put("password",l.password).put("website",l.website).put("folder",l.folder).put("notes",l.notes).put("favourite",l.favourite).put("extra",JSONObject(l.extra)))}}).put("generator",JSONObject().put("length",g.length).put("upper",g.upper).put("lower",g.lower).put("digits",g.digits).put("symbols",g.symbols).put("readable",g.readable).put("punctuation",g.punctuation)).toString().toByteArray(Charsets.UTF_8).also{require(it.size<=VaultCrypto.MAX_BYTES){"Vault is too large"}}
 }
 companion object {
  fun decode(bytes:ByteArray):VaultContents {
   require(bytes.size<=VaultCrypto.MAX_BYTES);val o=JSONObject(String(bytes,Charsets.UTF_8));require(o.getInt("schema")==1){"Unsupported vault version"}
   val a=o.getJSONArray("entries");require(a.length()<=2000);val g=o.optJSONObject("generator")?:JSONObject()
   return VaultContents(List(a.length()){i->val l=a.getJSONObject(i);Login(l.getString("id"),l.getString("title"),l.optString("username"),l.getString("password"),l.optString("website"),l.optString("folder"),l.optString("notes"),l.optBoolean("favourite"),l.optJSONObject("extra")?.let{e->e.keys().asSequence().associateWith{e.getString(it)}}?:emptyMap())},GeneratorOptions(g.optInt("length",20),g.optBoolean("upper",true),g.optBoolean("lower",true),g.optBoolean("digits",true),g.optBoolean("symbols",true),g.optBoolean("readable",true),g.optString("punctuation","!@#$%&*+-_=?")),o.optBoolean("confirmBiometrics",true),o.optInt("autoLockSeconds",60),o.optString("accent","blue")).validate()
  }
 }
}
internal object VaultCrypto {
 const val MAX_BYTES=5_000_000
 private val magic="JCV1".toByteArray(Charsets.US_ASCII)
 private val random=SecureRandom()
 fun salt()=ByteArray(16).also(random::nextBytes)
 fun key(password:CharArray,salt:ByteArray):ByteArray {
  require(password.size in 1..1024&&salt.size==16){"Invalid master password"}
  val spec=PBEKeySpec(password,salt,600000,256)
  return try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
 }
 fun header(bytes:ByteArray):ByteArray {require(bytes.size in 48..MAX_BYTES+100&&bytes.copyOfRange(0,4).contentEquals(magic)){"Not a supported encrypted JC vault"};return bytes.copyOfRange(4,20)}
 fun encrypt(contents:VaultContents,key:ByteArray,salt:ByteArray):ByteArray {
  require(key.size==32&&salt.size==16);val aad=magic+salt;val nonce=ByteArray(12).also(random::nextBytes);val plain=contents.encode()
  try{val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce));c.updateAAD(aad);return aad+nonce+c.doFinal(plain)}finally{plain.fill(0)}
 }
 fun decrypt(bytes:ByteArray,key:ByteArray):VaultContents {
  header(bytes);require(key.size==32)
  val plain=try{val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,bytes.copyOfRange(20,32)));c.updateAAD(bytes.copyOfRange(0,20));c.doFinal(bytes.copyOfRange(32,bytes.size))}catch(e:Exception){throw IllegalArgumentException("Wrong master password or damaged vault")}
  try{return VaultContents.decode(plain)}finally{plain.fill(0)}
 }
 fun open(bytes:ByteArray,password:CharArray):Triple<VaultContents,ByteArray,ByteArray> {val salt=header(bytes);val key=key(password,salt);return try{Triple(decrypt(bytes,key),key,salt)}catch(e:Exception){key.fill(0);throw e}}
}
/** Only ciphertext ever reaches disk; all access to entries requires an unlocked session. */
internal class VaultStore(private val dir:File) {
 private companion object{val locks=java.util.concurrent.ConcurrentHashMap<String,Any>()}
 private val fileMutex=locks.getOrPut(dir.canonicalPath){Any()}
 private var fileRevision:ByteArray?=null
 private val readRevision=ThreadLocal<ByteArray>()
 private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
 constructor(context:Context):this(File(context.noBackupFilesDir,"password-vault"))
 private val file=AtomicFile(File(dir,"vault.jcv"))
 private var key:ByteArray?=null;private var salt:ByteArray?=null;private var contents:VaultContents?=null
 val exists get()=file.baseFile.exists()||File(file.baseFile.path+".bak").exists()
 val unlocked get()=key!=null
 @Synchronized fun read():VaultContents{
  val k=key?:error("Unlock the vault first");val current=bytes();val revision=digest(current)
  if(fileRevision?.contentEquals(revision)!=true){contents=VaultCrypto.decrypt(current,k);fileRevision=revision}
  readRevision.set(revision.copyOf());return requireNotNull(contents)
 }
 @Synchronized fun lock(){key?.fill(0);key=null;salt?.fill(0);salt=null;contents=null}
 private fun bytes():ByteArray=synchronized(fileMutex){require(file.baseFile.length()<=VaultCrypto.MAX_BYTES+100);file.readFully().also{VaultCrypto.header(it)}}
 private fun write(bytes:ByteArray)=synchronized(fileMutex){
  val current=if(exists)digest(this.bytes())else null;val expected=readRevision.get()?:fileRevision
  require(if(current==null)expected==null else expected?.contentEquals(current)==true){"Vault changed in another window. Unlock again before saving."}
  dir.mkdirs();val stream=file.startWrite();try{stream.write(bytes);file.finishWrite(stream);fileRevision=digest(bytes);readRevision.set(fileRevision?.copyOf())}catch(e:Exception){file.failWrite(stream);throw e}}
 @Synchronized fun create(master:CharArray)=synchronized(fileMutex){check(!exists){"A vault already exists"};require(master.size in 8..256){"Use a master password of 8–256 characters"};val s=VaultCrypto.salt();val k=VaultCrypto.key(master,s);try{val data=VaultContents();write(VaultCrypto.encrypt(data,k,s));lock();key=k;salt=s;contents=data}catch(e:Exception){k.fill(0);throw e}}
 @Synchronized fun unlock(master:CharArray){val raw=bytes();val(data,k,s)=VaultCrypto.open(raw,master);lock();key=k;salt=s;contents=data;fileRevision=digest(raw);readRevision.set(fileRevision?.copyOf())}
 @Synchronized fun verify(master:CharArray){val s=salt?:error("Unlock the vault first");val k=VaultCrypto.key(master,s);try{require(MessageDigest.isEqual(k,key)){"Incorrect master password"}}finally{k.fill(0)}}
 @Synchronized fun save(next:VaultContents){val k=key?:error("Unlock the vault first");write(VaultCrypto.encrypt(next,k,requireNotNull(salt)));contents=next}
 @Synchronized fun addOnly(entry:Login):Boolean=synchronized(fileMutex){
  val old=read();val existing=old.logins.firstOrNull{it.id==entry.id}
  if(existing!=null){require(existing==entry){"Hub cannot change an existing login"};false}else{save(old.copy(logins=old.logins+entry));true}
 }
 @Synchronized fun put(entry:Login){val old=read();save(old.copy(logins=old.logins.filterNot{it.id==entry.id}+entry))}
 @Synchronized fun delete(id:String){val old=read();save(old.copy(logins=old.logins.filterNot{it.id==id}))}
 @Synchronized fun export():ByteArray {check(unlocked){"Unlock the vault first"};return bytes()}
 @Synchronized fun biometricSalt():ByteArray=VaultCrypto.header(bytes())
 @Synchronized fun biometricKey(master:CharArray):ByteArray{verify(master);return requireNotNull(key).copyOf()}
 @Synchronized fun unlockBiometric(authenticatedKey:ByteArray){val bytes=bytes();val data=VaultCrypto.decrypt(bytes,authenticatedKey);val s=VaultCrypto.header(bytes);lock();key=authenticatedKey.copyOf();salt=s;contents=data;fileRevision=digest(bytes);readRevision.set(fileRevision?.copyOf())}
 @Synchronized fun verifyBiometric(authenticatedKey:ByteArray){check(unlocked);require(MessageDigest.isEqual(authenticatedKey,key)){"Unlock with your master password"}}
 @Synchronized fun changeMaster(old:CharArray,new:CharArray){verify(old);require(new.size in 8..256){"Use a master password of 8–256 characters"};val s=VaultCrypto.salt();val k=VaultCrypto.key(new,s);try{val data=read();write(VaultCrypto.encrypt(data,k,s));lock();key=k;salt=s;contents=data}catch(e:Exception){k.fill(0);throw e}}
 @Synchronized fun restore(bytes:ByteArray,backupMaster:CharArray):Int {
  val (data,k,s)=VaultCrypto.open(bytes,backupMaster)
  try{if(!exists){write(bytes);lock();key=k.copyOf();salt=s.copyOf();contents=data;return data.logins.size}
   val old=read();val added=data.logins.filter{entry->old.logins.none{it.id==entry.id}}
   save(old.copy(logins=old.logins+added));return added.size
  }finally{k.fill(0);s.fill(0)}
 }
}
