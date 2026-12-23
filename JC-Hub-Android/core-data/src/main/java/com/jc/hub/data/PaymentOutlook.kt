package com.jc.hub.data

import java.time.*
import java.time.temporal.*

data class PaymentWindow(val from:LocalDate,val through:LocalDate)
val paymentPeriods=listOf("today" to "Today","week" to "This week","nextweek" to "Next week","month" to "This month","nextmonth" to "Next month","next7" to "Next 7 days","next30" to "Next 30 days","next90" to "Next 90 days","custom" to "Custom dates")
fun paymentWindow(period:String,today:LocalDate=LocalDate.now(),from:String="",through:String=""):PaymentWindow{
 val monday=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
 val month=YearMonth.from(today)
 return when(period){
  "today"->PaymentWindow(today,today)
  "week"->PaymentWindow(monday,monday.plusDays(6))
  "nextweek"->PaymentWindow(monday.plusWeeks(1),monday.plusDays(13))
  "month"->PaymentWindow(month.atDay(1),month.atEndOfMonth())
  "nextmonth"->month.plusMonths(1).let{PaymentWindow(it.atDay(1),it.atEndOfMonth())}
  "next7"->PaymentWindow(today,today.plusDays(6))
  "next30"->PaymentWindow(today,today.plusDays(29))
  "next90"->PaymentWindow(today,today.plusDays(89))
  "overdue"->PaymentWindow(LocalDate.MIN,today.minusDays(1))
  "custom"->{val a=runCatching{LocalDate.parse(from)}.getOrElse{throw IllegalArgumentException("Choose a valid start date")};val b=runCatching{LocalDate.parse(through)}.getOrElse{throw IllegalArgumentException("Choose a valid end date")};require(a<=b&&ChronoUnit.DAYS.between(a,b)<=366){"Choose a date range of up to one year, with the end after the start"};PaymentWindow(a,b)}
  else->throw IllegalArgumentException("Choose a timeframe")
 }
}
data class FinancePaymentRow(val plan:String,val name:String,val provider:String,val providerName:String,val installment:Int,val date:String,val currency:String,val scheduled:Long,val paid:Long,val remaining:Long,val overdue:Boolean){
 val status get()=if(remaining==0L)"Paid"else if(overdue&&paid>0)"Overdue · part-paid"else if(overdue)"Overdue"else if(paid>0)"Part-paid"else"Upcoming"
}
/** Read-only view: acknowledged history and matched expenses reduce the same installment once. */
fun BState.financePayments(window:PaymentWindow,currency:String,provider:String="",status:String="All",today:LocalDate=LocalDate.now()):List<FinancePaymentRow>{
 require(window.from<=window.through);require(currency in budgetCurrencies);require(status in listOf("All","Unpaid","Paid"))
 return financing.filter{it.currency==currency&&(provider.isBlank()||if(provider=="unassigned")it.financeAccount.isBlank()else it.financeAccount==provider)}.flatMap{p->
  val label=financeAccounts.firstOrNull{it.id==p.financeAccount}?.let(::financeAccountLabel)?:"Unassigned"
  p.schedule().filter{LocalDate.parse(it.date) in window.from..window.through}.map{d->val remaining=financeOutstanding(p,d,today.toString());FinancePaymentRow(p.id,p.name,p.financeAccount,label,d.installment,d.date,currency,d.amount,d.amount-remaining,remaining,d.date<today.toString()&&remaining>0)}
 }.filter{status=="All"||(if(status=="Paid")it.remaining==0L else it.remaining>0)}.sortedWith(compareBy<FinancePaymentRow>{it.date}.thenBy{it.providerName}.thenBy{it.name}.thenBy{it.installment})
}
data class ExpenseCategoryTotal(val category:String,val amount:Long)
data class ExpenseOutlook(val recordedIncome:Long,val recordedExpenses:Long,val pendingAmount:Long,val futureAmount:Long,val financingScheduled:Long,val financingRemaining:Long,val subscriptionScheduled:Long,val subscriptionUpcoming:Long,val categories:List<ExpenseCategoryTotal>,val recorded:List<BTx>,val pending:List<BTx>,val future:List<BTx>){
 val scheduledTotal get()=financingScheduled+subscriptionScheduled
 val upcomingTransactions get()=pendingAmount+futureAmount
}
/** Totals deliberately separate ledger entries from forecasts that may describe the same purchase. */
fun BState.expenseOutlook(window:PaymentWindow,currency:String,today:LocalDate=LocalDate.now()):ExpenseOutlook{
 require(window.from<=window.through&&ChronoUnit.DAYS.between(window.from,window.through)<=366){"Choose a range of up to one year"}
 val tx=transactions.filter{account(it.account).currency==currency&&LocalDate.parse(it.date) in window.from..window.through}
 val posted=tx.filter{it.status=="posted"&&it.date<=today.toString()}
 val recorded=posted.filter{it.kind in listOf("expense","refund")}
 val pending=tx.filter{it.status=="pending"&&it.kind=="expense"}
 val future=tx.filter{it.status=="posted"&&it.date>today.toString()&&it.kind=="expense"}
 val categoryTotals=mutableMapOf<String,Long>()
 recorded.forEach{t->val sign=if(t.kind=="refund")-1 else 1
  (if(t.splits.isEmpty())mapOf(t.category to t.amount)else t.splits).forEach{(category,amount)->categoryTotals[category]=(categoryTotals[category]?:0)+sign*amount}
 }
 val finance=financePayments(window,currency,today=today)
 val charges=subscriptions.filter{it.currency==currency}.flatMap{it.chargesBetween(window.from,window.through)}
 return ExpenseOutlook(posted.sumOf{if(it.kind in listOf("income","interest"))it.amount else 0},recorded.sumOf{if(it.kind=="refund")-it.amount else it.amount},pending.sumOf{it.amount},future.sumOf{it.amount},finance.sumOf{it.scheduled},finance.sumOf{it.remaining},charges.sumOf{it.amount},charges.filter{it.date>=today.toString()}.sumOf{it.amount},categoryTotals.map{ExpenseCategoryTotal(it.key,it.value)}.sortedByDescending{it.amount},recorded.sortedByDescending{it.date},pending.sortedBy{it.date},future.sortedBy{it.date})
}
