package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class TdChequingParserTest {
 private val cash=BAccount(id="td",bank="TD",name="Chequing",opening=57242,openingDate="2026-10-01")
 private val other=BAccount(id="ws",bank="Wealthsimple",name="Spending",openingDate="2026-10-01")
 private fun l(t:String,y:Int,x:Int=25,h:Int=28)=OcrLine(t,x,y,x+350,y+h)
 private fun block(desc:String,amount:String,detail:String,balance:String,y:Int)=listOf(l(desc,y),l(amount,y,520),l(detail,y+45,h=18),l(balance,y+45,520,18))
 private fun lines()=listOf(l("TD STUDENT CHEQUING ACCOUNT",20),l("$300.00",65),l("Transactions",120),l("Friday October 30, 2026",180))+
  block("SEND E-TFR ***AAA","-$50.00","e-Transfer","$300.00",240)+
  block("E-TRANSFER ***BBB","$50.00","e-Transfer","$350.00",370)+
  block("PTS TO: 11112222","-$10.00","Transfer","$300.00",500)+
  listOf(l("Thursday October 29, 2026",630))+
  block("PAYPAL MSP","-$12.42","Pre-auth payment","$310.00",700)+
  block("EXAMPLE INVESTMENT INV","-$100.00","Pre-auth payment","$322.42",830)+
  block("IW304 TFR-TO 33334444","-$150.00","Transfer","$422.42",960)+listOf(l("Home",1120),l("Move Money",1120,450))
 @Test fun transactionBlocksKeepSubtitlesButNeverImportRunningBalances(){
  val scan=BankScreenshotParser.parse(lines(),cash,BProfile(cash.id,"TD chequing",layout="td_deposit"),1250)
  assertEquals(6,scan.rows.size);assertEquals(listOf(5000L,5000L,1000L,1242L,10000L,15000L),scan.rows.map{it.amount})
  assertEquals(listOf("transfer","transfer","transfer","expense","review","transfer"),scan.rows.map{it.kind})
  assertEquals(listOf("out","in","out","","","out"),scan.rows.map{it.direction})
  assertEquals("2026-10-29",scan.rows[3].date);assertEquals(30000L,scan.fields["Account balance"])
  assertTrue(scan.rows[0].notes.contains("e-Transfer"));assertFalse(scan.rows[4].selected)
 }
 @Test fun allETransferSpellingsAndFriendsDefaultToTransfers(){
  for(desc in listOf("E-TRANSFER ***Friend","INTERAC E TRANSFER Friend","E TFR ***Friend")){
   for((amount,direction)in listOf("$25.00" to "in","-$25.00" to "out")){
    val scan=BankScreenshotParser.parse(listOf(l("Transactions",100),l("October 30, 2026",160))+block(desc,amount,"e-Transfer","$100.00",220),cash,BProfile(cash.id,"TD",layout="td_deposit"),500)
    assertEquals("transfer",scan.rows.single().kind);assertEquals(direction,scan.rows.single().direction)
   }
  }
 }
 @Test fun savedAccountRuleClarifiesInvestmentWithoutChangingOtherAccounts(){
  val raw=BankScreenshotParser.parse(lines(),cash,BProfile(cash.id,"TD",layout="td_deposit"),1250).rows[4]
  val rule=BRule(contains="EXAMPLE INVESTMENT",category="Other",account=cash.id,kind="transfer",direction="out",peer=other.id)
  val state=BState(accounts=listOf(cash,other),rules=listOf(rule)).validate()
  val tx=applyScanRule(raw.tx(cash.id),cash.id,state)
  assertEquals("transfer",tx.kind);assertEquals(other.id,tx.to);assertEquals("",tx.direction);assertEquals("",scanTransactionIssue(tx,state,raw.issue))
  val unrelated=applyScanRule(raw.tx(other.id),other.id,state);assertEquals("review",unrelated.kind)
  assertEquals(state,BudgetJson.decode(BudgetJson.encode(state)))
 }
 @Test fun eTransferNoteIsNotUsedToGuessOrCreateAnAccountLink(){
  val row=ScanRow(description="E-TRANSFER ***Friend",amount=2500,date="2026-10-30",kind="transfer",direction="in",notes="From / to: Wealthsimple or Alex")
  val state=BState(accounts=listOf(cash,other));val tx=applyScanRule(row.tx(cash.id),cash.id,state)
  assertEquals("",tx.to);val next=state.copy(transactions=listOf(tx)).validate()
  assertEquals(59742L,next.balance(cash));assertEquals(0L,next.balance(other));assertEquals(0L,next.income("2026-10","CAD"));assertEquals(0L,next.spending("2026-10","CAD"))
  assertTrue(BudgetCsv.export(next).contains("Wealthsimple or Alex"));assertEquals(tx.notes,BudgetJson.decode(BudgetJson.encode(next)).transactions.single().notes)
 }
 @Test fun balancePreviewFollowsOpeningDateAndLeavesSnapshotUntouched(){
  val a=cash.copy(openingDate="2026-10-30",snapshot=30000)
  val old=BTx(account=a.id,date="2026-10-29",description="History",amount=1000)
  val current=old.copy(id="new",date="2026-10-30",amount=500)
  val state=BState(accounts=listOf(a));val preview=importBalancePreview(state,listOf(old,current)).single()
  assertEquals(57242L,preview.second);assertEquals(56742L,preview.third);assertEquals(30000L,state.recorded(a))
 }
 @Test fun missingMainAmountDoesNotPromoteTheSmallerRunningBalance(){
  val scan=BankScreenshotParser.parse(listOf(l("Transactions",100),l("October 30, 2026",160),l("PAYPAL MSP",220),l("Pre-auth payment",265,h=18),l("$100.00",265,520,18)),cash,BProfile(cash.id,"TD",layout="td_deposit"),500)
  assertNull(scan.rows.single().amount);assertFalse(scan.rows.single().selected)
 }
}
