package com.jc.authenticator

import android.security.keystore.KeyProperties
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class AuthBiometricsTest {
 @Test fun authenticatedWrappingPreservesJca1AndMasterFallback(){
  val dir=Files.createTempDirectory("synthetic-auth-bio").toFile()
  try{
   val store=AuthStore(File(dir,"auth.jca"))
   val token=Token("test","Example","demo","GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
   store.unlock("synthetic-master".toCharArray());store.save(listOf(token))
   val before=store.backup()
   val wrapping=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
   val bio=AuthBiometrics(dir){wrapping}
   val raw=store.keyForBiometrics();val salt=store.saltForUnlock()
   bio.storeAuthenticated(bio.enrollmentCipher(salt),raw,salt);raw.fill(0);store.lock()
   val recovered=bio.authenticatedKey(bio.unlockCipher(salt),salt)
   assertEquals(listOf(token),store.unlockWithKey(recovered,salt));recovered.fill(0)
   assertArrayEquals(before,store.backup());store.lock()
   assertThrows(IllegalArgumentException::class.java){store.unlockWithKey(ByteArray(32),salt)}
   assertThrows(IllegalArgumentException::class.java){bio.unlockCipher(ByteArray(16))}
   assertEquals(listOf(token),store.unlock("synthetic-master".toCharArray()))
   store.lock();bio.disable()
   assertFalse(bio.enabled)
  }finally{dir.deleteRecursively()}
 }
 @Test fun freshStrongBiometricPolicy(){
  val spec=AuthBiometrics.keySpec()
  assertTrue(spec.isUserAuthenticationRequired);assertEquals(0,spec.userAuthenticationValidityDurationSeconds)
  assertEquals(KeyProperties.AUTH_BIOMETRIC_STRONG,spec.userAuthenticationType)
  assertTrue(spec.isInvalidatedByBiometricEnrollment)
 }
 @Test fun rejectsNonTotpAndAcceptsSyntheticQr(){
  val t=parseTotpUri("otpauth://totp/Example:demo?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=Example&algorithm=SHA1&digits=6&period=30")
  assertEquals("Example",t.issuer);assertEquals("demo",t.account);assertEquals(30,t.period)
  assertThrows(IllegalArgumentException::class.java){parseTotpUri("https://example.invalid/")}
  assertThrows(IllegalArgumentException::class.java){parseTotpUri("otpauth://hotp/Example?secret=GEZDGNBVGY3TQOJQ")}
 }
}
