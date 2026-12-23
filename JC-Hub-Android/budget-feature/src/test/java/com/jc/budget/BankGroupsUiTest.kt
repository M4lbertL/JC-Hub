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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class BankGroupsUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 @Test fun accountsShareCollapsibleBankCardsAndSavedCollapseState(){
  val accounts=listOf(BAccount(id="cash",bank="TD",name="Everyday chequing",opening=100000),BAccount(id="visa",bank="TD Canada Trust",name="Rewards Visa",type="credit",opening=30000),BAccount(id="other",bank="Wealthsimple",name="Spending",opening=25000))
  compose.activity.getSharedPreferences("budget-bank-groups",0).edit().clear().commit()
  BudgetStore(compose.activity).use{it.change{BState(accounts=accounts)}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(73)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget Accounts tab").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Accounts content").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Accounts content").performScrollToNode(hasContentDescription("Collapse TD accounts"))
  compose.onNodeWithContentDescription("Collapse TD accounts").assertExists()
  compose.onNodeWithText("Everyday chequing").assertExists();compose.onNodeWithText("Rewards Visa").assertExists()
  compose.runOnIdle{
   val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"budget-bank-groups.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
  }
  compose.onNodeWithContentDescription("Collapse TD accounts").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Expand TD accounts").assertExists()
  compose.onNodeWithText("Everyday chequing").assertDoesNotExist();compose.onNodeWithText("Rewards Visa").assertDoesNotExist()
  assertTrue(compose.activity.getSharedPreferences("budget-bank-groups",0).getBoolean("td",false))
  compose.onNodeWithContentDescription("Budget Overview tab").performClick()
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Bank accounts"));compose.onNodeWithContentDescription("Bank accounts").performClick()
  compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Expand TD accounts"))
  compose.onNodeWithContentDescription("Expand TD accounts").assertExists()
  compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
  compose.onNodeWithContentDescription("Expand TD accounts").performScrollTo().performClick()
  compose.onNodeWithText("Rewards Visa").assertExists()
  compose.onNodeWithText("Everyday chequing").performClick()
  compose.onNodeWithText("Scanner profile",substring=false).assertExists()
 }
}
