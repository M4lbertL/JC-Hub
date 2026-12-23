package com.jc.passwords

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Hardware/system-authenticated wrapping only; never persist a raw vault key. */
internal class VaultBiometrics(private val directory:File,private val keySource:(Boolean)->SecretKey = ::androidBiometricKey){
 constructor(c:Context):this(File(c.noBackupFilesDir,"password-vault"))
 private val file=AtomicFile(File(directory,"biometric.wrap"))
 val enabled get()=file.baseFile.exists()
 private val magic="JCBIO1".toByteArray(Charsets.US_ASCII)
 private fun aad(salt:ByteArray)=magic+salt
 fun enrollmentCipher(salt:ByteArray):Cipher{require(salt.size==16);return Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,keySource(true))}}
 fun storeAuthenticated(cipher:Cipher,vaultKey:ByteArray,salt:ByteArray){
  require(vaultKey.size==32&&salt.size==16&&cipher.iv.size==12)
  cipher.updateAAD(aad(salt))
  val bytes=aad(salt)+cipher.iv+cipher.doFinal(vaultKey)
  directory.mkdirs();val output=file.startWrite();try{output.write(bytes);file.finishWrite(output)}catch(e:Exception){file.failWrite(output);throw e}
 }
 private fun record(salt:ByteArray):ByteArray{val data=file.readFully();require(data.size==82&&data.copyOfRange(0,22).contentEquals(aad(salt))){"Biometric unlock needs to be enabled again with your master password"};return data}
 fun unlockCipher(salt:ByteArray):Cipher{val data=record(salt);return Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,keySource(false),GCMParameterSpec(128,data.copyOfRange(22,34)))}}
 fun authenticatedKey(cipher:Cipher,salt:ByteArray):ByteArray=record(salt).let{cipher.updateAAD(aad(salt));cipher.doFinal(it.copyOfRange(34,it.size))}.also{require(it.size==32)}
 fun disable(){file.delete();runCatching{KeyStore.getInstance("AndroidKeyStore").apply{load(null)}.deleteEntry(BIOMETRIC_ALIAS)}}
 companion object {
  const val BIOMETRIC_ALIAS="jc.passwords.biometric.v1"
  fun keySpec():KeyGenParameterSpec {
   val b=KeyGenParameterSpec.Builder(BIOMETRIC_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true)
   if(Build.VERSION.SDK_INT>=30)b.setUserAuthenticationParameters(0,KeyProperties.AUTH_BIOMETRIC_STRONG)else @Suppress("DEPRECATION") b.setUserAuthenticationValidityDurationSeconds(-1)
   return b.build()
  }
 }
}
private fun androidBiometricKey(create:Boolean):SecretKey {
 val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 if(store.containsAlias(VaultBiometrics.BIOMETRIC_ALIAS))return store.getKey(VaultBiometrics.BIOMETRIC_ALIAS,null)as SecretKey
 check(create){"Biometric key is unavailable; use your master password"}
 return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(VaultBiometrics.keySpec())}.generateKey()
}
