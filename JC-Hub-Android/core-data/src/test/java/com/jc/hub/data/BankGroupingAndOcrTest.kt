package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BankGroupingAndOcrTest {
 private val card=BAccount(id="visa",bank="TD",name="Visa",type="credit",opening=100000,openingDate="2026-01-01")
 private val cash=BAccount(id="cash",bank="TD Canada Trust",name="Chequing",opening=100000,openingDate="2026-01-01")
 private fun l(t:String,y:Int,x:Int=20)=OcrLine(t,x,y,x+350,y+24)
 @Test fun croppedHeaderLostMinusAndArrowArtifactsStillRecognizeRepayments(){
  val input=listOf(l("October 29, 2026",50),l("> PAYMENT - THANK YOU",100),l("$60.00 >",100,500),l("October 28, 2026",180),l("PAYMENT – THANK YOU",230),l("$40.00",230,500),l("October 27, 2026",300),l("STORE",350),l("$5.00",350,500))
  val result=BankScreenshotParser.parse(input,card,BProfile(card.id,"TD credit",layout="auto"),700)
  assertEquals(listOf("payment","payment","expense"),result.rows.map{it.kind})
  assertTrue(result.rows.all{it.selected&&it.issue.isEmpty()})
  assertFalse(result.rows[0].description.startsWith(">"))
  val state=BState(accounts=listOf(card),transactions=result.rows.map{it.tx(card.id)}).validate()
  assertEquals(90500L,state.balance(card));assertEquals(500L,state.spending("2026-10","CAD"));assertEquals(0L,state.income("2026-10","CAD"))
 }
 @Test fun tdDepositAutomaticallyClassifiesIncomeExpenseAndBothTransferDirections(){
  val input=listOf(l("TD STUDENT CHEQUING ACCOUNT",10),l("Transactions",60),l("October 29, 2026",120),l("PAYROLL DEPOSIT",180),l("$50.00",180,500),l("SHOP",240),l("-$5.00",240,500),l("I0001 TFR-FR 123456",300),l("$25.00",300,500),l("TFR-TO 987654",360),l("-$10.00",360,500))
  val rows=BankScreenshotParser.parse(input,cash,BProfile(cash.id,"TD deposit"),700).rows
  assertEquals(listOf("income","expense","transfer","transfer"),rows.map{it.kind})
  assertEquals(listOf("","","in","out"),rows.map{it.direction});assertTrue(rows.all{it.selected})
  val state=BState(accounts=listOf(cash),transactions=rows.map{it.tx(cash.id)}).validate()
  assertEquals(106000L,state.balance(cash));assertEquals(5000L,state.income("2026-10","CAD"));assertEquals(500L,state.spending("2026-10","CAD"))
  val table=BudgetCsv.parse(BudgetCsv.export(state));val imported=BudgetCsv.rows(table,BudgetCsv.Mapping(kind=3,status=5,to=8,direction=11),cash,state)
  assertTrue(imported.all{it.issue.isEmpty()});assertEquals(2,imported.count{it.kind=="transfer"&&it.direction.isNotBlank()})
  assertEquals(state,BudgetJson.decode(BudgetJson.encode(state)))
 }
 @Test fun groupingNormalizesBankNamesButKeepsLedgersCurrenciesAndProfilesSeparate(){
  val usd=cash.copy(id="usd",bank="  td  ",name="USD",currency="USD",opening=1000)
  val other=cash.copy(id="other",bank="Wealthsimple",name="Spending",opening=25000)
  val state=BState(accounts=listOf(card,cash,usd,other),profiles=listOf(BProfile(card.id,"Visa",layout="td_credit"),BProfile(cash.id,"Deposit",layout="td_deposit"))).validate()
  val groups=bankGroups(state.accounts)
  assertEquals(2,groups.size);assertEquals(3,groups[0].accounts.size)
  assertEquals(0L,bankNet(state,groups[0].accounts,"CAD"));assertEquals(1000L,bankNet(state,groups[0].accounts,"USD"))
  assertEquals(listOf("td_credit","td_deposit"),BudgetJson.decode(BudgetJson.encode(state)).profiles.map{it.layout})
 }
 @Test fun cashScreenDoesNotTreatPaymentAcknowledgementAsIncomeWithoutItsOwnRules(){
  val input=listOf(l("Transactions",60),l("October 29, 2026",120),l("PAYMENT THANK YOU",180),l("$50.00",180,500))
  val row=BankScreenshotParser.parse(input,cash.copy(bank="Other Bank"),BProfile(cash.id,"Other",layout="generic"),600).rows.single()
  assertEquals("review",row.kind)
 }
}
