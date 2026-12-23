package com.jc.passwords

import android.os.Bundle
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.*

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class VaultHubWritesTest{
 private val c get()=RuntimeEnvironment.getApplication()
 private val master="Synthetic master password 123!"
 private val old=Login(id="keep",title="Existing",password="Original-password!42")
 @Before fun seed(){VaultStore(c).apply{create(master.toCharArray());put(old);lock()}}
 private fun request(id:String=UUID.randomUUID().toString(),password:String="New-synthetic-password!77")=Bundle().apply{putString("request",id);putString("title","Synthetic Hub login");putString("username","example@example.invalid");putString("password",password);putCharArray("master",master.toCharArray())}
 private fun read()=VaultStore(c).let{try{it.unlock(master.toCharArray());it.read()}finally{it.lock()}}
 private fun bytes()=VaultStore(c).let{try{it.unlock(master.toCharArray());it.export()}finally{it.lock()}}
 @Test fun addsToExistingEncryptedStoreAndIdenticalRetryDoesNothing(){val id=UUID.randomUUID().toString();val args=request(id);val chars=args.getCharArray("master")!!;val result=VaultHubWrites(c).add(args);assertEquals(setOf("saved","id"),result.keySet());assertTrue(chars.all{it=='\u0000'});assertFalse(args.containsKey("master"));val before=bytes();VaultHubWrites(c).add(request(id));assertArrayEquals(before,bytes());assertEquals(old,read().logins.first{it.id==old.id});assertEquals(2,read().logins.size);val raw=String(before,Charsets.ISO_8859_1);assertFalse(raw.contains(master));assertFalse(raw.contains("New-synthetic-password!77"))}
 @Test fun overwriteDeleteUpdateAndWrongMasterAreRejected(){val id=UUID.randomUUID().toString();VaultHubWrites(c).add(request(id));val before=bytes();assertTrue(runCatching{VaultHubWrites(c).add(request(id,"Rewritten-password!"))}.isFailure);assertTrue(runCatching{VaultHubWrites(c).add(request().apply{putCharArray("master","Wrong master password".toCharArray())})}.isFailure);val provider=VaultShortcutProvider();provider.attachInfo(c,android.content.pm.ProviderInfo().apply{authority="test.vault"});listOf("hub_edit_login","hub_delete_login","hub_restore").forEach{assertTrue(runCatching{provider.call(it,id,request(id))}.isFailure)};assertTrue(runCatching{provider.delete(android.net.Uri.parse("content://test/frequent"),null,null)}.isFailure);assertArrayEquals(before,bytes())}
 @Test fun simultaneousSameIdCannotOverwrite(){val id=UUID.randomUUID().toString();val start=CountDownLatch(1);val success=ConcurrentLinkedQueue<String>();val errors=ConcurrentLinkedQueue<Throwable>();val workers=listOf("First-password!","Second-password!").map{password->Thread{start.await();try{VaultHubWrites(c).add(request(id,password));success.add(password)}catch(t:Throwable){errors.add(t)}}.apply{start()}};start.countDown();workers.forEach{it.join(20000)};assertTrue(workers.none{it.isAlive});assertEquals(1,success.size);assertEquals(1,errors.size);assertEquals(success.single(),read().logins.first{it.id==id}.password);assertEquals(old,read().logins.first{it.id==old.id})}
 @Test fun openToolSessionRefreshesAndStaleWorkerCannotEraseHubAddition(){val tool=VaultStore(c);tool.unlock(master.toCharArray());val oldContents=tool.read();val id=UUID.randomUUID().toString();VaultHubWrites(c).add(request(id));assertTrue(runCatching{tool.save(oldContents)}.isFailure);assertTrue(tool.read().logins.any{it.id==id});tool.put(Login(title="Added in tool",password="Tool-password-3!"));assertEquals(3,read().logins.size);tool.lock()}
 @Test fun firstVaultNeedsExplicitConfirmationAndNeverResetsExisting(){java.io.File(c.noBackupFilesDir,"password-vault").deleteRecursively();assertTrue(runCatching{VaultHubWrites(c).add(request())}.isFailure);assertFalse(VaultStore(c).exists);VaultHubWrites(c).add(request().apply{putBoolean("create_new",true);putCharArray("confirm_master",master.toCharArray())});val before=bytes();assertTrue(runCatching{VaultHubWrites(c).add(request().apply{putBoolean("create_new",true);putCharArray("master","different master".toCharArray());putCharArray("confirm_master","different master".toCharArray())})}.isFailure);assertArrayEquals(before,bytes())}
 @Test fun providerRejectsOtherUid(){val provider=VaultShortcutProvider();provider.attachInfo(c,android.content.pm.ProviderInfo().apply{authority="test.vault"});try{org.robolectric.shadows.ShadowBinder.setCallingUid(android.os.Process.myUid()+1000);assertTrue(runCatching{provider.call("hub_add_login",null,request())}.isFailure)}finally{org.robolectric.shadows.ShadowBinder.setCallingUid(android.os.Process.myUid())}}
}
