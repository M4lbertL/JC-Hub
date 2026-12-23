package com.jc.hub.data

import java.time.*
import java.time.temporal.ChronoUnit

fun subscriptionForecastKey(c:SubscriptionCharge)="subscription:${c.subscription}:${c.component}:${c.date}"
fun subscriptionCombinedKey(id:String,date:String)="subscription:$id:all:$date"
fun BState.subscriptionForecastCovered(sub:BSubscription,charge:SubscriptionCharge,companions:List<SubscriptionCharge>,postedThrough:String?=null):Long{
 val rows=transactions.filter{it.kind=="expense"&&account(it.account).currency==sub.currency&&(sub.account.isBlank()||it.account==sub.account)&&(postedThrough==null||it.status=="posted"&&it.date<=postedThrough)}
 val regular=companions.firstOrNull{it.date==charge.date&&it.component=="regular"}?.amount?:0L
 val together=rows.filter{it.forecast==subscriptionCombinedKey(sub.id,charge.date)}.sumOf{it.amount}
 val allocation=if(companions.count{it.date==charge.date}<2)0L else if(charge.component=="regular")minOf(regular,together)else maxOf(0,together-regular)
 return rows.filter{it.forecast==subscriptionForecastKey(charge)}.sumOf{it.amount}+allocation
}
data class ForecastOverlap(val key:String,val transaction:String,val title:String,val date:String,val amount:Long)
data class BudgetProjection(val actual:CashFlowTotals,val forecast:CashFlowTotals,val plannedIncome:Long,val undatedIncome:Long,val plannedExpenses:Long,val financing:Long,val subscriptions:Long,val trackerPaid:Long,val overlaps:List<ForecastOverlap>,val events:List<BudgetDueEvent>){
 val projected get()=CashFlowTotals(actual.income+forecast.income,actual.expenses+forecast.expenses)
}
/** Projections read the saved schedule; they neither post entries nor infer that a charge was paid. */
fun BState.projectedCashFlow(window:PaymentWindow,currency:String,today:LocalDate=LocalDate.now()):BudgetProjection{
 require(window.from<=window.through&&ChronoUnit.DAYS.between(window.from,window.through)<=366){"Choose up to one year"}
 require(currency in budgetCurrencies)
 val matchingCurrency=transactions.filter{account(it.account).currency==currency}
 val rows=matchingCurrency.filter{LocalDate.parse(it.date) in window.from..window.through}
 val posted=rows.filter{it.status=="posted"&&it.date<=today.toString()}
 val planned=rows.filter{it.status=="pending"||it.date>today.toString()}
 fun expense(t:BTx)=when(t.kind){"expense"->t.amount;"refund"->-t.amount;else->0L}
 fun income(t:BTx)=if(t.kind in listOf("income","interest"))t.amount else 0L
 val trackers=financing.filter{it.currency==currency}.flatMap{it.payments}.filter{!it.historical&&it.tx.isBlank()&&LocalDate.parse(it.date) in window.from..window.through}
 val actualTracker=trackers.filter{it.date<=today.toString()}.sumOf{it.amount}
 val actual=CashFlowTotals(posted.sumOf(::income),posted.sumOf(::expense)+actualTracker)
 val plannedIncome=planned.sumOf(::income)
 val plannedExpenses=planned.sumOf(::expense)+trackers.filter{it.date>today.toString()}.sumOf{it.amount}
 // An undated monthly plan is a total target, not an additional salary or a daily estimate.
 var undatedIncome=0L
 monthPlans.filter{it.currency==currency}.forEach{plan->
  val month=YearMonth.parse(plan.month)
  if(month.atDay(1)>=window.from&&month.atEndOfMonth()<=window.through&&month.atEndOfMonth()>=today){
   val known=matchingCurrency.filter{it.date.startsWith(plan.month)}.sumOf(::income)
   undatedIncome+=maxOf(0,plan.income-known)
  }
 }
 val events=mutableListOf<BudgetDueEvent>()
 var finance=0L
 if(window.through>=today)financing.filter{it.currency==currency}.forEach{p->p.schedule().filter{LocalDate.parse(it.date) in window.from..window.through}.forEach{d->
  // A linked pending/future expense is already in planned entries. Manual future payments are
  // counted on their recorded date. History-only acknowledgments reduce the schedule only.
  val covered=p.payments.filter{it.installment==d.installment}.sumOf{pay->
   if(pay.tx.isBlank())pay.amount else transactions.firstOrNull{t->t.id==pay.tx&&t.kind=="expense"&&account(t.account).currency==currency&&(pay.account.isBlank()||pay.account==t.account)}?.let{minOf(pay.amount,it.amount)}?:0L
  }
  val remaining=maxOf(0,d.amount-covered);finance+=remaining
  if(remaining>0)events+=BudgetDueEvent("finance:${p.id}:${d.installment}","Financing",p.id,d.date,p.name,remaining,currency,if(d.date<today.toString())"Overdue"else"Upcoming","Installment ${d.installment+1}",d.installment)
 }}
 val overlaps=mutableListOf<ForecastOverlap>();var subscriptions=0L
 if(window.through>=today){
  val start=maxOf(window.from,today)
  this.subscriptions.filter{it.currency==currency}.forEach{sub->
   val charges=sub.chargesBetween(start,window.through)
   charges.forEach{c->
   val key=subscriptionForecastKey(c)
   val candidates=matchingCurrency.filter{it.kind=="expense"&&(sub.account.isBlank()||it.account==sub.account)}
   val covered=subscriptionForecastCovered(sub,c,charges)
   val remaining=maxOf(0,c.amount-covered);subscriptions+=remaining
   if(remaining>0)events+=BudgetDueEvent(key,"Subscriptions",sub.id,c.date,sub.name,remaining,currency,"Forecast",if(c.component=="annual")"Annual fee"else"Regular charge")
   if(covered<c.amount){
    fun normal(s:String)=s.lowercase().filter{it.isLetterOrDigit()}
    val name=normal(sub.name)
    candidates.filter{it.forecast.isBlank()&&it.amount==c.amount&&kotlin.math.abs(ChronoUnit.DAYS.between(LocalDate.parse(it.date),LocalDate.parse(c.date)))<=3}.forEach{t->
     val text=normal(t.description)
     if(name.length>=4&&text.length>=4&&(text.contains(name)||name.contains(text)))overlaps+=ForecastOverlap(key,t.id,sub.name,c.date,minOf(c.amount,t.amount))
    }
   }
  }
   charges.groupBy{it.date}.filterValues{it.size>1}.forEach{(date,group)->
    val key=subscriptionCombinedKey(sub.id,date);val amount=group.sumOf{it.amount}
    val name=sub.name.lowercase().filter{it.isLetterOrDigit()}
    matchingCurrency.filter{it.kind=="expense"&&it.forecast.isBlank()&&(sub.account.isBlank()||it.account==sub.account)&&it.amount==amount&&kotlin.math.abs(ChronoUnit.DAYS.between(LocalDate.parse(it.date),LocalDate.parse(date)))<=3}.forEach{t->
     val text=t.description.lowercase().filter{it.isLetterOrDigit()}
     if(name.length>=4&&text.length>=4&&(text.contains(name)||name.contains(text)))overlaps+=ForecastOverlap(key,t.id,sub.name,date,amount)
    }
   }
  }
 }
 return BudgetProjection(actual,CashFlowTotals(plannedIncome+undatedIncome,plannedExpenses+finance+subscriptions),plannedIncome,undatedIncome,plannedExpenses,finance,subscriptions,actualTracker,overlaps.distinctBy{it.key to it.transaction},events.sortedWith(compareBy<BudgetDueEvent>{it.date}.thenBy{it.title}.thenBy{it.id}))
}
fun BState.matchSubscriptionForecast(transaction:String,key:String):BState{
 val t=transactions.firstOrNull{it.id==transaction}?:error("Transaction no longer exists")
 require(t.kind=="expense"){"Choose an expense"}
 val date=LocalDate.parse(t.date)
 val charges=subscriptions.filter{it.currency==account(t.account).currency&&(it.account.isBlank()||it.account==t.account)}.flatMap{it.chargesBetween(date.minusDays(7),date.plusDays(7))}
 val valid=charges.any{subscriptionForecastKey(it)==key}||charges.groupBy{it.subscription to it.date}.any{(id,rows)->rows.size>1&&subscriptionCombinedKey(id.first,id.second)==key}
 require(valid){"That forecast changed; review the payment again"}
 return copy(transactions=transactions.map{if(it.id==t.id)it.copy(forecast=key)else it}).validate()
}
