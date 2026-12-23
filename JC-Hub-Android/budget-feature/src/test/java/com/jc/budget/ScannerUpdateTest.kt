package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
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
class ScannerUpdateTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val card=BAccount(id="ws",name="Credit",bank="Wealthsimple",type="credit",openingDate="2026-01-01")
 @Test fun scannerShowsQualifiedAccountAndItsActualParser(){
  val td=card.copy(id="td",bank="TD")
  val state=BState(accounts=listOf(td,card))
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column{ScannerFlow(state,card.id,commit={})}}}}
  compose.onNodeWithText("Parser: Wealthsimple Credit").assertExists()
  compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"budget-qualified-scanner.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
  compose.onNodeWithContentDescription("Target account").performClick()
  compose.onNodeWithText(accountPickerLabel(td,state.accounts)).performClick()
  compose.onNodeWithText("Parser: TD Credit").assertExists()
 }
 @Test fun screenshotDateCanBeEnteredOrExplicitlySetToToday(){
  var value by mutableStateOf("")
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(BSettings()){Column{ScreenshotDateField(0,value){value=it}}}}}
  compose.onNodeWithContentDescription("Screenshot 1 taken on (YYYY-MM-DD)").performTextInput("2026-10-30")
  compose.runOnIdle{assertEquals("2026-10-30",value)}
  compose.onNodeWithText("Screenshot 1: taken today").performClick()
  compose.runOnIdle{assertEquals(LocalDate.now().toString(),value)}
 }
 @Test fun repeatedPendingIsSkippedAndSettledRowIsOfferedForReplacement(){
  val old=BTx(account=card.id,description="Shop",date="2026-10-28",amount=1200,kind="expense",status="pending")
  val state=BState(accounts=listOf(card),transactions=listOf(old))
  val pending=ScanRow(description="Shop",date="2026-10-28",amount=1200,kind="expense",status="pending")
  assertFalse(reviewRows(listOf(pending),card.id,state).single().selected)
  val settled=reviewRows(listOf(pending.copy(status="posted")),card.id,state).single()
  assertEquals(old.id,settled.pending);assertFalse(settled.selected);assertEquals("",settled.duplicate)
  val batch=reviewRows(listOf(pending,pending.copy(status="posted")),card.id,BState(accounts=listOf(card)))
  assertFalse(batch[0].selected);assertTrue(batch[1].selected)
 }
 @Test fun editingTransferNotePreservesCaptureAndBankMetadata(){
  val metadata="Screenshot taken on: 2026-10-30\nDate heading: YESTERDAY\nBank detail: e-Transfer"
  val notes=withTransferNote(metadata,"Alex")
  assertEquals("Alex",transferNote(notes));assertTrue(notes.contains(metadata))
 }
 @Test fun importedFeesAppearInCategoriesAndReduceAvailableCredit(){
  BudgetStore(compose.activity).use{store->
   store.change{BState(accounts=listOf(card.copy(opening=100000,limit=200000)))}
   store.importTransactions(listOf(BTx(account=card.id,description="Interest charge",date="2026-10-28",amount=4000,kind="expense",category="Interest & Fees")))
   val saved=store.state();assertTrue(saved.categories.any{it.name=="Interest & Fees"&&it.currency=="CAD"});assertEquals(104000L,saved.balance(saved.account(card.id)))
  }
 }
}
