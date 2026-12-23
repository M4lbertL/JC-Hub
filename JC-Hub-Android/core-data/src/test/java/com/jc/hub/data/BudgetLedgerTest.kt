package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetLedgerTest {
 private val cash=BAccount(id="cash",bank="Example",name="Chequing",opening=100000,openingDate="2026-01-01")
 private val credit=BAccount(id="credit",name="Credit",type="credit",opening=20000,limit=300000,openingDate="2026-01-01")
 private fun tx(id:String="tx",account:String="cash",kind:String="expense",amount:Long=1000,to:String="",status:String="posted",date:String="2026-10-20",description:String="Market")=BTx(id=id,account=account,to=to,date=date,description=description,amount=amount,kind=kind,category="Food",status=status)
 private fun state(vararg rows:BTx)=BState(accounts=listOf(cash,credit),transactions=rows.toList()).validate()
 @Test fun creditPaymentsAndTransfersDoNotInflateSpending(){
  val s=state(tx(),tx("purchase","credit",amount=2500),tx("pay",kind="payment",amount=5000,to="credit"),tx("refund","credit","refund",500),tx("pending",amount=9999,status="pending"))
  assertEquals(94000L,s.balance(cash));assertEquals(17000L,s.balance(credit));assertEquals(3000L,s.spending("2026-10","CAD"));assertEquals(0L,s.income("2026-10","CAD"))
 }
 @Test fun currenciesDatesSplitsAndSnapshotStaySeparate(){
  val usd=BAccount(id="usd",name="USD",currency="USD",openingDate="2026-01-01")
  val s=state(tx().copy(splits=mapOf("Food" to 600L,"Transport" to 400L)),tx("older",date="2025-12-31"),tx("refund",kind="refund",amount=100))
   .copy(accounts=listOf(cash.copy(snapshot=12345),credit,usd),transactions=state().transactions+listOf(tx().copy(splits=mapOf("Food" to 600L,"Transport" to 400L)),tx("usd","usd",amount=500),tx("older",date="2025-12-31"),tx("refund",kind="refund",amount=100))).validate()
  assertEquals(99100L,s.balance(cash));assertEquals(12345L,s.recorded(s.account("cash")));assertEquals(500L,s.categorySpent("Food","2026-10","CAD"));assertEquals(500L,s.spending("2026-10","USD"))
 }
 @Test fun invalidValuesAndCrossCurrencyPaymentsAreRejected(){
  assertThrows(IllegalArgumentException::class.java){state(tx(to="credit",kind="transfer"))}
  assertThrows(IllegalArgumentException::class.java){state(tx(amount=0))}
  assertThrows(IllegalArgumentException::class.java){state().copy(accounts=listOf(cash.copy(last4="123"))).validate()}
  assertThrows(IllegalArgumentException::class.java){state(tx().copy(splits=mapOf("Food" to 999L)))}
  assertEquals(1001L,bamount("10.01"));assertThrows(IllegalArgumentException::class.java){bamount("1.001")}
 }
 @Test fun spatialScreenshotParserNeverImportsRunningOrHeaderBalances(){
  fun line(t:String,x:Int,y:Int,w:Int=250,h:Int=24)=OcrLine(t,x,y,x+w,y+h)
  val lines=listOf(line("EXAMPLE CHEQUING ACCOUNT",20,40),line("$526.13",20,80),line("Transactions",20,160),line("Thursday August 27, 2026",20,220),line("TRANSFER RECEIVED",20,300),line("$250.00",500,300,120),line("$431.61",500,340,120,18),line("Wednesday August 26, 2026",20,410),line("STORE",20,470),line("-$75.57",500,470,120),line("$181.61",500,510,120,18),line("Monday August 24, 2026",20,570),line("GYM",20,630),line("-$15.81",500,630,120),line("$257.18",500,670,120,18))
  val scan=BankScreenshotParser.parse(lines,cash,BProfile("cash","Example",unsigned="money_in"),900)
  assertEquals(52613L,scan.fields["Account balance"]);assertEquals(listOf(25000L,7557L,1581L),scan.rows.map{it.amount});assertEquals("2026-08-26",scan.rows[1].date);assertTrue(scan.rows[0].selected);assertEquals("transfer",scan.rows[0].kind);assertEquals("in",scan.rows[0].direction);assertEquals("expense",scan.rows[1].kind)
 }
 @Test fun parserRejectsAccountMismatchAndAmbiguousCredits(){
  val lines=listOf(OcrLine("CREDIT ending in 9876",0,0,400,30),OcrLine("Transactions",0,100,200,130),OcrLine("August 27, 2026",0,200,300,230),OcrLine("STORE $10.00",0,300,500,330))
  val scan=BankScreenshotParser.parse(lines,credit.copy(last4="1234"),BProfile("credit","Card"),500)
  assertTrue(scan.mismatch.isNotBlank());assertFalse(scan.rows.single().selected)
 }
 @Test fun zeroHeaderAndStrictDatesAreHandled(){
  val scan=BankScreenshotParser.parse(listOf(OcrLine("$0.00",0,40,100,70),OcrLine("Transactions",0,100,200,130)),cash,BProfile("cash","Profile"),500)
  assertEquals(0L,scan.fields["Account balance"]);assertNull(bdate("02/30/2026","MM/dd/yyyy"));assertEquals("2026-04-03",bdate("03/04/2026","dd/MM/yyyy"));assertNull(bdate("13/02/2026","MM/dd/yyyy"))
 }
 @Test fun csvHandlesQuotedFieldsZeroDebitsPendingAndDestination(){
  val parsed=BudgetCsv.parse("date,description,debit,credit,status\r\n2026-10-20,\"Market, main\",0.00,25.50,pending\r\n2026-10-21,\"Cafe \"\"North\"\"\",10.01,0,posted")
  val rows=BudgetCsv.rows(parsed,BudgetCsv.Mapping(debit=2,credit=3,status=4),cash,state())
  assertEquals(2550L,rows[0].amount);assertEquals("income",rows[0].kind);assertEquals("pending",rows[0].tx("cash").status);assertEquals("Cafe \"North\"",rows[1].description)
  val payment=BudgetCsv.rows(listOf(listOf("date","desc","amount","kind","to"),listOf("2026-10-20","Payment","50.00","payment","credit")),BudgetCsv.Mapping(kind=3,to=4),cash,state()).single()
  assertEquals("",payment.issue);assertEquals("credit",payment.tx("cash").to)
 }
 @Test fun backupRoundTripAuthenticatesAndPreservesRepeatedLegitimatePurchases(){
  val a=tx("one");val s=state(a,a.copy(id="two"));val json=BudgetJson.encode(s)
  val sealed=BudgetBackup.encrypt(json,"long-password".toCharArray());val restored=BudgetJson.decode(BudgetBackup.decrypt(sealed,"long-password".toCharArray()))
  assertEquals(s,restored);assertThrows(IllegalArgumentException::class.java){BudgetBackup.decrypt(sealed,"wrong-password".toCharArray())}
  sealed[sealed.lastIndex]=(sealed.last().toInt() xor 1).toByte();assertThrows(IllegalArgumentException::class.java){BudgetBackup.decrypt(sealed,"long-password".toCharArray())}
  assertEquals(2,BudgetBackup.restore(state(),s,BackupSelection(),false).transactions.size)
 }
 @Test fun selectiveRestoreCannotLeaveOrphanedTransactions(){
  val incoming=BState(accounts=listOf(cash),transactions=listOf(tx()))
  assertThrows(IllegalStateException::class.java){BudgetBackup.restore(BState(),incoming,BackupSelection(accounts=false),false)}
 }
 @Test fun importUndoAndLegacyMigrationPersistAcrossReopen(){
  val c=RuntimeEnvironment.getApplication();c.deleteDatabase("jc-budget.db");c.deleteDatabase("jc-hub.db")
  HubStore(c).use{it.save("budget","Legacy deposit","memo",5000,id="legacy")}
  BudgetStore(c).use{store->store.migrateLegacy();store.migrateLegacy();assertEquals(1,store.state().transactions.size);store.change{state()};val pending=tx("pending",status="pending");store.saveTx(pending);val posted=tx("posted");val imported=store.importTransactions(listOf(posted),mapOf("posted" to "pending"));assertFalse(imported.transactions.any{it.id=="pending"});store.undoImport(imported.batches.last().id);assertEquals("pending",store.state().transactions.single().status)}
  BudgetStore(c).use{assertEquals("pending",it.state().transactions.single().status)}
 }
 @Test fun editedOrDeletedImportBlocksUndoAndPendingCannotBeReused(){
  val c=RuntimeEnvironment.getApplication();c.deleteDatabase("jc-budget.db")
  BudgetStore(c).use{store->store.change{state()};val result=store.importTransactions(listOf(tx()));store.deleteTx("tx");assertThrows(IllegalArgumentException::class.java){store.undoImport(result.batches.single().id)};store.saveTx(tx("p",status="pending"));assertThrows(IllegalArgumentException::class.java){store.importTransactions(listOf(tx("a"),tx("b")),mapOf("a" to "p","b" to "p"))}}
 }
}
