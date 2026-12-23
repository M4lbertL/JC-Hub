package com.jc.hub.data

import java.time.*
import java.time.temporal.TemporalAdjusters

data class CashFlowTotals(val income:Long,val expenses:Long){val net get()=income-expenses}
fun BState.cashFlow(from:LocalDate,through:LocalDate,currency:String):CashFlowTotals{
    if(through<from)return CashFlowTotals(0,0)
    val rows=transactions.filter{it.status=="posted"&&it.date>=from.toString()&&it.date<=through.toString()&&account(it.account).currency==currency}
    return CashFlowTotals(rows.sumOf{if(it.kind in listOf("income","interest"))it.amount else 0L},rows.sumOf{when(it.kind){"expense"->it.amount;"refund"->-it.amount;else->0L}})
}
fun cashFlowDates(period:String,month:String,today:LocalDate=LocalDate.now()):Pair<LocalDate,LocalDate> = when(period){
    "day"->today to today
    "week"->today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today
    else->YearMonth.parse(month).atDay(1) to minOf(YearMonth.parse(month).atEndOfMonth(),today)
}
