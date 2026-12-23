package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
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
class ImportPopupTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val card=BAccount(id="card",name="Visa",type="credit",openingDate="2026-01-01")
 @Test fun editOpensAsDialogSavesOrCancelsAndKeepsPreviewPosition(){
  val state=BState(accounts=listOf(card))
  var rows by mutableStateOf((1..18).map{ReviewRow(BTx(id="row$it",account=card.id,description="Purchase $it",amount=1000,date="2026-10-29"),selected=true)})
  lateinit var scroll:ScrollState
  lateinit var focus:androidx.compose.ui.focus.FocusManager
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){scroll=rememberScrollState();focus=LocalFocusManager.current;Column(Modifier.fillMaxSize().verticalScroll(scroll)){ReviewRows(rows,state){rows=it}}}}}
  compose.onAllNodesWithText("Review / edit")[9].performScrollTo().performClick()
  compose.onNode(isDialog()).assertExists()
  compose.onNodeWithText("Edit imported transaction").assertIsDisplayed()
  val before=scroll.value
  assertTrue("The preview is scrolled before opening the popup",before>0)
  compose.runOnIdle{
   val view=android.view.inspector.WindowInspector.getGlobalWindowViews().last()
   val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
   view.draw(android.graphics.Canvas(bitmap))
   val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
   java.io.File(dir,"budget-import-popup.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
  }
  compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().performTextReplacement("Edited purchase")
  compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.onNode(isDialog()).assertDoesNotExist()
  compose.runOnIdle{assertEquals("Edited purchase",rows[9].tx.description);assertEquals(before,scroll.value)}
  compose.onAllNodesWithText("Review / edit")[9].performScrollTo().performClick()
  compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().performTextReplacement("Discard this change")
  compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.onNodeWithText("Close",substring=false).performClick()
  compose.onNode(isDialog()).assertDoesNotExist()
  compose.runOnIdle{assertEquals("Edited purchase",rows[9].tx.description);assertEquals(before,scroll.value)}
 }
 @Test fun repaymentsAlreadyRecordedFromCashAreSkippedInCardReview(){
  val cash=BAccount(id="cash",name="Chequing",openingDate="2026-01-01")
  val existing=BTx(account="cash",to="card",date="2026-10-29",description="Visa payment",amount=10000,kind="payment")
  val state=BState(accounts=listOf(card,cash),transactions=listOf(existing)).validate()
  val scan=ScanRow(description="PAYMENT - THANK YOU",amount=10000,date="2026-10-29",kind="payment")
  val row=reviewRows(listOf(scan),card.id,state).single()
  assertFalse(row.selected);assertEquals("Possible duplicate",row.duplicate)
 }
}
