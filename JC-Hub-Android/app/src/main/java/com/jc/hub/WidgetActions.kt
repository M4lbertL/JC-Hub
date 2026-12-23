package com.jc.hub

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.*
import com.jc.hub.data.BAccount

internal fun budgetActionRoute(action:String,account:String="")="budget:action:$action:${Uri.encode(account)}"
internal fun budgetWidgetAction(route:String):Pair<String,String>?{
 val p=route.split(":",limit=4);if(p.size<3||p[0]!="budget"||p[1]!="action"||p[2] !in listOf("expense","income","scan"))return null
 val account=Uri.decode(p.getOrElse(3){""});if(account.length>160)return null;return p[2] to account
}
internal fun widgetAccountLabel(a:BAccount)=listOf(a.name,a.last4.takeIf{it.isNotBlank()}?.let{"••$it"},a.bank).filterNotNull().filter{it.isNotBlank()}.joinToString(" · ")
@Composable internal fun WidgetAccountChoice(value:String,accounts:List<BAccount>,onChange:(String)->Unit){
 var expanded by remember{mutableStateOf(false)}
 Column{OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth().semantics{contentDescription="Choose widget account"}){Text(accounts.firstOrNull{it.id==value}?.let(::widgetAccountLabel)?:if(value.isBlank())"Choose when adding / all accounts"else"Choose an existing account",maxLines=2,overflow=TextOverflow.Ellipsis)}
 DropdownMenu(expanded,{expanded=false}){
  DropdownMenuItem(text={Text("Choose when adding / all accounts")},onClick={expanded=false;onChange("")})
  accounts.forEach{a->DropdownMenuItem(text={Text(widgetAccountLabel(a))},onClick={expanded=false;onChange(a.id)})}
 }}
}
@Composable internal fun BudgetWidgetActions(panel:Panel,onOpen:(String)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
 TextButton(onClick={onOpen(budgetActionRoute("expense",panel.account))},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=4.dp)){Text("Add",fontSize=12.sp,maxLines=1)}
 TextButton(onClick={onOpen(budgetActionRoute("scan",panel.account))},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=4.dp)){Text("Import",fontSize=12.sp,maxLines=1)}
}}
@Composable internal fun AccountActionWidget(panel:Panel,data:DashboardData,modifier:Modifier,onOpen:(String)->Unit){
 val c=LocalHome.current
 WidgetTile(modifier){Text("Account quick actions",color=c.text,style=MaterialTheme.typography.titleSmall)
 Text(data.budget?.accounts?.firstOrNull{it.id==panel.account}?.let(::widgetAccountLabel)?:"Choose a card when adding",color=c.muted,fontSize=12.sp,maxLines=2)
 if(panel.size!="wide")BudgetWidgetActions(panel,onOpen)else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){listOf("expense" to "Expense","income" to "Income","scan" to "Import").forEach{(action,label)->TextButton(onClick={onOpen(budgetActionRoute(action,panel.account))},modifier=Modifier.weight(1f).semantics{contentDescription="Account widget $action"},contentPadding=PaddingValues(horizontal=4.dp)){Text(label,fontSize=12.sp,maxLines=1)}}}
 }
}
@Composable internal fun VaultActionWidget(panel:Panel,modifier:Modifier,onOpen:(String)->Unit){val c=LocalHome.current
 WidgetTile(modifier){Text("Password shortcuts",color=c.text,style=MaterialTheme.typography.titleSmall);Text("Unlock Vault to save or view logins",color=c.muted,fontSize=12.sp)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
  listOf("add" to if(panel.size=="wide")"Add password"else"Add","search" to "Search").forEach{(action,label)->TextButton(onClick={onOpen("passwords:$action")},contentPadding=PaddingValues(horizontal=4.dp),modifier=Modifier.weight(1f).semantics{contentDescription="Vault widget $action"}){Text(label,fontSize=12.sp,maxLines=1)}}
  if(panel.size=="wide")TextButton(onClick={onOpen("passwords:generator")},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=4.dp)){Text("Generate",fontSize=12.sp,maxLines=1)}
 }
 }
}
