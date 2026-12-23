package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import java.time.*

class PaymentOutlookTest {
 private val today=LocalDate.of(2026,12,13)
 private val bank=BAccount(id="cash",name="Cash",opening=100000,openingDate="2026-01-01")
 private val usd=bank.copy(id="usd",currency="USD")
 private val provider=BFinanceAccount(id="affirm",provider="Affirm")
 private fun plan(id:String,date:LocalDate,amount:Long=10000)=BFinance(id=id,name=id,purchase=amount,total=amount,monthly=amount,months=1,firstDue=date.toString(),financeAccount=provider.id)
 private fun tx(id:String,amount:Long,date:LocalDate=today,kind:String="expense",status:String="posted",source:String="Manual",category:String="Food",account:String=bank.id)=BTx(id=id,account=account,date=date.toString(),description=id,amount=amount,kind=kind,status=status,source=source,category=category)
 @Test fun weeksAreMondayThroughSundayAndNextWeekStartsMonday(){
  assertEquals(PaymentWindow(LocalDate.of(2026,12,7),today),paymentWindow("week",today))
  assertEquals(PaymentWindow(today.plusDays(1),today.plusDays(7)),paymentWindow("nextweek",today))
  assertEquals(PaymentWindow(today.plusDays(1),today.plusDays(7)),paymentWindow("week",today.plusDays(1)))
 }
 @Test fun nextMonthCrossesYearAndLeapFebruaryIsComplete(){
  assertEquals(PaymentWindow(LocalDate.of(2027,1,1),LocalDate.of(2027,1,31)),paymentWindow("nextmonth",today))
  assertEquals(PaymentWindow(LocalDate.of(2028,2,1),LocalDate.of(2028,2,29)),paymentWindow("nextmonth",LocalDate.of(2028,1,31)))
 }
 @Test fun rollingRangesIncludeExactlySevenThirtyOrNinetyDatesAndCustomValidates(){
  for((period,days) in listOf("next7" to 6L,"next30" to 29L,"next90" to 89L))assertEquals(PaymentWindow(today,today.plusDays(days)),paymentWindow(period,today))
  assertEquals(PaymentWindow(today,today),paymentWindow("custom",today,today.toString(),today.toString()))
  assertThrows(IllegalArgumentException::class.java){paymentWindow("custom",today,"invalid",today.toString())}
  assertThrows(IllegalArgumentException::class.java){paymentWindow("custom",today,today.toString(),today.minusDays(1).toString())}
  assertThrows(IllegalArgumentException::class.java){paymentWindow("custom",today,today.toString(),today.plusDays(367).toString())}
 }
 @Test fun financingFiltersDateProviderCurrencyAndPartialPaidStatus(){
  val paid=BFinancePayment(id="pay",installment=0,date=today.toString(),amount=2500,historical=true)
  val p=plan("partial",today).copy(payments=listOf(paid));val q=plan("paid",today).copy(payments=listOf(paid.copy(id="paid-full",amount=10000)))
  val unassigned=plan("legacy",today).copy(financeAccount="")
  val s=BState(accounts=listOf(bank,usd),financeAccounts=listOf(provider),financing=listOf(p,q,unassigned,plan("future",today.plusDays(1)),plan("usd",today).copy(currency="USD"))).validate()
  val window=paymentWindow("today",today)
  val all=s.financePayments(window,"CAD",provider.id,today=today)
  assertEquals(2,all.size);assertEquals(7500L,all.first{it.plan==p.id}.remaining);assertEquals("Part-paid",all.first{it.plan==p.id}.status)
  assertEquals(listOf("paid"),s.financePayments(window,"CAD",provider.id,"Paid",today).map{it.plan})
  assertEquals(listOf("partial"),s.financePayments(window,"CAD",provider.id,"Unpaid",today).map{it.plan})
  assertEquals(listOf("legacy"),s.financePayments(window,"CAD","unassigned",today=today).map{it.plan})
  assertEquals(1,s.financePayments(window,"USD",today=today).size)
 }
 @Test fun overdueWindowIncludesOnlyPastDatesWhileStatusRemovesPaid(){
  val p=plan("old",today.minusYears(5));val paid=plan("paid",today.minusDays(1)).copy(payments=listOf(BFinancePayment(installment=0,date=today.minusDays(1).toString(),amount=10000,historical=true)))
  val s=BState(financeAccounts=listOf(provider),financing=listOf(p,paid,plan("today",today))).validate()
  val rows=s.financePayments(paymentWindow("overdue",today),"CAD",status="Unpaid",today=today)
  assertEquals(listOf("old"),rows.map{it.plan});assertTrue(rows.single().overdue)
 }
 @Test fun manualScreenshotCsvAndRefundsCountOnceWhilePendingFutureTransfersAndPaymentsStaySeparate(){
  val rows=listOf(tx("food",2000),tx("shop",3000,source="Screenshot",category="Shopping"),tx("csv",4000,source="CSV"),tx("refund",500,kind="refund"),tx("pending",700,status="pending"),tx("future",800,date=today.plusDays(1)),tx("future-pending",900,date=today.plusDays(1),status="pending"),tx("transfer",1000,kind="transfer").copy(direction="out"),tx("repayment",1100,kind="payment",account="credit"),tx("income",20000,kind="income"),tx("usd",9999,account=usd.id))
  val s=BState(accounts=listOf(bank,usd,bank.copy(id="credit",type="credit")),transactions=rows).validate()
  val o=s.expenseOutlook(paymentWindow("month",today),"CAD",today)
  assertEquals(8500L,o.recordedExpenses);assertEquals(20000L,o.recordedIncome);assertEquals(1600L,o.pendingAmount);assertEquals(800L,o.futureAmount);assertEquals(2400L,o.upcomingTransactions)
  assertEquals(4,o.recorded.size);assertEquals(8500L,o.categories.sumOf{it.amount});assertEquals(5500L,o.categories.single{it.category=="Food"}.amount)
  assertEquals(rows,s.transactions)
 }
 @Test fun nextWeekAndNextMonthExcludeRecordedPurchasesOutsideTheirDateRanges(){
  val next=paymentWindow("nextweek",today)
  val s=BState(accounts=listOf(bank),transactions=listOf(tx("now",100),tx("next",200,date=next.from),tx("jan",300,date=LocalDate.of(2027,1,1))))
  val w=s.expenseOutlook(next,"CAD",today);assertEquals(0L,w.recordedExpenses);assertEquals(200L,w.futureAmount)
  val m=s.expenseOutlook(paymentWindow("nextmonth",today),"CAD",today);assertEquals(0L,m.recordedExpenses);assertEquals(300L,m.futureAmount)
 }
 @Test fun splitCategoriesAndRefundAllocationsMatchNetPostedExpenses(){
  val s=BState(accounts=listOf(bank),transactions=listOf(tx("split",10000).copy(splits=mapOf("Food" to 7000,"Shopping" to 3000)),tx("return",1000,kind="refund").copy(splits=mapOf("Food" to 1000))))
  val o=s.expenseOutlook(paymentWindow("today",today),"CAD",today)
  assertEquals(9000L,o.recordedExpenses);assertEquals(6000L,o.categories.single{it.category=="Food"}.amount);assertEquals(3000L,o.categories.single{it.category=="Shopping"}.amount)
 }
 @Test fun subscriptionRegularAndAnnualFeesAreScheduledWithoutTreatingPastForecastsAsUnpaid(){
  val s=BState(subscriptions=listOf(BSubscription(id="gym",name="Gym",amount=2000,nextDate="2026-12-01",annualFee=6000,annualDate="2026-12-20"),BSubscription(name="Paused",amount=9999,nextDate=today.toString(),status="paused"),BSubscription(name="Trial",amount=0,nextDate=today.plusDays(1).toString(),trialEnd=today.toString())))
  val o=s.expenseOutlook(paymentWindow("month",today),"CAD",today)
  assertEquals(8000L,o.subscriptionScheduled);assertEquals(6000L,o.subscriptionUpcoming);assertEquals(0L,o.recordedExpenses)
 }
 @Test fun linkedLoanExpenseReducesFinancingDueWithoutBeingAddedAgainToRecordedSpending(){
  val t=tx("bank-payment",4000);val p=plan("loan",today).copy(payments=listOf(BFinancePayment(installment=0,date=today.toString(),amount=4000,tx=t.id,account=bank.id)))
  val s=BState(accounts=listOf(bank),financeAccounts=listOf(provider),financing=listOf(p),transactions=listOf(t)).validate()
  val o=s.expenseOutlook(paymentWindow("today",today),"CAD",today)
  assertEquals(4000L,o.recordedExpenses);assertEquals(6000L,o.financingRemaining);assertEquals(10000L,o.financingScheduled);assertEquals(10000L,o.scheduledTotal);assertEquals(1,s.transactions.size)
 }
 @Test fun historyOnlyAcknowledgmentChangesDueButNeverPostedExpenseOrCategories(){
  val s=BState(financeAccounts=listOf(provider),financing=listOf(plan("loan",today))).markFinanceInstallmentPaid("loan",0,true,today)
  val o=s.expenseOutlook(paymentWindow("today",today),"CAD",today)
  assertEquals(0L,o.recordedExpenses);assertEquals(0L,o.financingRemaining);assertTrue(o.categories.isEmpty());assertTrue(s.transactions.isEmpty())
 }
}
