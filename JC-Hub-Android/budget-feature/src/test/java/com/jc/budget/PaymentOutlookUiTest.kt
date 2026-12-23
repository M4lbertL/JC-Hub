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
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class PaymentOutlookUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now();private val nw=paymentWindow("nextweek",today).from;private val nm=paymentWindow("nextmonth",today).through
 private val bank=BAccount(id="cash",bank="TD",name="Everyday",opening=100000,openingDate=today.minusMonths(2).toString())
 private val provider=BFinanceAccount(id="affirm",provider="Affirm")
 private fun plan(id:String,date:LocalDate,amount:Long)=BFinance(id=id,name=id,purchase=amount,total=amount,monthly=amount,months=1,firstDue=date.toString(),financeAccount=provider.id)
 private val fixture=BState(accounts=listOf(bank),financeAccounts=listOf(provider),financing=listOf(plan("Today phone",today,2000),plan("Next week laptop",nw,3000),plan("Next month desk",nm,4000)),subscriptions=listOf(BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate=nw.toString(),annualFee=6000,annualDate=nw.toString())),transactions=listOf(BTx(id="food",account=bank.id,description="Groceries",date=today.toString(),amount=2500,category="Food"),BTx(id="shop",account=bank.id,description="Shopping screenshot",date=today.toString(),amount=1200,category="Shopping",source="Screenshot"),BTx(id="pending",account=bank.id,description="Pending food",date=today.toString(),amount=700,status="pending",category="Food"),BTx(id="future",account=bank.id,description="Planned groceries",date=nw.toString(),amount=1500,category="Food")),settings=BSettings(motion=false))
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 private fun start(s:BState=fixture){BudgetStore(compose.activity).use{it.change{s}};compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(724)}};compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget content").fetchSemanticsNodes().isNotEmpty()}}
 private fun scroll(label:String){compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription(label,substring=false))}
 private fun click(label:String){
  if(label in listOf("Actual cash flow","Projected cash flow")){
   scroll("Cash flow view");compose.onNodeWithContentDescription("Cash flow view").performClick();compose.onNode(hasText(label.removeSuffix(" cash flow")) and hasAnyAncestor(isPopup())).performClick()
  }else if(label.startsWith("Open outlook ")){
   compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Upcoming payments",substring=true));val d=compose.onNodeWithContentDescription("Upcoming payments",substring=true);if(d.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]=="Collapsed")d.performClick();scroll(label);compose.onNodeWithContentDescription(label).performClick()
  }else if(label.startsWith("Overview ")&&label!="Overview timeframe"){
   scroll("Overview timeframe");compose.onNodeWithContentDescription("Overview timeframe").performClick();compose.onNode(hasText(label.removePrefix("Overview ")) and hasAnyAncestor(isPopup())).performClick()
  }else{
   if(label=="View financing payments"){compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Upcoming payments",substring=true));val d=compose.onNodeWithContentDescription("Upcoming payments",substring=true);if(d.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]=="Collapsed")d.performClick()}
   scroll(label);compose.onNodeWithContentDescription(label,substring=false).performClick()}
 }
 private fun show(content:@Composable ()->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(fixture.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){content()}}}}}}
 private fun choice(label:String,text:String){
 if(label.startsWith("Payment view")&&compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isEmpty())compose.onNodeWithContentDescription("Financing filters").performScrollTo().performClick()
 compose.onNodeWithContentDescription(label).performScrollTo().performClick();compose.onNode(hasText(text,substring=false) and hasAnyAncestor(isPopup())).performClick()}
 @Test fun trackerButtonOpensMonthAndPeriodProviderStatusFiltersAreReadOnly(){
  start();compose.onNodeWithContentDescription("Budget More tab").performClick();click("Financing tracker")
  compose.onNodeWithContentDescription("Payments this month").performScrollTo().performClick();compose.onNodeWithContentDescription("Financing timeframe").assertExists()
  choice("Financing timeframe","Next week");compose.onNodeWithContentDescription("Open financing due Next week laptop:0").performScrollTo().assertExists();compose.onNodeWithContentDescription("Open financing due Today phone:0").assertDoesNotExist()
  choice("Payment view provider","Affirm");choice("Payment view status","All");capture("payments-024-next-week.png",true)
  compose.onNodeWithText("Close",substring=false).performClick();compose.onNodeWithContentDescription("Payments this month").assertExists();assertEquals(fixture,saved())
 }
 @Test fun paymentHistorySaveAndCloseReturnToFilteredViewWithoutExpenses(){
  start();click("View financing payments");choice("Financing timeframe","Today");choice("Payment view status","All")
  compose.onNodeWithContentDescription("Open financing due Today phone:0").performScrollTo().performClick()
  choice("Payment recording","Already paid · history only");compose.onNodeWithContentDescription("Save financing payment").performScrollTo().performClick()
  compose.waitUntil(10000){saved().financing.first{it.id=="Today phone"}.payments.isNotEmpty()}
  compose.onNodeWithContentDescription("Financing timeframe").assertExists();compose.onNodeWithContentDescription("Payment view status").assertTextContains("All")
  compose.onNodeWithContentDescription("Open financing due Today phone:0").performScrollTo().performClick();compose.onNodeWithText("Close",substring=false).performClick();compose.onNodeWithContentDescription("Financing timeframe").assertExists()
  assertEquals(fixture.transactions,saved().transactions);assertEquals(0L,saved().financePayments(paymentWindow("today",today),"CAD").sumOf{it.remaining})
 }
 @Test fun overviewIncludesManualScreenshotPendingFutureAndForecastTotalsForSelectedWeek(){
  start();click("Overview This month");click("Actual cash flow");scroll("Overview expense total");compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"CAD 37.00"));capture("overview-024-spending.png")
  click("Overview Next week");click("Projected cash flow");scroll("Overview expense total");compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"CAD 125.00"))
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Upcoming payments",substring=true));compose.onNodeWithContentDescription("Upcoming payments",substring=true).performClick();scroll("Open outlook transaction future");capture("overview-024-coming.png");click("Open outlook transaction future")
  compose.onNodeWithText("Planned groceries",substring=false).assertExists();compose.onNodeWithText("Close",substring=false).performClick();scroll("Overview timeframe");compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("Next week");assertEquals(fixture,saved())
 }
 @Test fun nextMonthShortcutPreservesCurrencyDatesAndReturnsToOverview(){
  start();click("Overview Next month");click("View financing payments")
  compose.onNodeWithContentDescription("Financing timeframe").assertTextContains("Next month");compose.onNodeWithContentDescription("Open financing due Next month desk:0").performScrollTo().assertExists()
  compose.onNodeWithText("Close",substring=false).performClick();scroll("Overview timeframe");compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("Next month");assertEquals(fixture,saved())
 }
 @Test fun overviewForecastEntryOpensCorrectCalendarMonth(){
  start();click("Overview Next month");click("Open outlook finance:Next month desk:0")
  compose.onNodeWithContentDescription("Calendar source").assertExists();compose.onNodeWithContentDescription("Open calendar finance:Next month desk:0").performScrollTo().assertExists();assertEquals(fixture,saved())
 }
 @Test fun customOverviewDatesAndCurrencyCarryIntoFinancingView(){
  val usd=bank.copy(id="usd",currency="USD");val loan=plan("USD custom",nw,4321).copy(currency="USD")
  val s=fixture.copy(accounts=fixture.accounts+usd,financing=fixture.financing+loan)
  start(s);click("Overview timeframe");compose.onNode(hasText("Custom dates") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Outlook from (YYYY-MM-DD)").performScrollTo().performTextReplacement(nw.toString())
  compose.onNodeWithContentDescription("Outlook through (YYYY-MM-DD)").performScrollTo().performTextReplacement(nw.toString())
  choice("Outlook currency","USD");click("View financing payments")
  compose.onNodeWithContentDescription("Financing timeframe").assertTextContains("Custom dates")
  compose.onNodeWithContentDescription("Financing from (YYYY-MM-DD)").assertTextContains(nw.toString())
  compose.onNodeWithContentDescription("Payment view currency").assertTextContains("USD")
  compose.onNodeWithContentDescription("Open financing due USD custom:0").performScrollTo().assertExists()
  compose.onNodeWithText("Close",substring=false).performClick();scroll("Overview timeframe");compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("Custom dates");assertEquals(s,saved())
 }
 @Test fun customRangeInvalidThenValidAndEmptyStateWorksInSlate(){
  var filters by mutableStateOf(FinancePaymentFilters(period="custom",from="invalid",through=today.toString()))
  val slate=fixture.copy(settings=fixture.settings.copy(layout="slate"))
  show{BudgetTheme(slate.settings){FinancePaymentsPanel(slate,filters,{filters=it}){_,_,_->}}}
  compose.onNodeWithText("Choose a valid start date").performScrollTo().assertExists()
  compose.onNodeWithContentDescription("Financing from (YYYY-MM-DD)").performScrollTo().performTextReplacement(today.minusYears(1).toString());compose.onNodeWithContentDescription("Financing through (YYYY-MM-DD)").performScrollTo().performTextReplacement(today.minusYears(1).toString())
  compose.onNodeWithText("No financing payments in this selection.").performScrollTo().assertExists();capture("payments-024-slate-empty.png")
 }
 private fun capture(name:String,dialog:Boolean=false){compose.runOnIdle{val v=if(dialog)requireNotNull(ShadowDialog.getLatestDialog()).window!!.decorView else compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
