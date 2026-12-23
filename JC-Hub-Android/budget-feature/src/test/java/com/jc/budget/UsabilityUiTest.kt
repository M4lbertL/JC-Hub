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
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class UsabilityUiTest{
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="cash",bank="TD",name="Everyday",opening=100000,openingDate="2026-01-01")
 private val state=BState(accounts=listOf(bank),settings=BSettings(motion=false))
 private fun show(content:@Composable ()->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){content()}}}}}}
 private fun field(label:String,value:String)=compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)
 private fun start(s:BState=state){BudgetStore(compose.activity).use{it.change{s}};compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(521)}};compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}}
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 @Test fun compactOverviewCanExpandCollapseAndPersistsPreference(){
  start();compose.onNodeWithContentDescription("Compact account overview").assertExists();capture("usability-021-compact.png")
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Bank accounts"));compose.onNodeWithContentDescription("Bank accounts").performClick();compose.onNodeWithContentDescription("Account display",substring=false).performClick()
  compose.onNodeWithContentDescription("Expand account orbit").performScrollTo().performClick()
  compose.waitUntil(10000){!saved().settings.compactOverview};compose.onNodeWithContentDescription("Collapse account orbit").assertExists()
  compose.onNodeWithContentDescription("Collapse account orbit").performClick();compose.waitUntil(10000){saved().settings.compactOverview};compose.activityRule.scenario.recreate()
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Compact account overview").fetchSemanticsNodes().isNotEmpty()};assertTrue(saved().transactions.isEmpty())
 }
 @Test fun calendarOpensFinancingAndReturnsToCalendarWithoutPostingAnExpense(){
  val p=BFinance(id="plan",name="Phone",purchase=30000,total=30000,monthly=10000,months=3,firstDue=today.toString(),cycle="weekly")
  start(state.copy(financing=listOf(p),subscriptions=listOf(BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate=today.plusDays(1).toString()))))
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Upcoming payments",substring=true));compose.onNodeWithContentDescription("Upcoming payments",substring=true).performClick()
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Open payment calendar"));compose.onNodeWithContentDescription("Open payment calendar").performClick()
  compose.onNodeWithContentDescription("Calendar source").assertExists();capture("usability-021-calendar.png",true)
  compose.onNodeWithContentDescription("Open calendar finance:plan:0").performScrollTo().performClick();compose.onNodeWithContentDescription("Payment recording").assertExists()
  compose.onNodeWithText("Close",substring=false).performClick();compose.onNodeWithContentDescription("Calendar source").assertExists();assertTrue(saved().transactions.isEmpty())
  compose.onNodeWithContentDescription("Calendar source").performScrollTo().performClick();compose.onNodeWithText("Subscriptions",substring=false).performClick();compose.onNodeWithContentDescription("Open calendar finance:plan:0").assertDoesNotExist()
 }
 @Test fun bulkCategoriesAffectOnlySelectedUnsplitRowsAndUndoRestoresDraftEdits(){
  val s=state.copy(categories=state.categories+BCategory(name="Subscription",iconStyle="subscriptions"))
  val a=BTx(id="a",account=bank.id,date=today.toString(),description="Music",amount=1000)
  val initial=listOf(ReviewRow(a,selected=true),ReviewRow(a.copy(id="b",description="Gym",category="Food"),selected=true),ReviewRow(a.copy(id="c",description="Duplicate"),duplicate="Possible duplicate"),ReviewRow(a.copy(id="d",description="Split",splits=mapOf("Food" to 1000L)),selected=true))
  var rows by mutableStateOf(initial);val drafts=BudgetDraftStore(compose.activity);drafts.save("row-parent-b","row",bank.id,"Gym",JSONObject().put("category","Transport").put("notes","Keep unfinished note"),"parent")
  show{ReviewRows(rows,s,draftParent="parent"){rows=it}}
  compose.onNodeWithText("Bulk categories",substring=false).performClick();compose.onNodeWithContentDescription("Category for selected rows").performClick();compose.onNodeWithText("Subscription",substring=false).performClick();compose.onNodeWithContentDescription("Apply category to selected rows").performClick()
  compose.runOnIdle{assertEquals(listOf("Subscription","Subscription","Other","Other"),rows.map{it.tx.category});assertEquals(initial[2],rows[2]);assertEquals(initial[3],rows[3]);assertEquals("Subscription",drafts.read("row-parent-b")!!.data.getString("category"))}
  capture("usability-021-bulk-categories.png")
  compose.onNodeWithText("Undo bulk category change").performClick();compose.runOnIdle{assertEquals(initial,rows);assertEquals("Transport",drafts.read("row-parent-b")!!.data.getString("category"));assertEquals("Keep unfinished note",drafts.read("row-parent-b")!!.data.getString("notes"))}
 }
 @Test fun datePickerCancelKeepsDateAndChoosingDayUsesCalendarDateWithoutTimezoneShift(){
  var date by mutableStateOf("2028-02-29")
  show{BDateField("Example date (YYYY-MM-DD)",date,{date=it})}
  compose.onNodeWithContentDescription("Choose Example date (YYYY-MM-DD)").performClick();compose.onNodeWithText("Cancel date").performClick();compose.runOnIdle{assertEquals("2028-02-29",date)}
  compose.onNodeWithContentDescription("Choose Example date (YYYY-MM-DD)").performClick();capture("usability-021-date-picker.png",true)
  compose.onNode(hasText("15",substring=true) or hasContentDescription("15",substring=true)).performClick();compose.onNodeWithText("Use date",substring=false).performClick();compose.runOnIdle{assertEquals("2028-02-15",date)}
 }
 @Test fun financingBulkCountAndPaidThroughDateCanBeUndoneBeforeSaving(){
  var result:BFinance?=null
  show{FinanceForm(state,null){result=it}}
  field("Plan name","Ongoing phone");field("Purchase / financed amount (CAD)","1000");field("Payment amount (CAD)","100");field("Number of payments","10");field("First payment due (YYYY-MM-DD)",today.minusWeeks(5).toString())
  compose.onNodeWithContentDescription("Payment frequency").performScrollTo().performClick();compose.onNodeWithText("Weekly",substring=false).performClick();compose.onNodeWithContentDescription("Show already-paid installments (optional)").performScrollTo().performClick()
  field("Number already paid","3");compose.onNodeWithContentDescription("Mark first payments paid").performScrollTo().performClick();compose.onNodeWithContentDescription("Paid installment 3 ·",substring=true).performScrollTo().assertIsOn()
  compose.onNodeWithText("Undo unsaved paid selections").performScrollTo().performClick();compose.onNodeWithContentDescription("Paid installment 3 ·",substring=true).performScrollTo().assertIsOff()
  field("Paid through date (optional, YYYY-MM-DD)",today.minusWeeks(2).toString());compose.onNodeWithContentDescription("Mark payments through date").performScrollTo().performClick();capture("usability-021-finance-shortcuts.png")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick();compose.runOnIdle{assertEquals(4,result!!.payments.size);assertTrue(result!!.payments.all{it.historical});assertTrue(state.transactions.isEmpty());assertEquals(100000L,state.balance(bank))}
 }
 @Test fun subscriptionChangesRecordHistoryAndIndependentTrialReminderWithoutExpenses(){
  var s by mutableStateOf(state.saveSubscription(BSubscription(id="trial",name="Music trial",amount=1000,nextDate=today.plusDays(7).toString()),today.minusMonths(1)))
  show{SubscriptionForm(s,s.subscriptions.single(),save={s=s.saveSubscription(it)},remove={})}
  field("Regular payment (CAD)","20");compose.onNodeWithContentDescription("Track trial ending").performScrollTo().performClick();field("Trial ends (YYYY-MM-DD)",today.plusDays(7).toString());compose.onNodeWithContentDescription("Trial-ending reminder").performScrollTo().performClick();compose.onNodeWithContentDescription("Save subscription").performScrollTo().performClick()
  compose.runOnIdle{val sub=s.subscriptions.single();assertEquals(2,sub.priceHistory.size);assertEquals(1000L,sub.priceHistory.first().amount);assertEquals(2000L,sub.priceHistory.last().amount);assertFalse(sub.reminder);assertTrue(sub.trialReminder);assertTrue(s.transactions.isEmpty());assertEquals(100000L,s.balance(bank));assertEquals("subscription:trial:trial",subscriptionReminderBills(s,today).single().id)}
  compose.onNodeWithText("Price history",substring=false).performScrollTo().assertExists();capture("usability-021-price-history.png")
 }
 @Test fun trialRemindersStopWhenPausedOrCancelledAndUseStableDistinctIdentity(){
  val sub=BSubscription(id="s",name="Trial",amount=2000,nextDate=today.plusDays(7).toString(),trialEnd=today.plusDays(7).toString(),trialReminder=true,reminder=true)
  val s=state.copy(subscriptions=listOf(sub));val reminders=subscriptionReminderBills(s,today)
  assertEquals(setOf("subscription:s:regular","subscription:s:trial"),reminders.map{it.id}.toSet())
  listOf("paused","cancelled").forEach{assertTrue(subscriptionReminderBills(s.copy(subscriptions=listOf(sub.copy(status=it))),today).isEmpty())}
  assertTrue(subscriptionReminderBills(s.copy(subscriptions=listOf(sub.copy(reminder=false,trialEnd=today.minusDays(1).toString()))),today).isEmpty())
 }
 @Test fun mixedCurrencyBulkCategoryIsDisabled(){
  val usd=bank.copy(id="usd",currency="USD");var rows by mutableStateOf(listOf(ReviewRow(BTx(account=bank.id,description="CAD",amount=1000),selected=true),ReviewRow(BTx(account=usd.id,description="USD",amount=1000),selected=true)))
  show{ReviewRows(rows,state.copy(accounts=listOf(bank,usd))){rows=it}}
  compose.onNodeWithText("Bulk categories",substring=false).performClick();compose.onNodeWithContentDescription("Apply category to selected rows").assertIsNotEnabled()
 }
 private fun capture(name:String,dialog:Boolean=false){compose.runOnIdle{
  val v=if(dialog)requireNotNull(ShadowDialog.getLatestDialog()).window!!.decorView else compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
 }}
}
