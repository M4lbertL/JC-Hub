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
class ChequingReviewTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val cash=BAccount(id="td",bank="TD",name="Chequing",opening=10000,openingDate="2026-01-01")
 @Test fun optionalETransferOriginNoteIsSavedWithoutChangingClassification(){
  val state=BState(accounts=listOf(cash))
  var rows by mutableStateOf(reviewRows(listOf(ScanRow(description="E-TRANSFER ***Friend",amount=2500,date="2026-10-30",kind="transfer",direction="in",notes="Bank detail: e-Transfer")),cash.id,state))
  lateinit var focus:androidx.compose.ui.focus.FocusManager
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){focus=LocalFocusManager.current;Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){ReviewRows(rows,state){rows=it};ImportImpactPreview(rows,state)}}}}
  compose.onNodeWithContentDescription("From / to note (optional)").performTextInput("Alex · reimbursement")
  compose.runOnUiThread{focus.clearFocus(force=true)}
  compose.runOnIdle{
   val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"budget-chequing-preview.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
   assertEquals("transfer",rows.single().tx.kind);assertEquals("",rows.single().tx.to)
   assertTrue(rows.single().tx.notes.contains("Alex · reimbursement"));assertTrue(rows.single().tx.notes.contains("Bank detail: e-Transfer"))
   BudgetStore(compose.activity).use{store->store.change{state};store.importTransactions(rows.map{it.tx});assertTrue(store.state().transactions.single().notes.contains("Alex · reimbursement"))}
  }
 }
 @Test fun rememberedCorrectionResolvesMatchingPreviewRowsAndPersistsPerAccount(){
  val state=BState(accounts=listOf(cash))
  val raw=listOf(ScanRow(description="EXAMPLE INVESTMENT INV",amount=1000,date="2026-10-30",kind="review",issue="Choose transaction type",selected=false))
  val rule=BRule(contains="EXAMPLE INVESTMENT",category="Other",account=cash.id,kind="expense")
  val rows=applyRememberedRule(reviewRows(raw,cash.id,state),rule,state)
  assertEquals("expense",rows.single().tx.kind);assertTrue(rows.single().selected);assertEquals("",rows.single().issue)
  BudgetStore(compose.activity).use{store->store.change{state.copy(rules=listOf(rule))}}
  BudgetStore(compose.activity).use{store->assertEquals("expense",reviewRows(raw,cash.id,store.state()).single().tx.kind)}
 }
 @Test fun popupCanRememberTheSelectedTypeForThisAccount(){
  val state=BState(accounts=listOf(cash))
  var rows by mutableStateOf(reviewRows(listOf(ScanRow(description="EXAMPLE INVESTMENT INV",amount=1000,date="2026-10-30",kind="review",issue="Choose transaction type",selected=false)),cash.id,state))
  var learned:BRule?=null
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){ReviewRows(rows,state,onRemember={learned=it}){rows=it}}}}}
  compose.onNodeWithText("Review / edit").performClick()
  compose.onNodeWithContentDescription("Remember this correction for this account").performClick()
  compose.onNodeWithContentDescription("Transaction type",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Expense",substring=false).performClick()
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.onNode(isDialog()).assertDoesNotExist()
  compose.runOnIdle{assertEquals(cash.id,learned!!.account);assertEquals("expense",learned!!.kind);assertTrue(rows.single().selected);assertEquals("expense",rows.single().tx.kind)}
 }
 @Test fun linkedTransferAlreadyRecordedOnOtherSideIsSkipped(){
  val other=BAccount(id="ws",name="Wealthsimple",openingDate="2026-01-01")
  val linked=BTx(account=cash.id,to=other.id,kind="transfer",date="2026-10-30",description="Move to savings",amount=2500)
  val state=BState(accounts=listOf(cash,other),transactions=listOf(linked)).validate()
  val incoming=ScanRow(description="E-TRANSFER ***Ref",kind="transfer",direction="in",date="2026-10-30",amount=2500)
  val result=reviewRows(listOf(incoming),other.id,state).single()
  assertFalse(result.selected);assertEquals("Possible duplicate",result.duplicate)
 }
}
