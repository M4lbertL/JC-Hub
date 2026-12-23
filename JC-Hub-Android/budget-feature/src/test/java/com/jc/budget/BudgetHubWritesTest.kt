package com.jc.budget

import android.content.pm.ProviderInfo
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.jc.hub.data.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class BudgetHubWritesTest{
 private val c get()=RuntimeEnvironment.getApplication()
 private val a=BAccount(id="first",name="Daily",opening=100000,openingDate="2026-01-01")
 private val card=BAccount(id="card-two",name="Travel",type="credit",last4="2222",openingDate="2026-01-01")
 private val old=BTx(id="keep",account="first",description="Existing purchase",amount=500,date="2026-12-01",updated=1)
 private val pending=BTx(id="pending",account="card-two",description="Pending purchase",amount=700,date="2026-12-02",status="pending",updated=1)
 @Before fun seed(){BudgetStore(c).use{it.change{BState(accounts=listOf(a,card),transactions=listOf(old,pending),settings=BSettings(retainScreenshots=true))}}}
 private fun state()=BudgetStore(c).use{it.state()}
 private fun tx()=BTx(account=card.id,description="Synthetic new purchase",amount=1234,date="2026-12-03",source="JC Hub",updated=5)
 private fun request(t:BTx)=JSONObject().put("operation","transaction").put("tx",draftTx(t))
 private fun send(doc:JSONObject,image:Boolean=false):android.os.Bundle{
  val id=UUID.randomUUID().toString();val writer=BudgetHubWrites(c)
  fun write(name:String,bytes:ByteArray){val uri=Uri.parse("content://test/hub-inbox/$id/$name");ParcelFileDescriptor.AutoCloseOutputStream(writer.open(uri,"wt")).use{it.write(bytes)}}
  write("request.json",doc.toString().toByteArray());if(image)write("image-0.png",byteArrayOf(1,2,3));return writer.commit(id)
 }
 @Test fun addsToChosenCardUsingSameStoreAndRetriesDoNotDuplicate(){val t=tx();assertEquals(1,send(request(t)).getInt("saved"));send(request(t));assertEquals(3,state().transactions.size);assertEquals(card.id,state().transactions.first{it.id==t.id}.account);assertEquals(old,state().transactions.first{it.id==old.id});assertEquals(pending,state().transactions.first{it.id==pending.id})}
 @Test fun cannotOverwriteExistingOrBypassDuplicateAndMissingAccountChecks(){val t=tx();send(request(t));val before=state();assertTrue(runCatching{send(request(t.copy(amount=9000)))}.isFailure);assertEquals(before,state());assertTrue(runCatching{send(request(t.copy(id=bid())))}.isFailure);assertTrue(runCatching{send(request(t.copy(id=bid(),account="missing")))}.isFailure);assertEquals(before,state())}
 @Test fun scansAppendRetainScreenshotsAndHistoryWithoutChangingPendingOrBalances(){val t=tx();val row=ReviewRow(t,selected=true);val doc=JSONObject().put("operation","scan").put("account",card.id).put("rows",draftRows(listOf(row)));send(doc,true);val after=state();assertEquals(pending,after.transactions.first{it.id==pending.id});assertEquals(listOf(a,card),after.accounts);assertTrue(after.batches.single().replaced.isEmpty());val saved=after.transactions.first{it.id==t.id};assertTrue(File(c.filesDir,"budget-screens/${saved.attachment}").isFile);send(doc);assertEquals(after,state());BudgetStore(c).use{it.undoImport(after.batches.single().id)};assertEquals(listOf(old,pending),state().transactions)}
 @Test fun rejectsPendingReplacementBalanceUpdatesAndAllManagementOperations(){val before=state();val t=tx();val row=ReviewRow(t,selected=true,pending=pending.id,replace=true);val doc=JSONObject().put("operation","scan").put("account",card.id).put("rows",draftRows(listOf(row)));assertTrue(runCatching{send(doc)}.isFailure);doc.put("rows",draftRows(listOf(row.copy(pending="",replace=false)))).put("saveBalance",true);assertTrue(runCatching{send(doc)}.isFailure);listOf("delete","update","undo","rule").forEach{op->assertTrue(runCatching{send(JSONObject().put("operation",op))}.isFailure)};assertEquals(before,state())}
 @Test fun providerRejectsUntrustedUidAndManagementEndpoints(){val provider=BudgetProvider();provider.attachInfo(c,ProviderInfo().apply{authority="test.budget"});assertTrue(runCatching{provider.delete(Uri.parse("content://test/entries/budget"),null,null)}.isFailure);try{org.robolectric.shadows.ShadowBinder.setCallingUid(android.os.Process.myUid()+1000);assertTrue(runCatching{provider.call("hub_inline",null,null)}.isFailure)}finally{org.robolectric.shadows.ShadowBinder.setCallingUid(android.os.Process.myUid())}}
 @Test fun stagingIsWriteOnlyAndCannotEscapeDirectory(){val writer=BudgetHubWrites(c);listOf("content://test/hub-inbox/no/request.json","content://test/hub-inbox/${UUID.randomUUID()}/../other","content://test/hub-inbox/${UUID.randomUUID()}/wrong.json").forEach{assertTrue(runCatching{writer.open(Uri.parse(it),"wt")}.isFailure)};assertTrue(runCatching{writer.open(Uri.parse("content://test/hub-inbox/${UUID.randomUUID()}/request.json"),"r")}.isFailure)}
}
