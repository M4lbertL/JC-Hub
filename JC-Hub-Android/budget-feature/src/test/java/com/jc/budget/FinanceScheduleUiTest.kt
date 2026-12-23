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
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class FinanceScheduleUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val today=LocalDate.now()
 private val bank=BAccount(id="bank",bank="TD",name="Chequing",opening=100000,openingDate="2026-01-01")
 private val provider=BFinanceAccount(id="affirm",provider="Affirm",name="Personal")
 private val original=BState(accounts=listOf(bank),financeAccounts=listOf(provider),settings=BSettings(motion=false))
 private fun field(label:String,value:String)=compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)
 private fun show(content:@Composable ()->Unit){compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(original.settings){Surface(color=LocalBudget.current.bg){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){content()}}}}}}
 @Test fun addOngoingBiweeklyPlanWithTwoPriorPaymentsWithoutAffectingCashOrExpenses(){
  var saved:BFinance?=null
  show{FinanceForm(original,null,initialFinanceAccount=provider.id){saved=it}}
  field("Plan name","Ongoing Samsung");field("Purchase / financed amount (CAD)","200");field("Payment amount (CAD)","50");field("Number of payments","4");field("First payment due (YYYY-MM-DD)",today.minusWeeks(4).toString())
  compose.onNodeWithContentDescription("Payment frequency").performScrollTo().performClick()
  compose.onNodeWithText("Every 2 weeks",substring=false).performClick()
  compose.onNodeWithContentDescription("Show already-paid installments (optional)").performScrollTo().performClick()
  val first="Paid installment 1 · ${today.minusWeeks(4)} · CAD 50.00"
  val second="Paid installment 2 · ${today.minusWeeks(2)} · CAD 50.00"
  compose.onNodeWithContentDescription(first,substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription(second,substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription(first,substring=false).assertIsOn()
  capture("finance-020-prior-payments.png")
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.runOnIdle{
   val p=requireNotNull(saved);val state=original.copy(financing=listOf(p)).validate()
   assertEquals("biweekly",p.cycle);assertEquals(provider.id,p.financeAccount);assertEquals(2,p.payments.size);assertTrue(p.payments.all{it.historical})
   assertEquals(10000L,state.financePaid(p));assertEquals(100000L,state.balance(bank));assertEquals(0L,state.monthRoom(today.toString().take(7),"CAD",today).spending);assertTrue(state.transactions.isEmpty())
   BudgetStore(compose.activity).use{it.change{state}}
   BudgetStore(compose.activity).use{assertEquals(p,it.state().financing.single())}
  }
 }
 @Test fun existingScheduleCheckboxMarksAndUndoesHistoryAndAdvancesReminder(){
  val plan=BFinance(id="samsung",name="Samsung",purchase=20000,total=20000,monthly=5000,months=4,firstDue=today.minusWeeks(2).toString(),cycle="weekly",financeAccount=provider.id)
  var state by mutableStateOf(original.copy(financing=listOf(plan)))
  show{FinanceAccountPanel(state,provider,edit={},add={},onEdit={},onPayment={_,_,_->},onPaid={id,index,paid->state=state.markFinanceInstallmentPaid(id,index,paid)})}
  compose.onNodeWithText("Show schedule and history").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Already paid installment 1").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Already paid installment 1").assertIsOn()
  compose.runOnIdle{assertEquals(5000L,state.financePaid(state.financing.single()));assertEquals(today.minusWeeks(1).toString(),financeReminderBills(state).single().due);assertEquals(100000L,state.balance(bank));assertEquals(0L,state.monthRoom(today.toString().take(7),"CAD",today).spending)}
  capture("finance-020-schedule.png")
  compose.onNodeWithContentDescription("Already paid installment 1").performClick()
  compose.onNodeWithContentDescription("Already paid installment 1").assertIsOff()
  compose.runOnIdle{assertTrue(state.financing.single().payments.isEmpty());assertEquals(plan.firstDue,financeReminderBills(state).single().due)}
 }
 @Test fun changingPaidPlanFrequencyRequiresConfirmationAndKeepsPaymentDates(){
  val pay=BFinancePayment(id="old-pay",installment=0,date=today.minusMonths(1).toString(),amount=5000,historical=true)
  val plan=BFinance(id="p",name="Existing",purchase=20000,total=20000,monthly=5000,months=4,firstDue=pay.date,payments=listOf(pay))
  val state=original.copy(financing=listOf(plan)).validate();var saved:BFinance?=null
  show{FinanceForm(state,plan){saved=it}}
  compose.onNodeWithContentDescription("Payment frequency").performScrollTo().performClick();compose.onNodeWithText("Weekly",substring=false).performClick()
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick()
  compose.onNodeWithText("Change payment schedule?").assertExists();compose.runOnIdle{assertNull(saved)}
  compose.onNodeWithText("Keep editing",substring=false).performClick()
  compose.onNodeWithContentDescription("Save financing plan").performScrollTo().performClick();compose.onNodeWithText("Save changed schedule",substring=false).performClick()
  compose.runOnIdle{assertEquals("weekly",saved!!.cycle);assertEquals(listOf(pay),saved!!.payments);assertEquals(LocalDate.parse(pay.date).plusWeeks(1).toString(),saved!!.schedule()[1].date)}
 }
 @Test fun historicalPaymentCanBeMatchedToImportedExpenseWithoutAddingAnotherExpense(){
  val pay=BFinancePayment(id="history",installment=0,date=today.toString(),amount=5000,historical=true)
  val plan=BFinance(id="p",name="Ongoing",purchase=10000,total=10000,monthly=5000,months=2,firstDue=today.toString(),cycle="biweekly",payments=listOf(pay))
  val tx=BTx(id="bank-pay",account=bank.id,date=today.toString(),description="AFFIRM PAYMENT",amount=5000)
  val state=original.copy(financing=listOf(plan),transactions=listOf(tx)).validate();var saved:BFinancePayment?=null
  show{FinancePaymentForm(state,plan,0,pay,save={saved=it},remove={})}
  compose.onNodeWithContentDescription("Payment recording").performScrollTo().performClick();compose.onNodeWithText("Match existing bank expense",substring=false).performClick()
  compose.onNodeWithContentDescription("Bank expense").performScrollTo().performClick();compose.onNodeWithText("AFFIRM PAYMENT",substring=true).performClick()
  compose.onNodeWithContentDescription("Save financing payment").performScrollTo().performClick()
  compose.runOnIdle{
   assertEquals(tx.id,saved!!.tx);assertFalse(saved!!.historical)
   val linked=state.copy(financing=listOf(plan.copy(payments=listOf(saved!!)))).validate()
   assertEquals(state.monthRoom(today.toString().take(7),"CAD",today),linked.monthRoom(today.toString().take(7),"CAD",today));assertEquals(1,linked.transactions.size)
  }
 }
 @Test fun customPaidAmountPreviewsFinalAndSavesWithoutExpense(){
  val plan=BFinance(id="custom",name="Synthetic financing",purchase=40000,total=40000,monthly=10000,months=4,firstDue=today.toString())
  val state=original.copy(financing=listOf(plan)).validate();var saved:BFinance?=null
  show{CustomPaidForm(state,plan,0){saved=state.setCustomFinancePaid(plan,0,it)}}
  field("Actual paid amount (CAD)","150")
  compose.onNodeWithText("Final payment: CAD 100.00 → CAD 50.00").assertExists()
  capture("finance-custom-paid-preview.png")
  compose.onNodeWithContentDescription("Confirm custom payment").performScrollTo().performClick()
  compose.runOnIdle{assertEquals(listOf(15000L,10000L,10000L,5000L),saved!!.schedule().map{it.amount});assertTrue(saved!!.payments.single().historical)}
 }
 private fun capture(name:String){compose.runOnIdle{
  val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
 }}
}
