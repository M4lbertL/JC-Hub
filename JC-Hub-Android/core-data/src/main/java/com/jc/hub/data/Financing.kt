package com.jc.hub.data

import java.time.*

/** Agreement totals are entered by the user; this is a schedule, not an APR estimate. */
data class BFinance(val id:String=bid(),val name:String,val currency:String="CAD",val purchase:Long,val total:Long,val monthly:Long,val months:Int,val firstDue:String,val account:String="",val reminder:Boolean=false,val payments:List<BFinancePayment> = emptyList(),val financeAccount:String="",val cycle:String="monthly",val finalDue:String="",val exactTerm:Boolean=false)
data class BFinancePayment(val id:String=bid(),val installment:Int,val date:String,val amount:Long,val tx:String="",val account:String="",val historical:Boolean=false,val scheduleAmount:Long?=null)
data class BMonthPlan(val month:String,val currency:String,val income:Long=0)
data class FinanceDue(val installment:Int,val date:String,val amount:Long)
val financeCycles=listOf("weekly","biweekly","fourweekly","monthly","quarterly","semiannual","annual")
fun financeCycleLabel(cycle:String)=when(cycle){"weekly"->"Weekly";"biweekly"->"Every 2 weeks";"fourweekly"->"Every 4 weeks";"quarterly"->"Every 3 months";"semiannual"->"Every 6 months";"annual"->"Yearly";else->"Monthly"}
fun financeDueDate(first:LocalDate,cycle:String,index:Int):LocalDate=when(cycle){
 "weekly"->first.plusWeeks(index.toLong());"biweekly"->first.plusWeeks(index*2L);"fourweekly"->first.plusWeeks(index*4L)
 "quarterly"->first.plusMonths(index*3L);"semiannual"->first.plusMonths(index*6L);"annual"->first.plusYears(index.toLong());else->first.plusMonths(index.toLong())
}
private fun BFinance.baseSchedule():List<FinanceDue>{
 require(cycle in financeCycles){"Choose a payment frequency"}
 require(months in 1..600&&monthly>0&&total>0){"Enter positive amounts and 1–600 payments"}
 val first=LocalDate.parse(firstDue)
 val fixedCount=exactTerm||finalDue.isNotBlank()||total>monthly*months
 val last=finalDue.takeIf{it.isNotBlank()}?.let{LocalDate.parse(it)}
 if(last!=null){
  if(months==1)require(last==first){"For one payment, the first and final dates must match"}
  else require(last>financeDueDate(first,cycle,months-2)){"The final date must be after the preceding installment; adjust the payment count or frequency"}
 }
 if(fixedCount){
  val remainder=total-monthly*(months-1L)
  require(remainder>0){"Earlier installments already cover the total. Reduce the regular amount or payment count, or use a suggested pattern"}
  return (0 until months).map{i->FinanceDue(i,(if(i==months-1&&last!=null)last else financeDueDate(first,cycle,i)).toString(),if(i==months-1)remainder else monthly)}
 }
 // Old saved plans used a maximum term and could finish early. Preserve those schedules.
 return (0 until months).mapNotNull{i->val amount=minOf(monthly,total-monthly*i);if(amount<=0)null else FinanceDue(i,financeDueDate(first,cycle,i).toString(),amount)}
}
/** A custom already-paid installment changes only itself and the final scheduled remainder.
 * The agreement total, original term, dates and other installments are unchanged. */
fun BFinance.schedule():List<FinanceDue>{
 val schedule=baseSchedule().toMutableList()
 val overrides=payments.filter{it.scheduleAmount!=null}
 require(overrides.map{it.installment}.distinct().size==overrides.size){"Only one custom amount per installment"}
 var delta=0L
 overrides.forEach{pay->
  require(pay.installment in 0 until schedule.lastIndex){"The final payment is the remaining agreement balance"}
  val amount=requireNotNull(pay.scheduleAmount)
  require(amount in 1..total){"Enter a positive custom payment"}
  val due=schedule[pay.installment]
  delta+=amount-due.amount
  schedule[pay.installment]=due.copy(amount=amount)
 }
 val final=schedule.last().amount-delta
 require(final>=0){"This payment would make the final installment negative. Reduce the custom amount or revise the agreement."}
 schedule[schedule.lastIndex]=schedule.last().copy(amount=final)
 return schedule
}
fun BState.setCustomFinancePaid(p:BFinance,index:Int,amount:Long,today:LocalDate=LocalDate.now()):BFinance{
 val due=p.schedule().getOrNull(index)?:error("Installment no longer exists")
 require(amount>0){"Enter a positive payment amount"}
 val historical=p.payments.filter{it.installment==index&&it.historical}
 require(historical.size<=1){"This installment has multiple prior records. Review its payment history first."}
 val existing=historical.singleOrNull()
 val base=p.copy(payments=p.payments.filterNot{it.id==existing?.id})
 val others=base.payments.filter{it.installment==index}.sumOf{financePaymentAmount(base,it)}
 val actual=amount+others
 val override=if(index==p.schedule().lastIndex){
  require(actual==base.schedule()[index].amount){"The last installment must equal the remaining balance. Record a partial payment instead."};null
 }else actual
 val next=base.copy(payments=base.payments+BFinancePayment(id=existing?.id?:bid(),installment=index,date=existing?.date?:minOf(LocalDate.parse(due.date),today).toString(),amount=amount,historical=true,scheduleAmount=override))
 copy(financing=financing.filterNot{it.id==p.id}+next).validate()
 return next
}
fun BState.financePaymentAmount(p:BFinance,payment:BFinancePayment,cutoff:String="9999-12-31"):Long{
 if(payment.tx.isBlank())return if(payment.date<=cutoff)payment.amount else 0
 val t=transactions.firstOrNull{it.id==payment.tx}?:return 0
 return if(t.status=="posted"&&t.kind=="expense"&&t.date<=cutoff&&account(t.account).currency==p.currency&&(payment.account.isBlank()||t.account==payment.account))minOf(t.amount,payment.amount) else 0
}
fun BState.financePaid(p:BFinance,cutoff:String="9999-12-31")=p.payments.sumOf{financePaymentAmount(p,it,cutoff)}
fun BState.financeOutstanding(p:BFinance,d:FinanceDue,cutoff:String="9999-12-31")=maxOf(0,d.amount-p.payments.filter{it.installment==d.installment}.sumOf{financePaymentAmount(p,it,cutoff)})
fun BState.validateFinancing(){
 require(financeAccounts.size<=100&&financeAccounts.map{it.id}.distinct().size==financeAccounts.size){"Duplicate or too many financing accounts"}
 require(financeAccounts.map{it.provider.trim().lowercase()+"|"+it.name.trim().lowercase()}.distinct().size==financeAccounts.size){"Use a different account name for the same provider"}
 financeAccounts.forEach{require(it.id.isNotBlank()&&it.id.length<=120&&it.provider.isNotBlank()&&it.provider.length<=80&&it.name.isNotBlank()&&it.name.length<=80){"Enter a provider and account name"}}
 require(financing.size<=200&&monthPlans.size<=600){"Too many financing plans or monthly plans"}
 require(financing.map{it.id}.distinct().size==financing.size&&financing.none{it.id.isBlank()})
 require(monthPlans.map{it.currency+it.month}.distinct().size==monthPlans.size)
 monthPlans.forEach{YearMonth.parse(it.month);require(it.currency in budgetCurrencies&&it.income in 0..99999999999L)}
 val links=mutableSetOf<String>();val paymentIds=mutableSetOf<String>()
 financing.forEach{p->
  require(p.financeAccount.isBlank()||financeAccounts.any{it.id==p.financeAccount}){"Financing account no longer exists"}
  require(p.name.isNotBlank()&&p.name.length<=120){"Enter a plan name (up to 120 characters)"}
  require(p.currency in budgetCurrencies&&p.cycle in financeCycles&&p.months in 1..600&&p.purchase in 1..99999999999L&&p.total in 1..99999999999L&&p.monthly in 1..99999999999L){"Check the agreement total, payment and term"}
  LocalDate.parse(p.firstDue);if(p.account.isNotBlank())require(account(p.account).currency==p.currency){"Payment account must use the plan currency"}
  require(p.payments.size<=2000)
  val schedule=p.schedule()
  p.payments.forEach{pay->
   require(pay.scheduleAmount==null||pay.historical||pay.tx.isNotBlank()){"Custom schedule adjustments must remain attached to acknowledged or matched payments"}
   require(!pay.historical||pay.tx.isBlank()){"Already-paid history cannot also link a bank transaction"}
   require(pay.id.isNotBlank()&&paymentIds.add(pay.id)&&pay.installment in schedule.indices&&pay.amount in 1..99999999999L);LocalDate.parse(pay.date)
   if(pay.account.isNotBlank())require(account(pay.account).currency==p.currency)
   if(pay.tx.isNotBlank())require(links.add(pay.tx)){"A transaction is already linked to a financing payment"}
  }
  schedule.forEach{d->require(p.payments.filter{it.installment==d.installment}.sumOf{financePaymentAmount(p,it)}<=d.amount){"Recorded payments exceed installment ${d.installment+1}. Keep its original amount or review payment history; saved payments have not been changed"}}
 }
}

/** Acknowledges earlier payments without posting or subtracting bank expenses again. */
fun BState.setFinanceInstallmentPaid(p:BFinance,index:Int,paid:Boolean,today:LocalDate=LocalDate.now()):BFinance {
 val due=p.schedule().firstOrNull{it.installment==index}?:throw IllegalArgumentException("Installment no longer exists")
 if(!paid)return p.copy(payments=p.payments.filterNot{it.installment==index&&it.historical})
 val remaining=financeOutstanding(p,due)
 if(remaining==0L)return p
 return p.copy(payments=p.payments+BFinancePayment(installment=index,date=minOf(LocalDate.parse(due.date),today).toString(),amount=remaining,historical=true))
}
fun BState.markFinanceInstallmentPaid(id:String,index:Int,paid:Boolean,today:LocalDate=LocalDate.now()):BState {
 val plan=financing.firstOrNull{it.id==id}?:throw IllegalArgumentException("Financing plan no longer exists")
 val next=setFinanceInstallmentPaid(plan,index,paid,today)
 return copy(financing=financing.map{if(it.id==id)next else it}).validate()
}

data class MonthRoom(val income:Long,val spending:Long,val expectedRemaining:Long,val cash:Long,val financingDue:Long,val billsDue:Long,val cardFinancingDue:Long,val unassignedDue:Long){
 val leeway get()=cash-financingDue-billsDue
 val projected get()=leeway+expectedRemaining
}
/** Ledger-based cash at cutoff, then reserve unpaid obligations. Credit purchases never become cash withdrawals. */
fun BState.monthRoom(month:String,currency:String,today:LocalDate=LocalDate.now()):MonthRoom{
 val ym=YearMonth.parse(month);val end=ym.atEndOfMonth();val cutoff=minOf(today,end).toString()
 val received=transactions.filter{it.status=="posted"&&it.date<=cutoff&&it.date.startsWith(month)&&account(it.account).currency==currency&&it.kind in listOf("income","interest")}.sumOf{it.amount}
 val spent=transactions.filter{it.status=="posted"&&it.date<=cutoff&&it.date.startsWith(month)&&account(it.account).currency==currency}.sumOf{when(it.kind){"expense"->it.amount;"refund"->-it.amount;else->0}}
 val manual=financing.filter{it.currency==currency}.flatMap{p->p.payments.filter{it.tx.isBlank()&&!it.historical&&it.date<=cutoff}.map{p to it}}
 val manualSpent=manual.filter{it.second.date.startsWith(month)}.sumOf{it.second.amount}
 val cash=accounts.filter{it.currency==currency&&it.type!="credit"&&it.openingDate<=cutoff}.sumOf{a->
  balanceAt(a,cutoff)-
   manual.filter{it.second.account==a.id&&it.second.date>=a.openingDate&&(a.reconciledBalance==null||a.balanceThrough>cutoff||it.second.date>a.balanceThrough)}.sumOf{it.second.amount}
 }-manual.filter{it.second.account.isBlank()&&it.second.date.startsWith(month)}.sumOf{it.second.amount}
 var financeCash=0L;var financeCard=0L;var unassigned=0L
 financing.filter{it.currency==currency}.forEach{p->
  val due=p.schedule().filter{it.date<=end.toString()}.sumOf{financeOutstanding(p,it,cutoff)}
  if(p.account.isBlank()){financeCash+=due;unassigned+=due}else if(account(p.account).type=="credit")financeCard+=due else financeCash+=due
 }
 val bills=bills.filter{!it.paid&&it.due<=end.toString()&&account(it.account).currency==currency&&account(it.account).type!="credit"}.sumOf{b->
  val matched=transactions.firstOrNull{it.id==b.matchedTx&&it.status=="posted"&&it.date<=cutoff&&it.account==b.account&&it.kind in listOf("expense","payment")}
  maxOf(0,b.amount-(matched?.amount?:0))
 }
 val expected=monthPlans.firstOrNull{it.month==month&&it.currency==currency}?.income?:0
 return MonthRoom(received,spent+manualSpent,maxOf(0,expected-received),cash,financeCash,bills,financeCard,unassigned)
}
