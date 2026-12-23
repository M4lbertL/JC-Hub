package com.jc.budget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.ui.text.font.FontWeight
import com.jc.hub.data.*

@Composable internal fun ProtectedBudgetSheet(title:String,busy:Boolean,error:String?,close:()->Unit,scrollState:ScrollState,footer:(@Composable ()->Unit)?,content:@Composable ColumnScope.()->Unit){
    val c=LocalBudget.current
    Dialog(onDismissRequest={},properties=DialogProperties(dismissOnBackPress=false,dismissOnClickOutside=false,usePlatformDefaultWidth=false,securePolicy=SecureFlagPolicy.Inherit)){
        BackHandler{if(!busy)close()}
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
            Column(Modifier.fillMaxWidth().fillMaxHeight(.94f).clip(RoundedCornerShape(topStart=24.dp,topEnd=24.dp)).background(c.panel).padding(horizontal=16.dp).padding(top=10.dp,bottom=16.dp)){
                Box(Modifier.align(Alignment.CenterHorizontally).width(34.dp).height(3.dp).background(c.cyan,RoundedCornerShape(3.dp)))
                Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=6.dp)){
                    Text(title,Modifier.weight(1f),color=c.text,fontSize=21.sp,fontWeight=FontWeight.Bold)
                    TextButton(onClick=close,enabled=!busy){Text("Close")}
                }
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let{Text(it,color=c.red)}
                Box(Modifier.weight(1f)){
                    Column(Modifier.fillMaxSize().then(if(busy)Modifier.clearAndSetSemantics{}else Modifier).verticalScroll(scrollState).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
                    if(busy)Box(Modifier.fillMaxSize().pointerInput(Unit){awaitPointerEventScope{while(true){val event=awaitPointerEvent();event.changes.forEach{it.consume()}}}})
                }
                footer?.invoke()
            }
        }
    }
}

@Composable internal fun SavedDraftsPanel(drafts:List<BudgetDraft>,state:BState,resume:(BudgetDraft)->Unit,discard:(BudgetDraft)->Unit){
    var deleting by remember{mutableStateOf<BudgetDraft?>(null)}
    BText("Unfinished work is saved on this phone. Drafts do not change balances or spending until you save or import.",muted=true)
    if(drafts.isEmpty())BText("No unfinished drafts.",muted=true)
    drafts.forEach{d->
        ArcticPanel(Modifier.fillMaxWidth()){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                ArcticIcon(if(d.kind=="scan")R.drawable.arctic_icon_bank else R.drawable.arctic_icon_receipt,Modifier.size(42.dp))
                Column(Modifier.weight(1f)){
                    BText(if(d.kind=="scan")"Screenshot review"else d.title)
                    BText(state.accounts.firstOrNull{it.id==d.account}?.name?:"Choose an account",muted=true)
                    if(d.kind=="scan")BText("${d.data.optJSONArray("rows")?.length()?:0} extracted rows · ${d.data.optJSONArray("images")?.length()?:0} screenshots",muted=true)
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                BAction("Resume draft",Modifier.weight(1f),primary=true){resume(d)}
                TextButton(onClick={deleting=d}){Text("Discard",color=LocalBudget.current.red)}
            }
        }
    }
    deleting?.let{d->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Discard this draft?")},text={Text("This permanently deletes this unfinished draft and its temporary screenshots. Saved ledger transactions are kept.")},
            confirmButton={TextButton(onClick={discard(d);deleting=null}){Text("Discard draft",color=LocalBudget.current.red)}},
            dismissButton={TextButton(onClick={deleting=null}){Text("Keep draft")}})
    }
}
