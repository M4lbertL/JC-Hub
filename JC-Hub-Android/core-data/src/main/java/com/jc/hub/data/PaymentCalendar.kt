package com.jc.hub.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class BudgetDueEvent(val id:String,val source:String,val reference:String,val date:String,val title:String,val amount:Long,val currency:String,val status:String,val detail:String="",val installment:Int=-1)
/** Derived agenda only; never posts transactions or merges different obligations into one expense. */
fun BState.paymentCalendar(from:LocalDate,through:LocalDate,currency:String,today:LocalDate=LocalDate.now()):List<BudgetDueEvent>{
 require(from<=through&&ChronoUnit.DAYS.between(from,through)<=366){"Choose up to one year"}
 val events=mutableListOf<BudgetDueEvent>()
 fun inside(d:String)=d>=from.toString()&&d<=through.toString()
 fun status(d:String,paid:Boolean)=if(paid)"Paid"else if(d<today.toString())"Overdue"else"Upcoming"
 financing.filter{it.currency==currency}.forEach{p->p.schedule().filter{inside(it.date)}.forEach{d->
  val remaining=financeOutstanding(p,d,today.toString())
  events+=BudgetDueEvent("finance:${p.id}:${d.installment}","Financing",p.id,d.date,p.name,if(remaining==0L)d.amount else remaining,currency,status(d.date,remaining==0L),"Installment ${d.installment+1} · ${financeCycleLabel(p.cycle)}",d.installment)
 }}
 subscriptions.filter{it.currency==currency}.forEach{sub->val charges=sub.chargesBetween(from,through);charges.forEach{c->
  val covered=subscriptionForecastCovered(sub,c,charges,today.toString());val remaining=maxOf(0,c.amount-covered)
  events+=BudgetDueEvent(subscriptionForecastKey(c),"Subscriptions",sub.id,c.date,sub.name,if(remaining==0L)c.amount else remaining,currency,if(remaining==0L)"Paid"else"Forecast",(if(c.component=="annual")"Annual fee"else"Regular charge")+if(covered>0)" · matched expense"else"")
 }}
 subscriptions.filter{it.currency==currency&&it.status=="active"&&it.trialEnd.isNotBlank()&&inside(it.trialEnd)}.forEach{sub->events+=BudgetDueEvent("subscription:${sub.id}:trial:${sub.trialEnd}","Subscriptions",sub.id,sub.trialEnd,sub.name,0,currency,"Forecast","Trial ends · no charge inferred")}
 bills.filter{account(it.account).currency==currency&&inside(it.due)}.forEach{bill->
  val matched=transactions.firstOrNull{it.id==bill.matchedTx&&it.status=="posted"&&it.date<=today.toString()&&it.account==bill.account&&it.kind in listOf("expense","payment")}
  val remaining=if(bill.paid)0 else maxOf(0,bill.amount-(matched?.amount?:0))
  events+=BudgetDueEvent("bill:${bill.id}","Bills",bill.id,bill.due,bill.name,if(remaining==0L)bill.amount else remaining,currency,status(bill.due,remaining==0L),"Saved bill")
 }
 statements.filter{account(it.account).currency==currency&&inside(it.due)}.forEach{st->
  val paid=statementPayments(st).filter{it.date<=today.toString()}.sumOf{it.amount}
  val remaining=maxOf(0,st.balance-paid);val minimum=maxOf(0,st.minimum-paid)
  events+=BudgetDueEvent("card:${st.id}","Cards",st.account,st.due,account(st.account).name,if(remaining==0L)st.balance else remaining,currency,status(st.due,remaining==0L),"Statement remaining · minimum remaining $currency ${java.math.BigDecimal.valueOf(minimum,2).toPlainString()}")
 }
 // Legacy card statement amounts have no separate history record yet.
 accounts.filter{it.type=="credit"&&it.currency==currency&&it.due.isNotBlank()&&inside(it.due)&&statements.none{st->st.account==it.id}}.forEach{a->events+=BudgetDueEvent("card:${a.id}","Cards",a.id,a.due,a.name,a.statement,currency,"Forecast","Legacy card due date · review statement")}
 return events.sortedWith(compareBy<BudgetDueEvent>{it.date}.thenBy{it.source}.thenBy{it.title}.thenBy{it.id})
}
