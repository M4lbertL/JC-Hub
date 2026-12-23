package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class TdCreditParserTest {
 private val card=BAccount(id="card",bank="TD",name="Visa",type="credit",opening=200000,openingDate="2026-01-01")
 private val cash=BAccount(id="cash",bank="TD",name="Chequing",opening=300000,openingDate="2026-01-01")
 private fun l(t:String,y:Int,x:Int=20,h:Int=24)=OcrLine(t,x,y,x+350,y+h)
 private val lines=listOf(l("TD CASH BACK VISA* CARD",40),l("$2,000.00",80),l("Transactions",160),l("Posted",220),l("Thursday October 29, 2026",300),l("PAYMENT – THANK YOU",360),l("-$600.00",360,500),l("Wednesday October 28, 2026",430),l("PAYMENT - THANK YOU",490),l("−$400.00",490,500),l("Tuesday October 27, 2026",560),l("GAME STORE",620),l("$8.90",620,500),l("RESTAURANT",680),l("$28.40",680,500),l("VIDEO STORE",740),l("$10.94",740,500),l("Current Statement",800),l("$999.00",840))
 @Test fun tdCardUsesPaymentAndPurchaseRulesAndDateGroups(){
  val result=BankScreenshotParser.parse(lines,card,BProfile(card.id,"TD card"),1000)
  assertEquals(listOf("payment","payment","expense","expense","expense"),result.rows.map{it.kind})
  assertEquals(listOf(60000L,40000L,890L,2840L,1094L),result.rows.map{it.amount})
  assertEquals(listOf("2026-10-29","2026-10-28","2026-10-27","2026-10-27","2026-10-27"),result.rows.map{it.date})
  assertTrue(result.rows.all{it.selected&&it.status=="posted"})
  assertEquals(200000L,result.fields["Amount owed"])
  val state=BState(accounts=listOf(card,cash),transactions=result.rows.map{it.tx(card.id)}).validate()
  assertEquals(104824L,state.balance(card));assertEquals(300000L,state.balance(cash))
  assertEquals(4824L,state.spending("2026-10","CAD"));assertEquals(0L,state.income("2026-10","CAD"))
 }
 @Test fun uncertainNegativeMerchantCreditStaysInReview(){
  val extra=listOf(l("TD VISA CARD",40),l("Transactions",160),l("October 29, 2026",300),l("UNKNOWN MERCHANT",360),l("-$12.00",360,500),l("MERCHANT REFUND",420),l("-$5.00",420,500))
  val r=BankScreenshotParser.parse(extra,card,BProfile(card.id,"Card"),800)
  assertEquals("review",r.rows[0].kind);assertFalse(r.rows[0].selected)
  assertEquals("refund",r.rows[1].kind)
 }
 @Test fun profileRulesAreIsolatedAndPersistedWithLegacyDefaults(){
  val cp=BProfile(card.id,"Visa",layout="td_credit",balanceField="Amount owed")
  val dp=BProfile(cash.id,"Deposit",unsigned="money_in",layout="td_deposit")
  val state=BState(accounts=listOf(card,cash),profiles=listOf(cp,dp)).validate()
  assertEquals(state,BudgetJson.decode(BudgetJson.encode(state)))
  val legacy=org.json.JSONObject(BudgetJson.encode(state));legacy.getJSONArray("profiles").getJSONObject(0).remove("layout")
  assertEquals("auto",BudgetJson.decode(legacy.toString()).profiles[0].layout)
  assertTrue(BankScreenshotParser.parse(lines,cash,dp,1000).mismatch.isNotBlank())
  assertTrue(BankScreenshotParser.parse(lines,card.copy(bank="RBC"),cp,1000).mismatch.isNotBlank())
  val generic=BankScreenshotParser.parse(lines,card,cp.copy(layout="generic",unsigned="review"),1000)
  assertEquals(listOf("payment","payment","review","review","review"),generic.rows.map{it.kind})
  assertThrows(IllegalArgumentException::class.java){BankScreenshotParser.parse(lines,card,dp,1000)}
  val deposits=listOf(l("TD CHEQUING ACCOUNT",40),l("Transactions",160),l("October 29, 2026",300),l("DEPOSIT",360),l("$25.00",360,500),l("$125.00",400,500,18),l("STORE",460),l("-$5.00",460,500),l("$120.00",500,500,18))
  val r=BankScreenshotParser.parse(deposits,cash,dp,800)
  assertEquals(listOf("income","expense"),r.rows.map{it.kind});assertEquals(2,r.rows.size)
 }
 @Test fun cardOnlyPaymentRoundTripsInCsvWithoutInventingFundingAccount(){
  val t=BTx(account=card.id,description="PAYMENT - THANK YOU",kind="payment",amount=10000,date="2026-10-29")
  val s=BState(accounts=listOf(card,cash),transactions=listOf(t)).validate()
  val table=BudgetCsv.parse(BudgetCsv.export(s))
  val row=BudgetCsv.rows(table,BudgetCsv.Mapping(kind=3,category=4,status=5,to=8,currency=9,notes=10),card,s).single()
  assertEquals("",row.issue);assertEquals("payment",row.kind);assertEquals("",row.to)
  assertEquals(190000L,BudgetJson.decode(BudgetJson.encode(s)).balance(card))
 }
 @Test fun pendingSectionAndFooterAreNotPostedTransactionsOrBalances(){
  val r=BankScreenshotParser.parse(listOf(l("TD VISA CARD",40),l("$100.00",80),l("Transactions",160),l("Pending",220),l("October 29, 2026",300),l("STORE",360),l("$5.00",360,500),l("Current Statement",420),l("$123.00",480)),card,BProfile(card.id,"Card"),800)
  assertEquals("pending",r.rows.single().status);assertEquals(mapOf("Amount owed" to 10000L),r.fields)
 }
}
