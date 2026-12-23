package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class FinancingTest {
 private val a=BAccount(id="cash",name="Chequing",opening=100000,openingDate="2026-01-01")
 private val card=BAccount(id="card",name="Visa",type="credit",opening=10000,openingDate="2026-01-01")
 private val p=BFinance(id="f",name="Affirm — Samsung",purchase=220000,total=276000,monthly=23000,months=12,firstDue="2026-10-31",account="cash")
 private val today=LocalDate.of(2026,10,31)
 private fun s(plan:BFinance=p,tx:List<BTx> = emptyList())=BState(accounts=listOf(a,card),financing=listOf(plan),transactions=tx).validate()
 @Test fun agreementTotalsAndCalendarAnchorsAreExplicit(){
  assertEquals(12,p.schedule().size);assertEquals("2027-09-30",p.schedule().last().date)
  val noInterest=p.copy(total=220000);assertEquals(10,noInterest.schedule().size);assertEquals(13000L,noInterest.schedule().last().amount)
  assertEquals("2027-03-31",p.copy(firstDue="2027-01-31").schedule()[2].date)
  assertEquals(47000L,s(p.copy(total=300000)).financing.single().schedule().last().amount)
 }
 @Test fun matchingAnExpenseRemovesItsForecastWithoutAddingSpending(){
  val tx=BTx(id="expense",account="cash",description="AFFIRM",date="2026-10-31",amount=23000)
  val linked=p.copy(payments=listOf(BFinancePayment(installment=0,date=tx.date,amount=23000,tx=tx.id,account="cash")))
  val state=s(linked,listOf(tx));val r=state.monthRoom("2026-10","CAD",today)
  assertEquals(77000L,r.cash);assertEquals(23000L,r.spending);assertEquals(0L,r.financingDue);assertEquals(77000L,r.leeway)
  assertEquals(1,state.transactions.size);assertEquals(23000L,state.financePaid(linked))
 }
 @Test fun deletingOrUnpostingLinkedExpenseReopensInstallment(){
  val tx=BTx(id="expense",account="cash",description="AFFIRM",date="2026-10-31",amount=23000)
  val linked=p.copy(payments=listOf(BFinancePayment(installment=0,date=tx.date,amount=23000,tx=tx.id,account="cash")))
  val deleted=s(linked);assertEquals(0L,deleted.financePaid(linked));assertEquals(23000L,deleted.monthRoom("2026-10","CAD",today).financingDue)
  assertEquals(0L,s(linked,listOf(tx.copy(status="pending"))).financePaid(linked))
  assertEquals(10000L,s(linked,listOf(tx.copy(amount=10000))).financePaid(linked))
 }
 @Test fun manualPaymentCountsOnceAndRelinkingReplacesIt(){
  val pay=BFinancePayment(id="pay",installment=0,date="2026-10-31",amount=23000,account="cash")
  val manual=p.copy(payments=listOf(pay));val r=s(manual).monthRoom("2026-10","CAD",today)
  assertEquals(23000L,r.spending);assertEquals(77000L,r.cash);assertEquals(0L,r.financingDue)
  val tx=BTx(id="expense",account="cash",description="AFFIRM",date="2026-10-31",amount=23000)
  val relinked=p.copy(payments=listOf(pay.copy(tx="expense")))
  assertEquals(r,s(relinked,listOf(tx)).monthRoom("2026-10","CAD",today))
 }
 @Test fun cashCardAndUnassignedCommitmentsStayDistinct(){
  assertEquals(77000L,s().monthRoom("2026-10","CAD",today).leeway)
  val cardRoom=s(p.copy(account="card")).monthRoom("2026-10","CAD",today)
  assertEquals(100000L,cardRoom.leeway);assertEquals(23000L,cardRoom.cardFinancingDue)
  val unassigned=s(p.copy(account="")).monthRoom("2026-10","CAD",today)
  assertEquals(77000L,unassigned.leeway);assertEquals(23000L,unassigned.unassignedDue)
 }
 @Test fun actualAndExpectedIncomeRemainSeparateAndCurrencyIsolated(){
  val tx=listOf(BTx(account="cash",description="Salary",kind="income",amount=50000,date="2026-10-30"),BTx(account="cash",description="Future pay",kind="income",amount=50000,date="2026-11-15"))
  val state=s(tx=tx).copy(monthPlans=listOf(BMonthPlan("2026-10","CAD",80000)))
  val r=state.monthRoom("2026-10","CAD",today)
  assertEquals(50000L,r.income);assertEquals(30000L,r.expectedRemaining);assertEquals(127000L,r.leeway);assertEquals(157000L,r.projected)
  assertEquals(0L,state.monthRoom("2026-10","USD",today).leeway)
 }
 @Test fun partialPaymentsOverdueAndBillsAreReservedOnce(){
  val pay=BFinancePayment(installment=0,date="2026-10-31",amount=10000,account="cash")
  val state=s(p.copy(payments=listOf(pay))).copy(bills=listOf(BBill(id="bill",name="Internet",account="cash",amount=5000,due="2026-11-05")))
  val r=state.monthRoom("2026-11","CAD",LocalDate.of(2026,11,10))
  assertEquals(36000L,r.financingDue);assertEquals(5000L,r.billsDue);assertEquals(49000L,r.leeway)
  assertThrows(IllegalArgumentException::class.java){s(p.copy(payments=listOf(pay.copy(amount=24000))))}
 }
 @Test fun financingRoundTripsAndSelectiveBackupsPreserveData(){
  val state=s().copy(monthPlans=listOf(BMonthPlan("2026-10","CAD",80000)))
  assertEquals(state,BudgetJson.decode(BudgetJson.encode(state)))
  val legacy=org.json.JSONObject(BudgetJson.encode(state)).apply{remove("financing");remove("monthPlans")}
  assertTrue(BudgetJson.decode(legacy.toString()).financing.isEmpty())
  val empty=state.copy(financing=emptyList(),monthPlans=emptyList())
  assertEquals(state,BudgetBackup.restore(empty,state,BackupSelection(),false))
  assertTrue(BudgetBackup.restore(empty,state,BackupSelection(financing=false),false).financing.isEmpty())
 }
 @Test fun oneBankTransactionCannotPayTwoFinancingInstallments(){
  val pay=BFinancePayment(installment=0,date="2026-10-31",amount=23000,tx="same",account="cash")
  assertThrows(IllegalArgumentException::class.java){s(p.copy(payments=listOf(pay,pay.copy(id=bid(),installment=1))))}
 }
}
