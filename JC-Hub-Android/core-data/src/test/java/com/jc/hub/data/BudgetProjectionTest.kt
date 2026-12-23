package com.jc.hub.data

import java.time.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetProjectionTest {
 private val today=LocalDate.of(2026,12,14)
 private val bank=BAccount(id="cash",name="Cash",opening=100000,openingDate="2026-01-01")
 private val usd=bank.copy(id="usd",currency="USD")
 private val month=PaymentWindow(LocalDate.of(2027,1,1),LocalDate.of(2027,1,31))
 private val current=paymentWindow("month",today)
 private fun tx(id:String,amount:Long,date:String=today.toString(),kind:String="expense",status:String="posted")=BTx(id=id,account=bank.id,description=id,amount=amount,date=date,kind=kind,status=status)
 private fun loan(first:String=today.toString(),payments:List<BFinancePayment> = emptyList())=BFinance(id="loan",name="Phone",purchase=10000,total=10000,monthly=10000,months=1,firstDue=first,payments=payments)
 private fun state(rows:List<BTx> = emptyList(),plans:List<BFinance> = emptyList(),subs:List<BSubscription> = emptyList(),income:List<BMonthPlan> = emptyList())=BState(accounts=listOf(bank,usd),transactions=rows,financing=plans,subscriptions=subs,monthPlans=income).validate()
 private fun music(date:String=today.toString())=BSubscription(id="music",name="Music service",amount=10000,nextDate=date,account=bank.id)
 @Test fun futureJanuaryHasLoanSubscriptionsAnnualFeePurchasesAndExpectedIncome(){
  val p=loan("2027-01-10").copy(purchase=5500,total=5500,monthly=3000,months=2,cycle="weekly",finalDue="2027-01-17",exactTerm=true)
  val sub=music("2027-01-20").copy(amount=1000,annualFee=6000,annualDate="2027-01-20")
  val s=state(listOf(tx("purchase",1250,"2027-01-05"),tx("salary",50000,"2027-01-03","income")),listOf(p),listOf(sub),listOf(BMonthPlan("2027-01","CAD",60000)))
  val r=s.projectedCashFlow(month,"CAD",today)
  assertEquals(CashFlowTotals(0,0),r.actual);assertEquals(5500L,r.financing);assertEquals(7000L,r.subscriptions);assertEquals(10000L,r.undatedIncome)
  assertEquals(CashFlowTotals(60000,13750),r.projected);assertEquals(4,r.events.size);assertEquals(2500L,r.events.single{it.id=="finance:loan:1"}.amount)
 }
 @Test fun actualCountsManualScreenshotCsvAndRefundButNotPendingOrFuture(){
  val s=state(listOf(tx("manual",2000),tx("screenshot",3000).copy(source="Screenshot"),tx("csv",4000).copy(source="CSV"),tx("refund",500,kind="refund"),tx("pending",600,status="pending"),tx("future",700,"2026-12-20"),tx("income",20000,kind="income")))
  val r=s.projectedCashFlow(current,"CAD",today)
  assertEquals(CashFlowTotals(20000,8500),r.actual);assertEquals(CashFlowTotals(20000,9800),r.projected);assertEquals(1300L,r.plannedExpenses)
 }
 @Test fun linkedPostedExpenseAndLoanRemainderAreCountedOnce(){
  val t=tx("bank loan payment",4000);val pay=BFinancePayment(installment=0,date=today.toString(),amount=4000,tx=t.id,account=bank.id)
  val r=state(listOf(t),listOf(loan(payments=listOf(pay)))).projectedCashFlow(current,"CAD",today)
  assertEquals(4000L,r.actual.expenses);assertEquals(6000L,r.financing);assertEquals(10000L,r.projected.expenses)
 }
 @Test fun linkedFuturePendingExpenseReplacesSamePartOfScheduleWithoutMarkingPaid(){
  val t=tx("planned loan payment",2000,"2026-12-20",status="pending");val p=loan().copy(payments=listOf(BFinancePayment(installment=0,date=t.date,amount=t.amount,tx=t.id,account=t.account)))
  val s=state(listOf(t),listOf(p));val r=s.projectedCashFlow(current,"CAD",today)
  assertEquals(2000L,r.plannedExpenses);assertEquals(8000L,r.financing);assertEquals(10000L,r.projected.expenses);assertEquals(0L,s.financePaid(p,today.toString()));assertEquals("pending",s.transactions.single().status)
 }
 @Test fun futureLinkedPaymentMovesItsPortionToKnownTransactionDateAcrossMonths(){
  val t=tx("planned",2000,"2027-01-05");val p=loan(payments=listOf(BFinancePayment(installment=0,date=t.date,amount=2000,tx=t.id,account=t.account)))
  val s=state(listOf(t),listOf(p));assertEquals(8000L,s.projectedCashFlow(current,"CAD",today).projected.expenses);assertEquals(2000L,s.projectedCashFlow(month,"CAD",today).projected.expenses)
 }
 @Test fun historicalPaidFlagsReduceForecastWithoutInventingExpense(){
  val s=state(plans=listOf(loan())).markFinanceInstallmentPaid("loan",0,true,today)
  val r=s.projectedCashFlow(current,"CAD",today);assertEquals(0L,r.projected.expenses);assertEquals(0L,r.actual.expenses);assertTrue(s.transactions.isEmpty())
 }
 @Test fun trackerOnlyActualPaymentAndRemainingDebtAreNotLostOrDoubleCounted(){
  val p=loan(payments=listOf(BFinancePayment(installment=0,date=today.toString(),amount=2500,account=bank.id)))
  val r=state(plans=listOf(p)).projectedCashFlow(current,"CAD",today);assertEquals(2500L,r.actual.expenses);assertEquals(2500L,r.trackerPaid);assertEquals(7500L,r.financing);assertEquals(10000L,r.projected.expenses)
 }
 @Test fun futureTrackerPaymentIsForecastOnItsDateAndReplacesSchedulePortion(){
  val p=loan(payments=listOf(BFinancePayment(installment=0,date="2026-12-20",amount=2500,account=bank.id)))
  val r=state(plans=listOf(p)).projectedCashFlow(current,"CAD",today);assertEquals(0L,r.actual.expenses);assertEquals(2500L,r.plannedExpenses);assertEquals(7500L,r.financing);assertEquals(10000L,r.projected.expenses)
 }
 @Test fun incomeTargetsAreTotalNotAdditionalSalaryAndOnlyUsedForWholeMonths(){
  val s=state(listOf(tx("salary paid",20000,kind="income"),tx("salary planned",10000,"2026-12-28","income","pending")),income=listOf(BMonthPlan("2026-12","CAD",50000)))
  val r=s.projectedCashFlow(current,"CAD",today);assertEquals(20000L,r.undatedIncome);assertEquals(50000L,r.projected.income)
  assertEquals(0L,s.projectedCashFlow(paymentWindow("week",today),"CAD",today).undatedIncome)
  val low=s.copy(monthPlans=listOf(BMonthPlan("2026-12","CAD",10000))).projectedCashFlow(current,"CAD",today);assertEquals(30000L,low.projected.income)
 }
 @Test fun weeklyAndDailyUseDatedIncomeOnlyAndDoNotGuessMonthlyPayday(){
  val s=state(listOf(tx("dated",10000,"2026-12-15","income","pending")),income=listOf(BMonthPlan("2026-12","CAD",60000)))
  assertEquals(10000L,s.projectedCashFlow(paymentWindow("week",today),"CAD",today).projected.income)
  assertEquals(0L,s.projectedCashFlow(paymentWindow("today",today),"CAD",today).projected.income)
 }
 @Test fun plannedRefundReducesExpensesInterestIsIncomeAndTransfersAreExcluded(){
  val s=state(listOf(tx("expense",1000,"2026-12-20"),tx("refund",200,"2026-12-21","refund","pending"),tx("interest",50,"2026-12-22","interest"),tx("transfer",20000,"2026-12-20","transfer").copy(direction="out")))
  assertEquals(CashFlowTotals(50,800),s.projectedCashFlow(current,"CAD",today).projected)
 }
 @Test fun currencyFiltersDoNotMixAccountsOrConvertMoney(){
  val s=state(listOf(tx("CAD",1000),tx("USD",9999).copy(account=usd.id)),plans=listOf(loan().copy(id="usd loan",currency="USD")))
  assertEquals(1000L,s.projectedCashFlow(current,"CAD",today).projected.expenses);assertEquals(19999L,s.projectedCashFlow(current,"USD",today).projected.expenses)
 }
 @Test fun annualAndRegularChargesAreSeparateAndInactiveAndTrialRemindersAreNotExpenses(){
  val sub=music().copy(amount=1000,annualFee=6000,annualDate=today.toString())
  val s=state(subs=listOf(sub,sub.copy(id="paused",status="paused"),sub.copy(id="cancelled",status="cancelled"),sub.copy(id="trial",amount=0,annualFee=0,annualDate="",trialEnd=today.toString())))
  assertEquals(7000L,s.projectedCashFlow(current,"CAD",today).subscriptions)
 }
 @Test fun explicitPartialSubscriptionMatchReplacesForecastWithRecordedExpense(){
  val sub=music();val key=subscriptionForecastKey(sub.nextCharges(today).single());val t=tx("Music service",4000).copy(forecast=key)
  val r=state(listOf(t),subs=listOf(sub)).projectedCashFlow(current,"CAD",today)
  assertEquals(4000L,r.actual.expenses);assertEquals(6000L,r.subscriptions);assertEquals(10000L,r.projected.expenses)
 }
 @Test fun matchingPendingSubscriptionAvoidsDoubleForecastAndAnnualFeeIsStillIncluded(){
  val sub=music().copy(annualFee=6000,annualDate=today.toString());val key=subscriptionForecastKey(sub.nextCharges(today).single{it.component=="regular"})
  val t=tx("Music",10000,status="pending").copy(forecast=key)
  val r=state(listOf(t),subs=listOf(sub)).projectedCashFlow(current,"CAD",today);assertEquals(10000L,r.plannedExpenses);assertEquals(6000L,r.subscriptions);assertEquals(16000L,r.projected.expenses)
 }
 @Test fun potentialOverlapIsOnlySuggestedAndExplicitMatchNeverCreatesAnotherLedgerEntry(){
  val s=state(listOf(tx("Music service",10000)),subs=listOf(music()));val before=s.projectedCashFlow(current,"CAD",today)
  assertEquals(1,before.overlaps.size);assertEquals(20000L,before.projected.expenses)
  val next=s.matchSubscriptionForecast(s.transactions.single().id,before.overlaps.single().key)
  assertEquals(10000L,next.projectedCashFlow(current,"CAD",today).projected.expenses);assertEquals(1,next.transactions.size);assertEquals(s.transactions.single().amount,next.transactions.single().amount)
  val undo=next.copy(transactions=next.transactions.map{it.copy(forecast="")}).validate();assertEquals(s,undo)
 }
 @Test fun sameAmountUnrelatedPurchaseDoesNotSilentlyCoverSubscription(){
  val s=state(listOf(tx("Unrelated supermarket",10000)),subs=listOf(music()));val r=s.projectedCashFlow(current,"CAD",today)
  assertTrue(r.overlaps.isEmpty());assertEquals(20000L,r.projected.expenses);assertTrue(s.transactions.single().forecast.isEmpty())
 }
 @Test fun fullJsonAndEncryptedBackupsKeepNewMatchesWhileOldJsonDefaultsBlank(){
  val sub=music();val key=subscriptionForecastKey(sub.nextCharges(today).single());val s=state(listOf(tx("Music",10000).copy(forecast=key)),subs=listOf(sub))
  assertEquals(s,BudgetJson.decode(BudgetJson.encode(s)))
  val encrypted=BudgetBackup.encrypt(BudgetJson.encode(s),"test-password".toCharArray());val decoded=BudgetJson.decode(BudgetBackup.decrypt(encrypted,"test-password".toCharArray()));assertEquals(s,decoded)
  val j=JSONObject(BudgetJson.encode(s));j.getJSONArray("transactions").getJSONObject(0).remove("forecast");assertEquals("",BudgetJson.decode(j.toString()).transactions.single().forecast)
 }
 @Test fun postedScreenshotReplacementAndUndoPreservePendingSubscriptionMatch(){
  val sub=music();val key=subscriptionForecastKey(sub.nextCharges(today).single());val pending=tx("Music",10000,status="pending").copy(forecast=key)
  BudgetStore(RuntimeEnvironment.getApplication()).use{store->
   store.change{state(listOf(pending),subs=listOf(sub))}
   val posted=pending.copy(id="posted",status="posted",forecast="",source="Screenshot")
   val result=store.importTransactions(listOf(posted),mapOf(posted.id to pending.id));assertEquals(key,result.transactions.single().forecast);assertEquals(10000L,result.projectedCashFlow(current,"CAD",today).projected.expenses)
   assertEquals(pending,store.undoImport(result.batches.single().id).transactions.single())
  }
 }
 @Test fun historicalRangeHasNoNewForecastAndMissingIncomeIsNeverInvented(){
  val old=PaymentWindow(LocalDate.of(2026,11,1),LocalDate.of(2026,11,30));val s=state(listOf(tx("Nov purchase",500,"2026-11-10")),listOf(loan("2026-11-20")),listOf(music("2026-11-20")),listOf(BMonthPlan("2026-11","CAD",60000)))
  val r=s.projectedCashFlow(old,"CAD",today);assertEquals(CashFlowTotals(0,500),r.projected);assertEquals(CashFlowTotals(0,0),r.forecast)
 }
 @Test fun deletedOrWrongCurrencyMatchDoesNotHideAnExistingCharge(){
  val sub=music();val key=subscriptionForecastKey(sub.nextCharges(today).single());val s=state(listOf(tx("Wrong currency",10000).copy(account=usd.id,forecast=key)),subs=listOf(sub))
  assertEquals(10000L,s.projectedCashFlow(current,"CAD",today).subscriptions)
  assertThrows(IllegalArgumentException::class.java){state(listOf(tx("Income",1000,kind="income").copy(forecast=key)))}
  assertThrows(IllegalArgumentException::class.java){s.matchSubscriptionForecast(s.transactions.single().id,key)}
 }
 @Test fun combinedRegularAndAnnualBankChargeCanReplaceBothForecastComponents(){
  val sub=music().copy(amount=2500,annualFee=6500,annualDate=today.toString())
  val s=state(listOf(tx("Music service",9000)),subs=listOf(sub));val r=s.projectedCashFlow(current,"CAD",today)
  assertEquals(1,r.overlaps.size);assertEquals(subscriptionCombinedKey(sub.id,today.toString()),r.overlaps.single().key)
  val next=s.matchSubscriptionForecast(s.transactions.single().id,r.overlaps.single().key)
  assertEquals(0L,next.projectedCashFlow(current,"CAD",today).subscriptions);assertEquals(9000L,next.projectedCashFlow(current,"CAD",today).projected.expenses)
 }
 @Test fun partialCombinedChargeAllocatesRegularFirstAndLeavesExactAnnualRemainder(){
  val sub=music().copy(amount=2500,annualFee=6500,annualDate=today.toString());val key=subscriptionCombinedKey(sub.id,today.toString())
  val s=state(listOf(tx("Music service",4000).copy(forecast=key)),subs=listOf(sub));val r=s.projectedCashFlow(current,"CAD",today)
  assertEquals(5000L,r.subscriptions);assertEquals(9000L,r.projected.expenses);assertEquals(5000L,r.events.single().amount);assertTrue(r.events.single().detail.contains("Annual"))
 }

 @Test fun calendarUsesPostedMatchesWithoutCallingPendingPurchasesPaid(){
  val sub=music();val key=subscriptionForecastKey(sub.nextCharges(today).single());val t=tx("Music",10000,status="pending").copy(forecast=key);val s=state(listOf(t),subs=listOf(sub))
  val pending=s.paymentCalendar(today,today,"CAD",today).single();assertEquals("Forecast",pending.status);assertEquals(10000L,pending.amount)
  val paid=s.copy(transactions=listOf(t.copy(status="posted"))).validate().paymentCalendar(today,today,"CAD",today).single();assertEquals("Paid",paid.status);assertEquals(10000L,paid.amount)
 }
 @Test fun calendarAndProjectedTotalAgreeOnPartialMatchedSubscriptionRemainder(){
  val sub=music().copy(amount=2500,annualFee=6500,annualDate=today.toString());val t=tx("Music",4000).copy(forecast=subscriptionCombinedKey(sub.id,today.toString()));val s=state(listOf(t),subs=listOf(sub))
  val cal=s.paymentCalendar(today,today,"CAD",today);assertEquals("Paid",cal.single{it.detail.startsWith("Regular")}.status);assertEquals(5000L,cal.single{it.detail.startsWith("Annual")}.amount);assertEquals(9000L,s.projectedCashFlow(current,"CAD",today).projected.expenses)
 }

}
