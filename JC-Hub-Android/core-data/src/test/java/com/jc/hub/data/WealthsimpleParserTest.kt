package com.jc.hub.data

import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class WealthsimpleParserTest {
 private val card=BAccount(id="ws",bank="Wealthsimple",name="Credit",type="credit",opening=100000,openingDate="2026-01-01")
 private val profile=BProfile(card.id,"Card",layout="ws_credit",balanceField="Amount owed")
 private fun l(t:String,y:Int,x:Int=20,h:Int=24)=OcrLine(t,x,y,x+300,y+h)
 private val header=listOf(l("Wealthsimple credit card activity",30),l("Quick filters",90),l("Pending",160),l("2 transactions",200))
 private val activity=header+listOf(l("YESTERDAY",260),l("Credit card payment",320),l("$125.00 CAD",320,500),l("From: Chequing",360,h=18),l("DELIVERY STORE",420),l("−$42.35 CAD",420,500),l("Purchase",460,h=18),l("Pending",460,650,18),l("OCTOBER 28, 2026",520),l("COFFEE SHOP",580),l("−$11.82 CAD",580,500),l("Purchase",620,h=18),l("Wealthsimple",680),l("−$60.63 CAD",680,500),l("Interest charge",720,h=18))
 private fun parse(lines:List<OcrLine> = activity,date:LocalDate?=LocalDate.of(2026,10,30),height:Int=1000)=BankScreenshotParser.parse(lines,card,profile,height,screenshotDate=date)
 @Test fun purchasePaymentInterestAndPendingHaveSeparateEffects(){
  val r=parse();assertEquals(4,r.rows.size)
  assertEquals(listOf("payment","expense","expense","expense"),r.rows.map{it.kind})
  assertEquals(listOf("posted","pending","posted","posted"),r.rows.map{it.status})
  assertEquals("Interest & Fees",r.rows.last().category);assertTrue(r.rows.all{it.selected})
  val state=BState(accounts=listOf(card),transactions=r.rows.map{it.tx(card.id)}).validate()
  assertEquals(94745L,state.balance(card));assertEquals(7245L,state.spending("2026-10","CAD"));assertEquals(0L,state.income("2026-10","CAD"))
 }
 @Test fun yesterdayUsesCaptureDateAndKeepsAbsoluteDates(){
  val rows=parse(date=LocalDate.of(2026,11,1)).rows
  assertEquals(listOf("2026-10-31","2026-10-31","2026-10-28","2026-10-28"),rows.map{it.date})
  assertTrue(rows.first().notes.contains("Screenshot taken on: 2026-11-01"));assertTrue(rows.first().notes.contains("Date heading: YESTERDAY"))
  assertEquals("2025-12-31",screenshotHeadingDate("Yesterday","MMM d, yyyy",LocalDate.of(2026,1,1)))
  assertEquals("2026-01-01",screenshotHeadingDate("Today","MMM d, yyyy",LocalDate.of(2026,1,1)))
 }
 @Test fun noCaptureDateDoesNotGuessYesterday(){
  val r=parse(date=null).rows
  assertNull(r.first().date);assertFalse(r.first().selected);assertTrue(r.first().issue.contains("taken-on"));assertEquals("2026-10-28",r.last().date)
 }
 @Test fun croppedTopDoesNotBorrowNextHeadingAndBottomIsFlagged(){
  val lines=header+listOf(l("COFFEE SHOP",260),l("−$12.00 CAD",260,500),l("Purchase",300,h=18),l("OCTOBER 17, 2026",360),l("OTHER STORE",420),l("−$15.00 CAD",420,500),l("Purchase",460,h=18))
  val r=parse(lines,height=482).rows
  assertEquals(2,r.size);assertNull(r.first().date);assertFalse(r.first().selected);assertTrue(r.last().issue.contains("Partial"))
 }
 @Test fun selectedParserCannotSilentlySwitchInstitutions(){
  val td=card.copy(id="td",bank="TD")
  val result=BankScreenshotParser.parse(activity,td,BProfile(td.id,"TD",layout="td_credit"),1000)
  assertTrue(result.mismatch.isNotBlank())
  val cash=card.copy(id="cash",type="chequing")
  assertTrue(BankScreenshotParser.parse(activity,cash,BProfile(cash.id,"Cash"),1000).mismatch.isNotBlank())
  assertEquals("ws_credit",resolvedScannerLayout(card,profile.copy(layout="auto")))
  assertEquals("generic",resolvedScannerLayout(card.copy(bank="Unknown"),profile.copy(layout="auto")))
 }
 @Test fun captureMetadataOnlyAcceptsValidOriginalDate(){
  assertEquals("2026-10-30",parseOriginalCaptureDate("2026:10:30 19:32:10"));assertNull(parseOriginalCaptureDate(null));assertNull(parseOriginalCaptureDate("2026:02:30 12:00:00"))
 }
 @Test fun accountLabelsDisambiguateInstitutionsLastFourAndDuplicates(){
  val td=card.copy(id="td",bank="TD",last4="1234")
  assertTrue(accountPickerLabel(td).contains("TD"));assertTrue(accountPickerLabel(td).contains("1234"))
  assertNotEquals(accountPickerLabel(card),accountPickerLabel(td))
  val twin=card.copy(id="twin");val all=listOf(card,twin)
  assertNotEquals(accountPickerLabel(card,all),accountPickerLabel(twin,all))
  assertEquals(profile,BudgetJson.decode(BudgetJson.encode(BState(accounts=listOf(card),profiles=listOf(profile)))).profiles.single())
 }
 @Test fun pendingMatchRequiresOneExactAmountCandidate(){
  val pending=BTx(id="p",account=card.id,kind="expense",description="COFFEE *SHOP",amount=1200,date="2026-10-28",status="pending")
  val posted=pending.copy(id="s",description="Coffee Shop",status="posted",date="2026-10-30")
  assertEquals(pending,pendingMatch(posted,listOf(pending)));assertNull(pendingMatch(posted.copy(amount=1201),listOf(pending)));assertNull(pendingMatch(posted,listOf(pending,pending.copy(id="p2"))))
 }
 @Test fun tdChequingRelativeHeadingUsesTheSameCaptureDate(){
  val a=card.copy(id="td",bank="TD",type="chequing")
  val lines=listOf(l("TD CHEQUING ACCOUNT",30),l("Transactions",100),l("YESTERDAY",200),l("E-TRANSFER FRIEND",260),l("$25.00",260,500),l("e-Transfer",300,h=18))
  val result=BankScreenshotParser.parse(lines,a,BProfile(a.id,"TD",layout="td_deposit"),700,screenshotDate=LocalDate.of(2026,11,1))
  assertEquals("2026-10-31",result.rows.single().date);assertEquals("transfer",result.rows.single().kind);assertEquals("in",result.rows.single().direction)
  assertNull(BankScreenshotParser.parse(lines,a,BProfile(a.id,"TD",layout="td_deposit"),700).rows.single().date)
 }

}
