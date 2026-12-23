package com.jc.hub
import com.jc.hub.data.*
import java.time.LocalDate
internal fun hubRecordedSpending(s:BState,window:PaymentWindow,currency:String,account:String="",today:LocalDate=LocalDate.now()):Long =
 s.transactions.filter{it.status=="posted"&&it.kind in listOf("expense","refund")&&it.date<=today.toString()&&LocalDate.parse(it.date) in window.from..window.through&&s.account(it.account).currency==currency&&(account.isBlank()||it.account==account)}.sumOf{if(it.kind=="refund")-it.amount else it.amount}
internal fun hubUpcomingPayments(s:BState,currency:String,today:LocalDate=LocalDate.now()):List<BudgetDueEvent> =
 s.paymentCalendar(today,today.plusDays(29),currency,today).filter{it.source in listOf("Financing","Subscriptions")&&it.status!="Paid"&&it.amount>0}
