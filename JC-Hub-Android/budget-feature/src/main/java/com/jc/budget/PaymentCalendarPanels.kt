package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable internal fun PaymentCalendarPanel(s:BState,initialMonth:String=YearMonth.now().toString(),onMonthChange:(String)->Unit={},onEvent:(BudgetDueEvent)->Unit){
 var month by remember{mutableStateOf(YearMonth.parse(initialMonth))};var day by remember{mutableStateOf<Int?>(null)}
 var about by remember{mutableStateOf(false)}
 var source by remember{mutableStateOf("All")};var filter by remember{mutableStateOf("All")};var currency by remember{mutableStateOf(s.settings.currency)}
 val events=s.paymentCalendar(month.atDay(1),month.atEndOfMonth(),currency)
 val filtered=events.filter{(source=="All"||it.source==source)&&(filter=="All"||if(filter=="Paid")it.status=="Paid"else it.status!="Paid")}
 ArcticSection("Monthly agenda","Bills, financing, subscriptions and card statements")
 BText("Open an entry to review its payment. Schedules stay separate from posted spending.",muted=true)
 TextButton(onClick={about=!about}){Text(if(about)"Hide calendar details"else"About forecast entries")}
 if(about)BText("This agenda keeps separate obligations. Overlapping bills, subscriptions, financing and statements are not automatically merged or added as new expenses.",muted=true)
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Box(Modifier.weight(1f)){CompactChoice("Calendar currency",currency,budgetCurrencies.map{it to it}){currency=it}}
  Box(Modifier.weight(1f)){CompactChoice("Calendar source",source,listOf("All","Financing","Subscriptions","Bills","Cards").map{it to it}){source=it}}
 }
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
  TextButton(onClick={month=month.minusMonths(1);onMonthChange(month.toString());day=null},modifier=Modifier.semantics{contentDescription="Previous calendar month"}){Text("‹")}
  BText(month.format(DateTimeFormatter.ofPattern("MMM yyyy")),large=true)
  TextButton(onClick={month=month.plusMonths(1);onMonthChange(month.toString());day=null},modifier=Modifier.semantics{contentDescription="Next calendar month"}){Text("›")}
 }
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Open","Paid").forEach{label->TextButton(onClick={filter=label},modifier=Modifier.semantics{contentDescription="Calendar status $label";selected=filter==label}){Text(label)}}}
 ArcticPanel(Modifier.fillMaxWidth()){
  Row(Modifier.fillMaxWidth()){listOf("M","T","W","T","F","S","S").forEach{Text(it,Modifier.weight(1f),color=LocalBudget.current.muted,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
  val offset=month.atDay(1).dayOfWeek.value-1
  for(week in 0..5){if(week*7-offset<month.lengthOfMonth())Row(Modifier.fillMaxWidth()){
   for(column in 0..6){val d=week*7+column-offset+1
    if(d !in 1..month.lengthOfMonth())Spacer(Modifier.weight(1f).height(42.dp))else{
     val date=month.atDay(d).toString();val count=filtered.count{it.date==date}
     Column(Modifier.weight(1f).heightIn(min=42.dp).clip(RoundedCornerShape(8.dp)).background(if(day==d)LocalBudget.current.cyan.copy(alpha=.22f)else androidx.compose.ui.graphics.Color.Transparent).clickable{day=if(day==d)null else d}.semantics{contentDescription="Calendar $date, $count entries";selected=day==d},horizontalAlignment=Alignment.CenterHorizontally){Text(d.toString(),color=LocalBudget.current.text);if(count>0)Text("●",fontSize=9.sp,color=if(filtered.any{it.date==date&&it.status=="Overdue"})LocalBudget.current.red else LocalBudget.current.cyan)}
    }
   }
  }}
 }
 if(day!=null)TextButton(onClick={day=null}){Text("Show whole month")}
 val shown=filtered.filter{day==null||LocalDate.parse(it.date).dayOfMonth==day}
 if(shown.isEmpty())BText("No entries in this selection.",muted=true)
 shown.groupBy{it.date}.forEach{(date,entries)->
  ArcticSection(LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE, MMM d")))
  entries.forEach{e->ArcticPanel(Modifier.fillMaxWidth().clickable{onEvent(e)}.semantics{contentDescription="Open calendar ${e.id}"}){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
    ArcticIcon(when(e.source){"Financing"->R.drawable.category_icon_financing;"Subscriptions"->R.drawable.category_icon_subscriptions;"Cards"->R.drawable.arctic_icon_credit;else->R.drawable.arctic_icon_receipt},Modifier.size(34.dp))
    Column(Modifier.weight(1f)){BText(e.title);BText("${e.source} · ${e.status}",muted=true)}
    if(e.amount>0)Text(bmoney(e.amount,e.currency),color=if(e.status=="Overdue")LocalBudget.current.red else LocalBudget.current.cyan)
   }
   BText(e.detail,muted=true)
  }}
 }
}
@Composable internal fun UpcomingPaymentStrip(s:BState,open:()->Unit,onFinancePayments:((FinancePaymentFilters)->Unit)?=null,onTransaction:((BTx)->Unit)?=null,onCalendarMonth:((String)->Unit)?=null,initialMonth:String=YearMonth.now().toString(),onMonthChange:(String)->Unit={},onForecastMatch:((String,String)->Unit)?=null){
 SpendingOutlookPanel(s,open,onFinancePayments,onTransaction,onCalendarMonth,initialMonth,onMonthChange,onForecastMatch)
}
