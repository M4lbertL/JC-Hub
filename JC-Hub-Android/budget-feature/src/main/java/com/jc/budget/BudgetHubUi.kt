package com.jc.budget

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import com.jc.hub.data.*
import org.json.JSONObject
import java.io.File

/** Shared add UI; Hub submits this request to Budget rather than saving its own ledger. */
@Composable fun HubTransactionForm(state:BState,account:String,kind:String,draft:String,onSave:(JSONObject)->Unit){
 BudgetTheme(state.settings){Column{
  BText("Hub adds new entries only",muted=true)
  EntryForm(state,preferred=account,initialKind=kind,draftKey=draft,showAccountSummary=true,onConfirmedRepeat={onSave(JSONObject().put("operation","transaction").put("tx",draftTx(it.copy(source="JC Hub"))).put("repeat",true))}){onSave(JSONObject().put("operation","transaction").put("tx",draftTx(it.copy(source="JC Hub"))))}
 }}
}
data class HubScanRequest(val document:JSONObject,val images:List<File>)
@Composable fun HubScreenshotForm(state:BState,account:String,draft:String,busy:Boolean,onWorking:(Boolean)->Unit,newBatch:()->Unit,onSave:(HubScanRequest)->Unit){
 BudgetTheme(state.settings){Column{
  BText("Hub adds new entries only",muted=true)
  ScannerFlow(state,account,draftKey=draft,onWorking=onWorking,newBatch=newBatch,importBusy=busy,addOnly=true,showAccountSummary=true){s->onSave(HubScanRequest(JSONObject().put("operation","scan").put("account",s.account).put("rows",draftRows(s.rows)).put("saveBalance",false),s.images))}
 }}
}
fun completeHubBudgetDraft(context:android.content.Context,key:String,document:JSONObject){
 val drafts=BudgetDraftStore(context)
 if(document.optString("operation")=="scan")drafts.completeScanImport(key,draftRows(document.getJSONArray("rows")).map{it.tx.id}.toSet())else drafts.delete(key)
}
fun hubBudgetDrafts(context:android.content.Context,action:String,account:String):List<Pair<String,String>> = BudgetDraftStore(context).list().filter{it.id.startsWith("hub-$action-$account-")}.map{it.id to (it.title+" · "+java.time.Instant.ofEpochMilli(it.updated).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().toString().replace('T',' ').take(16))}

@Composable internal fun HubTargetSummary(account:BAccount?){account?.let{BText("Adding to: "+listOf(it.name,it.last4.takeIf{it.isNotBlank()}?.let{digits->"••$digits"},it.bank).filterNotNull().filter{it.isNotBlank()}.joinToString(" · "),muted=true)}}
