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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w360dp-h915dp-xhdpi")
class CompactLayoutUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="cash",name="Everyday",opening=100000)
 private val plan=BFinance(id="plan",name="Phone",purchase=10000,total=10000,monthly=10000,months=1,firstDue=today.toString())
 private val fixture=BState(accounts=listOf(bank),financing=listOf(plan),transactions=listOf(BTx(account=bank.id,description="Food purchase",category="Food",date=today.toString(),amount=2500)),subscriptions=listOf(BSubscription(name="Music",amount=1299,nextDate=today.toString())),settings=BSettings(motion=false))
 private fun show(content:@Composable ()->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(fixture.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){content()}}}}}}
 @Test fun overviewHasOnePeriodSelectorAndDisclosesCategoriesWithoutChangingAmounts(){
  show{SpendingOutlookPanel(fixture,{})}
  compose.onNodeWithContentDescription("Overview This week").assertDoesNotExist()
  compose.onNodeWithContentDescription("Overview timeframe").assertTextContains("This month")
  compose.onNodeWithText("Food",substring=false).assertDoesNotExist()
  compose.onNodeWithText("Details",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Recorded categories (1)").performScrollTo().performClick();compose.onNodeWithText("Food",substring=false).assertExists()
  compose.onNodeWithText("Hide categories").performClick()
  compose.onNodeWithContentDescription("Cash flow view").performScrollTo().performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"CAD 25.00"))
  compose.onNodeWithText("Less",substring=false).performScrollTo().performClick()
  val height=compose.onNodeWithContentDescription("Overview spending outlook").fetchSemanticsNode().boundsInRoot.height/compose.activity.resources.displayMetrics.density
  assertTrue("Compact outlook should fit within 480dp, was $height",height<=480)
  capture("compact-budget-overview-360.png")
 }
 @Test fun financingFiltersAreOptionalAndRowsRemainEasyToOpen(){
  var filters by mutableStateOf(FinancePaymentFilters());var opened=""
  show{FinancePaymentsPanel(fixture,filters,{filters=it}){id,_,_->opened=id}}
  compose.onNodeWithContentDescription("Payment view provider").assertDoesNotExist()
  val density=compose.activity.resources.displayMetrics.density
  assertTrue(compose.onNodeWithContentDescription("Financing payment totals").fetchSemanticsNode().boundsInRoot.height/density<=110)
  val row=compose.onNodeWithContentDescription("Open financing due plan:0").performScrollTo()
  assertTrue(row.fetchSemanticsNode().boundsInRoot.height/density in 48f..88f)
  row.performClick();compose.runOnIdle{assertEquals(plan.id,opened)}
  compose.onNodeWithContentDescription("Financing filters").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Payment view status").performClick();compose.onNode(hasText("All") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Financing filters").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Payment view status").assertDoesNotExist();compose.onNodeWithText("All · All providers · CAD").assertExists()
  compose.runOnIdle{assertEquals("All",filters.status);assertTrue(fixture.financing.single().payments.isEmpty())}
  capture("compact-budget-financing-360.png")
 }
 @Test fun compactPeriodControlStillAcceptsNextMonthAndCustomDates(){
  show{SpendingOutlookPanel(fixture,{})}
  compose.onNodeWithContentDescription("Overview timeframe").performClick();compose.onNode(hasText("Next month") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Cash flow view").performScrollTo().performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"CAD 0.00"))
  compose.onNodeWithContentDescription("Overview timeframe").performClick();compose.onNode(hasText("Custom dates") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Outlook from (YYYY-MM-DD)").assertExists();compose.onNodeWithContentDescription("Outlook through (YYYY-MM-DD)").assertExists()
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val d=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(d,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
