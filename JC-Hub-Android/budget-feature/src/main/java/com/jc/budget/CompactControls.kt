package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** A labelled accessible filter, without repeating a visible field label above each choice. */
@Composable internal fun CompactChoice(label:String,value:String,options:List<Pair<String,String>>,modifier:Modifier=Modifier,onChoose:(String)->Unit){
 var expanded by remember{mutableStateOf(false)};val c=LocalBudget.current
 Box(modifier){
  Surface(onClick={expanded=true},shape=RoundedCornerShape(8.dp),color=c.cyan.copy(alpha=.08f),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics{contentDescription=label;stateDescription=options.firstOrNull{it.first==value}?.second.orEmpty()}){
   Row(Modifier.padding(horizontal=6.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
    Text(options.firstOrNull{it.first==value}?.second?:"Choose",Modifier.weight(1f),color=c.cyan,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    Text("⌄",color=c.muted,fontSize=12.sp)
   }
  }
  DropdownMenu(expanded,{expanded=false}){options.forEach{(id,title)->DropdownMenuItem(text={Text(title)},onClick={expanded=false;onChoose(id)})}}
 }
}
@Composable internal fun CompactHeading(title:String,action:String?=null,onAction:()->Unit={}){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),color=LocalBudget.current.text,fontSize=15.sp,fontWeight=FontWeight.SemiBold);if(action!=null)TextButton(onClick=onAction,contentPadding=PaddingValues(horizontal=6.dp)){Text(action,fontSize=12.sp)}}
}
