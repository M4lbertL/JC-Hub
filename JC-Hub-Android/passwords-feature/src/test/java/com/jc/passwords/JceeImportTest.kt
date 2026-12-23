package com.jc.passwords

import android.util.Base64
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.*
import javax.crypto.spec.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class JceeImportTest {
 private val pass="synthetic legacy master".toCharArray()
 private val records=JSONArray().put(JSONObject().put("id","one").put("name","Example Mail").put("email","alex@example.invalid").put("password","Synthetic-only-47!").put("url","https://example.invalid").put("category","Personal").put("favorite",true).put("customField","kept encrypted"))
 private fun encrypted(body:String=JSONObject().put("items",records).toString(),textSalt:Boolean=false,declared:Int=1):ByteArray {
  val saltText="00112233445566778899aabbccddeeff";val salt=if(textSalt)saltText.toByteArray()else saltText.chunked(2).map{it.toInt(16).toByte()}.toByteArray();val spec=PBEKeySpec(pass,salt,310000,256)
  val key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded;spec.clearPassword();val iv=ByteArray(12){(it+1).toByte()};val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv));val data=c.doFinal(body.toByteArray());key.fill(0)
  return JSONObject().put("format",JceeImport.FORMAT).put("version",1).put("encrypted",true).put("app","JCEE Pass").put("kdf",JSONObject().put("name","PBKDF2").put("hash","SHA-256").put("iterations",310000).put("salt",saltText)).put("cipher",JSONObject().put("name","AES-GCM").put("iv",Base64.encodeToString(iv,Base64.NO_WRAP))).put("data",Base64.encodeToString(data,Base64.NO_WRAP)).put("itemCount",declared).toString().toByteArray()
 }
 @Test fun suppliedEnvelopeStyleDecryptsAndMapsLoginFieldsWithoutLosingExtras(){
  val payload=JceeImport.decrypt(encrypted(),pass);val list=payload.lists.first();val rows=JceeImport.preview(list,JceeImport.mapping(list.records),emptyList());val l=rows.single().login
  assertEquals("Example Mail",l.title);assertEquals("alex@example.invalid",l.username);assertEquals("Synthetic-only-47!",l.password);assertEquals("Personal",l.folder);assertTrue(l.favourite);assertTrue(rows.single().selected)
  assertTrue(l.extra.getValue("JCEE Pass original record").contains("kept encrypted"));val merged=JceeImport.merge(VaultContents(),rows);assertEquals(merged,VaultContents.decode(merged.encode()))
 }
 @Test fun utf8SaltVariantIsAcceptedOnlyWhenTheAuthenticationTagIsValid(){assertEquals(1,JceeImport.decrypt(encrypted(textSalt=true),pass).lists.first().records.size)}
 @Test fun wrongPasswordTamperingAndExcessiveKdfAreRejected(){
  val bytes=encrypted();assertTrue(runCatching{JceeImport.decrypt(bytes,"incorrect".toCharArray())}.isFailure)
  val o=JSONObject(String(bytes));o.put("data",Base64.encodeToString(ByteArray(64),Base64.NO_WRAP));assertTrue(runCatching{JceeImport.decrypt(o.toString().toByteArray(),pass)}.isFailure)
  o.getJSONObject("kdf").put("iterations",Int.MAX_VALUE);assertTrue(runCatching{JceeImport.envelope(o.toString().toByteArray())}.isFailure)
 }
 @Test fun duplicatesAreSkippedAndExplicitKeepBothNeverOverwritesExisting(){
  val p=JceeImport.decrypt(encrypted(),pass);val list=p.lists.first();val first=JceeImport.preview(list,JceeImport.mapping(list.records),emptyList());val existing=JceeImport.merge(VaultContents(),first)
  val repeated=JceeImport.preview(list,JceeImport.mapping(list.records),existing.logins);assertTrue(repeated.single().duplicate);assertFalse(repeated.single().selected);assertEquals(existing,JceeImport.merge(existing,repeated))
  val both=JceeImport.merge(existing,repeated.map{it.copy(selected=true)});assertEquals(2,both.logins.size);assertEquals(2,both.logins.map{it.id}.distinct().size);assertEquals(existing.logins.first(),both.logins.first())
 }
 @Test fun nestedAndCustomFieldMappingKeepMissingPasswordsOutOfImport(){
  val custom=JSONArray().put(JSONObject().put("label","Custom").put("credentials",JSONObject().put("email","a@example.invalid").put("credentialValue","Synthetic!")))
  val payload=JceeImport.decrypt(encrypted(JSONObject().put("vault",JSONObject().put("entries",custom)).toString()),pass);val list=payload.lists.first();val auto=JceeImport.mapping(list.records);assertTrue(auto.password.isEmpty());assertFalse(JceeImport.preview(list,auto,emptyList()).single().selected)
  val corrected=auto.copy(password="credentials.credentialValue");assertTrue(JceeImport.preview(list,corrected,emptyList()).single().selected)
 }
 @Test fun all77SyntheticRecordsCanBePreviewedAndImportedWithoutTruncation(){
  val items=JSONArray();for(i in 1..77)items.put(JSONObject().put("id","record-$i").put("title","Service $i").put("username","user$i@example.invalid").put("password","Synthetic-only-$i!"))
  val p=JceeImport.decrypt(encrypted(JSONObject().put("items",items).toString(),declared=77),pass);assertEquals(77,p.declaredCount)
  val list=p.lists.first();val rows=JceeImport.preview(list,JceeImport.mapping(list.records),emptyList());assertEquals(77,rows.size);assertTrue(rows.all{it.selected})
  val imported=JceeImport.merge(VaultContents(),rows);assertEquals(77,imported.logins.size);assertEquals("user77@example.invalid",imported.logins.last().username)
 }

}
