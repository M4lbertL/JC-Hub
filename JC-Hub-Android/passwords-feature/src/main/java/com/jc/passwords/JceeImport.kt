package com.jc.passwords

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal data class JceeRecords(val path:String,val records:List<JSONObject>)
internal data class JceePayload(val lists:List<JceeRecords>,val declaredCount:Int?)
internal data class JceeMapping(val title:String="",val username:String="",val password:String="",val website:String="",val folder:String="",val notes:String="")
internal data class JceeDraft(val index:Int,val login:Login,val issue:String="",val duplicate:Boolean=false,val selected:Boolean=false)
internal object JceeImport {
 const val FORMAT="JCEE_PASS_ENCRYPTED_VAULT"
 fun envelope(bytes:ByteArray):JSONObject {
  require(bytes.size<=VaultCrypto.MAX_BYTES){"Export is too large"}
  val o=runCatching{JSONObject(String(bytes,Charsets.UTF_8))}.getOrElse{throw IllegalArgumentException("Choose an encrypted JCEE Pass JSON export")}
  require(o.optString("format")==FORMAT&&o.optInt("version")==1&&o.optBoolean("encrypted")){"Not a supported encrypted JCEE Pass v1 export"}
  val k=o.getJSONObject("kdf");val c=o.getJSONObject("cipher")
  require(k.getString("name").equals("PBKDF2",true)&&k.getString("hash").equals("SHA-256",true)&&k.getInt("iterations") in 100000..2000000&&c.getString("name").equals("AES-GCM",true)){"Unsupported JCEE Pass encryption settings"}
  require(k.getString("salt").length in 16..256);require(base64(c.getString("iv")).size==12){"Unsupported JCEE Pass IV"};require(base64(o.getString("data")).size in 16..VaultCrypto.MAX_BYTES)
  return o
 }
 private fun base64(s:String):ByteArray {require(s.length<=VaultCrypto.MAX_BYTES*2&&s.matches(Regex("[A-Za-z0-9+/=\\s]+"))){"Invalid encrypted data encoding"};return Base64.decode(s,Base64.DEFAULT)}
 fun decrypt(bytes:ByteArray,password:CharArray):JceePayload {
  require(password.size in 1..1024){"Enter the JCEE Pass master password"}
  val o=envelope(bytes);val k=o.getJSONObject("kdf");val saltText=k.getString("salt");val iterations=k.getInt("iterations");val iv=base64(o.getJSONObject("cipher").getString("iv"));val ciphertext=base64(o.getString("data"))
  val salts=buildList{if(saltText.matches(Regex("[0-9a-fA-F]+"))&&saltText.length%2==0)add(saltText.chunked(2).map{it.toInt(16).toByte()}.toByteArray());add(saltText.toByteArray(Charsets.UTF_8))}.distinctBy{it.toList()}
  // Legacy exporters used either hexadecimal bytes or UTF-8 salt text. Accept only a valid GCM tag.
  for(salt in salts){
   val spec=PBEKeySpec(password,salt,iterations,256);val key=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
   try{for(size in listOf(32,16)){
    val candidate=key.copyOf(size)
    val plain=try{val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,SecretKeySpec(candidate,"AES"),GCMParameterSpec(128,iv));c.doFinal(ciphertext)}catch(e:Exception){null}finally{candidate.fill(0)}
    if(plain!=null){try{return payload(plain,o.optInt("itemCount",-1).takeIf{it>=0})}finally{plain.fill(0)}}
   }}finally{key.fill(0)}
  }
  throw IllegalArgumentException("Wrong JCEE Pass password, damaged export, or unsupported encryption details. Nothing was imported.")
 }
 private fun payload(bytes:ByteArray,count:Int?):JceePayload {
  val text=String(bytes,Charsets.UTF_8).trim();val root:Any=try{if(text.startsWith("["))JSONArray(text)else JSONObject(text)}catch(e:Exception){throw IllegalArgumentException("The decrypted export has an unsupported data layout")}
  val lists=mutableListOf<JceeRecords>()
  fun walk(value:Any,path:String,depth:Int){if(depth>4||lists.size>30)return
   when(value){
    is JSONArray->{require(value.length()<=2000){"Maximum 2,000 imported records"};val rows=List(value.length()){i->value.optJSONObject(i)?:JSONObject().put("unsupportedValue",value.opt(i))};if(rows.isNotEmpty())lists.add(JceeRecords(path.ifBlank{"Items"},rows))}
    is JSONObject->{val keys=value.keys().asSequence().toList();if(keys.isNotEmpty()&&keys.all{value.opt(it)is JSONObject}&&keys.size<=2000&&keys.any{fields(value.getJSONObject(it)).isNotEmpty()}){lists.add(JceeRecords(path.ifBlank{"Items"},keys.map{key->JSONObject(value.getJSONObject(key).toString()).apply{if(!has("id"))put("id",key)}}))};keys.forEach{key->val child=value.opt(key);if(child is JSONObject||child is JSONArray)walk(child,if(path.isBlank())key else "$path.$key",depth+1)}}
   }
  }
  walk(root,"",0)
  if(lists.isEmpty()&&root is JSONObject&&fields(root).keys.any{it.substringAfterLast('.').equals("password",true)})lists.add(JceeRecords("Item",listOf(root)))
  require(lists.isNotEmpty()){"No login list was found. The original export was kept unchanged."}
  val ranked=lists.distinctBy{it.path}.sortedByDescending{list->list.records.sumOf{r->val m=mapping(listOf(r));(if(m.password.isNotBlank())1000 else 0)+(if(m.title.isNotBlank())10 else 0)+(if(m.username.isNotBlank())1 else 0)}}
  return JceePayload(ranked,count)
 }
 fun fields(record:JSONObject):Map<String,String> {
  val out=linkedMapOf<String,String>()
  fun walk(o:JSONObject,prefix:String,depth:Int){if(depth>4)return;o.keys().asSequence().forEach{key->val path=if(prefix.isEmpty())key else "$prefix.$key";when(val v=o.opt(key)){is JSONObject->walk(v,path,depth+1);is JSONArray->if((0 until v.length()).all{v.opt(it)is String})out[path]=(0 until v.length()).joinToString(", "){v.getString(it)};null,JSONObject.NULL->{};else->out[path]=v.toString()}}}
  walk(record,"",0);return out
 }
 fun mapping(records:List<JSONObject>):JceeMapping {
  val keys=records.take(30).flatMap{fields(it).keys}.distinct()
  fun key(vararg aliases:String)=aliases.firstNotNullOfOrNull{alias->keys.firstOrNull{it.substringAfterLast('.').replace(Regex("[^A-Za-z]"),"").equals(alias,true)}}.orEmpty()
  return JceeMapping(key("title","name","service","siteName","label","accountName"),key("username","email","login","user","userName","loginName"),key("password","pass","pwd"),key("website","url","uri","site","loginUrl"),key("folder","group","category","collection"),key("notes","note","description","comment","remarks"))
 }
 private fun same(a:Login,b:Login)=a.title.equals(b.title,true)&&a.username==b.username&&a.password==b.password&&a.website==b.website
 fun preview(list:JceeRecords,m:JceeMapping,existing:List<Login>):List<JceeDraft> {
  val seen=mutableListOf<Login>()
  return list.records.mapIndexed{i,record->
   val f=fields(record);fun value(key:String)=f[key].orEmpty()
   val sourceId=f.entries.firstOrNull{it.key.substringAfterLast('.').equals("id",true)}?.value
   val fingerprint=sourceId?:listOf(value(m.title),value(m.username),value(m.website),value(m.password)).joinToString("\u0000")
   val id=UUID.nameUUIDFromBytes(("JCEE Pass|"+fingerprint).toByteArray(Charsets.UTF_8)).toString()
   val favourite=f.entries.any{it.key.substringAfterLast('.').lowercase()in listOf("favourite","favorite","starred","isfavorite")&&it.value.lowercase()in listOf("true","1")}
   val raw=record.toString()
   val l=Login(id=id,title=value(m.title),username=value(m.username),password=value(m.password),website=value(m.website),folder=value(m.folder),notes=value(m.notes),favourite=favourite,extra=mapOf("JCEE Pass original record" to raw))
   val issue=when{l.title.isBlank()->"Map or enter a name";l.password.isEmpty()->"Map or enter a password";raw.length>64000->"Record is too large; review it separately";else->runCatching{VaultContents(listOf(l)).validate();""}.getOrElse{it.message?:"Review the record fields"}}
   val duplicate=(existing+seen).any{same(it,l)};val conflict=existing.any{it.id==id&&!same(it,l)};seen.add(l)
   JceeDraft(i,l,issue,duplicate,issue.isEmpty()&&!duplicate&&!conflict)
  }
 }
 fun merge(current:VaultContents,rows:List<JceeDraft>):VaultContents {
  val result=current.logins.toMutableList()
  rows.filter{it.selected}.forEach{r->require(r.issue.isEmpty());val l=if(result.any{it.id==r.login.id})r.login.copy(id=UUID.randomUUID().toString())else r.login;result.add(l)}
  return current.copy(logins=result).validate()
 }
}
