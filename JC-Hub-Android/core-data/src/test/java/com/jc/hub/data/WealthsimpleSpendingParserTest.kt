package com.jc.hub.data

import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class WealthsimpleSpendingParserTest {
 private val cash=BAccount(id="ws-cash",bank="Wealthsimple",name="Spending",type="chequing",opening=193974,openingDate="2026-01-01")
 private val profile=BProfile(cash.id,"Spending")
 private fun l(t:String,y:Int,x:Int=110,h:Int=28)=OcrLine(t,x,y,x+300,y+h)
 private val header=listOf(l("Spending activity",90),l("Quick filters",160),l("Type",160,300),l("Holdings",160,450))
 private fun block(desc:String,amount:String,detail:String,balance:String,y:Int)=listOf(l(desc,y),l(amount,y,490),l(detail,y+38,h=21),l(balance,y+38,580,21))
 // Synthetic names with the same geometry, amounts and dates as the supplied bank screenshot.
 private val activity=header+listOf(l("YESTERDAY",280,h=18))+block("FRIEND A...","$60.00 CAD","Interac e-Transfer","$764.78",340)+block("FRIEND B...","$500.00 CAD","Interac e-Transfer","$704.78",465)+listOf(l("OCTOBER 29, 2026",615,h=18))+block("Wealthsimple credit card","− $150.00 CAD","Credit card payment","$204.78",670)+block("FRIEND C","− $900.00 CAD","Interac e-Transfer","$354.78",790)+block("FRIEND D","− $750.00 CAD","Interac e-Transfer","$1,254.78",920)+block("PAYROLL COMPANY","$865.04 CAD","Direct deposit","$2,004.78",1045)+listOf(l("OCTOBER 28, 2026",1195,h=18))+block("FRIEND C","− $800.00 CAD","Interac e-Transfer","$1,139.74",1250)
 private fun parse(lines:List<OcrLine> = activity,anchor:LocalDate?=LocalDate.of(2026,10,31),height:Int=1536)=BankScreenshotParser.parse(lines,cash,profile,height,screenshotDate=anchor)
 @Test fun screenshotHasSevenTransactionsAndNoRunningBalances(){
  val scan=parse();assertEquals("",scan.mismatch);assertEquals(7,scan.rows.size)
  assertEquals(listOf(6000L,50000L,15000L,90000L,75000L,86504L,80000L),scan.rows.map{it.amount})
  assertTrue(scan.rows.all{it.selected});assertTrue(scan.fields.isEmpty())
  assertFalse(scan.rows.any{it.amount in listOf(76478L,70478L,20478L,35478L,125478L,200478L,113974L)})
  assertEquals(listOf("transfer","transfer","transfer","transfer","transfer","income","transfer"),scan.rows.map{it.kind})
  assertEquals(listOf("in","in","out","out","out","","out"),scan.rows.map{it.direction})
  val state=BState(accounts=listOf(cash),transactions=scan.rows.map{it.tx(cash.id)}).validate()
  assertEquals(76478L,state.balance(cash));assertEquals(86504L,state.income("2026-10","CAD"));assertEquals(0L,state.spending("2026-10","CAD"))
 }
 @Test fun yesterdayRequiresCaptureDateAndNeverUsesUploadDate(){
  val rows=parse(anchor=null).rows;assertNull(rows[0].date);assertNull(rows[1].date);assertFalse(rows[0].selected);assertTrue(rows[0].issue.contains("taken-on"));assertEquals("2026-10-29",rows[2].date)
  assertEquals("2026-10-30",parse().rows.first().date)
  assertEquals("2025-12-31",parse(anchor=LocalDate.of(2026,1,1)).rows.first().date)
 }
 @Test fun subtitleWithBalanceButMissingMainAmountIsNotAnIncome(){
  val lines=header+listOf(l("OCTOBER 29, 2026",280),l("PAYROLL COMPANY",340),l("Direct deposit",378,h=21),l("$2,004.78",378,580,21))
  val row=parse(lines).rows.single();assertNull(row.amount);assertFalse(row.selected);assertTrue(row.issue.startsWith("Amount needs review"))
 }
 @Test fun detachedSmallBalanceNeverBecomesTheMissingPrimaryAmount(){
  val lines=header+listOf(l("OCTOBER 29, 2026",280),l("FRIEND",340),l("$764.78",378,580,21),l("Interac e-Transfer",410,h=21))
  val row=parse(lines).rows.single();assertNull(row.amount);assertFalse(row.selected)
 }
 @Test fun combinedMerchantAndAmountAndDetachedCurrencyDoNotCreateExtraRows(){
  val lines=header+listOf(l("OCTOBER 29, 2026",280),l("FRIEND A...$60.00 CAD",340),l("Interac e-Transfer $764.78",378,h=21),l("FRIEND B",465),l("-",465,470),l("$500.00",465,490),l("CAD",465,650),l("Interac e-Transfer",503,h=21),l("$704.78",503,580,21))
  val rows=parse(lines).rows;assertEquals(2,rows.size);assertEquals(listOf(6000L,50000L),rows.map{it.amount});assertEquals(listOf("in","out"),rows.map{it.direction});assertTrue(rows.all{it.selected})
 }
 @Test fun detachedPrimaryAmountIsAcceptedButLaterBalanceIsIgnored(){
  val lines=header+listOf(l("OCTOBER 29, 2026",280),l("FRIEND",340),l("$60.00 CAD",370,490),l("Interac e-Transfer",392,h=21),l("$764.78",392,580,21))
  assertEquals(6000L,parse(lines).rows.single().amount)
 }
 @Test fun croppedTopAndBottomStayForReview(){
  val lines=header+block("STORE","− $20.00 CAD","Purchase","$50.00",300)+listOf(l("OCTOBER 29, 2026",420))+block("OTHER STORE","− $10.00 CAD","Purchase","$40.00",480)
  val rows=parse(lines,height=545).rows;assertEquals(2,rows.size);assertNull(rows.first().date);assertFalse(rows.first().selected);assertTrue(rows.last().issue.startsWith("Partial row"));assertFalse(rows.last().selected)
 }
 @Test fun spendingProfileRoundTripsAndCannotBeAssignedToCredit(){
  assertEquals("ws_spending",resolvedScannerLayout(cash,profile));val explicit=profile.copy(layout="ws_spending")
  assertEquals(explicit,BudgetJson.decode(BudgetJson.encode(BState(accounts=listOf(cash),profiles=listOf(explicit)))).profiles.single())
  assertTrue(runCatching{BState(accounts=listOf(cash.copy(type="credit")),profiles=listOf(explicit)).validate()}.isFailure)
  assertEquals("generic",resolvedScannerLayout(cash,profile.copy(layout="generic")))
 }
 @Test fun spendingAndCreditHeadersRejectTheWrongAccount(){
  val card=cash.copy(type="credit");assertTrue(BankScreenshotParser.parse(activity,card,BProfile(card.id,"Credit"),1536).mismatch.isNotBlank())
  val credit=header.map{if(it.text=="Spending activity")it.copy(text="Wealthsimple credit card activity")else it}+listOf(l("OCTOBER 29, 2026",280))+block("STORE","− $20.00 CAD","Purchase","$40.00",340)
  assertTrue(parse(credit).mismatch.isNotBlank())
 }
 @Test fun purchaseAndInterestHaveCorrectBudgetEffects(){
  val lines=header+listOf(l("OCTOBER 29, 2026",280))+block("STORE","− $20.00 CAD","Purchase","$50.00",340)+block("Wealthsimple","$2.00 CAD","Interest payment","$70.00",460)
  val rows=parse(lines).rows;assertEquals(listOf("expense","interest"),rows.map{it.kind});assertTrue(rows.all{it.selected})
 }
 @Test fun croppedCardRepaymentMerchantIsNotMistakenForACreditAccountHeader(){
  val lines=block("Wealthsimple credit card","- $150.00 CAD","Credit card payment","$200.00",50)+listOf(l("OCTOBER 29, 2026",200))+block("FRIEND","$20.00 CAD","Interac e-Transfer","$350.00",250)
  val scan=parse(lines);assertEquals("",scan.mismatch);assertEquals(2,scan.rows.size);assertNull(scan.rows.first().date);assertEquals("transfer",scan.rows.first().kind)
 }

}
