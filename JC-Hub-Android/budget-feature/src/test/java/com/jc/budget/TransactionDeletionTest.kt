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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class TransactionDeletionTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private lateinit var focus:androidx.compose.ui.focus.FocusManager
 private val account=BAccount(id="a",name="Everyday chequing",bank="TD",opening=100000,openingDate="2026-01-01")
 private val other=account.copy(id="b",name="Other account",bank="Wealthsimple")
 private fun tx(id:String,account:String="a")=BTx(id=id,account=account,date=LocalDate.now().toString(),description="Purchase $id",amount=1000,kind="expense")
 private fun start(rows:List<BTx>){
  compose.activity.getSharedPreferences("budget-bank-groups",0).edit().clear().commit()
  BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(account,other),transactions=rows)}}
  compose.activityRule.scenario.onActivity{it.setContent{focus=androidx.compose.ui.platform.LocalFocusManager.current;BudgetScreen(77)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget Accounts tab").fetchSemanticsNodes().isNotEmpty()}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Compact account overview").fetchSemanticsNodes().isNotEmpty()}
 }
 private fun openAccount(){compose.onNodeWithContentDescription("Budget Accounts tab").performClick();compose.onNodeWithText(account.name).performClick()}
 private fun saved()=BudgetStore(compose.activity).use{it.state()}
 private fun awaitCount(n:Int){compose.waitUntil(10000){saved().transactions.size==n};compose.waitForIdle()}
 @Test fun singleDeleteReturnsToAccountAtItsPreviousPosition(){
  start((1..16).map{tx("row$it")});openAccount()
  compose.onNodeWithContentDescription("Transaction row10").performScrollTo()
  val before=compose.onNodeWithContentDescription("Transaction row10").fetchSemanticsNode().boundsInRoot.top
  compose.onNodeWithContentDescription("Transaction row10").performClick()
  compose.onNodeWithText("Delete transaction",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Cancel",substring=false).performClick()
  compose.onNodeWithText("Transaction details",substring=false).assertExists()
  compose.onNodeWithText("Delete transaction",substring=false).performClick()
  compose.onNodeWithContentDescription("Confirm delete transaction").performClick();awaitCount(15)
  compose.onNodeWithText("Recent transactions").assertExists()
  compose.onNodeWithContentDescription("Transaction row10").assertDoesNotExist()
  compose.onNodeWithContentDescription("Transaction row11").assertIsDisplayed()
  val after=compose.onNodeWithContentDescription("Transaction row11").fetchSemanticsNode().boundsInRoot.top
  assertEquals("The next card occupies the deleted card's position",before,after,3f)
  assertEquals(85000L,saved().balance(account))
 }
 @Test fun longPressCheckboxesAndBulkDeleteStayScopedToSelectedAccount(){
  start(listOf(tx("one"),tx("two"),tx("three"),tx("other","b")));openAccount()
  compose.onNodeWithContentDescription("Transaction one").performScrollTo().performTouchInput{longClick()}
  compose.onNodeWithContentDescription("Select transaction one").assertIsOn()
  compose.onNodeWithContentDescription("Select transaction two").assertIsOff()
  compose.onNodeWithText("Deselect all",substring=false).performClick()
  compose.onNodeWithText("0 selected").assertExists()
  compose.onNodeWithText("Select all (3)",substring=false).performClick()
  compose.onNodeWithContentDescription("Select transaction two").performScrollTo().performClick()
  compose.onNodeWithText("2 selected").assertExists()
  compose.onNodeWithText("Delete (2)",substring=false).performClick()
  compose.onNodeWithText("Cancel",substring=false).performClick()
  compose.onNodeWithText("2 selected").assertExists();assertEquals(4,saved().transactions.size)
  capture("budget-transaction-selection.png")
  compose.onNodeWithText("Delete (2)",substring=false).performClick()
  compose.onNodeWithContentDescription("Confirm delete selected transactions").performClick();awaitCount(2)
  assertEquals(setOf("two","other"),saved().transactions.map{it.id}.toSet())
  compose.onNodeWithText("Recent transactions").assertExists()
  compose.onNodeWithContentDescription("Transaction two").assertExists()
  compose.onNodeWithContentDescription("Select transaction two").assertDoesNotExist()
  assertEquals(99000L,saved().balance(account));assertEquals(99000L,saved().balance(other))
 }
 @Test fun filteredSelectAllDeletesOnlyMatchingTransactionsAndKeepsTheFilter(){
  start(listOf(tx("match1"),tx("match2"),tx("keep")))
  compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
  compose.onNodeWithContentDescription("Search transactions").performTextInput("match")
  compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.onNodeWithContentDescription("Transaction match1").performScrollTo().performTouchInput{longClick()}
  compose.onNodeWithText("Select all (2)").performClick()
  compose.onNodeWithText("Delete (2)").performClick()
  compose.onNodeWithContentDescription("Confirm delete selected transactions").performClick();awaitCount(1)
  compose.onNodeWithContentDescription("Search transactions").assertTextContains("match")
  compose.onNodeWithText("0 transactions").assertExists();assertEquals("keep",saved().transactions.single().id)
 }
 @Test fun selectedLinkedTransferDeletionUpdatesBothAccountsOnce(){
  val transfer=tx("move").copy(kind="transfer",to="b",amount=5000)
  start(listOf(transfer,tx("keep")));openAccount()
  compose.onNodeWithContentDescription("Transaction move").performScrollTo().performTouchInput{longClick()}
  compose.onNodeWithText("Delete (1)").performClick()
  compose.onNodeWithText("Linked transfers and credit payments will be removed from both accounts.").assertExists()
  compose.onNodeWithContentDescription("Confirm delete selected transactions").performClick();awaitCount(1)
  assertEquals(99000L,saved().balance(account));assertEquals(100000L,saved().balance(other))
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
