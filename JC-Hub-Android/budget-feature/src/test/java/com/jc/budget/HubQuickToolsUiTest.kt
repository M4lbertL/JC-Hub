package com.jc.budget
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class HubQuickToolsUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private fun open(action:String){
  // Let the activity's initial load finish before replacing content and supplying a one-shot route.
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
  BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(BAccount(id="cash",name="Cash")))}}
  compose.activityRule.scenario.onActivity{a->a.intent.putExtra("budget_action",action);a.setContent{BudgetScreen(200)}}
 }
 @Test fun incomeShortcutCreatesIncomeRatherThanExpense(){
  open("income")
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Amount (CAD)").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Amount (CAD)").performTextInput("42.00")
  compose.onNodeWithContentDescription("Description",substring=false).performTextInput("Synthetic income shortcut")
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.waitUntil(15000){BudgetStore(compose.activity).use{it.state().transactions.any{t->t.description=="Synthetic income shortcut"&&t.kind=="income"&&t.amount==4200L}}}
 }
 @After fun disposeOpenSheets(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 @Test fun calendarShortcutOpensTheExistingPaymentCalendar(){
  open("calendar")
  compose.waitUntil(15000){compose.onAllNodesWithText("Payment calendar",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithText("Payment calendar",substring=false).assertExists()
  compose.onNodeWithText("Close",substring=false).performClick()
  compose.waitUntil(15000){compose.onAllNodesWithText("Close",substring=false).fetchSemanticsNodes().isEmpty()}
 }
}
