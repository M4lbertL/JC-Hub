package com.jc.passwords

import android.security.keystore.KeyProperties
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BiometricVaultTest {
 private lateinit var dir:File
 @Before fun setup(){dir=Files.createTempDirectory("jc-biometric-test").toFile()}
 @After fun teardown(){dir.deleteRecursively()}
 @Test fun eightCharacterMasterCreatesAndChangesWithoutLosingOldBackup(){
  val store=VaultStore(dir);val pass="eight-ok".toCharArray();store.create(pass);store.put(Login(title="Synthetic",password="example-secret"));val backup=store.export();store.changeMaster(pass,"another8".toCharArray());store.lock();store.unlock("another8".toCharArray());assertEquals(1,store.read().logins.size)
  val old=VaultCrypto.open(backup,pass);assertEquals(1,old.first.logins.size);old.second.fill(0);store.lock()
 }
 @Test fun wrappedKeyNeverAppearsInTheRecordAndIsBoundToTheVaultSalt(){
  val wrapping=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey();val bio=VaultBiometrics(dir){wrapping};val salt=VaultCrypto.salt();val raw=ByteArray(32){it.toByte()}
  bio.storeAuthenticated(bio.enrollmentCipher(salt),raw,salt);assertTrue(bio.enabled)
  val bytes=File(dir,"biometric.wrap").readBytes();assertFalse(bytes.toList().windowed(raw.size).any{it==raw.toList()})
  assertArrayEquals(raw,bio.authenticatedKey(bio.unlockCipher(salt),salt));assertTrue(runCatching{bio.unlockCipher(VaultCrypto.salt())}.isFailure)
  bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();File(dir,"biometric.wrap").writeBytes(bytes);assertTrue(runCatching{bio.authenticatedKey(bio.unlockCipher(salt),salt)}.isFailure)
  bio.disable();assertFalse(bio.enabled)
 }
 @Test fun authenticatedKeyMustActuallyDecryptTheVaultAndMatchCurrentMaster(){
  val store=VaultStore(dir);val master="eight-ok".toCharArray();store.create(master);store.put(Login(title="Synthetic",password="test-secret"));val key=store.biometricKey(master);store.lock()
  assertTrue(runCatching{store.unlockBiometric(ByteArray(32))}.isFailure);assertFalse(store.unlocked)
  store.unlockBiometric(key);assertEquals(1,store.read().logins.size);store.verifyBiometric(key)
  store.changeMaster(master,"new-eight".toCharArray());assertTrue(runCatching{store.verifyBiometric(key)}.isFailure);key.fill(0);store.lock()
 }
 @Test fun keyPolicyRequiresAFreshStrongBiometricAndInvalidatesNewEnrollment(){
  val spec=VaultBiometrics.keySpec();assertTrue(spec.isUserAuthenticationRequired);assertEquals(0,spec.userAuthenticationValidityDurationSeconds);assertEquals(KeyProperties.AUTH_BIOMETRIC_STRONG,spec.userAuthenticationType);assertTrue(spec.isInvalidatedByBiometricEnrollment);assertEquals(256,spec.keySize)
 }
 @Test fun securityPreferencesRoundTripWithExistingLoginData(){
  val data=VaultContents(listOf(Login(title="Test",password="Synthetic-only!")),confirmBiometrics=false,autoLockSeconds=300,accent="mint")
  assertEquals(data,VaultContents.decode(data.encode()))
  assertTrue(runCatching{data.copy(autoLockSeconds=0).validate()}.isFailure)
 }
 @Test fun siteArtworkMatchesRealDomainBoundariesWithoutNetworkLookups(){
  assertEquals("com.google.android.googlequicksearchbox",siteIconPackage("https://accounts.google.com/signin"))
  assertNull(siteIconPackage("https://google.com.evil.invalid"));assertNull(siteIconPackage("https://notgoogle.com"));assertNull(siteIconPackage(""))
 }

}
