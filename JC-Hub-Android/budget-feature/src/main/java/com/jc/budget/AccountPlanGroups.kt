package com.jc.budget

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*

@Stable internal class AccountGroupCollapseState(private val prefs:android.content.SharedPreferences,private val key:String,default:Boolean){
 private var collapsed by mutableStateOf(prefs.getBoolean(key,default))
 var value:Boolean
  get()=collapsed
  set(next){collapsed=next;prefs.edit().putBoolean(key,next).apply()}
}
@Composable internal fun rememberAccountGroupCollapsed(key:String,default:Boolean=true):AccountGroupCollapseState{
 val context=LocalContext.current
 val prefs=remember{context.getSharedPreferences("budget-account-groups",0)}
 return remember(key){AccountGroupCollapseState(prefs,key,default)}
}
@Composable internal fun AccountGroupChevron(collapsed:Boolean){
 val c=LocalBudget.current
 val angle by animateFloatAsState(if(collapsed)-90f else 0f,animationSpec=if(c.motion)tween(180)else snap(),label="Account group expansion")
 Canvas(Modifier.size(18.dp).graphicsLayer{rotationZ=angle}){drawLine(c.muted,Offset(size.width*.2f,size.height*.35f),Offset(size.width*.5f,size.height*.65f),2.dp.toPx());drawLine(c.muted,Offset(size.width*.5f,size.height*.65f),Offset(size.width*.8f,size.height*.35f),2.dp.toPx())}
}
@Composable internal fun AccountGroupBody(expanded:Boolean,content:@Composable ()->Unit){
 val motion=LocalBudget.current.motion
 AnimatedVisibility(expanded,enter=if(motion)expandVertically()+fadeIn()else EnterTransition.None,exit=if(motion)shrinkVertically()+fadeOut()else ExitTransition.None){Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){content()}}
}
@Composable internal fun AccountFinanceGroup(s:BState,a:BFinanceAccount?,onPlan:(String)->Unit,onAddPlan:(String)->Unit,onEditProvider:(String)->Unit){
 val plans=s.financing.filter{it.financeAccount==a?.id.orEmpty()}
 val label=a?.let(::financeAccountLabel)?:"Unassigned plans"
 val collapsed=rememberAccountGroupCollapsed(if(a==null)"finance:unassigned"else"finance:provider:${a.id}")
 val colors=LocalBudget.current
 val surface=if(colors.orbit)Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(colors.panel,colors.bg))).border(1.dp,colors.cyan.copy(alpha=.20f),RoundedCornerShape(18.dp)).padding(horizontal=12.dp)else Modifier.fillMaxWidth()
 BCard(surface){
  Row(Modifier.fillMaxWidth().clickable(role=Role.Button){collapsed.value=!collapsed.value}.semantics{contentDescription="${if(collapsed.value)"Expand"else"Collapse"} financing $label";stateDescription=if(collapsed.value)"Collapsed"else"Expanded"}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
   ArcticIcon(R.drawable.category_icon_financing,Modifier.size(42.dp))
   Column(Modifier.weight(1f)){Text(label,color=colors.text,fontSize=18.sp,fontWeight=FontWeight.SemiBold);BText("${plans.size} ${if(plans.size==1)"plan"else"plans"}",muted=true)}
   Column(horizontalAlignment=Alignment.End){plans.map{it.currency}.distinct().forEach{currency->Text(bmoney(s.financeSummary(plans,currency).remaining,currency),color=colors.cyan,fontSize=14.sp,fontWeight=FontWeight.Bold)};Text("remaining",color=colors.muted,fontSize=10.sp)}
   AccountGroupChevron(collapsed.value)
  }
  AccountGroupBody(!collapsed.value){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    TextButton(onClick={onAddPlan(a?.id.orEmpty())},modifier=Modifier.semantics{contentDescription="Add plan under $label"}){Text("+ Add plan")}
    Spacer(Modifier.weight(1f))
    if(a!=null)TextButton(onClick={onEditProvider(a.id)},modifier=Modifier.semantics{contentDescription="Edit financing provider $label"}){BIcon(13,18.dp);Text("Edit provider",fontSize=12.sp)}
   }
   if(plans.isEmpty())BText("No plans yet. Add each financed purchase separately.",muted=true)
   plans.forEach{p->
    val paid=s.financePaid(p);val next=p.schedule().firstOrNull{s.financeOutstanding(p,it)>0}
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.top.copy(alpha=.32f)).clickable{onPlan(p.id)}.semantics{contentDescription="Open financing plan ${p.name}"}.padding(horizontal=8.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     ArcticIcon(R.drawable.arctic_icon_credit,Modifier.size(40.dp))
     Column(Modifier.weight(1f)){Text(p.name,color=colors.text,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);BText(financeCycleLabel(p.cycle),muted=true);if(next!=null)Text("Next ${next.date}",color=colors.muted,fontSize=11.sp)else Text("Fully paid",color=colors.mint,fontSize=11.sp)}
     Column(horizontalAlignment=Alignment.End){Text(plain(maxOf(0,p.total-paid)),color=colors.cyan,fontSize=16.sp,fontWeight=FontWeight.Bold);Text("${p.currency} remaining",color=colors.muted,fontSize=10.sp)}
    }
   }
  }
  if(!colors.orbit)BDivider()
 }
}
@Composable internal fun AccountSubscriptionRow(sub:BSubscription,onOpen:(String)->Unit){
 val colors=LocalBudget.current
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.top.copy(alpha=.32f)).clickable{onOpen(sub.id)}.semantics{contentDescription="Open account subscription ${sub.name}"}.padding(horizontal=10.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
  ArcticIcon(R.drawable.category_icon_subscriptions,Modifier.size(42.dp))
  Column(Modifier.weight(1f)){Text(sub.name,color=colors.text,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);BText("${sub.status.replaceFirstChar{it.uppercase()}} · ${subscriptionCycleLabel(sub.cycle)}",muted=true);if(sub.annualFee>0)Text("Annual fee ${bmoney(sub.annualFee,sub.currency)}",color=colors.muted,fontSize=11.sp)}
  Column(horizontalAlignment=Alignment.End){Text(plain(sub.amount),color=colors.cyan,fontSize=16.sp,fontWeight=FontWeight.Bold);Text(sub.currency,color=colors.muted,fontSize=11.sp)}
 }
}
