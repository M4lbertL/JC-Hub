package com.jc.hub.data

import java.time.YearMonth

/** Financing providers are containers, not cash or credit-card ledger accounts. */
data class BFinanceAccount(val id:String=bid(),val provider:String,val name:String=provider)
fun financeAccountLabel(a:BFinanceAccount)=if(a.name.equals(a.provider,true))a.provider else "${a.provider} · ${a.name}"
fun BState.saveFinanceAccount(a:BFinanceAccount)=copy(financeAccounts=financeAccounts.filterNot{it.id==a.id}+a).validate()
fun BState.deleteFinanceAccount(id:String):BState{
    require(financing.none{it.financeAccount==id}){"Move or delete this account's financing plans first"}
    return copy(financeAccounts=financeAccounts.filterNot{it.id==id}).validate()
}
data class FinanceSummary(val currency:String,val count:Int,val remaining:Long,val paid:Long,val dueThisMonth:Long,val nextDate:String?,val nextAmount:Long)
fun BState.financeSummary(plans:List<BFinance>,currency:String,month:String=YearMonth.now().toString()):FinanceSummary{
    val p=plans.filter{it.currency==currency}
    val due=p.flatMap{plan->plan.schedule().map{it.date to financeOutstanding(plan,it)}}.filter{it.second>0}
    val next=due.minOfOrNull{it.first}
    return FinanceSummary(currency,p.size,p.sumOf{maxOf(0,it.total-financePaid(it))},p.sumOf{financePaid(it)},due.filter{it.first.startsWith(month)}.sumOf{it.second},next,due.filter{it.first==next}.sumOf{it.second})
}
