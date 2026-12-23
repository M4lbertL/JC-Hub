package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class SpendingScannerTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val cash=BAccount(id="spend",name="Spending",bank="Wealthsimple",opening=100000,openingDate="2026-01-01")
 private fun l(s:String,y:Int,x:Int=100,h:Int=28)=OcrLine(s,x,y,x+300,y+h)
 private fun parse()=BankScreenshotParser.parse(listOf(l("Spending activity",80),l("Quick filters",150),l("YESTERDAY",250),l("FRIEND",310),l("$60.00 CAD",310,500),l("Interac e-Transfer",348,h=20),l("$1,060.00",348,580,20),l("Wealthsimple credit card",430),l("- $150.00 CAD",430,500),l("Credit card payment",468,h=20),l("$1,000.00",468,580,20)),cash,BProfile(cash.id,"Spending"),800,screenshotDate=LocalDate.of(2026,10,31))
 @Test fun selectedSpendingAccountShowsDedicatedParserAndCreditKeepsItsOwn(){
  val card=cash.copy(id="card",name="Credit",type="credit");val state=BState(accounts=listOf(cash,card))
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column{ScannerFlow(state,cash.id,commit={})}}}}
  compose.onNodeWithText("Parser: Wealthsimple Spending / Chequing").assertExists()
  compose.onNodeWithContentDescription("Target account").performClick()
  compose.onNodeWithText(accountPickerLabel(card,state.accounts)).performClick()
  compose.onNodeWithText("Parser: Wealthsimple Credit").assertExists()
 }
 @Test fun reviewImportsOnlyPrimaryAmountsAndDetectsRepeatImport(){
  val state=BState(accounts=listOf(cash));val preview=reviewRows(parse().rows,cash.id,state)
  assertEquals(2,preview.size);assertTrue(preview.all{it.selected&&it.issue.isEmpty()});assertEquals(listOf(6000L,15000L),preview.map{it.tx.amount})
  BudgetStore(compose.activity).use{store->
   store.change{state};store.importTransactions(preview.map{it.tx})
   val saved=store.state();assertEquals(91000L,saved.balance(cash));assertEquals(0L,saved.spending("2026-10","CAD"));assertEquals(0L,saved.income("2026-10","CAD"));assertTrue(reviewRows(parse().rows,cash.id,saved).all{!it.selected&&it.duplicate.isNotEmpty()})
  }
 }
 @Test fun repaymentOnlyLinksCardWhenExplicitRuleWasSaved(){
  val card=cash.copy(id="card",name="Credit",type="credit",opening=30000)
  val state=BState(accounts=listOf(cash,card),rules=listOf(BRule(contains="Wealthsimple credit card",category="Other",account=cash.id,kind="payment",peer=card.id)))
  val plain=reviewRows(parse().rows,cash.id,state.copy(rules=emptyList())).last();assertEquals("transfer",plain.tx.kind);assertEquals("",plain.tx.to)
  val linked=reviewRows(parse().rows,cash.id,state).last();assertTrue(linked.selected);assertEquals("payment",linked.tx.kind);assertEquals(card.id,linked.tx.to)
  assertEquals(15000L,state.copy(transactions=listOf(linked.tx)).balance(card))
 }
}
