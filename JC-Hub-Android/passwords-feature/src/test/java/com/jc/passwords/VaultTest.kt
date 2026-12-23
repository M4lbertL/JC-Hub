package com.jc.passwords

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class VaultTest {
 private lateinit var dir:File;private lateinit var store:VaultStore
 private val master="test-only unique master 47".toCharArray()
 private val entry=Login(id="test",title="Synthetic account",username="test@example.invalid",password="Synthetic-Secret-6842!",website="https://example.invalid",notes="Synthetic private note")
 @Before fun start(){dir=Files.createTempDirectory("jc-vault-test").toFile();store=VaultStore(dir)}
 @After fun end(){store.lock();dir.deleteRecursively()}
 @Test fun plaintextNeverAppearsOnDiskAndLockRejectsAccess(){
  store.create(master);store.put(entry);val encrypted=store.export();val raw=String(encrypted,Charsets.ISO_8859_1)
  listOf(entry.title,entry.username,entry.password,entry.notes,String(master)).forEach{assertFalse(raw.contains(it))}
  store.lock();assertFalse(store.unlocked);assertTrue(runCatching{store.read()}.isFailure);assertTrue(runCatching{store.put(entry)}.isFailure);assertTrue(runCatching{store.export()}.isFailure)
  val reopened=VaultStore(dir);reopened.unlock(master);assertEquals(entry,reopened.read().logins.single());reopened.lock()
 }
 @Test fun wrongPasswordAndTamperedCiphertextCannotUnlock(){
  store.create(master);store.put(entry);val data=store.export();store.lock()
  assertTrue(runCatching{store.unlock("wrong password".toCharArray())}.isFailure);assertFalse(store.unlocked)
  for(index in listOf(4,20,32,data.lastIndex)){
   val bad=data.copyOf();bad[index]=(bad[index].toInt() xor 1).toByte();assertTrue(runCatching{VaultCrypto.open(bad,master)}.isFailure)
  }
  assertTrue(runCatching{VaultCrypto.open(ByteArray(10),master)}.isFailure)
 }
 @Test fun everyWriteUsesAFreshNonceAndKeepsGeneratorPreferences(){
  store.create(master);store.put(entry);val before=store.export();val options=GeneratorOptions(length=32,symbols=false,readable=true)
  store.save(store.read().copy(generator=options));val after=store.export();assertFalse(before.contentEquals(after));assertFalse(before.copyOfRange(20,32).contentEquals(after.copyOfRange(20,32)))
  store.lock();store.unlock(master);assertEquals(options,store.read().generator)
 }
 @Test fun masterChangeReencryptsAndOldBackupKeepsOldPassword(){
  store.create(master);store.put(entry);val backup=store.export();val new="new test-only master password 62".toCharArray()
  assertTrue(runCatching{store.changeMaster("wrong".toCharArray(),new)}.isFailure)
  store.changeMaster(master,new);store.lock();assertTrue(runCatching{store.unlock(master)}.isFailure);store.unlock(new);assertEquals(entry,store.read().logins.single())
  val opened=VaultCrypto.open(backup,master);assertEquals(entry,opened.first.logins.single());opened.second.fill(0)
 }
 @Test fun restoreWorksOnANewDeviceAndMergeNeverOverwritesExistingEntries(){
  store.create(master);store.put(entry);val backup=store.export();val targetDir=File(dir,"other-device");val other=VaultStore(targetDir)
  assertEquals(1,other.restore(backup,master));assertEquals(entry,other.read().logins.single())
  other.put(entry.copy(title="Locally edited"));assertEquals(0,other.restore(backup,master));assertEquals("Locally edited",other.read().logins.single().title)
  other.lock();assertTrue(runCatching{other.restore(backup,master)}.isFailure);other.unlock(master);assertEquals("Locally edited",other.read().logins.single().title);other.lock()
 }
 @Test fun editingAndDeletingPersistAndInvalidEntriesDoNotOverwriteTheVault(){
  store.create(master);store.put(entry);store.put(entry.copy(username="edited@example.invalid",favourite=true));assertEquals(1,store.read().logins.size)
  val before=store.export();assertTrue(runCatching{store.put(entry.copy(password=""))}.isFailure);assertArrayEquals(before,store.export())
  store.verify(master);assertTrue(runCatching{store.verify("incorrect".toCharArray())}.isFailure)
  store.delete(entry.id);store.lock();store.unlock(master);assertTrue(store.read().logins.isEmpty())
 }
 @Test fun creatingAnExistingVaultOrWeakMasterCannotOverwriteData(){
  assertTrue(runCatching{store.create("short".toCharArray())}.isFailure);assertFalse(store.exists)
  store.create(master);store.put(entry);assertTrue(runCatching{store.create(master)}.isFailure);assertEquals(entry,store.read().logins.single())
 }
 @Test fun allGeneratorFiltersProduceOnlyAllowedCharactersAndEverySelectedGroup(){
  for(mask in 1..15)for(readable in listOf(false,true)){
   val o=GeneratorOptions(length=24,upper=mask and 1!=0,lower=mask and 2!=0,digits=mask and 4!=0,symbols=mask and 8!=0,readable=readable,punctuation="!@#_")
   val groups=PasswordGenerator.groups(o);repeat(10){val result=PasswordGenerator.generate(o);assertEquals(24,result.length);assertTrue(result.all{it in groups.joinToString("")});assertTrue(groups.all{g->result.any{it in g}});if(readable)assertTrue(result.none{it in "O0Il1o|`'\""})}
  }
 }
 @Test fun generatorValidatesBoundsEmptyGroupsAndCustomSymbols(){
  assertTrue(runCatching{PasswordGenerator.generate(GeneratorOptions(upper=false,lower=false,digits=false,symbols=false))}.isFailure)
  assertTrue(runCatching{PasswordGenerator.generate(GeneratorOptions(length=7))}.isFailure);assertTrue(runCatching{PasswordGenerator.generate(GeneratorOptions(length=129))}.isFailure)
  assertTrue(runCatching{PasswordGenerator.generate(GeneratorOptions(punctuation="abc"))}.isFailure);assertTrue(runCatching{PasswordGenerator.generate(GeneratorOptions(punctuation=""))}.isFailure)
  assertEquals(128,PasswordGenerator.generate(GeneratorOptions(length=128)).length)
  assertEquals(100,(1..100).map{PasswordGenerator.generate(GeneratorOptions())}.toSet().size)
 }
}
