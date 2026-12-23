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
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class InlineAccountsUiTest{
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="cash",bank="TD",name="Everyday",opening=100000,openingDate="2026-01-01")
 private val affirm=BFinanceAccount(id="affirm",provider="Affirm")
 private val klarna=BFinanceAccount(id="klarna",provider="Klarna")
 private fun plan(id:String,name:String,provider:String=affirm.id,currency:String="CAD")=BFinance(id=id,name=name,purchase=100000,total=100000,monthly=10000,months=10,firstDue=today.toString(),financeAccount=provider,cycle="biweekly",currency=currency)
 private val fixture=BState(accounts=listOf(bank),financeAccounts=listOf(affirm,klarna),financing=listOf(plan("phone","Samsung"),plan("laptop","Laptop"),plan("desk","Desk",klarna.id)),subscriptions=listOf(BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate=today.toString(),annualFee=6000,annualDate=today.plusDays(7).toString()),BSubscription(id="music",name="Music",amount=1299,nextDate=today.toString())),settings=BSettings(motion=false))
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 private fun start(s:BState=fixture){
  compose.activity.getSharedPreferences("budget-account-groups",0).edit().clear().commit()
  BudgetStore(compose.activity).use{it.change{s}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(622)}}
  accounts()
 }
 private fun accounts(){compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget Accounts tab").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithContentDescription("Budget Accounts tab").performClick();compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Accounts content").fetchSemanticsNodes().isNotEmpty()}}
 private fun scroll(label:String){compose.onNodeWithContentDescription("Accounts content").performScrollToNode(hasContentDescription(label,substring=false))}
 private fun click(label:String){scroll(label);compose.onNodeWithContentDescription(label,substring=false).performClick()}
 private fun close(){compose.onNodeWithText("Close",substring=false).performClick()}
 private fun field(label:String,value:String)=compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)
 @Test fun providerHeaderExpandsInlineAndOnlyPlanOpensDetails(){
  start();scroll("Expand financing Affirm");compose.onNodeWithContentDescription("Open financing plan Samsung").assertDoesNotExist();capture("inline-022-collapsed.png")
  click("Expand financing Affirm");compose.onNode(isDialog()).assertDoesNotExist();compose.onNodeWithContentDescription("Open financing plan Samsung").assertExists();compose.onNodeWithContentDescription("Open financing plan Laptop").assertExists();compose.onNodeWithContentDescription("Open financing plan Desk").assertDoesNotExist();scroll("Open financing plan Laptop");capture("inline-022-finance-expanded.png")
  click("Open financing plan Laptop");compose.onNodeWithContentDescription("Record / match payment").assertExists();compose.onNodeWithContentDescription("Add plan to this account").assertDoesNotExist();capture("inline-022-plan-detail.png",true);close()
  compose.onNodeWithContentDescription("Accounts content").assertExists();click("Collapse financing Affirm");compose.onNodeWithContentDescription("Open financing plan Samsung").assertDoesNotExist();assertEquals(fixture,saved())
 }
 @Test fun providersSectionsAndSubscriptionsRememberIndependentStateAfterRecreation(){
  start();click("Expand financing Affirm");click("Expand financing Klarna");click("Collapse financing Affirm")
  click("Expand Subscriptions section");compose.onNodeWithContentDescription("Open account subscription Fit4Less").assertExists();click("Collapse Subscriptions section")
  compose.runOnIdle{assertFalse(compose.activity.getSharedPreferences("budget-account-groups",0).getBoolean("finance:provider:klarna",true))}
  compose.activityRule.scenario.recreate();accounts()
  scroll("Expand financing Affirm");scroll("Collapse financing Klarna");scroll("Expand Subscriptions section");compose.onNodeWithContentDescription("Open account subscription Fit4Less").assertDoesNotExist()
  click("Collapse Finance section");compose.onNodeWithContentDescription("Collapse financing Klarna").assertDoesNotExist();compose.onNodeWithContentDescription("Open financing plan Desk").assertDoesNotExist()
  click("Expand Finance section");scroll("Collapse financing Klarna");assertEquals(fixture,saved())
 }
 @Test fun subscriptionsExpandInAccountsAndOnlyIndividualEntryOpensEditor(){
  start();scroll("Expand Subscriptions section");compose.onNodeWithContentDescription("Open account subscription Fit4Less").assertDoesNotExist()
  click("Expand Subscriptions section");compose.onNode(isDialog()).assertDoesNotExist();scroll("Open account subscription Music");capture("inline-022-subscriptions-expanded.png")
  click("Open account subscription Fit4Less");compose.onNodeWithContentDescription("Regular payment (CAD)").assertTextContains("20.00");close();compose.onNodeWithContentDescription("Accounts content").assertExists();scroll("Collapse Subscriptions section")
  click("Collapse Subscriptions section");compose.onNodeWithContentDescription("Open account subscription Music").assertDoesNotExist();assertEquals(fixture,saved())
 }
 @Test fun createProviderAndPlanFromAccountsNeverRequiresProviderPage(){
  start(fixture.copy(financeAccounts=emptyList(),financing=emptyList()))
  click("Add finance");field("Provider / lender","Affirm");compose.onNodeWithContentDescription("Save financing account").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financeAccounts.size==1};compose.onNode(isDialog()).assertDoesNotExist()
  click("Add plan under Affirm");field("Plan name","New phone");field("Purchase / financed amount (CAD)","100");field("Payment amount (CAD)","10");field("Number of payments","10");compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financing.size==1};compose.onNodeWithContentDescription("Record / match payment").assertExists();close();scroll("Open financing plan New phone")
  click("Edit financing provider Affirm");field("Financing account name (optional)","Personal");compose.onNodeWithContentDescription("Save financing account").performScrollTo().performClick();compose.waitUntil(10000){saved().financeAccounts.single().name=="Personal"};compose.onNode(isDialog()).assertDoesNotExist()
  scroll("Collapse financing Affirm · Personal");assertTrue(saved().transactions.isEmpty());assertEquals(100000L,saved().balance(bank))
 }
 @Test fun editingAndPaidHistoryReturnToSameIndividualPlanThenAccounts(){
  start();click("Expand financing Affirm");click("Open financing plan Samsung")
  compose.onNodeWithText("Edit",substring=false).performClick();field("Plan name","Samsung phone");compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick();compose.waitUntil(10000){saved().financing.first{it.id=="phone"}.name=="Samsung phone"};compose.onNodeWithContentDescription("Record / match payment").assertExists()
  compose.onNodeWithText("Show schedule and history").performScrollTo().performClick();compose.onNodeWithContentDescription("Already paid installment 1").performScrollTo().performClick();compose.waitUntil(10000){saved().financing.first{it.id=="phone"}.payments.isNotEmpty()}
  compose.onNodeWithText("Edit payment",substring=false).performScrollTo().performClick();compose.onNodeWithContentDescription("Save financing payment").performScrollTo().performClick();compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Record / match payment").fetchSemanticsNodes().isNotEmpty()};close()
  scroll("Open financing plan Samsung phone");assertTrue(saved().transactions.isEmpty());assertEquals(100000L,saved().balance(bank))
 }
 @Test fun unassignedPlansAndMixedCurrenciesRemainInlineInSlateControl(){
  val usd=plan("usd","USD purchase",affirm.id,"USD")
  val original=fixture.copy(financing=fixture.financing+plan("old","Original plan","")+usd,settings=fixture.settings.copy(layout="slate"))
  start(original);click("Expand financing Unassigned plans");scroll("Open financing plan Original plan");click("Expand financing Affirm");scroll("Open financing plan USD purchase");capture("inline-022-slate.png")
  click("Open financing plan Original plan");compose.onNodeWithContentDescription("Record / match payment").assertExists();close();assertEquals(original,saved());assertEquals(100000L,saved().balance(bank))
 }
 private fun capture(name:String,dialog:Boolean=false){compose.runOnIdle{val v=if(dialog)requireNotNull(ShadowDialog.getLatestDialog()).window!!.decorView else compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
