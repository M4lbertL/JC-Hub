package com.jc.budget

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import kotlin.math.roundToInt

@Composable internal fun transactionColor(kind:String):Color=when(kind){"expense"->LocalBudget.current.red;"income","refund","interest"->LocalBudget.current.mint;"transfer","payment"->LocalBudget.current.cyan;else->LocalBudget.current.muted}

@Composable internal fun AccountTotals(state:BState,accounts:List<BAccount>){
 accounts.map{it.currency}.distinct().forEach{currency->
  val rows=accounts.filter{it.currency==currency};val available=rows.filter{it.type!="credit"}.sumOf{state.recorded(it)};val owed=rows.filter{it.type=="credit"}.sumOf{state.recorded(it)}
  BCard(Modifier.fillMaxWidth()){
   BText("Accounts · $currency",muted=true)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf(Triple("Net",plain(available-owed),if(available-owed<0)LocalBudget.current.red else LocalBudget.current.cyan),Triple("Available",plain(available),LocalBudget.current.cyan),Triple("Credit owed",plain(owed),LocalBudget.current.red),Triple("Accounts",rows.size.toString(),LocalBudget.current.cyan)).forEach{(label,value,color)->Column(Modifier.weight(1f)){Text(label,color=LocalBudget.current.muted,fontSize=10.sp);Text(value,color=color,fontSize=13.sp,fontWeight=FontWeight.Bold)}}
   }
  }
  BDivider()
 }
}

@Composable internal fun BankAccountGroup(group:BBankGroup,state:BState,onOpen:(String)->Unit,onScan:(String)->Unit,onOrder:((List<String>)->Unit)?=null){
 val c=LocalContext.current;val prefs=remember{c.getSharedPreferences("budget-bank-groups",0)}
 var collapsed by remember(group.key){mutableStateOf(prefs.getBoolean(group.key,false))}
 var order by remember(group.accounts.map{it.id}){mutableStateOf(group.accounts.map{it.id})}
 var dragging by remember{mutableStateOf<String?>(null)};var dragDelta by remember{mutableFloatStateOf(0f)}
 val orbit=LocalBudget.current.orbit;val rowHeight=(60*LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
 val rowPx=with(LocalDensity.current){rowHeight.toPx()};val currentOrder by rememberUpdatedState(order);val reorder by rememberUpdatedState(onOrder)
 val angle by animateFloatAsState(if(collapsed)-90f else 0f,label="Bank expansion")
 val surface=if(orbit)Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(LocalBudget.current.panel,LocalBudget.current.bg))).border(1.dp,LocalBudget.current.cyan.copy(alpha=.20f),RoundedCornerShape(18.dp)).padding(horizontal=12.dp)else Modifier.fillMaxWidth()
 BCard(surface){
  Row(Modifier.fillMaxWidth().clickable(role=Role.Button){collapsed=!collapsed;prefs.edit().putBoolean(group.key,collapsed).apply()}.semantics{contentDescription="${if(collapsed)"Expand"else"Collapse"} ${group.name} accounts";stateDescription=if(collapsed)"Collapsed"else"Expanded"}.heightIn(min=48.dp).padding(vertical=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
   if(LocalBudget.current.orbit)ArcticIcon(R.drawable.arctic_icon_bank,Modifier.size(28.dp))else BIcon(0,28.dp)
   Column(Modifier.weight(1f)){Text(group.name,color=LocalBudget.current.text,fontSize=15.sp,fontWeight=FontWeight.SemiBold);BText("${group.accounts.size} ${if(group.accounts.size==1)"account"else"accounts"}",muted=true)}
   Column(horizontalAlignment=Alignment.End){group.accounts.map{it.currency}.distinct().forEach{currency->val net=bankNet(state,group.accounts,currency);Text(bmoney(net,currency),color=if(net<0)LocalBudget.current.red else LocalBudget.current.cyan,fontWeight=FontWeight.Bold,fontSize=14.sp)}}
   val color=LocalBudget.current.muted
   Canvas(Modifier.size(18.dp).graphicsLayer{rotationZ=angle}){drawLine(color,Offset(size.width*.2f,size.height*.35f),Offset(size.width*.5f,size.height*.65f),2.dp.toPx());drawLine(color,Offset(size.width*.5f,size.height*.65f),Offset(size.width*.8f,size.height*.35f),2.dp.toPx())}
  }
  AnimatedVisibility(!collapsed){
   Box(Modifier.fillMaxWidth().height(rowHeight*order.size)){
    order.forEachIndexed{index,id->key(id){
     val a=group.accounts.first{it.id==id}
     val y by animateFloatAsState(index*rowPx,label="Account position")
     Row(Modifier.fillMaxWidth().offset{IntOffset(0,(if(dragging==id)index*rowPx+dragDelta else y).roundToInt())}.height(rowHeight).zIndex(if(dragging==id)1f else 0f)
      .then(if(onOrder!=null)Modifier.pointerInput(id,rowPx){detectDragGesturesAfterLongPress(onDragStart={dragging=id;dragDelta=0f},onDragCancel={dragging=null;dragDelta=0f;order=group.accounts.map{it.id}},onDragEnd={reorder?.invoke(currentOrder);dragging=null;dragDelta=0f}){change,delta->change.consume();dragDelta+=delta.y;val from=currentOrder.indexOf(id);val to=when{dragDelta>rowPx*.55f->from+1;dragDelta< -rowPx*.55f->from-1;else->from};if(to in currentOrder.indices&&to!=from){order=currentOrder.toMutableList().apply{add(to,removeAt(from))};dragDelta-=(to-from)*rowPx}}}else Modifier)
      .clickable{onOpen(id)}.then(if(orbit)Modifier.clip(RoundedCornerShape(12.dp)).background(LocalBudget.current.top.copy(alpha=.32f)).padding(horizontal=7.dp)else Modifier).padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
      if(LocalBudget.current.orbit||a.iconStyle!="auto")ArcticIcon(accountIcon(a),Modifier.size(28.dp))else BIcon(if(a.type=="credit")1 else if(a.type=="savings")2 else 0,25.dp)
      Column(Modifier.weight(1f)){Text(a.name,color=LocalBudget.current.text,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1);BText("${a.type.replaceFirstChar{it.uppercase()}}${if(a.hidden)" · hidden"else""}${if(a.last4.isBlank())""else" · ••${a.last4}"}",muted=true)}
      Column(horizontalAlignment=Alignment.End){Text(plain(state.recorded(a)),color=if(a.type=="credit"||state.recorded(a)<0)LocalBudget.current.red else LocalBudget.current.cyan,fontSize=14.sp,fontWeight=FontWeight.Bold);Text(if(a.type=="credit")"${a.currency} owed"else a.currency,color=LocalBudget.current.muted,fontSize=11.sp)}
      IconButton(onClick={onScan(id)},modifier=Modifier.size(48.dp).semantics{contentDescription="Scan ${a.name}"}){BIcon(3,20.dp)}
     }
    }}
   }
  }
  if(!orbit)BDivider()
 }
}
