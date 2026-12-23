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

@Composable internal fun SpendingOutlookPanel(s:BState,open:()->Unit,onFinancePayments:((FinancePaymentFilters)->Unit)?=null,onTransaction:((BTx)->Unit)?=null,onCalendarMonth:((String)->Unit)?=null,initialMonth:String=YearMonth.now().toString(),onMonthChange:(String)->Unit={},onForecastMatch:((String,String)->Unit)?=null){
 val c=LocalBudget.current;val today=LocalDate.now()
 var period by remember{mutableStateOf("month")};var currency by remember{mutableStateOf(s.settings.currency)}
 var from by remember{mutableStateOf(today.toString())};var through by remember{mutableStateOf(today.plusDays(30).toString())}
 var calendarMonth by remember(initialMonth){mutableStateOf(YearMonth.parse(initialMonth))}
 var projected by remember{mutableStateOf(true)}
 var showUpcoming by remember{mutableStateOf(false)}
 var reviewMatches by remember{mutableStateOf(false)}
 var details by remember{mutableStateOf(false)};var showRecorded by remember{mutableStateOf(false)};var showMore by remember{mutableStateOf(false)}
 var limit by remember(period,currency){mutableIntStateOf(3)}
 ArcticPanel(Modifier.fillMaxWidth().semantics{contentDescription="Overview spending outlook"}){
  CompactHeading("Income & expenses")
  BoxWithConstraints(Modifier.fillMaxWidth()){
  val filterWidth=maxWidth*androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
  Row(Modifier.horizontalScroll(rememberScrollState())){
  Row(Modifier.width(filterWidth).semantics{contentDescription="Overview filters"},horizontalArrangement=Arrangement.spacedBy(6.dp)){
   CompactChoice("Overview timeframe",period,paymentPeriods.map{if(it.first=="month"&&calendarMonth!=YearMonth.from(today))it.first to calendarMonth.format(DateTimeFormatter.ofPattern("MMM yyyy"))else it}+(if(calendarMonth!=YearMonth.from(today))listOf("currentmonth" to "This month")else emptyList()),Modifier.weight(1f)){
    if(it=="currentmonth"){calendarMonth=YearMonth.from(today);onMonthChange(calendarMonth.toString());period="month"}else{
     period=it
     if(it!="custom"){
      calendarMonth=if(it=="month")calendarMonth else YearMonth.from(paymentWindow(it,today).from)
      onMonthChange(calendarMonth.toString())
     }
    }
   }
   CompactChoice("Cash flow view",if(projected)"projected"else"actual",listOf("actual" to "Actual","projected" to "Projected"),Modifier.weight(1f)){projected=it=="projected"}
   CompactChoice("Outlook currency",currency,budgetCurrencies.map{it to it},Modifier.width(64.dp)){currency=it}
  }
  }
  }
  if(period=="custom"){
   BDateField("Outlook from (YYYY-MM-DD)",from,{from=it;runCatching{LocalDate.parse(it)}.onSuccess{d->onMonthChange(YearMonth.from(d).toString())}})
   BDateField("Outlook through (YYYY-MM-DD)",through,{through=it})
  }
  val result=runCatching{if(period=="month")PaymentWindow(calendarMonth.atDay(1),calendarMonth.atEndOfMonth())else paymentWindow(period,today,from,through)}
  val window=result.getOrNull()
  if(window==null)Text(result.exceptionOrNull()?.message?:"Check the dates",color=c.red)
  else{
   val outlook=remember(s,window,currency,today){s.expenseOutlook(window,currency,today)}
   val projection=remember(s,window,currency,today){s.projectedCashFlow(window,currency,today)}
   val totals=if(projected)projection.projected else projection.actual
   val fmt=DateTimeFormatter.ofPattern("MMM d, yyyy")
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("${window.from.format(fmt)} – ${window.through.format(fmt)}",Modifier.weight(1f),color=c.muted,fontSize=11.sp,lineHeight=16.sp)
    if(period in listOf("month","nextmonth")){
     IconButton(onClick={calendarMonth=YearMonth.from(window.from).minusMonths(1);period="month";onMonthChange(calendarMonth.toString())},modifier=Modifier.size(48.dp).semantics{contentDescription="Previous projection month"}){Text("‹",color=c.cyan)}
     IconButton(onClick={calendarMonth=YearMonth.from(window.from).plusMonths(1);period="month";onMonthChange(calendarMonth.toString())},modifier=Modifier.size(48.dp).semantics{contentDescription="Next projection month"}){Text("›",color=c.cyan)}
    }
   }
   Column(Modifier.fillMaxWidth().semantics{contentDescription="Overview cash flow";stateDescription="Income ${bmoney(totals.income,currency)}, expenses ${bmoney(totals.expenses,currency)}, net ${bmoney(totals.net,currency)}"}){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     CompactAmount(if(projected)"Expected income"else"Posted income",totals.income,c.mint,Modifier.weight(1f))
     Box(Modifier.weight(1f).semantics{contentDescription="Overview expense total";stateDescription=bmoney(totals.expenses,currency)}){CompactAmount(if(projected)"Expected expenses"else"Posted expenses",totals.expenses,c.red)}
    }
    Text("Net ${bmoney(totals.net,currency)}",color=if(totals.net<0)c.red else c.mint,fontSize=13.sp,lineHeight=18.sp)
   }
   Text(if(projected)"Projection includes remaining forecasts; not posted spending."else"Posted through today · forecasts excluded",color=c.muted,fontSize=12.sp,lineHeight=16.sp)
   val upcoming=s.transactions.filter{s.account(it.account).currency==currency&&LocalDate.parse(it.date) in window.from..window.through&&(it.status=="pending"||it.date>today.toString())&&it.kind in listOf("expense","refund","income","interest")}.sortedWith(compareBy<BTx>{it.date}.thenBy{it.description})
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
    TextButton(onClick={details=!details},contentPadding=PaddingValues(horizontal=4.dp)){Text(if(details)"Less"else"Details",fontSize=12.sp,lineHeight=16.sp)}
    TextButton(onClick={showUpcoming=!showUpcoming},modifier=Modifier.semantics{contentDescription="Upcoming payments (${upcoming.size+projection.events.size})";stateDescription=if(showUpcoming)"Expanded"else"Collapsed"},contentPadding=PaddingValues(horizontal=4.dp)){Text("Upcoming (${upcoming.size+projection.events.size}) ${if(showUpcoming)"⌃"else"⌄"}",fontSize=12.sp,lineHeight=16.sp)}
   }
   if(details){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    if(outlook.categories.isNotEmpty())TextButton(onClick={showMore=!showMore},contentPadding=PaddingValues(0.dp)){Text(if(showMore)"Hide categories"else"Recorded categories (${outlook.categories.size})",fontSize=12.sp,lineHeight=16.sp)}
    TextButton(onClick={showRecorded=!showRecorded},contentPadding=PaddingValues(horizontal=4.dp),modifier=Modifier.semantics{contentDescription="Review recorded entries (${outlook.recorded.size})"}){Text(if(showRecorded)"Hide entries"else"Entries (${outlook.recorded.size})",fontSize=12.sp,lineHeight=16.sp)}
   }
   if(outlook.categories.isNotEmpty()){
    if(showMore){
    val high=outlook.categories.maxOf{it.amount}.coerceAtLeast(1)
    outlook.categories.forEach{category->
     Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
      ArcticIcon(categoryIconResource(s.categories.firstOrNull{it.currency==currency&&it.name==category.category}?.iconStyle?:"auto",category.category),Modifier.size(28.dp))
      Column(Modifier.weight(1f)){Row{Text(category.category,Modifier.weight(1f),color=c.text,fontSize=12.sp,lineHeight=16.sp);Text(bmoney(category.amount,currency),color=c.muted,fontSize=12.sp,lineHeight=16.sp)};LinearProgressIndicator(progress={(category.amount.toFloat()/high).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(4.dp),color=c.cyan,trackColor=c.bg)}
     }
    }
    }
   }
   HorizontalDivider(color=c.muted.copy(alpha=.2f))
    Waterfall(totals.income,totals.expenses,if(projected)"No recorded or planned activity"else"No recorded activity")
    BText("Recorded: income ${bmoney(projection.actual.income,currency)} · expenses ${bmoney(projection.actual.expenses,currency)}",muted=true)
    BText("Upcoming: dated income ${bmoney(projection.plannedIncome,currency)} · undated monthly income ${bmoney(projection.undatedIncome,currency)}",muted=true)
    BText("Planned purchases / refunds ${bmoney(projection.plannedExpenses,currency)} · financing ${bmoney(projection.financing,currency)} · subscriptions ${bmoney(projection.subscriptions,currency)}",muted=true)
    BText("Projected combines recorded entries and remaining forecasts. Transfers, card repayments and drafts are excluded. Subscription charges forecast from today; overdue financing in these dates remains due. Undated income targets are included only for complete calendar months. Match a subscription expense or financing payment to its schedule so it replaces that forecast. Forecasts do not post transactions or alter balances.",muted=true)
   if(showRecorded){
    outlook.recorded.take(limit).forEach{t->OutlookTransactionRow(t,s,onTransaction)}
    if(outlook.recorded.size>limit)BAction("More recorded entries"){limit+=20}
   }

   }
   if(projection.overlaps.isNotEmpty()){
    TextButton(onClick={reviewMatches=!reviewMatches}){Text("Review possible matches (${projection.overlaps.size})",color=c.cyan,fontSize=12.sp,lineHeight=16.sp)}
    if(reviewMatches)projection.overlaps.forEach{match->
     val tx=s.transactions.first{it.id==match.transaction}
     BText("${match.title} · ${match.date} may already be ${tx.description} (${bmoney(tx.amount,currency)})",muted=true)
     if(onForecastMatch!=null)TextButton(onClick={onForecastMatch(tx.id,match.key)}){Text("Use existing entry",fontSize=12.sp,lineHeight=16.sp)}
     else if(onTransaction!=null)TextButton(onClick={onTransaction(tx)}){Text("Open expense to match",fontSize=12.sp,lineHeight=16.sp)}
    }
   }
   if(showUpcoming){
   if(upcoming.isNotEmpty()){
    CompactHeading("Pending & planned")
    upcoming.take(limit).forEach{t->OutlookTransactionRow(t,s,onTransaction)}
    if(upcoming.size>limit)BAction("More upcoming transactions"){limit+=20}
   }
   val events=projection.events
   CompactHeading("Coming up")
   if(events.isEmpty())BText("No upcoming agreement payments in this selection.",muted=true)
   events.take(limit).forEach{e->
    Row(Modifier.fillMaxWidth().clickable{if(onCalendarMonth!=null)onCalendarMonth(e.date.take(7))else open()}.semantics{contentDescription="Open outlook ${e.id}"}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
     Column(Modifier.width(34.dp).background(c.bg,RoundedCornerShape(8.dp)).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){val d=LocalDate.parse(e.date);Text(d.format(DateTimeFormatter.ofPattern("MMM")),color=c.muted,fontSize=10.sp);Text(d.dayOfMonth.toString(),color=c.cyan,fontWeight=FontWeight.Bold)}
     ArcticIcon(if(e.source=="Financing")R.drawable.category_icon_financing else R.drawable.category_icon_subscriptions,Modifier.size(24.dp))
     Column(Modifier.weight(1f)){Text(e.title,color=c.text,fontSize=13.sp,lineHeight=18.sp);Text("${e.source} · ${if(e.source=="Subscriptions")e.detail else e.status}",color=if(e.status=="Overdue")c.red else c.muted,fontSize=11.sp,lineHeight=16.sp)}
     Text(visualMoney(e.amount),color=c.cyan,fontSize=13.sp,lineHeight=18.sp)
    }
   }
   if(events.size>limit)BAction("More scheduled payments"){limit+=20}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
    if(onFinancePayments!=null)TextButton(onClick={onFinancePayments(FinancePaymentFilters(period=period,currency=currency,from=window.from.toString(),through=window.through.toString()))},modifier=Modifier.semantics{contentDescription="View financing payments"}){Text("Financing",fontSize=12.sp,lineHeight=16.sp)}
    TextButton(onClick={if(onCalendarMonth!=null)onCalendarMonth(window.from.toString().take(7))else open()},modifier=Modifier.semantics{contentDescription="Open payment calendar"}){Text("Calendar ›",fontSize=12.sp,lineHeight=16.sp)}
   }
   }
  }
 }
}
@Composable private fun OutlookTransactionRow(t:BTx,s:BState,open:((BTx)->Unit)?){
 val c=LocalBudget.current
 Row(Modifier.fillMaxWidth().then(if(open!=null)Modifier.clickable{open(t)}else Modifier).semantics{contentDescription="Open outlook transaction ${t.id}"}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
  ArcticTransactionIcon(t,s,Modifier.size(26.dp))
  Column(Modifier.weight(1f)){Text(t.description,color=c.text,fontSize=13.sp,lineHeight=18.sp);Text("${t.date} · ${if(t.kind in listOf("income","interest"))"Income"else t.category} · ${if(t.status=="pending")"Pending"else if(t.date>LocalDate.now().toString())"Future dated"else"Recorded"}",color=c.muted,fontSize=11.sp,lineHeight=16.sp)}
  Text(bmoney(if(t.kind=="refund")-t.amount else t.amount,s.account(t.account).currency),color=if(t.kind in listOf("refund","income","interest"))c.mint else c.red,fontSize=12.sp,lineHeight=16.sp)
 }
}

@Composable internal fun CompactAmount(label:String,amount:Long,color:androidx.compose.ui.graphics.Color,modifier:Modifier=Modifier){
 Column(modifier){Text(label,color=LocalBudget.current.muted,fontSize=12.sp,lineHeight=16.sp);Text(visualMoney(amount),color=color,fontSize=if(visualMoney(amount).length>12)14.sp else 18.sp,lineHeight=24.sp,fontWeight=FontWeight.SemiBold)}
}
