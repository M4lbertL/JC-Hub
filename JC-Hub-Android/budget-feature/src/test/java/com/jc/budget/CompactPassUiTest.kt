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
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w320dp-h800dp-xhdpi")
class CompactPassUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="synthetic",bank="Example Bank",name="Everyday",opening=456789,openingDate=today.minusMonths(2).toString())
 private val rows=(1..12).map{BTx(id="row$it",account=bank.id,description="Example purchase $it",date=today.minusDays((it-1).toLong()).toString(),amount=1234L*it,category="Food")}
 private val fixture=BState(accounts=listOf(bank),transactions=rows,subscriptions=listOf(BSubscription(id="sub",name="Example subscription",amount=1499,nextDate=today.toString())),settings=BSettings(motion=false))
 private fun start(s:BState=fixture){BudgetStore(compose.activity).use{it.change{s}};compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(728)}};compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Overview filters").fetchSemanticsNodes().isNotEmpty()}}
 private fun scroll(label:String)=compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription(label))
 @Test fun largerTextKeepsAmountsAndFiltersAccessible(){
  BudgetStore(compose.activity).use{it.change{fixture}}
  compose.activityRule.scenario.onActivity{activity->activity.setContent{
   val density=androidx.compose.ui.platform.LocalDensity.current
   androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density,1.3f)){BudgetScreen(729)}
  }}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Overview filters").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Cash flow view").performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Overview expense total").assertExists()
  compose.onNodeWithContentDescription("Outlook currency").performScrollTo().performClick();compose.onNode(hasText("USD") and hasAnyAncestor(isPopup())).performClick()
  compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"USD 0.00"))
  capture("compact-028-large-text-320.png")
 }
 @Test @Config(qualifiers="w412dp-h915dp-xhdpi") fun overviewAndCompactBankRowsAtPhoneWidth(){
  start();capture("compact-028-overview-412.png")
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
  compose.onNodeWithText("Everyday",substring=false).assertExists()
  compose.onNodeWithText(plain(fixture.recorded(bank)),substring=false).assertExists()
  capture("compact-028-accounts-412.png")
  compose.runOnIdle{BudgetStore(compose.activity).use{assertEquals(fixture,it.state())}}
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
 @Test fun oneFilterRowCollapsedDetailsAndHeaderAddStayClearAt320(){
  start();capture("compact-028-overview-320.png")
  val controls=listOf("Overview timeframe","Cash flow view","Outlook currency").map{compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot}
  assertTrue(controls.all{kotlin.math.abs(it.top-controls.first().top)<1f})
  val density=compose.activity.resources.displayMetrics.density
  assertTrue(controls.all{it.height/density>=48f})
  val outlook=compose.onNodeWithContentDescription("Overview spending outlook").fetchSemanticsNode().boundsInRoot
  assertTrue("Collapsed summary height ${outlook.height/density}",outlook.height/density<480)
  compose.onAllNodesWithContentDescription("Cash flow.",substring=true).assertCountEquals(0)
  scroll("Bank accounts");compose.onNodeWithContentDescription("Bank accounts").performClick()
  compose.onNodeWithContentDescription("Collapse Example Bank accounts").assertExists()
  compose.onNodeWithContentDescription("Bank accounts").performClick()
  compose.onNodeWithContentDescription("Collapse Example Bank accounts").assertDoesNotExist()
  compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Transaction row12"))
  val add=compose.onNodeWithContentDescription("Add",substring=false).fetchSemanticsNode().boundsInRoot
  val content=compose.onNodeWithContentDescription("Budget content").fetchSemanticsNode().boundsInRoot
  assertTrue("Add occupies reserved header space",add.bottom<=content.top)
  capture("compact-028-transactions-320.png")
  compose.onNodeWithContentDescription("Add",substring=false).performClick();compose.onNodeWithContentDescription("Expense",substring=false).assertExists()
  compose.runOnIdle{BudgetStore(compose.activity).use{assertEquals(fixture,it.state())}}
 }
 @Test @Config(qualifiers="w360dp-h800dp-xhdpi") fun viewSwitchChartDisclosureAndForecastKeepLedgerUnchanged(){
  start();compose.onNodeWithContentDescription("Cash flow view").performClick();compose.onNode(hasText("Actual") and hasAnyAncestor(isPopup())).performClick()
  val expected=fixture.projectedCashFlow(paymentWindow("month",today),"CAD",today).actual
  compose.onNodeWithContentDescription("Overview expense total").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,bmoney(expected.expenses)))
  compose.onNodeWithText("Details",substring=false).performClick()
  compose.onNodeWithContentDescription("Cash flow.",substring=true).assertExists()
  capture("compact-028-expanded-360.png")
  compose.onNodeWithText("Less",substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription("Cash flow.",substring=true).assertDoesNotExist()
  scroll("Upcoming payments (1)");compose.onNodeWithContentDescription("Upcoming payments (1)").performClick()
  compose.onNodeWithText("Example subscription",substring=false).assertExists()
  compose.runOnIdle{BudgetStore(compose.activity).use{assertEquals(fixture,it.state())}}
 }
}
