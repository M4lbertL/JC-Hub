package com.jc.hub.data

import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ManagersTest{
 private val cash=BAccount(id="cash",bank="TD",name="Chequing",opening=1000000,openingDate="2026-01-01")
 private val provider=BFinanceAccount(id="affirm",provider="Affirm",name="Personal")
 private val expense=BTx(id="expense",account=cash.id,description="Affirm payment",date="2026-12-10",amount=10000)
 private val samsung=BFinance(id="samsung",name="Samsung",purchase=100000,total=100000,monthly=10000,months=10,firstDue="2026-12-01",account=cash.id,payments=listOf(BFinancePayment(id="paid",installment=0,date="2026-12-10",amount=10000,tx=expense.id,account=cash.id)),financeAccount=provider.id)
 private val laptop=BFinance(id="laptop",name="Laptop",purchase=20000,total=20000,monthly=5000,months=4,firstDue="2026-12-10",financeAccount=provider.id)
 private fun state()=BState(accounts=listOf(cash),transactions=listOf(expense),financeAccounts=listOf(provider),financing=listOf(samsung,laptop)).validate()
 @Test fun multiplePlansShareProviderButRemainSeparateFromBankFunding(){
  val s=state();val summary=s.financeSummary(s.financing,"CAD","2026-12")
  assertEquals(2,summary.count);assertEquals(110000L,summary.remaining);assertEquals(10000L,summary.paid);assertEquals(5000L,summary.dueThisMonth);assertEquals("2026-12-10",summary.nextDate)
  val before=s.copy(financeAccounts=emptyList(),financing=s.financing.map{it.copy(financeAccount="")}).validate()
  assertEquals(before.monthRoom("2026-12","CAD",LocalDate.parse("2026-12-12")),s.monthRoom("2026-12","CAD",LocalDate.parse("2026-12-12")))
  assertEquals(before.balance(cash),s.balance(cash));assertEquals(before.transactions,s.transactions)
 }
 @Test fun deletingPopulatedProviderIsBlockedAndMovingPlansPreservesHistory(){
  val s=state()
  assertThrows(IllegalArgumentException::class.java){s.deleteFinanceAccount(provider.id)}
  val moved=s.copy(financing=s.financing.map{it.copy(financeAccount="")}).deleteFinanceAccount(provider.id)
  assertTrue(moved.financeAccounts.isEmpty());assertEquals(s.financing.map{it.payments},moved.financing.map{it.payments});assertEquals(s.transactions,moved.transactions)
  assertThrows(IllegalArgumentException::class.java){s.saveFinanceAccount(provider.copy(id="duplicate",provider="AFFIRM",name="PERSONAL"))}
 }
 @Test fun oldJsonLoadsWithoutNewGroupsAndKeepsExistingPlans(){
  val s=state().copy(financeAccounts=emptyList(),financing=listOf(samsung.copy(financeAccount="")))
  val json=JSONObject(BudgetJson.encode(s));json.remove("financeAccounts");json.remove("subscriptions");json.getJSONArray("financing").getJSONObject(0).remove("financeAccount")
  assertEquals(s,BudgetJson.decode(json.toString()))
 }
 @Test fun encryptedBackupAndSelectiveRestoreKeepProviderLinksAndSubscriptions(){
  val sub=BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate="2026-12-01",annualFee=6000,annualDate="2027-01-15",account=cash.id)
  val s=state().copy(subscriptions=listOf(sub)).validate()
  val restored=BudgetJson.decode(BudgetBackup.decrypt(BudgetBackup.encrypt(BudgetJson.encode(s),"test-password".toCharArray()),"test-password".toCharArray()))
  assertEquals(s,restored)
  val empty=BState(accounts=listOf(cash))
  val withGroups=BudgetBackup.restore(empty,s,BackupSelection(accounts=false,transactions=false),false)
  assertEquals(s.financeAccounts,withGroups.financeAccounts);assertEquals(s.subscriptions,withGroups.subscriptions)
  val without=BudgetBackup.restore(empty,s,BackupSelection(financing=false,subscriptions=false),false)
  assertTrue(without.financing.isEmpty());assertTrue(without.financeAccounts.isEmpty());assertTrue(without.subscriptions.isEmpty())
 }
 @Test fun membershipHasMonthlyChargeAndOneSeparateAnnualCharge(){
  val sub=BSubscription(name="Fit4Less",amount=2000,nextDate="2026-01-31",annualFee=6000,annualDate="2026-02-15")
  val charges=sub.chargesBetween(LocalDate.parse("2026-02-01"),LocalDate.parse("2026-02-28"))
  assertEquals(listOf("annual","regular"),charges.map{it.component})
  assertEquals(listOf("2026-02-15","2026-02-28"),charges.map{it.date})
  assertEquals(8000L,charges.sumOf{it.amount});assertEquals(30000L,sub.annualEstimate());assertEquals(2500L,sub.monthlyEstimate())
  val s=BState(accounts=listOf(cash)).saveSubscription(sub)
  assertTrue(s.transactions.isEmpty());assertEquals(1000000L,s.balance(cash));assertEquals(0L,s.spending("2026-02","CAD"))
 }
 @Test fun leapDayAnnualFeeAndMonthEndBillingDoNotDrift(){
  val annual=BSubscription(name="Annual",amount=0,nextDate="2024-01-01",annualFee=1000,annualDate="2024-02-29")
  assertEquals("2025-02-28",annual.nextCharges(LocalDate.parse("2025-01-01")).single().date)
  assertEquals("2028-02-29",annual.nextCharges(LocalDate.parse("2028-01-01")).single().date)
  val monthly=BSubscription(name="Monthly",amount=2000,nextDate="2026-01-31")
  assertEquals("2026-03-31",monthly.nextCharges(LocalDate.parse("2026-03-01")).single().date)
 }
 @Test fun pausedCancelledAndAdditionalBillingFrequenciesAreHandled(){
  val sub=BSubscription(name="Plan",amount=1000,nextDate="2026-01-01",annualFee=1200,annualDate="2026-01-15")
  for(status in listOf("paused","cancelled"))assertTrue(sub.copy(status=status).nextCharges(LocalDate.parse("2026-01-01")).isEmpty())
  assertEquals(53200L,sub.copy(cycle="weekly").annualEstimate())
  assertEquals(27200L,sub.copy(cycle="biweekly").annualEstimate())
  assertEquals(5200L,sub.copy(cycle="quarterly").annualEstimate())
  assertEquals(2200L,sub.copy(cycle="annual").annualEstimate())
  assertThrows(IllegalArgumentException::class.java){BState().saveSubscription(sub.copy(amount=0,annualFee=0))}
 }
 @Test fun dailyWeeklyMonthlyCashFlowUsesPostedEntriesOnlyAndExcludesTransfers(){
  val today=LocalDate.parse("2026-12-13")
  val usd=cash.copy(id="usd",currency="USD")
  val rows=listOf(
   BTx(id="income",account=cash.id,description="Salary",amount=10000,kind="income",date=today.toString()),
   BTx(id="interest",account=cash.id,description="Interest",amount=100,kind="interest",date=today.toString()),
   BTx(id="expense-today",account=cash.id,description="Shop",amount=2000,date=today.toString()),
   BTx(id="refund",account=cash.id,description="Refund",amount=500,kind="refund",date=today.toString()),
   BTx(id="week",account=cash.id,description="Earlier week",amount=400,date="2026-12-08"),
   BTx(id="month",account=cash.id,description="Earlier month",amount=1000,date="2026-12-02"),
   BTx(id="transfer",account=cash.id,description="Transfer",amount=999,kind="transfer",direction="in",date=today.toString()),
   BTx(id="pending",account=cash.id,description="Pending",amount=666,status="pending",date=today.toString()),
   BTx(id="foreign",account=usd.id,description="USD",amount=777,date=today.toString()),
   BTx(id="future",account=cash.id,description="Future",amount=9000,date="2026-12-14"))
  val s=BState(accounts=listOf(cash,usd),transactions=rows).validate()
  assertEquals(CashFlowTotals(10100,1500),s.cashFlow(today,today,"CAD"))
  val week=cashFlowDates("week","2026-12",today)
  assertEquals(LocalDate.parse("2026-12-07"),week.first);assertEquals(today,week.second)
  assertEquals(CashFlowTotals(10100,1900),s.cashFlow(week.first,week.second,"CAD"))
  val month=cashFlowDates("month","2026-12",today)
  assertEquals(CashFlowTotals(10100,2900),s.cashFlow(month.first,month.second,"CAD"))
  val future=cashFlowDates("month","2027-01",today)
  assertEquals(CashFlowTotals(0,0),s.cashFlow(future.first,future.second,"CAD"))
 }
 @Test fun deletingFundingAccountUnassignsSchedulesWithoutDeletingProviderOrSubscription(){
  BudgetStore(RuntimeEnvironment.getApplication()).use{store->
   store.change{state().copy(transactions=emptyList(),financing=listOf(laptop.copy(account=cash.id)),subscriptions=listOf(BSubscription(name="Gym",amount=2000,nextDate="2026-12-01",account=cash.id)))}
   val s=store.deleteAccount(cash.id)
   assertTrue(s.accounts.isEmpty());assertEquals(provider,s.financeAccounts.single());assertTrue(s.financing.single().account.isBlank());assertTrue(s.subscriptions.single().account.isBlank())
  }
 }
}
