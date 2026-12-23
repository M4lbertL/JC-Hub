package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.*
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class FinanceSchedulesTest {
 private val today=LocalDate.of(2026,12,12)
 private val bank=BAccount(id="cash",name="Chequing",opening=100000,openingDate="2026-01-01")
 private val plan=BFinance(id="p",name="Ongoing Affirm",purchase=10000,total=9500,monthly=2000,months=5,firstDue="2026-11-20",account=bank.id,cycle="weekly")
 private fun state(p:BFinance=plan)=BState(accounts=listOf(bank),financing=listOf(p)).validate()
 @Test fun weeklyBiweeklyAndFourWeeklyUseDayIntervalsAcrossYearBoundaries(){
  val p=plan.copy(firstDue="2026-12-25",total=10000)
  for((cycle,days) in listOf("weekly" to 7L,"biweekly" to 14L,"fourweekly" to 28L)){
   val ds=p.copy(cycle=cycle).schedule()
   assertEquals(5,ds.size)
   ds.forEachIndexed{i,d->assertEquals(LocalDate.of(2026,12,25).plusDays(days*i).toString(),d.date)}
   assertEquals(10000L,ds.sumOf{it.amount})
  }
 }
 @Test fun calendarCyclesRetainMonthEndAndLeapDayAnchors(){
  val p=plan.copy(firstDue="2028-01-31",total=10000)
  assertEquals(listOf("2028-01-31","2028-02-29","2028-03-31"),p.copy(cycle="monthly").schedule().take(3).map{it.date})
  assertEquals(listOf("2028-01-31","2028-04-30","2028-07-31"),p.copy(cycle="quarterly").schedule().take(3).map{it.date})
  assertEquals("2029-01-31",p.copy(cycle="semiannual").schedule()[2].date)
  assertEquals("2032-02-29",p.copy(firstDue="2028-02-29",cycle="annual").schedule()[4].date)
 }
 @Test fun agreementTotalMakesSmallerFinalInstallmentRegardlessOfFrequency(){
  financeCycles.forEach{cycle->val p=plan.copy(cycle=cycle);assertEquals(1500L,p.schedule().last().amount);assertEquals(9500L,p.schedule().sumOf{it.amount});state(p)}
  assertThrows(IllegalArgumentException::class.java){state(plan.copy(cycle="unknown"))}
  assertEquals(3000L,state(plan.copy(total=11000)).financing.single().schedule().last().amount)
 }
 @Test fun markingPriorInstallmentsIsIdempotentUndoableAndLeavesBankCashAndSpendingAlone(){
  val original=state();val marked=original.markFinanceInstallmentPaid(plan.id,0,true,today).markFinanceInstallmentPaid(plan.id,1,true,today)
  val p=marked.financing.single()
  assertEquals(4000L,marked.financePaid(p));assertEquals(5500L,marked.financeSummary(marked.financing,"CAD","2026-12").remaining)
  assertEquals(2,p.payments.size);assertTrue(p.payments.all{it.historical&&it.tx.isBlank()&&it.account.isBlank()})
  assertEquals(marked,marked.markFinanceInstallmentPaid(plan.id,0,true,today))
  assertEquals(original.transactions,marked.transactions);assertEquals(original.balance(bank),marked.balance(bank))
  assertEquals(100000L,marked.monthRoom("2026-12","CAD",today).cash);assertEquals(0L,marked.monthRoom("2026-12","CAD",today).spending)
  assertEquals(0L,marked.cashFlow(LocalDate.of(2026,1,1),LocalDate.of(2026,12,31),"CAD").expenses)
  val undone=marked.markFinanceInstallmentPaid(plan.id,0,false,today)
  assertEquals(2000L,undone.financePaid(undone.financing.single()));assertEquals(100000L,undone.balance(bank))
 }
 @Test fun checkboxOnlyFillsRemainingAndUndoPreservesManualAndMatchedPaymentHistory(){
  val manual=BFinancePayment(id="manual",installment=0,date="2026-11-20",amount=500,account=bank.id)
  val s=state(plan.copy(payments=listOf(manual)))
  val marked=s.markFinanceInstallmentPaid(plan.id,0,true,today)
  assertEquals(1500L,marked.financing.single().payments.single{it.historical}.amount)
  assertEquals(500L,marked.monthRoom("2026-11","CAD",today).spending)
  assertEquals(s,marked.markFinanceInstallmentPaid(plan.id,0,false,today))
  val tx=BTx(id="bank-expense",account=bank.id,date="2026-11-20",description="AFFIRM",amount=2000)
  val matched=state(plan.copy(payments=listOf(manual.copy(amount=2000,tx=tx.id)))).copy(transactions=listOf(tx)).validate()
  assertEquals(matched,matched.markFinanceInstallmentPaid(plan.id,0,true,today))
  assertEquals(matched,matched.markFinanceInstallmentPaid(plan.id,0,false,today))
 }
 @Test fun futureInstallmentAcknowledgmentUsesTodayAndCanBeRelinkedToImportedExpenseWithoutDoubleCount(){
  val base=state(plan.copy(firstDue="2026-12-19"));val marked=base.markFinanceInstallmentPaid(plan.id,0,true,today)
  val p=marked.financing.single();val pay=p.payments.single()
  assertEquals(today.toString(),pay.date);assertEquals(0L,marked.financeOutstanding(p,p.schedule().first(),today.toString()))
  val expense=BTx(id="expense",account=bank.id,date=today.toString(),description="Affirm payment",amount=2000)
  val imported=marked.copy(transactions=listOf(expense)).validate()
  assertEquals(98000L,imported.monthRoom("2026-12","CAD",today).cash);assertEquals(2000L,imported.monthRoom("2026-12","CAD",today).spending)
  val relinked=imported.copy(financing=listOf(p.copy(payments=listOf(pay.copy(tx=expense.id,account=bank.id,historical=false))))).validate()
  assertEquals(imported.monthRoom("2026-12","CAD",today),relinked.monthRoom("2026-12","CAD",today))
  assertThrows(IllegalArgumentException::class.java){imported.copy(financing=listOf(p.copy(payments=listOf(pay.copy(tx=expense.id))))).validate()}
 }
 @Test fun legacyJsonDefaultsToMonthlyAndExistingTrackerPaymentsRetainTheirBehavior(){
  val old=state(plan.copy(cycle="monthly",payments=listOf(BFinancePayment(installment=0,date="2026-11-20",amount=2000,account=bank.id))))
  val json=JSONObject(BudgetJson.encode(old));val p=json.getJSONArray("financing").getJSONObject(0);p.remove("cycle");p.getJSONArray("payments").getJSONObject(0).remove("historical")
  val restored=BudgetJson.decode(json.toString());assertEquals(old,restored)
  assertEquals(2000L,restored.monthRoom("2026-11","CAD",today).spending)
 }
 @Test fun newFrequencyAndPriorPaymentsRoundTripThroughJsonAndEncryptedSelectiveBackups(){
  val s=state().markFinanceInstallmentPaid(plan.id,0,true,today)
  assertEquals(s,BudgetJson.decode(BudgetJson.encode(s)))
  val encrypted=BudgetBackup.encrypt(BudgetJson.encode(s),"test-password".toCharArray())
  val decrypted=BudgetJson.decode(BudgetBackup.decrypt(encrypted,"test-password".toCharArray()))
  assertEquals(s,decrypted)
  assertEquals(s,BudgetBackup.restore(s.copy(financing=emptyList()),decrypted,BackupSelection(),false))
 }
}
