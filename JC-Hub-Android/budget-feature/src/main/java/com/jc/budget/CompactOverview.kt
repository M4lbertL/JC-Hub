package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*

@Composable internal fun OverviewDisclosure(title:String,content:@Composable ColumnScope.()->Unit){
 var expanded by rememberSaveable(title){mutableStateOf(false)}
 val c=LocalBudget.current
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{expanded=!expanded}.semantics{contentDescription=title;stateDescription=if(expanded)"Expanded"else"Collapsed"},verticalAlignment=Alignment.CenterVertically){
   Text(title,Modifier.weight(1f),color=c.text,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
   Text(if(expanded)"⌃"else"⌄",color=c.cyan,modifier=Modifier.padding(horizontal=8.dp))
  }
  if(expanded)content()
 }
}
@Composable internal fun CompactAccountSummary(s:BState,open:()->Unit){
 val c=LocalBudget.current;val currency=s.settings.currency
 val accounts=s.accounts.filter{!it.hidden&&it.currency==currency}
 val cash=accounts.filter{it.type!="credit"}.sumOf{s.recorded(it)}
 val debt=accounts.filter{it.type=="credit"}.sumOf{s.recorded(it)}
 ArcticPanel(Modifier.fillMaxWidth().semantics{contentDescription="Compact account overview"}){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Net money",color=c.muted,fontSize=12.sp);Text(bmoney(cash-debt,currency),color=c.text,fontSize=22.sp,fontWeight=FontWeight.Bold)}
   TextButton(onClick=open){Text("Accounts ›",fontSize=12.sp)}
  }
  Text("Cash ${visualMoney(cash)} · Credit owed ${visualMoney(debt)}",color=c.muted,fontSize=12.sp)
 }
}
@Composable internal fun CompactManagerLinks(financing:()->Unit,subscriptions:()->Unit){
 val c=LocalBudget.current
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  listOf("Financing" to financing,"Subscriptions" to subscriptions).forEach{(title,action)->
   OutlinedButton(onClick=action,modifier=Modifier.weight(1f).heightIn(min=48.dp).semantics{contentDescription="Open overview ${title.lowercase()}"},contentPadding=PaddingValues(horizontal=6.dp,vertical=4.dp)){Text("$title ›",fontSize=12.sp,color=c.cyan)}
  }
 }
}

@Composable internal fun CompactBankTotals(s:BState){
 val c=LocalBudget.current
 s.accounts.map{it.currency}.distinct().forEach{currency->
  val rows=s.accounts.filter{it.currency==currency}
  val cash=rows.filter{it.type!="credit"}.sumOf{s.recorded(it)}
  val owed=rows.filter{it.type=="credit"}.sumOf{s.recorded(it)}
  ArcticPanel(Modifier.fillMaxWidth()){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("Net balance · $currency",Modifier.weight(1f),color=c.muted,fontSize=12.sp,lineHeight=16.sp)
    Text(visualMoney(cash-owed),color=c.text,fontSize=18.sp,lineHeight=24.sp,fontWeight=FontWeight.SemiBold)
   }
   Text("Cash ${visualMoney(cash)} · Credit owed ${visualMoney(owed)}",color=c.muted,fontSize=12.sp,lineHeight=16.sp)
   OverviewDisclosure("Balance details · $currency"){ArcticAccountsSummary(s,rows)}
  }
 }
}
