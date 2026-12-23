package com.jc.budget

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jc.hub.data.*
import kotlinx.coroutines.*
import org.json.*
import java.io.*
import java.time.*

private fun readLimited(c:Context,uri:Uri,max:Int):ByteArray=c.contentResolver.openInputStream(uri).use{input->requireNotNull(input);val output=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0;while(true){val n=input.read(buffer);if(n<0)break;total+=n;require(total<=max){"Selected file is too large"};output.write(buffer,0,n)};output.toByteArray()}
@Composable internal fun CsvImportPanel(state:BState,rememberRule:((BRule)->Unit)?=null,save:(List<ReviewRow>)->Unit){
 val c=LocalContext.current;val scope=rememberCoroutineScope();var account by remember{mutableStateOf(state.accounts.firstOrNull()?.id.orEmpty())};var table by remember{mutableStateOf<List<List<String>>>(emptyList())};var mapping by remember{mutableStateOf(BudgetCsv.Mapping())};var rows by remember{mutableStateOf<List<ReviewRow>>(emptyList())};var step by remember{mutableIntStateOf(0)};var error by remember{mutableStateOf<String?>(null)};var loading by remember{mutableStateOf(false)};var confirmed by remember{mutableStateOf(false)}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){loading=true;scope.launch{try{val parsed=withContext(Dispatchers.IO){BudgetCsv.parse(String(readLimited(c,uri,10_000_000),Charsets.UTF_8).removePrefix("\uFEFF"))};require(parsed.size>1){"No transaction rows found"};table=parsed
 fun column(vararg names:String)=parsed.first().indexOfFirst{h->names.any{it.equals(h.trim(),true)}}
 mapping=BudgetCsv.Mapping(date=column("date","transaction date"),description=column("description","merchant","details"),amount=column("amount"),debit=column("debit","withdrawal","withdrawals"),credit=column("credit","deposit","deposits"),kind=column("kind","type"),category=column("category"),status=column("status"),to=column("to_account_id"),currency=column("currency"),notes=column("notes"),direction=column("direction"));step=1;error=null
 }catch(e:Exception){error=e.message}finally{loading=false}}}}
 error?.let{Text(it,color=LocalBudget.current.red)};if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
 BChoice("Import into account",account,state.accounts.map{it.id to "${it.name} · ${it.currency}"}){account=it;step=if(table.isEmpty())0 else 1}
 if(step==0){BText("Import a bank CSV export. Full app backups use Restore backup instead.",muted=true);BAction("Choose transaction CSV",icon=8,enabled=account.isNotBlank()&&!loading){picker.launch(arrayOf("text/*","application/vnd.ms-excel","application/csv","application/octet-stream"))}}
 if(step==1){val options=listOf(-1 to "Not used")+table.first().mapIndexed{i,h->i to h.take(60)};fun opts()=options.map{it.first.toString() to it.second}
  BText("Map columns",large=true);BText("Preview: ${table.getOrNull(1)?.joinToString(" · ")?.take(200)}",muted=true)
  BChoice("Date column",mapping.date.toString(),opts()){mapping=mapping.copy(date=it.toInt())};BChoice("Description column",mapping.description.toString(),opts()){mapping=mapping.copy(description=it.toInt())}
  BChoice("Signed amount column",mapping.amount.toString(),opts()){mapping=mapping.copy(amount=it.toInt(),debit=-1,credit=-1)}
  BChoice("Debit / money out column",mapping.debit.toString(),opts()){mapping=mapping.copy(debit=it.toInt())};BChoice("Credit / money in column",mapping.credit.toString(),opts()){mapping=mapping.copy(credit=it.toInt())}
  BChoice("Date format",mapping.format,listOf("yyyy-MM-dd","MMM d, yyyy","MMMM d, yyyy","MM/dd/yyyy","dd/MM/yyyy").map{it to it}){mapping=mapping.copy(format=it)}
  FormSave("Preview import"){require(mapping.date>=0&&mapping.description>=0&&(mapping.amount>=0||mapping.debit>=0||mapping.credit>=0)){"Map date, description and amount columns"};val raw=BudgetCsv.rows(table,mapping,state.account(account),state);rows=reviewRows(raw,account,state);step=2;confirmed=false}
 }
 if(step==2){BText("Review CSV import",large=true);BText("No changes saved. Matching transactions start unchecked. Select only verified separate purchases.",muted=true);ReviewRows(rows,state,onRemember=rememberRule){rows=it};ImportImpactPreview(rows.filter{it.selected&&it.issue.isEmpty()},state);BCheck("I confirm the selected account and amounts",confirmed,{confirmed=it});BAction("Import selected CSV rows",enabled=confirmed&&rows.any{it.selected&&it.issue.isEmpty()}){save(rows.filter{it.selected&&it.issue.isEmpty()})};TextButton(onClick={step=1}){Text("Change column mapping")}}
}

@Composable internal fun ExportPanel(state:BState){
 val c=LocalContext.current;val scope=rememberCoroutineScope();var mode by remember{mutableStateOf("backup")};var account by remember{mutableStateOf("")};var from by remember{mutableStateOf(LocalDate.now().withDayOfMonth(1).toString())};var to by remember{mutableStateOf(LocalDate.now().toString())};var password by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")};var images by remember{mutableStateOf(false)};var selection by remember{mutableStateOf(BackupSelection())};var busy by remember{mutableStateOf(false)};var message by remember{mutableStateOf<String?>(null)}
 var bytes by remember{mutableStateOf<ByteArray?>(null)}
 val writer=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null&&bytes!=null){busy=true;scope.launch{try{withContext(Dispatchers.IO){c.contentResolver.openOutputStream(uri,"wt").use{requireNotNull(it).write(bytes!!)}};message="Export saved to your selected location."}catch(e:Exception){message="Export failed: ${e.message}"}finally{bytes=null;password="";confirm="";busy=false}}}else{bytes=null;message="Export cancelled"}}
 BChoice("Export type",mode,listOf("backup" to "Encrypted full backup","csv" to "Transaction CSV")){mode=it};if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());message?.let{BText(it,muted=true)}
 if(mode=="csv"){
  BChoice("Export account",account,listOf("" to "All accounts")+state.accounts.map{it.id to it.name}){account=it};BDateField("From date (YYYY-MM-DD)",from,{from=it});BDateField("To date (YYYY-MM-DD)",to,{to=it});BText("CSV is not encrypted. It contains transaction data, not the complete app setup.",muted=true)
  FormSave("Export transaction CSV"){LocalDate.parse(from);LocalDate.parse(to);require(from<=to);bytes=BudgetCsv.export(state,account,from,to).toByteArray();writer.launch("JC-Budget-Transactions-${LocalDate.now()}.csv")}
 }else{
  BText("Accounts are included to keep transaction references valid.",muted=true)
  SelectionChecks(selection,{selection=it},allowAccounts=false)
  BCheck("Include retained bank screenshots",images,{images=it});BField("Backup password",password,{password=it},password=true);BField("Confirm password",confirm,{confirm=it},password=true)
  BText("Keep this password. It is not stored in the app and cannot be recovered.",muted=true)
  BAction("Export encrypted backup",icon=11,enabled=!busy){
   message=null
   if(password!=confirm||password.length<8)message="Passwords must match and contain at least 8 characters."
   else{busy=true;val secret=password.toCharArray();scope.launch{try{
    bytes=withContext(Dispatchers.Default){
     val included=state.copy(subscriptions=if(selection.subscriptions)state.subscriptions else emptyList(),financeAccounts=if(selection.financing)state.financeAccounts else emptyList(),financing=if(selection.financing)state.financing else emptyList(),monthPlans=if(selection.financing)state.monthPlans else emptyList(),transactions=if(selection.transactions)state.transactions.map{if(images)it else it.copy(attachment="")}else emptyList(),categories=if(selection.categories)state.categories else emptyList(),rules=if(selection.rules)state.rules else emptyList(),profiles=if(selection.profiles)state.profiles else emptyList(),bills=if(selection.bills)state.bills else emptyList(),batches=emptyList(),limits=if(selection.categories)state.limits else emptyMap(),settings=if(selection.settings)state.settings else BSettings())
     val attachments=JSONObject();var total=0
     if(images)included.transactions.map{it.attachment}.filter{it.isNotEmpty()}.distinct().forEach{name->val file=File(c.filesDir,"budget-screens/$name");if(file.isFile){val data=file.readBytes();total+=data.size;require(total<=12_000_000){"Screenshot attachments exceed backup limit. Export without images."};attachments.put(name,Base64.encodeToString(data,Base64.NO_WRAP))}}
     BudgetBackup.encrypt(JSONObject().put("format","JC-Budget-1").put("data",JSONObject(BudgetJson.encode(included.validate()))).put("attachments",attachments).toString(),secret)
    };writer.launch("JC-Budget-Backup-${LocalDate.now()}.jcb")
   }catch(e:Exception){message=e.message}finally{secret.fill('\u0000');busy=false}}}
  }
 }
}
@Composable private fun SelectionChecks(s:BackupSelection,change:(BackupSelection)->Unit,allowAccounts:Boolean=true){
 if(allowAccounts)BCheck("Bank accounts and statements",s.accounts,{change(s.copy(accounts=it))})
 BCheck("Subscriptions and annual fees",s.subscriptions,{change(s.copy(subscriptions=it))});BCheck("Finance accounts, plans and income plans",s.financing,{change(s.copy(financing=it))});BCheck("Transactions",s.transactions,{change(s.copy(transactions=it))});BCheck("Categories and budgets",s.categories,{change(s.copy(categories=it))});BCheck("Scanner profiles",s.profiles,{change(s.copy(profiles=it))});BCheck("Merchant rules",s.rules,{change(s.copy(rules=it))});BCheck("Bills and reminders",s.bills,{change(s.copy(bills=it))});BCheck("Appearance and settings",s.settings,{change(s.copy(settings=it))})
}
@Composable internal fun RestorePanel(state:BState,apply:(BState,Map<String,ByteArray>)->Unit){
 val c=LocalContext.current;val scope=rememberCoroutineScope();var file by remember{mutableStateOf<ByteArray?>(null)};var password by remember{mutableStateOf("")};var incoming by remember{mutableStateOf<BState?>(null)};var images by remember{mutableStateOf<Map<String,ByteArray>>(emptyMap())};var selection by remember{mutableStateOf(BackupSelection())};var replace by remember{mutableStateOf(false)};var reviewed by remember{mutableStateOf(false)};var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf<String?>(null)}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){scope.launch{busy=true;try{file=withContext(Dispatchers.IO){readLimited(c,uri,20_100_000)};incoming=null;reviewed=false;error=null}catch(e:Exception){error=e.message}finally{busy=false}}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());error?.let{Text(it,color=LocalBudget.current.red)}
 BAction("Choose backup file",icon=11){picker.launch(arrayOf("application/octet-stream","*/*"))}
 if(file!=null&&incoming==null){BField("Backup password",password,{password=it},password=true);BAction("Unlock backup preview",enabled=!busy){busy=true;val secret=password.toCharArray();scope.launch{try{val result=withContext(Dispatchers.Default){val root=JSONObject(BudgetBackup.decrypt(file!!,secret));require(root.getString("format")=="JC-Budget-1");val parsed=BudgetJson.decode(root.getJSONObject("data").toString());val a=root.optJSONObject("attachments")?:JSONObject();var total=0;val data=a.keys().asSequence().associateWith{name->require(name.matches(Regex("[a-zA-Z0-9-]+\\.png")));val bytes=Base64.decode(a.getString(name),Base64.DEFAULT);total+=bytes.size;require(bytes.size<=6_000_000&&total<=12_000_000);bytes};parsed to data};incoming=result.first;images=result.second;password="";error=null}catch(e:Exception){error=e.message?:"Invalid backup"}finally{secret.fill('\u0000');busy=false}}}}
 incoming?.let{next->
  BText("${next.accounts.size} bank accounts · ${next.financeAccounts.size} finance accounts · ${next.subscriptions.size} subscriptions · ${next.transactions.size} transactions",large=false)
  SelectionChecks(selection,{selection=it;reviewed=false});BChoice("Existing data",if(replace)"replace"else"merge",listOf("merge" to "Merge; keep existing records on ID conflicts","replace" to "Replace selected data groups")){replace=it=="replace";reviewed=false}
  BText("Merge preserves distinct saved transaction IDs and skips IDs already present. Replacing removes the selected current data. Device biometric lock is kept unchanged.",muted=true)
  FormSave(if(reviewed)"Apply reviewed restore"else"Review restore"){
   val result=BudgetBackup.restore(state,next,selection,replace)
   if(reviewed)apply(result,images)else{error="Preview: ${result.accounts.size} accounts and ${result.transactions.size} transactions after restore. Tap Apply reviewed restore to confirm.";reviewed=true}
  }
 }
}
