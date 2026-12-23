package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun CashFlowRangePicker(period:String,change:(String)->Unit){
 val c=LocalBudget.current
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
  listOf("day" to "Daily","week" to "Weekly","month" to "Monthly").forEach{(id,label)->
   Surface(onClick={change(id)},modifier=Modifier.weight(1f).semantics{contentDescription="$label cash flow";selected=id==period},
    color=if(id==period)c.cyan.copy(alpha=.18f)else c.top.copy(alpha=.35f),shape=RoundedCornerShape(12.dp)){
    Text(label,Modifier.padding(vertical=10.dp),color=if(id==period)c.cyan else c.muted,fontSize=12.sp,fontWeight=FontWeight.SemiBold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
   }
  }
 }
}
internal fun cashFlowLabel(period:String,month:String):String{
 val dates=cashFlowDates(period,month)
 val fmt=DateTimeFormatter.ofPattern("MMM d")
 return when(period){"day"->"Today · ${dates.first.format(fmt)}";"week"->"This week · ${dates.first.format(fmt)}–${dates.second.format(fmt)}";else->YearMonth.parse(month).format(DateTimeFormatter.ofPattern("MMM yyyy"))}
}
@Composable internal fun OverviewCommitments(state:BState,month:String,financing:()->Unit,subscriptions:()->Unit){
 val c=LocalBudget.current;val currency=state.settings.currency;val ym=YearMonth.parse(month)
 val f=state.financeSummary(state.financing,currency,month)
 val active=state.subscriptions.filter{it.currency==currency&&it.status=="active"}
 val yearly=active.sumOf{it.annualEstimate()}
 val charges=active.flatMap{it.chargesBetween(ym.atDay(1),ym.atEndOfMonth())}.sumOf{it.amount}
 ArcticSection("Financing & subscriptions","Scheduled commitments · separate from posted cash flow")
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
  ArcticPanel(Modifier.weight(1f).clickable(onClick=financing).semantics{contentDescription="Open overview financing"}){
   ArcticIcon(R.drawable.category_icon_financing,Modifier.size(36.dp))
   Text("Financing",color=c.text,fontWeight=FontWeight.Bold)
   ArcticMetric("Remaining · $currency",f.remaining,c.cyan)
   Text("Due ${ym.format(DateTimeFormatter.ofPattern("MMM"))}: ${visualMoney(f.dueThisMonth)}",color=c.muted,fontSize=11.sp)
   Text("${f.count} plans ›",color=c.cyan,fontSize=12.sp)
  }
  ArcticPanel(Modifier.weight(1f).clickable(onClick=subscriptions).semantics{contentDescription="Open overview subscriptions"}){
   ArcticIcon(R.drawable.category_icon_subscriptions,Modifier.size(36.dp))
   Text("Subscriptions",color=c.text,fontWeight=FontWeight.Bold)
   ArcticMetric("Monthly equivalent · $currency",(yearly+6)/12,c.mint)
   Text("Scheduled ${ym.format(DateTimeFormatter.ofPattern("MMM"))}: ${visualMoney(charges)}",color=c.muted,fontSize=11.sp)
   Text("${active.size} active ›",color=c.cyan,fontSize=12.sp)
  }
 }
 val next=active.flatMap{it.nextCharges()}.minByOrNull{it.date}
 if(next!=null)ArcticPanel(Modifier.fillMaxWidth().clickable(onClick=subscriptions)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
   ArcticIcon(R.drawable.category_icon_subscriptions,Modifier.size(32.dp))
   Column(Modifier.weight(1f)){Text(next.name,color=c.text,fontWeight=FontWeight.SemiBold);Text("${if(next.component=="annual")"Annual fee"else"Next regular charge"} · ${next.date}",color=c.muted,fontSize=11.sp)}
   Text(bmoney(next.amount,currency),color=c.cyan,fontWeight=FontWeight.Bold)
  }
 }
}
