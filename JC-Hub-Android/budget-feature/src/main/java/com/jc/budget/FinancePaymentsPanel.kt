package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import java.time.*
import java.time.format.DateTimeFormatter

internal data class FinancePaymentFilters(val period:String="month",val currency:String="",val provider:String="",val status:String="Unpaid",val from:String=LocalDate.now().toString(),val through:String=LocalDate.now().plusDays(30).toString())
@Composable internal fun PaymentPeriodPicker(label:String,period:String,change:(String)->Unit,overdue:Boolean=false){
 val choices=if(overdue)paymentPeriods+listOf("overdue" to "Overdue")else paymentPeriods
 CompactChoice(label,period,choices){change(it)}
}
@Composable internal fun FinancePaymentsPanel(s:BState,filters:FinancePaymentFilters,change:(FinancePaymentFilters)->Unit,onPayment:(String,Int,String)->Unit){
 val currency=filters.currency.ifBlank{s.settings.currency};val c=LocalBudget.current
 var limit by remember(filters){mutableIntStateOf(40)}
 var showFilters by remember{mutableStateOf(filters.provider.isNotBlank()||filters.status!="Unpaid"||currency!=s.settings.currency)}
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Box(Modifier.weight(1f)){PaymentPeriodPicker("Financing timeframe",filters.period,{change(filters.copy(period=it,status=if(it=="overdue")"Unpaid"else filters.status))},true)}
  TextButton(onClick={showFilters=!showFilters},modifier=Modifier.semantics{contentDescription="Financing filters"}){Text(if(showFilters)"Hide filters"else"Filters",fontSize=12.sp)}
 }
 BText("${filters.status} · ${s.financeAccounts.firstOrNull{it.id==filters.provider}?.let(::financeAccountLabel)?:if(filters.provider=="unassigned")"Unassigned"else"All providers"} · $currency",muted=true)
 if(filters.period=="custom"){
  BDateField("Financing from (YYYY-MM-DD)",filters.from,{change(filters.copy(from=it))})
  BDateField("Financing through (YYYY-MM-DD)",filters.through,{change(filters.copy(through=it))})
 }
 if(showFilters){
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Box(Modifier.weight(1f)){CompactChoice("Payment view currency",currency,budgetCurrencies.map{it to it}){change(filters.copy(currency=it))}}
  Box(Modifier.weight(1f)){CompactChoice("Payment view status",filters.status,if(filters.period=="overdue")listOf("Unpaid" to "Unpaid")else listOf("Unpaid","Paid","All").map{it to it}){change(filters.copy(status=it))}}
 }
 CompactChoice("Payment view provider",filters.provider,listOf("" to "All providers")+s.financeAccounts.map{it.id to financeAccountLabel(it)}+listOf("unassigned" to "Unassigned plans")){change(filters.copy(provider=it))}
 }
 val result=runCatching{paymentWindow(filters.period,from=filters.from,through=filters.through)}
 val window=result.getOrNull()
 if(window==null){Text(result.exceptionOrNull()?.message?:"Check the dates",color=c.red);return}
 val rows=remember(s,window,currency,filters.provider,filters.status){s.financePayments(window,currency,filters.provider,filters.status)}
 if(filters.period!="overdue")BText("${window.from} – ${window.through}",muted=true)else BText("All unpaid installments before today",muted=true)
 val scheduled=rows.sumOf{it.scheduled};val paid=rows.sumOf{it.paid};val remaining=rows.sumOf{it.remaining}
 ArcticPanel(Modifier.fillMaxWidth().semantics{contentDescription="Financing payment totals";stateDescription="Scheduled ${bmoney(scheduled,currency)}, paid ${bmoney(paid,currency)}, remaining ${bmoney(remaining,currency)}"}){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Left to pay · $currency",color=c.muted,fontSize=11.sp);Text(visualMoney(remaining),color=c.text,fontSize=24.sp,fontWeight=FontWeight.Bold)}
   Text("${rows.size} ${if(rows.size==1)"payment"else"payments"}${if(rows.any{it.overdue})" · ${rows.count{it.overdue}} overdue"else""}",color=if(rows.any{it.overdue})c.red else c.muted,fontSize=12.sp)
  }
  Text("Scheduled ${bmoney(scheduled,currency)} · paid ${bmoney(paid,currency)}",color=c.muted,fontSize=11.sp)
 }
 if(rows.isEmpty())ArcticPanel(Modifier.fillMaxWidth()){BText("No financing payments in this selection.");BText("Try All status, another timeframe or provider.",muted=true)}
 rows.take(limit).groupBy{it.date}.forEach{(date,entries)->
  CompactHeading(LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE, MMM d")))
  entries.forEach{row->
   val plan=s.financing.first{it.id==row.plan}
   Column(Modifier.fillMaxWidth().clickable{onPayment(row.plan,row.installment,if(row.remaining>0)""else plan.payments.firstOrNull{it.installment==row.installment}?.id.orEmpty())}.semantics{contentDescription="Open financing due ${row.plan}:${row.installment}"}.padding(vertical=6.dp)){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     ArcticIcon(R.drawable.category_icon_financing,Modifier.size(26.dp))
     Column(Modifier.weight(1f)){Text(row.name,color=c.text,fontWeight=FontWeight.SemiBold);Text("${row.providerName} · #${row.installment+1} · ${row.status}",color=if(row.overdue)c.red else c.muted,fontSize=11.sp)}
     Text(bmoney(if(row.remaining==0L)row.scheduled else row.remaining,currency),color=if(row.overdue)c.red else if(row.remaining==0L)c.mint else c.cyan)
    }
    if(row.paid>0&&row.remaining>0)BText("${bmoney(row.paid,currency)} paid of ${bmoney(row.scheduled,currency)}",muted=true)
    HorizontalDivider(color=c.muted.copy(alpha=.13f),modifier=Modifier.padding(top=8.dp))
   }
  }
 }
 if(rows.size>limit)BAction("Show more financing payments"){limit+=40}
}
