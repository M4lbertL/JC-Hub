package com.jc.budget
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class BudgetUiTest{
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 @Test fun accountCardsManualEntryAndScannerProfileWork(){
  val a=BAccount(id="cash",bank="Example Bank",name="Everyday chequing",opening=125000,openingDate="2026-01-01")
  val card=BAccount(id="credit",bank="Example Bank",name="Rewards Visa",type="credit",opening=32500,limit=300000,openingDate="2026-01-01",minimum=2500,due=LocalDate.now().plusDays(10).toString())
  val seed=BState(accounts=listOf(a,card),transactions=listOf(BTx(account="cash",description="Grocery Market",amount=4550,category="Food")),limits=mapOf("CAD|${YearMonth.now()}" to 180000L))
  BudgetStore(compose.activity).use{it.change{seed}}
  lateinit var focusManager:androidx.compose.ui.focus.FocusManager
  compose.activityRule.scenario.onActivity{it.setContent{focusManager=androidx.compose.ui.platform.LocalFocusManager.current;BudgetScreen(55)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Compact account overview").fetchSemanticsNodes().isNotEmpty()}
  capture("budget-overview.png")
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
  compose.onNodeWithText("Everyday chequing").assertExists()
  capture("budget-accounts.png")
  compose.onNodeWithContentDescription("Add",substring=false).performClick()
  compose.onNodeWithContentDescription("Expense",substring=false).performClick()
  compose.onNodeWithContentDescription("Amount (CAD)").performTextInput("12.34")
  compose.onNodeWithContentDescription("Description",substring=false).performTextInput("Native input test")
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.waitUntil(15000){BudgetStore(compose.activity).use{it.state().transactions.any{t->t.description=="Native input test"&&t.amount==1234L}}}
  try{compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget Transactions tab").fetchSemanticsNodes().isNotEmpty()}}catch(e:Throwable){capture("budget-debug.png");println(compose.onRoot(useUnmergedTree=true).printToString());throw e}
  compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
  // Stop the text cursor before asking Espresso for a fully idle screenshot.
  compose.onNodeWithContentDescription("Search transactions").performTextInput("Native input")
  compose.runOnUiThread{focusManager.clearFocus(force=true)}
  compose.onNodeWithText("Native input test").assertExists()
  capture("budget-transactions.png")
  compose.onNodeWithContentDescription("Add",substring=false).performClick()
  compose.onNodeWithContentDescription("Scan",substring=false).performClick()
  compose.onNodeWithText("Scanner profile").assertExists()
  capture("budget-scanner-profile.png")
  compose.onNodeWithContentDescription("Save scanner profile").performScrollTo().performClick()
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Choose bank screenshots").fetchSemanticsNodes().isNotEmpty()}
  capture("budget-scanner.png")
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!);dir.mkdirs();java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
