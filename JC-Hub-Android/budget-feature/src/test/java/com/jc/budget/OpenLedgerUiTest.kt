package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class OpenLedgerUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private lateinit var focus:androidx.compose.ui.focus.FocusManager
 private val account=BAccount(id="cash",bank="TD",name="Chequing",opening=500000,openingDate="2026-01-01")
 private val card=account.copy(id="card",name="Visa",type="credit",opening=80000)
 private fun start(){
  compose.activity.getSharedPreferences("budget-bank-groups",0).edit().clear().commit()
  BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(account,card),transactions=listOf(BTx(id="affirm",account="cash",date=LocalDate.now().toString(),description="AFFIRM",amount=23000)))}}
  compose.activityRule.scenario.onActivity{it.setContent{focus=androidx.compose.ui.platform.LocalFocusManager.current;BudgetScreen(78)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
 }
 private fun field(name:String,value:String){compose.onNodeWithContentDescription(name,substring=false).performScrollTo().performTextReplacement(value)}
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 @Test fun addPopupContainsAllThreeRequestedRoutes(){
  start();compose.onNodeWithContentDescription("Add",substring=false).performClick()
  compose.onNodeWithText("Add income").assertExists();compose.onNodeWithText("Add expense").assertExists();compose.onNodeWithText("Import screenshots").assertExists()
  compose.onNodeWithText("Add expense").performClick();compose.onNodeWithText("Manual transaction").assertExists()
 }
 @Test fun createAssignedFinancingAndMatchImportedPaymentWithoutDuplicateExpense(){
  start();compose.onNodeWithContentDescription("Budget More tab").performClick()
  compose.onNodeWithContentDescription("Financing tracker",substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription("Add financing plan").performClick()
  field("Plan name","Affirm — Samsung");field("Purchase / financed amount (CAD)","2200");field("Payment amount (CAD)","230");field("Agreement total to repay (CAD)","2760")
  compose.onNodeWithContentDescription("Payment account (optional)").performScrollTo().performClick()
  compose.onNodeWithText(accountPickerLabel(account,listOf(account,card))).performClick()
  compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financing.size==1}
  assertEquals(276000L,saved().financing.single().total)
  compose.onNodeWithContentDescription("Record / match payment").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Bank expense").performScrollTo().performClick()
  compose.onNodeWithText("AFFIRM",substring=true).performClick()
  compose.onNodeWithContentDescription("Save financing payment").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financing.single().payments.size==1}
  assertEquals("affirm",saved().financing.single().payments.single().tx);assertEquals(1,saved().transactions.size)
  assertEquals(23000L,saved().financePaid(saved().financing.single()))
  capture("budget-financing-open-ledger.png")
 }
 @Test fun captureAllMainTabsAndMonthlyIncomePlan(){
  start();capture("budget-open-ledger-overview.png")
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick();capture("budget-open-ledger-accounts.png")
  compose.onNodeWithContentDescription("Budget Transactions tab").performClick();capture("budget-open-ledger-transactions.png")
  compose.onNodeWithContentDescription("Budget Budgets tab").performClick();capture("budget-open-ledger-budgets.png")
  compose.onNodeWithContentDescription("Budget More tab").performClick();capture("budget-open-ledger-more.png")
  compose.onNodeWithContentDescription("Monthly leeway",substring=false).performScrollTo().performClick()
  field("Expected total income (CAD)","3000");compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.onNodeWithContentDescription("Save monthly income plan").performScrollTo().performClick()
  compose.waitUntil(10000){saved().monthPlans.size==1};assertEquals(300000L,saved().monthPlans.single().income)
 }
 @Test fun financingReminderUsesNextUnpaidInstallment(){
  val p=BFinance(name="Test",purchase=220000,total=220000,monthly=23000,months=12,firstDue="2026-10-31",reminder=true)
  val s=BState(accounts=listOf(account),financing=listOf(p.copy(payments=listOf(BFinancePayment(installment=0,date="2026-10-31",amount=23000)))))
  assertEquals("2026-11-30",financeReminderBills(s).single().due)
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
