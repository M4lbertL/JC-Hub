package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import com.jc.hub.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class ManagersUiTest{
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val cash=BAccount(id="cash",bank="TD",name="Everyday",opening=1000000,openingDate="2026-01-01")
 private fun start(txs:List<BTx> = emptyList()){
  BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(cash),transactions=txs,settings=BSettings(motion=false))}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(418)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
 }
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 private fun field(label:String,value:String)=compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)
 private fun openOverview(label:String){
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription(label,substring=false))
  compose.onNodeWithContentDescription(label,substring=false).performClick()
 }
 private fun plan(name:String,total:String,monthly:String,months:String){
  compose.onNodeWithContentDescription("Add plan to this account").performScrollTo().performClick()
  field("Plan name",name);field("Purchase / financed amount (CAD)",total);field("Payment amount (CAD)",monthly);field("Number of payments",months)
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financing.any{it.name==name}}
 }
 @Test fun affirmAccountHoldsMultiplePlansAndLeavesCashAndLedgerUntouched(){
  start();openOverview("Open overview financing")
  compose.onNodeWithContentDescription("Add financing account").performClick()
  field("Provider / lender","Affirm");field("Financing account name (optional)","Personal")
  compose.onNodeWithContentDescription("Save financing account").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financeAccounts.size==1}
  plan("Samsung","2000","100","20")
  plan("Laptop","1200","100","12")
  assertEquals(2,saved().financing.size)
  assertTrue(saved().financing.all{it.financeAccount==saved().financeAccounts.single().id})
  assertEquals(320000L,saved().financeSummary(saved().financing,"CAD").remaining)
  assertEquals(1000000L,saved().balance(cash));assertTrue(saved().transactions.isEmpty())
  capture("manager-018-financing.png",true)
  compose.onNodeWithContentDescription("Edit financing account").performScrollTo().performClick()
  compose.onNodeWithText("Move or delete the plans before deleting this financing account.").assertExists()
  compose.onNodeWithText("Delete empty financing account").assertDoesNotExist()
 }
 @Test fun subscriptionCombinesMonthlyAndAnnualFeeThenPauseRemovesForecastWithoutExpenses(){
  start();openOverview("Open overview subscriptions")
  compose.onNodeWithContentDescription("Add subscription").performClick()
  field("Subscription name","Fit4Less")
  field("Regular payment (CAD)","20")
  compose.onNodeWithContentDescription("Additional annual fee",substring=false).performScrollTo().performClick()
  field("Additional annual fee (CAD)","60")
  field("Next annual fee (YYYY-MM-DD)",LocalDate.now().plusDays(20).toString())
  compose.onNodeWithContentDescription("Save subscription").performScrollTo().performClick()
  compose.waitUntil(10000){saved().subscriptions.size==1}
  val sub=saved().subscriptions.single()
  assertEquals(2000L,sub.amount);assertEquals(6000L,sub.annualFee);assertEquals(2500L,sub.monthlyEstimate())
  assertEquals(2,sub.nextCharges().size);assertTrue(saved().transactions.isEmpty());assertEquals(1000000L,saved().balance(cash))
  capture("manager-018-subscriptions.png",true)
  compose.onNodeWithContentDescription("Edit subscription Fit4Less").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Subscription status").performScrollTo().performClick()
  compose.onNodeWithText("Paused",substring=false).performClick()
  compose.onNodeWithContentDescription("Save subscription").performScrollTo().performClick()
  compose.waitUntil(10000){saved().subscriptions.single().status=="paused"}
  assertTrue(saved().subscriptions.single().nextCharges().isEmpty());assertTrue(saved().transactions.isEmpty())
  compose.onNodeWithText("Close",substring=false).performClick()
  openOverview("Open overview subscriptions")
  compose.onNodeWithContentDescription("Edit subscription Fit4Less").performScrollTo().performClick()
  compose.onNodeWithText("Delete subscription",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Cancel",substring=false).performClick()
  assertEquals(1,saved().subscriptions.size)
 }
 @Test fun overviewSwitchesIncomeAndExpensesTogetherAcrossDailyWeeklyAndMonthly(){
  val today=LocalDate.now()
  val tx=listOf(BTx(id="income",account=cash.id,description="Salary",kind="income",amount=10000,date=today.toString()),BTx(id="expense",account=cash.id,description="Shop",amount=2000,date=today.toString()),
   BTx(id="refund",account=cash.id,description="Refund",kind="refund",amount=500,date=today.toString()),BTx(id="pending",account=cash.id,description="Pending",amount=9000,status="pending",date=today.toString()))
  start(tx)
  fun period(label:String){compose.onNodeWithContentDescription("Overview timeframe").performScrollTo().performClick();compose.onNode(hasText(label) and hasAnyAncestor(isPopup())).performClick()}
  compose.onNodeWithContentDescription("Cash flow view").performScrollTo().performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick()
  period("Today")
  compose.onNodeWithContentDescription("Overview cash flow").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Income CAD 100.00, expenses CAD 15.00, net CAD 85.00"))
  compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("Today")
  capture("manager-018-overview-daily.png")
  period("This week");compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("This week")
  period("This month");compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("This month")
  val provider=BFinanceAccount(id="affirm",provider="Affirm")
  val s=saved().copy(financeAccounts=listOf(provider),financing=listOf(BFinance(name="Samsung",purchase=220000,total=220000,monthly=22000,months=10,firstDue=today.toString(),financeAccount=provider.id)),subscriptions=listOf(BSubscription(name="Fit4Less",amount=2000,nextDate=today.toString(),annualFee=6000,annualDate=today.plusDays(10).toString())))
  BudgetStore(compose.activity).use{it.change{s}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(419)}}
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Open overview financing"))
  capture("manager-018-overview-commitments.png")
  assertEquals(tx,saved().transactions)
 }
 @Test fun accountsTabSeparatesBanksFinanceAndSubscriptionsAndReturnsToOrigin(){
  start()
  val provider=BFinanceAccount(id="affirm",provider="Affirm")
  val state=saved().copy(financeAccounts=listOf(provider),financing=listOf(BFinance(id="plan",name="Samsung",purchase=220000,total=220000,monthly=22000,months=10,firstDue=LocalDate.now().toString(),financeAccount=provider.id)),subscriptions=listOf(BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate=LocalDate.now().toString(),annualFee=6000,annualDate=LocalDate.now().plusDays(10).toString())))
  BudgetStore(compose.activity).use{it.change{state}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(420)}}
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Accounts content").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithText("Banks",substring=false).assertExists()
  compose.onNodeWithContentDescription("Accounts content").performScrollToNode(hasContentDescription("Expand financing Affirm"))
  compose.onNodeWithText("Finance",substring=false).assertExists()
  capture("manager-018-accounts-finance.png")
  compose.onNodeWithContentDescription("Expand financing Affirm").performClick()
  compose.onNodeWithContentDescription("Open financing plan Samsung").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Record / match payment").assertExists()
  compose.onNodeWithText("Close",substring=false).performClick()
  compose.onNodeWithContentDescription("Accounts content").performScrollToNode(hasContentDescription("Expand Subscriptions section"))
  compose.onNodeWithContentDescription("Expand Subscriptions section").performClick()
  compose.onNodeWithContentDescription("Accounts content").performScrollToNode(hasContentDescription("Open account subscription Fit4Less"))
  capture("manager-018-accounts-subscriptions.png")
  compose.onNodeWithText("Subscriptions",substring=false).assertExists()
  compose.onNodeWithContentDescription("Open account subscription Fit4Less").performClick()
  compose.onNodeWithContentDescription("Regular payment (CAD)").assertTextContains("20.00")
  compose.onNodeWithText("Close",substring=false).performClick()
  compose.onNodeWithContentDescription("Budget Accounts tab").assertExists()
  assertEquals(state,saved())
 }
 @Test fun regularAndAnnualRemindersHaveSeparateIdsAndRespectPause(){
  val today=LocalDate.now()
  val sub=BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate=today.toString(),annualFee=6000,annualDate=today.plusDays(5).toString(),reminder=true)
  val s=BState(subscriptions=listOf(sub)).validate()
  val bills=subscriptionReminderBills(s,today)
  assertEquals(2,bills.size);assertEquals(2,bills.map{it.id}.distinct().size)
  assertTrue(bills.any{it.id=="subscription:gym:annual"&&it.amount==6000L})
  assertTrue(subscriptionReminderBills(s.copy(subscriptions=listOf(sub.copy(status="paused"))),today).isEmpty())
 }
 @Test fun reminderSchedulingSkipsEveryAlreadyAlertedChargeWithoutRepeatingOldDate(){
  val today=LocalDate.parse("2026-12-12")
  val sub=BSubscription(id="weekly",name="Weekly",amount=1000,cycle="weekly",nextDate="2026-12-15",reminder=true,daysBefore=14)
  val state=BState(subscriptions=listOf(sub)).validate()
  val sent=setOf("2026-12-15","2026-12-22")
  val scheduled=subscriptionBillsForScheduling(state,today){it.due in sent}
  assertEquals("2026-12-29",scheduled.single().due)
  assertEquals("subscription:weekly:regular",scheduled.single().id)
 }
 private fun capture(name:String,dialog:Boolean=false){
  compose.runOnIdle{
   val view=if(dialog)requireNotNull(ShadowDialog.getShownDialogs().lastOrNull{it.isShowing}?.window?.decorView)else compose.activity.window.decorView
   val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888);view.draw(android.graphics.Canvas(bitmap))
   val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
   java.io.File(dir,name).outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
  }
 }
}
