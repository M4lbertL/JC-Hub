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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class FinancePatternUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val original=BState(settings=BSettings(motion=false))
 private fun field(label:String,value:String)=compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)
 private fun show(old:BFinance?=null,save:(BFinance)->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(original.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){FinanceForm(original.copy(financing=listOfNotNull(old)),old,save=save)}}}}}}
 private fun dates(){field("First payment due (YYYY-MM-DD)","2026-12-13");field("Final payment due (YYYY-MM-DD, optional)","2027-03-28")}
 @Test fun totalAndTwoDatesSuggestPatternAndSaveWithoutTypingAmountOrCount(){
  var saved:BFinance?=null;show{saved=it}
  field("Plan name","Samsung");field("Agreement total to repay (CAD)","3424.61");dates()
  compose.onNodeWithContentDescription("Use pattern Weekly").performScrollTo().assertIsSelected()
  capture("finance-023-patterns.png")
  compose.onNodeWithContentDescription("Payment amount (CAD)").performScrollTo().assertTextContains("214.04")
  compose.onNodeWithContentDescription("Number of payments").performScrollTo().assertTextContains("16")
  compose.onNodeWithText("Final installment CAD 214.01").performScrollTo().assertExists();capture("finance-023-remainder.png")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.runOnIdle{val p=requireNotNull(saved);assertEquals(342461L,p.total);assertEquals(p.total,p.purchase);assertEquals("weekly",p.cycle);assertEquals("2027-03-28",p.schedule().last().date);assertEquals(21401L,p.schedule().last().amount);original.copy(financing=listOf(p)).validate()}
 }
 @Test fun choosingMonthlyAlternativeRetainsFinalDueDateAndExactTotal(){
  var saved:BFinance?=null;show{saved=it};field("Plan name","Other cadence");field("Agreement total to repay (CAD)","3424.61");dates()
  compose.onNodeWithContentDescription("Use pattern Monthly").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.runOnIdle{val p=requireNotNull(saved);assertEquals("monthly",p.cycle);assertEquals(5,p.months);assertEquals("2027-03-28",p.schedule().last().date);assertEquals(342461L,p.schedule().sumOf{it.amount})}
 }
 @Test fun blankAgreementTotalUsesPurchaseAndKeepsManuallyEnteredCount(){
  var saved:BFinance?=null;show{saved=it};field("Plan name","Manual");field("Purchase / financed amount (CAD)","3424.61");field("Payment amount (CAD)","214.04");field("Number of payments","16")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.runOnIdle{val p=requireNotNull(saved);assertEquals(342461L,p.total);assertEquals(16,p.schedule().size);assertEquals(21401L,p.schedule().last().amount)}
 }
 @Test fun editableFinalAmountUpdatesAgreementTotalExplicitly(){
  var saved:BFinance?=null;show{saved=it};field("Plan name","Edited final");field("Agreement total to repay (CAD)","3424.61");dates()
  compose.onNodeWithContentDescription("Edit final payment").performScrollTo().performClick();field("Final payment (CAD)","210.50")
  compose.onNodeWithContentDescription("Agreement total to repay (CAD)").performScrollTo().assertTextContains("3421.10")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.runOnIdle{val p=requireNotNull(saved);assertEquals(342110L,p.total);assertEquals(21050L,p.schedule().last().amount);assertEquals(16,p.months)}
 }
 @Test fun invalidFinalDateBlocksSaveAndExplainsDateError(){
  var saved:BFinance?=null;show{saved=it};field("Plan name","Invalid");field("Agreement total to repay (CAD)","100");field("Payment amount (CAD)","10");field("Number of payments","10");field("Final payment due (YYYY-MM-DD, optional)","invalid")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.onAllNodesWithText("Choose a valid final payment date").assertCountEquals(2);compose.runOnIdle{assertNull(saved)}
 }
 @Test fun existingActualPaymentIsKeptWhenFinalRemainderChanges(){
  val pay=BFinancePayment(id="paid",installment=0,date="2026-12-13",amount=21404,historical=true)
  val old=BFinance(id="p",name="Existing",purchase=342464,total=342464,monthly=21404,months=16,firstDue="2026-12-13",cycle="weekly",payments=listOf(pay))
  var saved:BFinance?=null;show(old){saved=it};field("Agreement total to repay (CAD)","3424.61")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.onNodeWithText("Save changed schedule").performClick()
  compose.runOnIdle{assertEquals(listOf(pay),saved!!.payments);assertEquals(21401L,saved!!.schedule().last().amount)}
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
