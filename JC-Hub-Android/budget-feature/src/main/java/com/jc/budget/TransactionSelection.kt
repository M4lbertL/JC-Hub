package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.jc.hub.data.*

/** Selection belongs to one visible account or filtered list, never the entire ledger. */
internal class TransactionSelection {
 var scope by mutableStateOf("");private set
 var ids by mutableStateOf<Set<String>>(emptySet());private set
 var candidates by mutableStateOf<Set<String>>(emptySet());private set
 val active get()=scope.isNotEmpty()
 fun start(listScope:String,id:String,rows:List<BTx>){scope=listScope;candidates=rows.map{it.id}.toSet();ids=setOf(id).intersect(candidates)}
 fun sync(rows:List<BTx>){candidates=rows.map{it.id}.toSet();ids=ids.intersect(candidates)}
 fun toggle(id:String){if(id in candidates)ids=if(id in ids)ids-id else ids+id}
 fun all(){ids=candidates.toSet()}
 fun none(){ids=emptySet()}
 fun exit(){scope="";ids=emptySet();candidates=emptySet()}
}

@Composable internal fun TransactionSelectionBar(selection:TransactionSelection,busy:Boolean,delete:()->Unit){
 val c=LocalBudget.current
 Surface(color=c.panel,shadowElevation=0.dp){Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("${selection.ids.size} selected",Modifier.weight(1f),color=c.text);TextButton(onClick={selection.exit()},enabled=!busy){BIcon(14,18.dp);Text("Done")}}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   TextButton(onClick={selection.all()},enabled=!busy&&selection.ids!=selection.candidates){Text("Select all (${selection.candidates.size})")}
   TextButton(onClick={selection.none()},enabled=!busy&&selection.ids.isNotEmpty()){Text("Deselect all")}
   TextButton(onClick=delete,enabled=!busy&&selection.ids.isNotEmpty()){Text("Delete (${selection.ids.size})",color=if(selection.ids.isNotEmpty())c.red else c.muted)}
  }
 }}
}

@Composable internal fun TransactionList(rows:List<BTx>,state:BState,listScope:String,selection:TransactionSelection,busy:Boolean=false,open:(BTx)->Unit){
 val selecting=selection.scope==listScope
 var shown by remember(listScope){mutableIntStateOf(50)}
 SideEffect{if(selecting)selection.sync(rows)}
 Column(verticalArrangement=Arrangement.spacedBy(0.dp)){
 rows.take(shown).forEachIndexed{index,t->key(t.id){
  if(index==0||rows[index-1].date!=t.date){
   Text(java.time.LocalDate.parse(t.date).format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")),color=LocalBudget.current.muted,modifier=Modifier.fillMaxWidth().padding(top=6.dp,bottom=2.dp),fontSize=12.sp,lineHeight=16.sp)
  }
  TransactionCard(t,state,selecting,t.id in selection.ids,!busy,
   onSelect={selection.toggle(t.id)},onLongPress={selection.start(listScope,t.id,rows)},open={open(t)})
 }}
 if(rows.size>shown)TextButton(onClick={shown+=50},enabled=!busy){Text("Show more transactions (${rows.size-shown} remaining)")}
 }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun TransactionCard(t:BTx,s:BState,selecting:Boolean=false,checked:Boolean=false,enabled:Boolean=true,onSelect:()->Unit={},onLongPress:()->Unit={},open:()->Unit){
 val colors=LocalBudget.current
 Box(Modifier.fillMaxWidth()){
  BCard(Modifier.fillMaxWidth().then(if(checked&&selecting)Modifier.background(colors.cyan.copy(alpha=.08f),RoundedCornerShape(10.dp))else Modifier)
   .combinedClickable(enabled=enabled,onLongClickLabel="Select transaction",onLongClick=onLongPress,onClick={if(selecting)onSelect()else open()})
   .semantics{contentDescription="Transaction ${t.id}";if(selecting)selected=checked}){
   Row(Modifier.heightIn(min=48.dp).padding(end=if(selecting)40.dp else 0.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    ArcticTransactionIcon(t,s,Modifier.size(28.dp))
    Column(Modifier.weight(1f)){Text(t.description,color=colors.text,fontSize=14.sp,lineHeight=18.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis);Text("${s.account(t.account).name} · ${t.category} · ${t.status}",color=colors.muted,fontSize=12.sp,lineHeight=16.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)}
    Text((if(t.kind=="expense")"−"else if(t.kind in listOf("income","refund","interest"))"+"else"")+plain(t.amount),color=transactionColor(t.kind))
   }
   BDivider()
  }
  if(selecting)Checkbox(checked,onCheckedChange={onSelect()},enabled=enabled,modifier=Modifier.align(Alignment.TopEnd).padding(top=4.dp,end=4.dp).semantics{contentDescription="Select transaction ${t.id}"})
 }
}
