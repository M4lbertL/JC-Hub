package com.jc.authenticator
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.io.File
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class AuthStoreTest{
 @Test fun encryptedRoundTripWrongPasswordAndNewRestore(){
  val dir=Files.createTempDirectory("auth-test").toFile()
  try{
   val store=AuthStore(File(dir,"primary.jca"));val pass="synthetic-password"
   assertTrue(store.unlock(pass.toCharArray()).isEmpty())
   val token=Token("synthetic","Example","tester","GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
   store.save(listOf(token));val backup=store.backup()
   assertFalse(backup.toString(Charsets.UTF_8).contains(token.secret))
   store.lock()
   assertThrows(IllegalArgumentException::class.java){store.unlock("incorrect-password".toCharArray())}
   assertEquals(listOf(token),store.unlock(pass.toCharArray()));store.lock()
   val restored=AuthStore(File(dir,"restored.jca"))
   assertEquals(listOf(token),restored.restoreNew(backup,pass.toCharArray()))
   assertThrows(IllegalArgumentException::class.java){restored.restoreNew(backup,pass.toCharArray())}
   restored.lock()
  }finally{dir.deleteRecursively()}
 }
}
