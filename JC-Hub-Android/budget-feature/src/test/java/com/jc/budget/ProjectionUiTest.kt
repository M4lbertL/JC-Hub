package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w360dp-h915dp-xhdpi")
class ProjectionUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="cash",bank="TD",name="Everyday",opening=100000,openingDate="2026-01-01")
 private val base=BState(accounts=listOf(bank),settings=BSettings(motion=false))
 private fun show(s:BState=base,content:@Composable ()->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(s.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){content()}}}}}}
 private fun start(s:BState=base){BudgetStore(compose.activity).use{it.change{s}};compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(727)}};compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget content").fetchSemanticsNodes().isNotEmpty()}}
 private fun field(label:String,text:String)=compose.onNodeWithContentDescription(label).performScrollTo().performTextReplacement(text)
 private fun choose(label:String,value:String){compose.onNodeWithContentDescription(label).performScrollTo().performClick();compose.onNode(hasText(value,substring=true) and hasAnyAncestor(isPopup())).performClick()}
 private fun totals(income:Long,expense:Long){compose.onNodeWithContentDescription("Overview cash flow").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Income ${bmoney(income)}, expenses ${bmoney(expense)}, net ${bmoney(income-expense)}"))}
 @Test fun futureJanuaryShowsProjectedAmountsThenActualZeroInSameSingleChart(){
  val plan=BFinance(id="loan",name="Phone",purchase=5500,total=5500,monthly=3000,months=2,firstDue="2027-01-10",cycle="weekly",finalDue="2027-01-17",exactTerm=true)
  val sub=BSubscription(name="Gym",amount=1000,nextDate="2027-01-20",annualFee=6000,annualDate="2027-01-20")
  val s=base.copy(financing=listOf(plan),subscriptions=listOf(sub),transactions=listOf(BTx(account=bank.id,description="Planned purchase",date="2027-01-05",amount=1250),BTx(account=bank.id,description="Payday",date="2027-01-03",amount=50000,kind="income",status="pending")),monthPlans=listOf(BMonthPlan("2027-01","CAD",60000)))
  show(s){SpendingOutlookPanel(s,{},initialMonth="2027-01")}
  compose.onAllNodesWithText("Income & expenses",substring=false).assertCountEquals(1);compose.onNodeWithText("Spending outlook",substring=false).assertDoesNotExist()
  compose.onNodeWithContentDescription("Cash flow view").assertTextContains("Projected");totals(60000,13750);capture("projected-january-027.png")
  compose.onNodeWithContentDescription("Cash flow view").performScrollTo().performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick();totals(0,0)
  compose.onNodeWithContentDescription("Cash flow view").performScrollTo().performClick();compose.onNode(hasText("Projected") and hasAnyAncestor(isPopup())).performClick();totals(60000,13750)
 }
 @Test fun actualAppOverviewHasOnlyOneIncomeExpensesCardInOrbit(){
  start();compose.onAllNodesWithText("Income & expenses",substring=false).assertCountEquals(1);compose.onAllNodesWithContentDescription("Overview cash flow").assertCountEquals(1)
  compose.onNodeWithText("Spending outlook",substring=false).assertDoesNotExist()
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Cash flow view"));compose.onNodeWithContentDescription("Cash flow view").assertTextContains("Projected")
 }
 @Test fun slateUsesSameMergedCardAndSelectedMonthCanMoveForward(){
  val s=base.copy(settings=base.settings.copy(layout="slate"),subscriptions=listOf(BSubscription(name="Monthly music",amount=1200,nextDate=today.toString())))
  start(s);compose.onAllNodesWithText("Income & expenses",substring=false).assertCountEquals(1)
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Next projection month"));compose.onNodeWithContentDescription("Next projection month").performClick()
  compose.onNodeWithContentDescription("Overview timeframe").assertTextContains(YearMonth.from(today).plusMonths(1).format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy")))
  totals(0,1200);capture("projected-slate-027.png")
 }
 @Test fun explicitSubscriptionMatchUpdatesProjectedTotalWithoutAddingAnExpense(){
  val sub=BSubscription(id="music",name="Music service",amount=10000,nextDate=today.toString(),account=bank.id)
  var s by mutableStateOf(base.copy(subscriptions=listOf(sub),transactions=listOf(BTx(id="paid",account=bank.id,description="Music service",amount=10000,date=today.toString()))))
  show{SpendingOutlookPanel(s,{},onForecastMatch={id,key->s=s.matchSubscriptionForecast(id,key)})}
  totals(0,20000)
  compose.onNodeWithText("Review possible matches (1)").performScrollTo().performClick();compose.onNodeWithText("Use existing entry",substring=false).performScrollTo().performClick()
  totals(0,10000);compose.runOnIdle{assertEquals(1,s.transactions.size);assertTrue(s.transactions.single().forecast.isNotBlank());assertEquals(10000L,s.transactions.single().amount)}
  capture("projected-matched-027.png")
 }
 @Test fun manualExpenseCanMatchSubscriptionAndLaterRemoveMatchWithoutChangingAmount(){
  val sub=BSubscription(id="music",name="Music service",amount=10000,nextDate=today.toString(),account=bank.id);val s=base.copy(subscriptions=listOf(sub));var saved:BTx?=null
  show{EntryForm(s){saved=it}}
  field("Description","Music service");field("Amount (CAD)","100");choose("Subscription forecast (optional)","Music service")
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.runOnIdle{assertNotNull(saved);assertEquals(subscriptionForecastKey(sub.nextCharges(today).single()),saved!!.forecast);assertEquals(10000L,saved!!.amount);assertEquals(saved,draftTx(draftTx(saved!!)))}
  val matched=s.copy(transactions=listOf(saved!!));show(matched){EntryForm(matched,saved){saved=it}}
  choose("Subscription forecast (optional)","Separate purchase / no match");compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.runOnIdle{assertEquals("",saved!!.forecast);assertEquals(10000L,saved!!.amount)}
 }
 @Test fun matchedDraftResumesAndChangingToIncomeClearsExpenseOnlyMatch(){
  val sub=BSubscription(id="music",name="Music service",amount=10000,nextDate=today.toString());val key=subscriptionForecastKey(sub.nextCharges(today).single());val t=BTx(id="t",account=bank.id,date=today.toString(),description="Music service",amount=10000,forecast=key)
  val s=base.copy(subscriptions=listOf(sub),transactions=listOf(t));var saved:BTx?=null
  val data=JSONObject().put("txId",t.id).put("account",bank.id).put("kind","expense").put("amount","100.00").put("date",today.toString()).put("description",t.description).put("forecast",key)
  BudgetDraftStore(compose.activity).save("match-draft","entry",bank.id,t.description,data)
  show{EntryForm(s,t,draftKey="match-draft"){saved=it}}
  compose.onNodeWithContentDescription("Subscription forecast (optional)").performScrollTo().assertTextContains("Music service",substring=true)
  choose("Transaction type","Income");compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.runOnIdle{assertEquals("income",saved!!.kind);assertEquals("",saved!!.forecast);assertEquals(10000L,saved!!.amount)}
 }
 @Test fun oneSubscriptionChargeCanCoverRegularAndAnnualFeeTogether(){
  val sub=BSubscription(id="gym",name="Fit4Less",amount=2500,nextDate=today.toString(),annualFee=6500,annualDate=today.toString());val s=base.copy(subscriptions=listOf(sub));var saved:BTx?=null
  show{EntryForm(s){saved=it}}
  field("Description","Fit4Less");field("Amount (CAD)","90");choose("Subscription forecast (optional)","regular + annual fee")
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.runOnIdle{val t=requireNotNull(saved);assertEquals(subscriptionCombinedKey(sub.id,today.toString()),t.forecast);val next=s.copy(transactions=listOf(t)).validate();assertEquals(9000L,next.projectedCashFlow(paymentWindow("month",today),"CAD",today).projected.expenses)}
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val d=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(d,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
