package com.jc.hub

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import com.jc.hub.ui.ProSymbol
import com.jc.hub.ui.ProfessionalIcon
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal val orbitWidgetTypes=setOf("budget_week","budget_month","budget_upcoming","vault_frequent")
@Composable internal fun WidgetTile(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
 val c=LocalHome.current
 Column(modifier.clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(c.raised,c.card))).border(1.dp,c.accent.copy(alpha=.22f),RoundedCornerShape(16.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=content)
}
@Composable private fun OrbitLink(label:String,action:()->Unit){
 TextButton(onClick=action,contentPadding=PaddingValues(horizontal=4.dp),modifier=Modifier.heightIn(min=44.dp)){Text(label,maxLines=1,overflow=TextOverflow.Ellipsis)}
}
@Composable internal fun OrbitWidgetCard(panel:Panel,data:DashboardData,modifier:Modifier,onOpen:(String)->Unit){
 val c=LocalHome.current;val compact=panel.size=="compact";val half=panel.size=="half"
 if(compact){
  WidgetTile(modifier){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Text(widgetCatalog.first{it.type==panel.type}.title,Modifier.weight(1f),color=c.text,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=2)
   when(panel.type){
    "vault_frequent"->{val rows=data.vaultShortcuts.take(2);if(rows.isEmpty())OrbitLink("Unlock"){onOpen("passwords:search")}else rows.forEach{login->TextButton(onClick={onOpen("passwords:entry:${login.id}")},modifier=Modifier.widthIn(max=85.dp)){Text(login.title,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=12.sp)}}}
    else->{val state=data.budget;if(state==null)OrbitLink("Open"){onOpen("budget")}else{
     val account=state.accounts.firstOrNull{it.id==panel.account};val currency=account?.currency?:state.settings.currency
     val value=if(panel.type=="budget_upcoming")hubUpcomingPayments(state,currency).firstOrNull()?.amount else hubRecordedSpending(state,paymentWindow(if(panel.type=="budget_week")"week"else"month"),currency,panel.account)
     TextButton(onClick={onOpen(if(panel.type=="budget_upcoming")"budget:action:calendar"else"budget")}){Text(if(panel.hideBalances)"••••"else value?.let{bmoney(it,currency)}?:"No payments",maxLines=1,fontSize=16.sp)}
    }}
   }
  }}
  return
 }
 WidgetTile(modifier.clickable{onOpen(if(panel.type=="vault_frequent")"passwords:search"else if(panel.type=="budget_upcoming")"budget:action:calendar"else"budget")}){
  val title=widgetCatalog.first{it.type==panel.type}.title
  Text(title,color=c.text,fontSize=if(half)14.sp else 17.sp,fontWeight=FontWeight.SemiBold)
  if(panel.type=="vault_frequent"){
   val rows=data.vaultShortcuts.take(if(half||compact)2 else 4)
   if(rows.isEmpty())OrbitLink("Unlock Vault to refresh"){onOpen("passwords:search")}
   else rows.chunked(if(half)1 else 2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    pair.forEach{login->Row(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(10.dp)).background(c.accent.copy(alpha=.06f)).clickable{onOpen("passwords:entry:${login.id}")}.padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
     Box(Modifier.size(24.dp).background(c.accent.copy(alpha=.10f),CircleShape),contentAlignment=Alignment.Center){Text(login.title.take(1).uppercase(),color=c.accent,fontSize=13.sp,fontWeight=FontWeight.Bold)}
     Text(login.title,color=c.text,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }}
    if(pair.size==1&&!half)Spacer(Modifier.weight(1f))
   }}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){OrbitLink("Add password"){onOpen("passwords:add")};OrbitLink("Search"){onOpen("passwords:search")}}
  }else{
   val state=data.budget
   if(state==null){Text("Open Budget to refresh this widget",color=c.muted);OrbitLink("Open Budget"){onOpen("budget")}}
   else{
    val account=state.accounts.firstOrNull{it.id==panel.account};val currency=account?.currency?:state.settings.currency
    fun amount(value:Long)=if(panel.hideBalances)"••••"else bmoney(value,currency)
    if(panel.account.isNotBlank()&&account==null){Text("Choose an existing account in Customize Home",color=c.muted)}
    else if(panel.type=="budget_upcoming"){
     val events=hubUpcomingPayments(state,currency)
     Text("Next 30 days · $currency",color=c.muted,fontSize=12.sp)
     if(events.isEmpty())Text("No scheduled payments",color=c.muted,fontSize=12.sp)
     else events.take(if(half)2 else 3).forEach{event->Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{onOpen("budget:action:calendar")},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
      Column(Modifier.weight(1f)){
       Text(event.title,color=c.text,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
       Text("${event.date.substring(5)} · ${event.source}",color=c.muted,fontSize=11.sp)
      }
      Text(amount(event.amount),color=c.accent,fontSize=13.sp,maxLines=1)
     }}
     Text("Scheduled ${amount(events.sumOf{it.amount})} · forecasts",color=c.muted,fontSize=11.sp)
    }else{
     val today=LocalDate.now();val window=paymentWindow(if(panel.type=="budget_week")"week"else"month",today)
     val value=hubRecordedSpending(state,window,currency,panel.account,today)
     val days=ChronoUnit.DAYS.between(window.from,window.through).toInt()+1
     val elapsed=ChronoUnit.DAYS.between(window.from,today).toInt()+1
     val progress by animateFloatAsState((elapsed.toFloat()/days).coerceIn(0f,1f),tween(400),label="Calendar arc")
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
      Canvas(Modifier.size(if(half)30.dp else 38.dp)){
       val stroke=Stroke(3.dp.toPx(),cap=StrokeCap.Round);val inset=3.dp.toPx();val extent=Size(size.width-inset*2,size.height-inset*2)
       drawArc(c.muted.copy(alpha=.18f),-90f,360f,false,Offset(inset,inset),extent,style=stroke)
       drawArc(c.accent,-90f,360f*progress,false,Offset(inset,inset),extent,style=stroke)
      }
      Text(amount(value),color=c.text,fontSize=if(half)18.sp else 22.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
     }
     Text("${window.from.monthValue}/${window.from.dayOfMonth} – ${window.through.monthValue}/${window.through.dayOfMonth} · posted",color=c.muted,fontSize=11.sp)
    }
   }
  }
 }
}
@Composable internal fun OrbitQuickDock(installed:Set<String>,onOpen:(String)->Unit,widgetSize:String="wide",onExpand:()->Unit){
 val c=LocalHome.current
 val actions=listOf(Triple("Expense",ProSymbol.PLUS,"budget:action:expense"),Triple("Income",ProSymbol.COINS,"budget:action:income"),Triple("Scan",ProSymbol.SCAN,"budget:action:scan"),Triple("Vault",ProSymbol.LOCK,"passwords:search"))
 WidgetTile(Modifier.fillMaxWidth()){
  if(widgetSize=="compact")Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   TextButton(onClick=onExpand,modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text("Quick Tools",color=c.text,fontWeight=FontWeight.Bold,fontSize=13.sp)}
   OrbitLink("Expense"){if("budget" in installed)onOpen("budget:action:expense")else onExpand()}
   OrbitLink("Vault"){if("passwords" in installed)onOpen("passwords:search")else onExpand()}
  }else{
   if(widgetSize=="half")TextButton(onClick=onExpand,contentPadding=PaddingValues(0.dp)){Text("Quick Tools",color=c.text,fontWeight=FontWeight.SemiBold,fontSize=13.sp)}
   actions.chunked(if(widgetSize=="half")2 else 4).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
    row.forEach{(title,symbol,route)->Column(Modifier.weight(1f).heightIn(min=56.dp).clip(RoundedCornerShape(10.dp)).clickable{if(route.substringBefore(":") in installed)onOpen(route)else onExpand()}.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
     ProfessionalIcon(symbol,20.dp,if(route.substringBefore(":") in installed)c.accent else c.muted);Text(title,color=c.text,fontSize=11.sp,maxLines=1)
    }}
    if(widgetSize=="wide")Column(Modifier.weight(1f).heightIn(min=56.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick=onExpand).padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
     ProfessionalIcon(ProSymbol.MORE,20.dp,c.accent);Text("Quick Tools",color=c.text,fontSize=10.sp,maxLines=1)
    }
   }}
  }
 }
}
