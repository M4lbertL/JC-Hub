package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class QuickCategoryTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val bank=BAccount(id="td",bank="TD",name="Chequing",opening=10000,openingDate="2026-01-01")
 private val state=BState(accounts=listOf(bank),categories=listOf(BCategory(name="Food",currency="CAD"),BCategory(name="Subscription",currency="CAD",iconStyle="subscriptions"),BCategory(name="USD only",currency="USD")),settings=BSettings(motion=false))
 private fun row(id:String="scan-1")=ReviewRow(BTx(id=id,account=bank.id,date="2026-12-12",description="Fit4Less",amount=2050,source="Screenshot"),selected=true,observedAccount=bank.id)
 @Test fun quickPickerIncludesCustomCategoriesAndChangesOnlyOneRowWithoutSelectingDuplicates(){
  val initial=listOf(row(),row("scan-2").copy(tx=row("scan-2").tx.copy(description="Duplicate purchase"),selected=false,duplicate="Possible duplicate"))
  var rows by mutableStateOf(initial)
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){ReviewRows(rows,state){rows=it}}}}}
  compose.runOnIdle{assertTrue(rows.all{it.tx.category=="Other"})}
  compose.onAllNodesWithContentDescription("Category",substring=false).onFirst().performScrollTo().performClick()
  compose.onNodeWithText("USD only",substring=false).assertDoesNotExist()
  compose.onNodeWithText("Subscription",substring=false).performClick()
  compose.runOnIdle{
   assertEquals(initial[0].copy(tx=initial[0].tx.copy(category="Subscription")),rows[0]);assertEquals(initial[1],rows[1]);assertTrue(state.transactions.isEmpty());assertEquals(10000L,state.recorded(bank))
  }
  compose.onAllNodesWithContentDescription("Category",substring=false).onFirst().performClick()
  compose.onAllNodesWithText("Other",substring=false).onLast().performClick()
  compose.runOnIdle{assertEquals(initial,rows)}
 }
 @Test fun quickCategorySurvivesReviewReopeningAndReachesImportWithoutPostingEarly(){
  val drafts=BudgetDraftStore(compose.activity);val id="quick-category-review"
  drafts.save(id,"scan",bank.id,"Screenshot review",JSONObject().put("account",bank.id).put("stage","review").put("rows",draftRows(listOf(row()))))
  var showing by mutableStateOf(true);var commit:ScanCommit?=null
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){if(showing)ScannerFlow(state,bank.id,draftKey=id,commit={commit=it})}}}}
  compose.onNodeWithContentDescription("Category",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Subscription",substring=false).performClick()
  compose.runOnIdle{
   assertEquals("Subscription",draftRows(drafts.read(id)!!.data.getJSONArray("rows")).single().tx.category)
   assertTrue(state.transactions.isEmpty());showing=false
  }
  compose.waitForIdle();compose.runOnIdle{showing=true}
  compose.onNodeWithText("Subscription",substring=false).performScrollTo().assertExists()
  compose.onNodeWithContentDescription("I confirm this screenshot belongs to the selected account").performScrollTo().performClick()
  capture()
  compose.onNodeWithContentDescription("Import reviewed entries").performScrollTo().performClick()
  compose.runOnIdle{
   assertEquals("Subscription",requireNotNull(commit).rows.single().tx.category)
   BudgetStore(compose.activity).use{store->store.change{state};store.importTransactions(commit!!.rows.filter{it.selected}.map{it.tx});assertEquals("Subscription",store.state().transactions.single().category);assertEquals(7950L,store.state().recorded(bank))}
  }
 }
 @Test fun choosingCategoryKeepsSavedDetailedEditsAndMerchantRuleDefaults(){
  val ruled=state.copy(rules=listOf(BRule(contains="Market",category="Food",account=bank.id)))
  val initial=reviewRows(listOf(ScanRow(description="Market",date="2026-12-12",amount=2000,kind="expense")),bank.id,ruled).single()
  assertEquals("Food",initial.tx.category)
  val drafts=BudgetDraftStore(compose.activity);val parent="quick-parent";val key="row-$parent-${initial.tx.id}"
  drafts.save(key,"row",bank.id,"Market",JSONObject().put("category","Food").put("amount","25.50").put("notes","Unapplied note"),parent)
  var rows by mutableStateOf(listOf(initial))
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(state.settings){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){ReviewRows(rows,ruled,draftParent=parent){rows=it}}}}}
  compose.onNodeWithContentDescription("Category",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Subscription",substring=false).performClick()
  compose.runOnIdle{
   val edit=drafts.read(key)!!.data
   assertEquals("Subscription",edit.getString("category"));assertEquals("25.50",edit.getString("amount"));assertEquals("Unapplied note",edit.getString("notes"));assertEquals("Subscription",rows.single().tx.category);assertEquals("Food",ruled.rules.single().category)
  }
 }
 private fun capture(){compose.runOnIdle{
  val view=compose.activity.window.decorView;val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888);view.draw(android.graphics.Canvas(bitmap))
  val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"quick-category-019-review.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
 }}
}
