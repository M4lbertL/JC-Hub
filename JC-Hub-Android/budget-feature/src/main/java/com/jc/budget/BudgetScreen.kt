package com.jc.budget

import android.content.*
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import kotlinx.coroutines.*
import java.io.File
import java.time.*

@Composable fun BudgetScreen(revision:Int=0,authenticate:(()->Unit)->Unit={},requestAlerts:()->Unit={}){
 val c=LocalContext.current;val scope=rememberCoroutineScope();val store=remember{BudgetStore(c.applicationContext)}
 var state by remember{mutableStateOf(BState())};var loaded by remember{mutableStateOf(false)};var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf<String?>(null)};var notice by remember{mutableStateOf<String?>(null)};var retry by remember{mutableIntStateOf(0)}
 var tab by remember{mutableStateOf("Overview")};var month by remember{mutableStateOf(YearMonth.now().toString())};var sheet by remember{mutableStateOf("")};var selectedAccount by remember{mutableStateOf("")};var selectedTx by remember{mutableStateOf<BTx?>(null)};var selectedCategory by remember{mutableStateOf<BCategory?>(null)};var selectedRule by remember{mutableStateOf<BRule?>(null)};var selectedBill by remember{mutableStateOf<BBill?>(null)};var entryKind by remember{mutableStateOf("expense")};var profileNextScan by remember{mutableStateOf(false)};var deletion by remember{mutableStateOf<Set<String>?>(null)}
 val selection=remember{TransactionSelection()}
 val draftStore=remember{BudgetDraftStore(c.applicationContext)}
 var activeDraft by remember{mutableStateOf<String?>(null)}
 var savedDrafts by remember{mutableStateOf<List<BudgetDraft>>(emptyList())}
 var draftTick by remember{mutableIntStateOf(0)}
 var draftWorking by remember{mutableStateOf(false)}
 var transactionReturn by remember{mutableStateOf("")};var transactionAccount by remember{mutableStateOf("")}
 var addMenu by remember{mutableStateOf(false)}
 var financeId by remember{mutableStateOf("")};var financeDue by remember{mutableIntStateOf(0)};var financePaymentId by remember{mutableStateOf("")}
 var financeAccountsMode by remember{mutableStateOf(false)}
 var financeReturn by remember{mutableStateOf("financing")}
 var financePaymentFilters by remember{mutableStateOf(FinancePaymentFilters())}
 var financePaymentsReturn by remember{mutableStateOf("financing")}
 var subscriptionReturn by remember{mutableStateOf("subscriptions")}
 var financeAccountId by remember{mutableStateOf("")}
 var calendarMonth by remember{mutableStateOf(YearMonth.now().toString())};var billReturn by remember{mutableStateOf("bills")}
 var subscriptionId by remember{mutableStateOf("")}
 var bulkDelete by remember{mutableStateOf(false)}
 var resetPreferred by remember{mutableStateOf("")}
 var editingStatement by remember{mutableStateOf<BStatement?>(null)}
 var returnSheet by remember{mutableStateOf("")}
 val sheetScrolls=remember{mutableMapOf<String,ScrollState>()}
 val tabLists=remember(state.settings.layout){mutableMapOf<String,LazyListState>()}
 fun commit(block:(BState)->BState,done:()->Unit={sheet=""}){
  if(busy)return;busy=true;error=null
  scope.launch{try{
   val next=withContext(Dispatchers.IO){store.change(block)}
   state=next
   done()
   // A successful ledger commit must not become a retryable form error if an
   // Android reminder or provider notification is temporarily unavailable.
   runCatching{c.getSharedPreferences("budget-security",0).edit().putBoolean("lock",next.settings.biometric).apply();(c as? android.app.Activity)?.window?.let{w->if(next.settings.biometric)w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)}}
   runCatching{BudgetReminders.schedule(c,next)}
   runCatching{c.contentResolver.notifyChange(Uri.parse("content://${c.packageName}.panels/budget"),null);c.contentResolver.notifyChange(Uri.parse("content://${c.packageName}.panels/entries/budget"),null)}
  }catch(e:Exception){error=e.message?:"Could not save. Existing data was kept."}finally{busy=false}}

 }
 fun finishedDraft(){activeDraft?.let{draftStore.delete(it)};activeDraft=null;draftTick++}
 fun saveEntry(tx:BTx,repeat:Boolean=false){commit({s->s.saveUniqueTransaction(tx,repeat)}){finishedDraft();sheet=""}}
 fun resumeDraft(d:BudgetDraft){
  try{
   selectedAccount=d.account;activeDraft=d.id
   if(d.kind=="scan"){sheet="scanner";error=null}
   else{
    val original=d.data.optJSONObject("original")?.let(::draftTx)
    if(original!=null)require(state.transactions.firstOrNull{it.id==original.id}==original){"The saved transaction changed since this draft. Your draft is kept."}
    selectedTx=original;entryKind=d.data.optString("kind","expense");sheet="entry";error=null
   }
  }catch(e:Exception){error=e.message}
 }
 LaunchedEffect(sheet,loaded,draftTick){if(loaded&&(sheet.isEmpty()||sheet=="drafts"))savedDrafts=withContext(Dispatchers.IO){draftStore.list()}}
 fun open(name:String){selection.exit();error=null;if(name=="bills")billReturn="bills";if(name=="financing"){financeAccountsMode=false;financeReturn="financing"};if(name=="subscriptions")subscriptionReturn="subscriptions";sheet=name}
 fun closeSheet(){
  if(selection.active){selection.exit();return}
  if(sheet=="financeplan"){sheet=""}
  else if(sheet=="financepayments"){sheet=financePaymentsReturn;financeReturn="financing"}
  else if(financeAccountsMode&&sheet in listOf("financeform","financepayment")){sheet=if(state.financing.any{it.id==financeId})"financeplan"else""}
  else if(financeAccountsMode&&sheet=="financeaccountform"){sheet=""}
  else if(sheet=="transaction"){selectedAccount=transactionAccount;sheet=transactionReturn}else if(sheet in listOf("financeform","financepayment"))sheet=if(financeAccountsMode)"financeplan"else if(financeAccountId.isBlank())financeReturn else"financeaccount"
  else if(sheet=="financeaccountform")sheet=if(state.financeAccounts.any{it.id==financeAccountId})"financeaccount"else financeReturn
  else if(sheet=="financeaccount")sheet=financeReturn
  else if(sheet=="bill")sheet=billReturn
  else if(sheet=="subscriptionform")sheet=subscriptionReturn else if(sheet=="statementform")sheet="statements"else if(sheet=="accounticon")sheet="detail"else if(sheet in listOf("reset","debitbalance","statements"))sheet=returnSheet else sheet=""
  error=null
 }
 fun viewFinancePayments(filters:FinancePaymentFilters,origin:String){
  financeAccountsMode=false;financeAccountId="";financePaymentFilters=filters;financePaymentsReturn=origin;open("financepayments")
 }
 fun matchForecast(id:String,key:String){commit({it.matchSubscriptionForecast(id,key)}){notice="Subscription forecast matched; no new expense added"}}
 fun openTransaction(tx:BTx){transactionReturn=sheet;transactionAccount=selectedAccount;selectedTx=tx;open("transaction")}
 fun requestBulkDelete(){bulkDelete=true;deletion=selection.ids.toSet();error=null}
 fun entry(kind:String="expense",account:String=""){activeDraft="entry-${bid()}";entryKind=kind;selectedTx=null;selectedAccount=account.ifBlank{state.accounts.firstOrNull{!it.hidden}?.id.orEmpty()};open(if(state.accounts.isEmpty())"account"else"entry")}
 fun scan(account:String=""){
  activeDraft="scan-${bid()}"
  selectedAccount=account.ifBlank{state.accounts.firstOrNull{!it.hidden}?.id.orEmpty()}
  if(selectedAccount.isBlank()){selectedAccount="";open("account")}else{profileNextScan=state.profiles.none{it.account==selectedAccount};open(if(profileNextScan)"profile"else"scanner")}
 }
 LaunchedEffect(revision,retry){try{val next=withContext(Dispatchers.IO){BudgetMigration.ensure(c);store.state()};state=next;loaded=true;BudgetReminders.schedule(c,next)
  val activity=c as? BudgetActivity;val intent=activity?.intent
  when{intent?.getStringExtra("budget_action") in setOf("income","expense")->{val action=intent?.getStringExtra("budget_action")?:"expense";intent?.removeExtra("budget_action");entry(action)};intent?.getStringExtra("budget_action")=="calendar"->{intent.removeExtra("budget_action");open("calendar")};intent?.getBooleanExtra("quick_add",false)==true->{intent.removeExtra("quick_add");entry()};intent?.getStringExtra("budget_action")=="scan"->{val id=intent.getStringExtra("budget_account").orEmpty();intent.removeExtra("budget_action");scan(id.takeIf{key->state.accounts.any{it.id==key}}.orEmpty())};intent?.getStringExtra("budget_action")=="account"->{val id=intent.getStringExtra("budget_account").orEmpty();intent.removeExtra("budget_action");if(state.accounts.any{it.id==id}){selectedAccount=id;open("detail")}};intent?.getStringExtra("budget_action")=="subscriptions"->{intent.removeExtra("budget_action");open("subscriptions")};intent?.getStringExtra("budget_action")=="financing"->{intent.removeExtra("budget_action");open("financing")};intent?.getStringExtra("budget_action")=="bills"->{intent.removeExtra("budget_action");open("bills")}}
 }catch(e:Exception){error="Could not open Budget data: ${e.message}"}}
 DisposableEffect(store){onDispose{store.close()}}
 BackHandler(busy||draftWorking||selection.active||sheet.isNotEmpty()||tab!="Overview"){if(!busy&&!draftWorking){when{selection.active->selection.exit();sheet.isNotEmpty()->closeSheet();else->tab="Overview"}}}
 val account=state.accounts.firstOrNull{it.id==selectedAccount};val currency=state.settings.currency
 BudgetTheme(state.settings){val colors=LocalBudget.current;val compact=LocalConfiguration.current.screenWidthDp<360
 Box(Modifier.fillMaxSize().background(colors.bg)){
  Column(Modifier.fillMaxSize().then(if(sheet.isNotEmpty()||deletion!=null)Modifier.clearAndSetSemantics{}else Modifier)){
   Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    if(!standaloneBudget(c)||com.jc.hub.ui.trustedHubInstalled(c))IconButton(onClick={com.jc.hub.ui.returnToHub(c)},enabled=!busy,modifier=Modifier.semantics{contentDescription="Return to JC Hub"}){BIcon(7,22.dp,colors.cyan)}else BLogo()
    Text("JC Budget",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.Bold,color=colors.text,maxLines=1,overflow=TextOverflow.Ellipsis)
    IconButton(onClick={open("settings")},modifier=Modifier.semantics{contentDescription="Budget settings"}){BIcon(13,24.dp)}
    if(loaded&&!selection.active&&sheet.isEmpty()){
   Box{
    BudgetFloatingAdd(enabled=!busy){addMenu=true}
    DropdownMenu(addMenu,{addMenu=false},containerColor=colors.panel,tonalElevation=0.dp,shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),border=BorderStroke(1.dp,colors.cyan.copy(alpha=.25f))){
     if(savedDrafts.isNotEmpty())DropdownMenuItem(text={Text("Saved drafts (${savedDrafts.size})")},onClick={addMenu=false;open("drafts")})
     DropdownMenuItem(text={Text("Add income")},leadingIcon={ArcticIcon(R.drawable.arctic_icon_investment,Modifier.size(30.dp))},onClick={addMenu=false;entry("income")},modifier=Modifier.semantics{contentDescription="Income"})
     DropdownMenuItem(text={Text("Add expense")},leadingIcon={ArcticIcon(R.drawable.arctic_icon_receipt,Modifier.size(30.dp))},onClick={addMenu=false;entry()},modifier=Modifier.semantics{contentDescription="Expense"})
     DropdownMenuItem(text={Text("Import screenshots")},leadingIcon={BIcon(3,27.dp,colors.cyan)},onClick={addMenu=false;scan()},modifier=Modifier.semantics{contentDescription="Scan"})
     if(state.accounts.any{it.type=="credit"})DropdownMenuItem(text={Text("Add credit card statement")},leadingIcon={ArcticIcon(R.drawable.arctic_icon_credit,Modifier.size(30.dp))},onClick={addMenu=false;returnSheet="";open("statementcard")})
     DropdownMenuItem(text={Text("New category")},leadingIcon={ArcticIcon(R.drawable.category_icon_subscriptions,Modifier.size(30.dp))},onClick={addMenu=false;selectedCategory=null;open("category")})
    }
   }
    }
   }
   if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
   error?.takeIf{sheet.isEmpty()}?.let{Text(it,Modifier.padding(horizontal=14.dp),color=colors.red)}
   notice?.let{Row(Modifier.fillMaxWidth().padding(horizontal=14.dp).background(colors.top.copy(alpha=.35f),androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(start=10.dp),verticalAlignment=Alignment.CenterVertically){Text(it,Modifier.weight(1f),color=colors.muted,fontSize=12.sp);TextButton(onClick={notice=null}){Text("Dismiss",fontSize=11.sp)}}}
   LaunchedEffect(notice){if(notice!=null){delay(6000);notice=null}}
   if(loaded&&savedDrafts.isNotEmpty())Row(Modifier.fillMaxWidth().padding(horizontal=14.dp).background(colors.top.copy(alpha=.4f),androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(start=10.dp),verticalAlignment=Alignment.CenterVertically){
    Text("${savedDrafts.size} unfinished draft${if(savedDrafts.size==1)""else"s"}",Modifier.weight(1f),color=colors.muted,fontSize=12.sp)
    TextButton(onClick={open("drafts")}){Text("Resume draft",fontSize=12.sp)}
   }
   if(!loaded){Column(Modifier.weight(1f).padding(20.dp)){BText("Opening your Budget…");if(error!=null)BAction("Retry"){retry++}}}
   else if(tab=="Accounts"){
    AccountArrangeList(state,Modifier.weight(1f),onOpen={selectedAccount=it;open("detail")},onScan={scan(it)},onAdd={selectedAccount="";open("account")},onOrder={order->commit({s->s.copy(accounts=order.map{id->s.account(id)})}){}},onFinance={id->financeAccountsMode=true;financeReturn="";financeId=id;financeAccountId=state.financing.firstOrNull{it.id==id}?.financeAccount.orEmpty();open("financeplan")},onAddFinance={financeAccountsMode=true;financeReturn="";financeAccountId="";open("financeaccountform")},onAddFinancePlan={id->financeAccountsMode=true;financeReturn="";financeId="";financeAccountId=id;open("financeform")},onEditFinanceAccount={id->financeAccountsMode=true;financeReturn="";financeAccountId=id;open("financeaccountform")},onSubscription={subscriptionReturn="";subscriptionId=it;open("subscriptionform")},onAddSubscription={subscriptionReturn="";subscriptionId="";open("subscriptionform")})
   }else{
    LazyColumn(Modifier.weight(1f).fillMaxWidth().semantics{contentDescription="Budget content"},state=tabLists.getOrPut(tab){LazyListState()},contentPadding=PaddingValues(start=14.dp,end=14.dp,top=8.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     if(tab=="Budgets"&&!colors.orbit)item{MonthSelector(month){selection.exit();month=it}}
     if(state.accounts.isEmpty()&&tab!="More")item{BCard(Modifier.fillMaxWidth()){BText("Add your first account",large=true);BText("Keep chequing, savings and credit cards separate. Existing entries are preserved in an Imported account when migrated.",muted=true);BAction("Add account",icon=16){selectedAccount="";open("account")}}}
     when(tab){
      "Overview"->{
       item{CompactAccountSummary(state){selection.exit();tab="Accounts"}}
       item{SpendingOutlookPanel(state,{open("calendar")},onFinancePayments={viewFinancePayments(it,"")},onTransaction=::openTransaction,onCalendarMonth={calendarMonth=it;open("calendar")},initialMonth=month,onMonthChange={month=it},onForecastMatch=::matchForecast)}
       item{ArcticPanel(Modifier.fillMaxWidth()){MonthlyRoomPanel(state,month,currency,{open("monthlyplan")},{open("financing")})}}
       item{CompactManagerLinks({open("financing")},{open("subscriptions")})}
       item{CompactHeading("Recent activity","View all"){selection.exit();tab="Transactions"}}
       item{TransactionList(state.transactions.sortedWith(compareByDescending<BTx>{it.date}.thenByDescending{it.updated}).take(3),state,"recent",selection,busy,::openTransaction)}
       if(state.transactions.isEmpty())item{BText("No transactions yet. Scan, import or add one.",muted=true)}
       item{OverviewDisclosure("Bank accounts"){
        BAction("Account display"){open("accountdisplay")}
        bankGroups(state.accounts.filterNot{it.hidden}).forEach{group->BankAccountGroup(group,state,{selectedAccount=it;open("detail")},{scan(it)})}
       }}
       item{OverviewDisclosure("Insights & categories"){
        ArcticOverviewInsights(state,month,{selection.exit();tab="Budgets"},{selectedAccount=it;open("detail")})
       }}
      }
      "Transactions"->{item{TransactionsPanel(state,month,selection,busy,{selection.exit();month=it},::openTransaction)}}
      "Budgets"->{
       item{if(colors.orbit)ArcticBudgetSummary(state,month){selection.exit();month=it}else MonthlyCard(state,month,currency);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){BAction("Set monthly limit",Modifier.weight(1f),icon=9){open("limit")};BAction("Add category",Modifier.weight(1f),icon=16){selectedCategory=null;open("category")}}}
       if(colors.orbit)item{ArcticSection("Categories","Tap a category to edit its budget and icon")}
       items(state.categories.filter{it.currency==currency},key={it.id}){category->val spent=state.categorySpent(category.name,month,currency);val limit=state.effectiveLimit(category,month);if(colors.orbit)ArcticCategoryCard(category,spent,limit){selectedCategory=category;open("category")}else BCard(Modifier.fillMaxWidth().clickable{selectedCategory=category;open("category")}){Row(verticalAlignment=Alignment.CenterVertically){ArcticCategoryIcon(category,Modifier.size(40.dp));Column(Modifier.padding(start=10.dp)){BText(category.name);BText("${bmoney(spent,currency)} / ${bmoney(limit,currency)}",muted=true)}};if(limit>0)LinearProgressIndicator(progress={(spent.toFloat()/limit).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=if(spent>limit)colors.red else colors.cyan);BText(if(limit>0)"${bmoney(limit-spent,currency)} remaining"else"No category limit set",muted=true)}}
       item{BAction("Merchant rules",icon=13){open("rules")}}
      }
      "More"->{
       if(colors.orbit){
        item{ArcticBanner("More","Your financial toolkit",R.drawable.arctic_lighthouse)}
        arcticToolGroups.forEach{(group,tools)->
         item("heading-"+group){ArcticSection(group)}
         items(tools,key={it.destination}){tool->ArcticToolRow(tool,::open)}
        }
       }else{
       item{BText("More",large=true)}
       listOf(Triple("Payment calendar","calendar",12),Triple("Financing tracker","financing",1),Triple("Subscription manager","subscriptions",12),Triple("Monthly leeway","monthlyplan",9),Triple("Scanner profiles","profiles",3),Triple("Import transaction CSV","csv",8),Triple("Export and encrypted backup","export",11),Triple("Restore backup","restore",11),Triple("Bills and reminders","bills",12),Triple("Reports","reports",9),Triple("Appearance and privacy","settings",14),Triple("JC Hub widgets","widgets",0),Triple("Recent imports / undo","imports",8)).forEach{(title,dest,icon)->item{BMenuRow(title,icon){open(dest)}}}
       }
       item{BText("Screenshots are read on this phone. This app has no live bank connection and never asks for bank passwords.",muted=true);if(!standaloneBudget(c)||com.jc.hub.ui.trustedHubInstalled(c))BAction("Return to JC Hub",icon=15){com.jc.hub.ui.returnToHub(c)}}
      }
     }
    }
   }
   if(selection.active&&sheet.isEmpty())TransactionSelectionBar(selection,busy,::requestBulkDelete)

   Row(Modifier.fillMaxWidth().background(colors.panel).padding(horizontal=4.dp,vertical=6.dp)){
    listOf("Overview" to 7,"Accounts" to 0,"Transactions" to 8,"Budgets" to 9,"More" to 17).forEach{(label,icon)->Surface(onClick={if(!busy){selection.exit();tab=label}},modifier=Modifier.weight(1f).semantics{contentDescription="Budget $label tab"},color=if(tab==label)colors.cyan.copy(alpha=.12f)else Color.Transparent,shape=androidx.compose.foundation.shape.RoundedCornerShape(15.dp)){Column(Modifier.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){if(tab==label)Box(Modifier.width(22.dp).height(2.dp).background(colors.cyan))else Spacer(Modifier.height(2.dp));BIcon(icon,25.dp,if(tab==label)colors.cyan else colors.muted);Text(label,fontSize=if(compact)9.sp else 10.sp,color=if(tab==label)colors.cyan else colors.muted,maxLines=1,overflow=TextOverflow.Ellipsis)}}}
   }
  }
  if(sheet.isNotEmpty())BSheet(when(sheet){"accountdisplay"->"Account display";"drafts"->"Saved drafts";"account"->if(account==null)"Add account"else"Edit account";"entry"->"Manual transaction";"scanner"->"Bank screenshot scanner";"csv"->"Import transaction CSV";"export"->"Export and backup";"restore"->"Restore backup";"profile"->"Scanner profile";"detail"->account?.name?:"Account";"transaction"->"Transaction details";"financing"->"Financing tracker";"financepayments"->"Financing payments";"financeaccount"->state.financeAccounts.firstOrNull{it.id==financeAccountId}?.name?:"Financing account";"financeplan"->state.financing.firstOrNull{it.id==financeId}?.name?:"Financing plan";"financeaccountform"->"Financing account";"subscriptions"->"Subscription manager";"subscriptionform"->"Subscription";"financeform"->"Financing agreement";"financepayment"->"Financing payment";"monthlyplan"->"Monthly leeway";"calendar"->"Payment calendar";"reset"->"Delete / reset transactions";"debitbalance"->"Update balance";"statements"->"Statement history";"statementform"->"Credit card statement";"statementcard"->"Choose credit card";"accounticon"->"Choose card icon";else->sheet.replaceFirstChar{it.uppercase()}},busy||draftWorking,error,{if(!busy&&!draftWorking)closeSheet()},
   scrollState=sheetScrolls.getOrPut(sheet+":"+when(sheet){"detail"->selectedAccount;"transaction"->selectedTx?.id.orEmpty();"financeaccount"->financeAccountId;"financeplan"->financeId;"financeaccountform"->financeAccountId;"subscriptionform"->subscriptionId;"financeform"->financeId;"financepayment"->"$financeId:$financeDue:$financePaymentId";else->""}){ScrollState(0)},
   protectDismiss=sheet in listOf("entry","scanner","financeaccountform","financeform","subscriptionform"),
   footer=if(sheet=="detail"&&selection.active)({TransactionSelectionBar(selection,busy,::requestBulkDelete)})else null){
   when(sheet){
    "accountdisplay"->ArcticOverview(state,month,{selectedAccount=it;open("detail")},{sheet="";tab="Accounts"},{month=it},onCompactChange={compact->commit({s->s.copy(settings=s.settings.copy(compactOverview=compact))}){}},includeOutlook=false)
    "calendar"->PaymentCalendarPanel(state,calendarMonth,{calendarMonth=it}){e->when(e.source){
     "Financing"->{financeAccountsMode=false;val p=state.financing.first{it.id==e.reference};financeId=p.id;financeDue=e.installment;financePaymentId=p.payments.firstOrNull{it.installment==e.installment}?.id.orEmpty();financeAccountId="";financeReturn="calendar";open("financepayment")}
     "Subscriptions"->{subscriptionId=e.reference;subscriptionReturn="calendar";open("subscriptionform")}
     "Bills"->{selectedBill=state.bills.firstOrNull{it.id==e.reference};billReturn="calendar";open("bill")}
     "Cards"->{selectedAccount=e.reference;returnSheet="calendar";open("statements")}
    }}
    "drafts"->SavedDraftsPanel(savedDrafts,state,::resumeDraft){d->draftStore.delete(d.id);draftTick++;notice="Draft discarded"}
    "financepayments"->FinancePaymentsPanel(state,financePaymentFilters,{financePaymentFilters=it}){id,index,payment->financeAccountsMode=false;financeId=id;financeDue=index;financePaymentId=payment;financeAccountId="";financeReturn="financepayments";open("financepayment")}
    "financing"->FinancingPanel(state,onPayments={viewFinancePayments(FinancePaymentFilters(),"financing")},onEdit={financeId=it;financeAccountId=state.financing.firstOrNull{p->p.id==it}?.financeAccount.orEmpty();open("financeform")},onPayment={id,index,payment->financeId=id;financeAccountId=state.financing.firstOrNull{it.id==id}?.financeAccount.orEmpty();financeDue=index;financePaymentId=payment;open("financepayment")},onPaid={id,index,paid->commit({it.markFinanceInstallmentPaid(id,index,paid)}){notice=if(paid)"Marked already paid; no expense or cash withdrawal added."else"Already-paid status undone; bank transactions kept."}},onAddAccount={financeAccountId="";open("financeaccountform")},onAccount={financeAccountId=it;open("financeaccount")})
    "financeplan"->state.financing.firstOrNull{it.id==financeId}?.let{p->FinancePlanPanel(state,p,onEdit={open("financeform")},onPayment={index,payment->financeDue=index;financePaymentId=payment;open("financepayment")},onPaid={index,paid->commit({it.markFinanceInstallmentPaid(p.id,index,paid)}){notice=if(paid)"Marked already paid; bank transactions kept."else"Already-paid status undone."}})}
    "financeaccount"->state.financeAccounts.firstOrNull{it.id==financeAccountId}?.let{a->FinanceAccountPanel(state,a,onPaid={id,index,paid->commit({it.markFinanceInstallmentPaid(id,index,paid)}){notice=if(paid)"Marked already paid; no expense or cash withdrawal added."else"Already-paid status undone; bank transactions kept."}},edit={open("financeaccountform")},add={financeId="";open("financeform")},onEdit={financeId=it;open("financeform")},onPayment={id,index,payment->financeId=id;financeDue=index;financePaymentId=payment;open("financepayment")})}
    "financeaccountform"->key(financeAccountId){FinanceAccountForm(state,state.financeAccounts.firstOrNull{it.id==financeAccountId},save={a->commit({it.saveFinanceAccount(a)}){financeAccountId=a.id;if(financeAccountsMode){c.getSharedPreferences("budget-account-groups",0).edit().putBoolean("finance:provider:${a.id}",false).apply();sheet=""}else sheet="financeaccount"}},remove={id->commit({it.deleteFinanceAccount(id)}){financeAccountId="";sheet=if(financeAccountsMode)""else financeReturn}})}
    "financeform"->key(financeId,financeAccountId){FinanceForm(state,state.financing.firstOrNull{it.id==financeId},requestAlerts,remove={id->commit({s->s.copy(financing=s.financing.filterNot{it.id==id})}){sheet=if(financeAccountsMode)""else if(financeAccountId.isBlank())financeReturn else"financeaccount"}},initialFinanceAccount=financeAccountId){plan->commit({s->s.copy(financing=s.financing.filterNot{it.id==plan.id}+plan)}){financeId=plan.id;financeAccountId=plan.financeAccount;sheet=if(financeAccountsMode)"financeplan"else if(financeAccountId.isBlank())financeReturn else"financeaccount"}}}
    "financepayment"->state.financing.firstOrNull{it.id==financeId}?.let{plan->key(plan.id,financeDue,financePaymentId){if(financePaymentId=="custom-paid"){
      CustomPaidForm(state,plan,financeDue){amount->commit({s-> val current=s.financing.first{it.id==plan.id};val next=s.setCustomFinancePaid(current,financeDue,amount);s.copy(financing=s.financing.map{if(it.id==current.id)next else it})}){sheet=if(financeAccountsMode)"financeplan"else if(financeAccountId.isBlank())financeReturn else"financeaccount"}}
     }else FinancePaymentForm(state,plan,financeDue,plan.payments.firstOrNull{it.id==financePaymentId},save={payment->commit({s->s.copy(financing=s.financing.map{if(it.id==plan.id)it.copy(payments=it.payments.filterNot{p->p.id==payment.id}+payment)else it})}){sheet=if(financeAccountsMode)"financeplan"else if(financeAccountId.isBlank())financeReturn else"financeaccount"}},remove={id->commit({s->s.copy(financing=s.financing.map{if(it.id==plan.id)it.copy(payments=it.payments.filterNot{p->p.id==id})else it})}){sheet=if(financeAccountsMode)"financeplan"else if(financeAccountId.isBlank())financeReturn else"financeaccount"}})}}
    "subscriptions"->SubscriptionsPanel(state,add={subscriptionId="";open("subscriptionform")},edit={subscriptionId=it;open("subscriptionform")})
    "subscriptionform"->key(subscriptionId){SubscriptionForm(state,state.subscriptions.firstOrNull{it.id==subscriptionId},requestAlerts,save={sub->commit({it.saveSubscription(sub)}){sheet=subscriptionReturn}},remove={id->commit({s->s.copy(subscriptions=s.subscriptions.filterNot{it.id==id})}){sheet=subscriptionReturn}})}
    "monthlyplan"->{MonthlyRoomPanel(state,month,currency,{}, {open("financing")});key(month,currency){MonthlyIncomeForm(state,month,currency){plan->commit({s->s.copy(monthPlans=s.monthPlans.filterNot{it.month==month&&it.currency==currency}+plan)}){sheet=""}}}}
    "account"->key(selectedAccount){AccountForm(account,state){updated->commit({s->s.copy(accounts=if(s.accounts.any{it.id==updated.id})s.accounts.map{if(it.id==updated.id)updated else it}else s.accounts+updated)})}}
    "entry"->key(activeDraft,selectedTx?.id){EntryForm(state,selectedTx,selectedAccount,entryKind,draftKey=activeDraft,onConfirmedRepeat={tx->saveEntry(tx,true)},onCreateCategory={created,done->commit({s->
     require(s.categories.none{it.currency==created.currency&&it.name.equals(created.name,true)}){"Category name already used"}
     s.copy(categories=s.categories+created)
    }){done();notice="Category added"}}){tx->saveEntry(tx)}}
    "reset"->key(resetPreferred){ResetTransactionsPanel(state,resetPreferred,busy){ids,reviewed->commit({s->require(s==reviewed){"Data changed. Review the deletion again."};s.removeTransactions(ids)}){sheet=returnSheet;notice="${ids.size} transactions deleted"}}}
    "debitbalance"->account?.let{a->DebitBalancePanel(state,a){value,through->commit({s->s.updateDebitBalance(a.id,value,through)}){sheet="detail";notice="Balance updated"}}}
    "statements"->account?.let{a->StatementHistoryPanel(state,a,{editingStatement=it;open("statementform")},{entry("payment",a.id)})}
    "statementcard"->{state.accounts.filter{it.type=="credit"}.forEach{a->BAction(accountPickerLabel(a,state.accounts)){selectedAccount=a.id;editingStatement=null;open("statementform")}}}
    "statementform"->account?.let{a->key(a.id,editingStatement?.id){StatementForm(state,a,editingStatement){st->commit({s->s.saveStatement(st)}){sheet="statements";notice="Statement saved"}}}}
    "accounticon"->account?.let{a->key(a.id){var chosen by remember{mutableStateOf(a.iconStyle)}
     CardIconPicker(chosen,a.type,true){chosen=it}
     FormSave("Save icon"){commit({s->s.copy(accounts=s.accounts.map{if(it.id==a.id)it.copy(iconStyle=chosen)else it})}){sheet="detail";notice="Card icon updated"}}
    }}
    "detail"->account?.let{a->
     AccountVisualSummary(state,a)
     BAction("Change card icon",icon=13){open("accounticon")}
     BText("${a.type} · ${a.currency}",muted=true)
     BText("Ledger: ${bmoney(state.balance(a),a.currency)} · opening date ${a.openingDate}",muted=true)
     if(a.balanceThrough.isNotBlank())BText("Balance reconciled through ${a.balanceThrough}",muted=true)
     if(a.snapshot!=null){BText("Bank snapshot: ${a.snapshotDate}",muted=true);val difference=requireNotNull(a.snapshot)-state.balance(a);if(difference!=0L){BText("Difference to review: ${bmoney(difference,a.currency)}",muted=true);BAction("Reconcile opening balance"){commit({s->val latest=s.account(a.id);s.copy(accounts=s.accounts.map{if(it.id==a.id)if(latest.reconciledBalance==null)it.copy(opening=Math.addExact(latest.opening,Math.subtractExact(requireNotNull(latest.snapshot),s.balance(latest))))else it.copy(reconciledBalance=Math.addExact(requireNotNull(latest.reconciledBalance),Math.subtractExact(requireNotNull(latest.snapshot),s.balance(latest))))else it})}){notice="Opening balance reconciled. No income or expense was created."}}}}
     if(a.type=="credit"){
      if(state.statements.none{it.account==a.id}||!colors.orbit){BText("Statement: ${bmoney(a.statement,a.currency)} · Minimum: ${bmoney(a.minimum,a.currency)}");BText("Due: ${a.due.ifBlank{"Not set"}}",muted=true)}
      BAction("Record credit payment",icon=10){entry("payment",a.id)}
     }
     if(a.type=="credit"&&colors.orbit)state.statements.filter{it.account==a.id}.maxByOrNull{it.closed}?.let{ArcticStatement(state,a,it)}
     if(a.type=="credit")BAction("Credit card statements",icon=8){returnSheet="detail";open("statements")}
     else BAction("Update balance",icon=8){returnSheet="detail";open("debitbalance")}
     BAction("Delete / reset transactions",icon=14){resetPreferred=a.id;returnSheet="detail";open("reset")}
     BAction("Scan this account",icon=3){scan(a.id)};BAction("Manual entry",icon=8){entry("expense",a.id)};BAction("Edit account",icon=13){open("account")};BAction("Scanner profile",icon=3){profileNextScan=false;open("profile")}
     BText("Recent transactions",large=true);TransactionList(state.transactions.filter{it.account==a.id||it.to==a.id}.sortedByDescending{it.date},state,"account:${a.id}",selection,busy,::openTransaction)
     if(state.transactions.none{it.account==a.id||it.to==a.id}&&state.bills.none{it.account==a.id}&&state.statements.none{it.account==a.id})TextButton(onClick={commit({s->s.copy(subscriptions=s.subscriptions.map{if(it.account==a.id)it.copy(account="")else it},statements=s.statements.filterNot{it.account==a.id},financing=s.financing.map{p->p.copy(account=if(p.account==a.id)""else p.account,payments=p.payments.map{it.copy(account=if(it.account==a.id)""else it.account)})},accounts=s.accounts.filterNot{it.id==a.id},profiles=s.profiles.filterNot{it.account==a.id},rules=s.rules.filterNot{it.account==a.id||it.peer==a.id})})}){Text("Delete empty account")}
    }
    "transaction"->selectedTx?.let{tx->
     BText(tx.description,large=true);Text(bmoney(tx.amount,state.account(tx.account).currency),color=transactionColor(tx.kind),style=MaterialTheme.typography.headlineMedium);BText("${state.account(tx.account).name} · ${tx.date} · ${tx.kind} · ${tx.status}",muted=true);if(tx.to.isNotBlank())BText("Destination: ${state.account(tx.to).name}")
     BText("Category: ${tx.category}");BText("Source: ${tx.source}",muted=true);if(tx.notes.isNotBlank())BText(tx.notes)
     if(tx.attachment.isNotEmpty()){val file=File(c.filesDir,"budget-screens/${tx.attachment}");val image=remember(file.absolutePath){android.graphics.BitmapFactory.decodeFile(file.absolutePath)};if(image!=null)Image(image.asImageBitmap(),"Retained bank screenshot",Modifier.fillMaxWidth().height(280.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)}else BText("No screenshot retained",muted=true)
     tx.splits.forEach{(name,value)->BText("$name · ${bmoney(value,state.account(tx.account).currency)}")}
     BAction("Edit / split transaction",icon=8){activeDraft="entry-${bid()}";selectedAccount=tx.account;entryKind=tx.kind;open("entry")};TextButton(onClick={bulkDelete=false;deletion=setOf(tx.id);error=null}){Text("Delete transaction")}
    }
    "scanner"->key(activeDraft){ScannerFlow(state,selectedAccount,draftKey=activeDraft,importBusy=busy,onWorking={draftWorking=it},newBatch={if(!busy&&!draftWorking){activeDraft="scan-${bid()}";draftTick++}},rememberRule={rule->commit({s->s.copy(rules=s.rules.filterNot{it.account==rule.account&&it.contains.equals(rule.contains,true)}+rule)}){}}){result->
     if(!busy){
      val importingDraft=activeDraft;busy=true;error=null
      val attachments=mutableMapOf<Int,String>();var ledgerCommitted=false
      scope.launch{try{
       val updated=withContext(Dispatchers.IO){
        if(state.settings.retainScreenshots)result.rows.map{it.sourceIndex}.distinct().forEach{i->result.images.getOrNull(i)?.let{file->
         val name="${bid()}.png";val dir=File(c.filesDir,"budget-screens").apply{mkdirs()};file.copyTo(File(dir,name));attachments[i]=name
        }}
        val rows=result.rows.map{it.tx.copy(attachment=attachments[it.sourceIndex].orEmpty())}
        val replacements=result.rows.filter{it.replace&&it.pending.isNotEmpty()}.associate{it.tx.id to it.pending}
        val profile=state.profiles.firstOrNull{it.account==result.account}?:BProfile(result.account,"Review required",balanceField=if(state.account(result.account).type=="credit")"Amount owed"else"Account balance")
        val value=if(result.saveBalance)result.fields[profile.balanceField]else null
        store.importTransactions(rows,replacements,result.account,value,profile.balanceField,result.rows.filter{it.selected&&it.duplicate.isNotEmpty()}.map{it.tx.id}.toSet())
       }
       ledgerCommitted=true;state=updated
       val remaining=importingDraft?.let{draftStore.completeScanImport(it,result.rows.map{r->r.tx.id}.toSet())}?:0
       if(activeDraft==importingDraft)activeDraft=null
       draftTick++;notice="${result.rows.size} reviewed transactions imported.${if(remaining>0)" $remaining unselected rows kept in Drafts."else" Undo is available in More."}";sheet=""
      }catch(e:Exception){if(ledgerCommitted){activeDraft=null;draftTick++;sheet="";notice="Transactions saved. Review draft kept because cleanup did not finish."}else{attachments.values.forEach{File(c.filesDir,"budget-screens/$it").delete()};error=e.message}}finally{busy=false}}
     }
    }}
    "csv"->CsvImportPanel(state,rememberRule={rule->commit({s->s.copy(rules=s.rules.filterNot{it.account==rule.account&&it.contains.equals(rule.contains,true)}+rule)}){}}){rows->if(!busy){busy=true;scope.launch{try{state=withContext(Dispatchers.IO){store.importTransactions(rows.map{it.tx},rows.filter{it.replace&&it.pending.isNotEmpty()}.associate{it.tx.id to it.pending},allowMatchingPurchases=rows.filter{it.selected&&it.duplicate.isNotEmpty()}.map{it.tx.id}.toSet())};notice="${rows.size} transactions imported from CSV";sheet=""}catch(e:Exception){error=e.message}finally{busy=false}}}}
    "export"->ExportPanel(state)
    "restore"->RestorePanel(state){restored,images->commit({current->require(current==state){"Data changed while reviewing restore. Reopen the backup."};images.forEach{(name,bytes)->val file=File(c.filesDir,"budget-screens/$name");if(!file.exists()){file.parentFile?.mkdirs();file.writeBytes(bytes)}};restored}){notice="Backup restored";sheet=""}}
    "profiles"->{if(state.accounts.isEmpty())BText("Add an account first.",muted=true);state.accounts.forEach{a->BAction("${a.name} scanner profile",icon=3){selectedAccount=a.id;profileNextScan=false;open("profile")}}}
    "profile"->account?.let{a->key(a.id){ProfileForm(a,state.profiles.firstOrNull{it.account==a.id}){p->commit({s->s.copy(profiles=s.profiles.filterNot{it.account==a.id}+p)}){sheet=if(profileNextScan)"scanner"else"";profileNextScan=false}}}}
    "category"->key(selectedCategory?.id){CategoryForm(selectedCategory,currency){category->commit({s->require(s.categories.none{it.id!=category.id&&it.currency==category.currency&&it.name.equals(category.name,true)}){"Category name already used"};val old=selectedCategory;val rename=old!=null&&old.name!=category.name;s.copy(categories=s.categories.filterNot{it.id==category.id}+category,transactions=if(rename)s.transactions.map{t->if(s.account(t.account).currency!=category.currency)t else t.copy(category=if(t.category==old!!.name)category.name else t.category,splits=t.splits.entries.groupBy{if(it.key==old!!.name)category.name else it.key}.mapValues{it.value.sumOf{pair->pair.value}})}else s.transactions,rules=if(rename)s.rules.map{if(it.category==old!!.name)it.copy(category=category.name)else it}else s.rules)})}}
    "limit"->{var amount by remember{mutableStateOf(plain(state.limits["$currency|$month"]?:0))};BField("Monthly limit ($currency)",amount,{amount=it},true);FormSave("Save monthly limit"){val value=inputAmount(amount,true);commit({it.copy(limits=it.limits+("$currency|$month" to value))})}}
    "rules"->{BAction("Add merchant rule",icon=13){selectedRule=null;open("rule")};state.rules.forEach{rule->BCard{BText("${rule.contains} → ${rule.category}${if(rule.kind.isBlank())""else" · ${rule.kind}"}");BToggle("Enabled: ${rule.contains}",rule.enabled,{enabled->commit({s->s.copy(rules=s.rules.map{if(it.id==rule.id)it.copy(enabled=enabled)else it})}){}});TextButton(onClick={selectedRule=rule;open("rule")}){Text("Edit rule")};TextButton(onClick={commit({s->s.copy(rules=s.rules.filterNot{it.id==rule.id})}){}}){Text("Remove rule")}}}}
    "rule"->key(selectedRule?.id){RuleForm(selectedRule,state){rule->commit({s->s.copy(rules=s.rules.filterNot{it.id==rule.id}+rule)})}}
    "bills"->{BAction("Add bill / reminder",icon=12){selectedBill=null;open("bill")};state.bills.sortedBy{it.due}.forEach{bill->BCard{BText(bill.name);BText("${bmoney(bill.amount,state.account(bill.account).currency)} · Due ${bill.due} · ${if(bill.paid)"Paid"else"Unpaid"}",muted=true);TextButton(onClick={selectedBill=bill;open("bill")}){Text("Edit bill")};if(!bill.paid)BAction("Mark ${bill.name} paid"){commit({s->val paid=s.bills.map{if(it.id==bill.id)it.copy(paid=true)else it};val next=if(bill.monthly){var date=LocalDate.parse(bill.due).plusMonths(1);while(date.isBefore(LocalDate.now()))date=date.plusMonths(1);listOf(bill.copy(id=bid(),due=date.toString(),paid=false,matchedTx=""))}else emptyList();s.copy(bills=paid+next)}){notice="Marked paid by your confirmation; no spending transaction was created."}};TextButton(onClick={commit({s->s.copy(bills=s.bills.filterNot{it.id==bill.id})}){}}){Text("Remove bill")}}}}
    "bill"->key(selectedBill?.id){BillForm(selectedBill,state){bill->commit({s->s.copy(bills=s.bills.filterNot{it.id==bill.id}+bill)}){if(bill.reminder)requestAlerts();sheet=billReturn}}}
    "reports"->{if(colors.orbit)ArcticReports(state,month){selection.exit();month=it}else{MonthSelector(month){selection.exit();month=it};BText("Income: ${bmoney(state.income(month,currency),currency)}",large=true);BText("Spending: ${bmoney(state.spending(month,currency),currency)}",large=true);BText("Posted transactions only. Transfers and credit payments excluded.",muted=true);state.categories.filter{it.currency==currency}.forEach{cat->val spent=state.categorySpent(cat.name,month,currency);BText("${cat.name}: ${bmoney(spent,currency)}");LinearProgressIndicator(progress={(spent.toFloat()/state.spending(month,currency).coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())}};BAction("Export report transactions",icon=11){open("export")}}
    "settings"->{
     BText("Budget ${runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull().orEmpty()}",muted=true)
     ArcticSettingsHeading("Your workspace","Currency and interface",R.drawable.arctic_lake)
     BChoice("Report currency",currency,budgetCurrencies.map{it to it}){value->commit({it.copy(settings=it.settings.copy(currency=value))}){}}
     BChoice("Interface layout",state.settings.layout,listOf("orbit" to "Orbit Flow · Arctic Night","slate" to "Slate Control")){value->commit({it.copy(settings=it.settings.copy(layout=value))}){}}
     BToggle("Interface animations",state.settings.motion,{value->commit({it.copy(settings=it.settings.copy(motion=value))}){}})
     if(state.settings.layout=="slate")BChoice("Theme",state.settings.palette,listOf("navy" to "Slate","charcoal" to "Dark","light" to "Light")){value->commit({it.copy(settings=it.settings.copy(palette=value))}){}}
     BChoice("Accent",state.settings.accent,listOf("cyan","blue","mint","violet","amber").map{it to it.replaceFirstChar{c->c.uppercase()}}){value->commit({it.copy(settings=it.settings.copy(accent=value))}){}}
     BToggle("Subtle dialog depth",state.settings.raised,{value->commit({it.copy(settings=it.settings.copy(raised=value))}){}})
     ArcticSettingsHeading("Privacy & security","Control access and stored screenshots",R.drawable.arctic_lighthouse)
     BToggle("Biometric app lock",state.settings.biometric,{value->if(value)authenticate{commit({it.copy(settings=it.settings.copy(biometric=true))}){}}else commit({it.copy(settings=it.settings.copy(biometric=false))}){}})
     BToggle("Retain imported bank screenshots",state.settings.retainScreenshots,{value->commit({it.copy(settings=it.settings.copy(retainScreenshots=value))}){}})
     BText("Imported screenshots are retained only when enabled. Unfinished screenshot drafts stay private on this phone until imported or discarded. Device lock is required again after leaving the app when biometric lock is enabled.",muted=true)
     ArcticSection("Data & maintenance")
     BAction("Manage saved drafts",icon=8){open("drafts")}
     BAction("Delete retained screenshots",icon=14){commit({s->File(c.filesDir,"budget-screens").deleteRecursively();s.copy(transactions=s.transactions.map{it.copy(attachment="")})}){notice="Retained screenshots deleted"}}
     BAction("Delete / reset transactions",icon=14){resetPreferred="";returnSheet="settings";open("reset")}
     BAction("Manage notification permission",icon=12){requestAlerts()}
    }
    "widgets"->WidgetPanel(state){widget,accountId,size->
     try{c.contentResolver.insert(Uri.parse("content://$HUB.panels/widgets"),ContentValues().apply{put("type",widget);put("account",accountId);put("size",size)})?:throw IllegalStateException("Update JC Hub first");com.jc.hub.ui.returnToHub(c)}catch(e:Exception){error="Update JC Hub to this release to add Budget widgets."}
    }
    "imports"->{if(state.batches.isEmpty())BText("No imports yet.",muted=true);state.batches.asReversed().take(20).forEach{batch->BCard{BText("${batch.added.size} transactions · ${Instant.ofEpochMilli(batch.created).atZone(ZoneId.systemDefault()).toLocalDateTime()}");BAction("Undo import ${batch.id.take(6)}"){if(!busy){busy=true;scope.launch{try{state=withContext(Dispatchers.IO){store.undoImport(batch.id)};notice="Import undone"}catch(e:Exception){error=e.message}finally{busy=false}}}}}}}
   }
  }
  deletion?.let{ids->
   com.jc.hub.ui.JcModalSheet(onDismissRequest={deletion=null;error=null},enabled=!busy,containerColor=colors.panel){close->
    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
     Text(if(ids.size==1)"Delete transaction?"else"Delete ${ids.size} transactions?",style=MaterialTheme.typography.titleLarge)
     BText("${ids.size} selected ${if(ids.size==1)"transaction will"else"transactions will"} be permanently deleted. Ledger totals will be recalculated.")
     if(state.transactions.any{it.id in ids&&it.to.isNotBlank()})BText("Linked transfers and credit payments will be removed from both accounts.",muted=true)
     error?.let{Text(it,color=colors.red)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
      TextButton(enabled=!busy,onClick=close){Text("Cancel")}
      TextButton(enabled=!busy,onClick={
       commit({s->s.removeTransactions(ids)}){
        if(!bulkDelete){selectedAccount=transactionAccount;sheet=transactionReturn;selectedTx=null}
        deletion=null;selection.exit();notice=if(ids.size==1)"Transaction deleted"else"${ids.size} transactions deleted"
       }
      },modifier=Modifier.semantics{contentDescription=if(bulkDelete)"Confirm delete selected transactions"else"Confirm delete transaction"}){Text(if(busy)"Deleting…"else"Delete",color=colors.red)}
     }
    }
   }
  }
 }
 }
}

@Composable private fun MonthSelector(month:String,change:(String)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){TextButton(onClick={change(YearMonth.parse(month).minusMonths(1).toString())}){Text("Previous")};BText(YearMonth.parse(month).format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy")));TextButton(onClick={change(YearMonth.parse(month).plusMonths(1).toString())}){Text("Next")}}}
@Composable private fun MonthlyCard(s:BState,month:String,currency:String){val room=s.monthRoom(month,currency);val spent=room.spending;val limit=s.limits["$currency|$month"]?:0;BCard(Modifier.fillMaxWidth()){BText("Spending this month");BText(bmoney(spent,currency),large=true);BText("Income: ${bmoney(room.income,currency)}",muted=true);if(limit>0){LinearProgressIndicator(progress={(spent.toFloat()/limit).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());BText("${bmoney(limit-spent,currency)} left of ${bmoney(limit,currency)}",muted=true)}else BText("Set an optional monthly limit in Budgets",muted=true);if(s.financing.any{p->p.currency==currency&&p.payments.any{it.tx.isBlank()&&!it.historical&&it.date.startsWith(month)}})BText("Includes tracker-only financing payments. Category reports use posted ledger entries.",muted=true)}}
@Composable private fun AccountCard(a:BAccount,s:BState,open:()->Unit,scan:()->Unit){BCard(Modifier.fillMaxWidth().clickable(onClick=open)){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){BIcon(when(a.type){"credit"->1;"savings"->2;else->0},38.dp);Column(Modifier.weight(1f)){BText("${a.bank} · ${a.name}");BText("${a.type}${if(a.last4.isBlank())""else" · ••${a.last4}"}",muted=true)};BAction("Scan",icon=3,onClick=scan)};BText(bmoney(s.recorded(a),a.currency),large=true);BText(if(a.type=="credit")"Amount owed · available credit is not cash"else if(a.snapshot!=null)"${a.snapshotKind} · updated ${a.snapshotDate.take(10)}"else"Ledger balance · since ${a.openingDate}",muted=true);if(a.type=="credit")BText("Limit ${plain(a.limit)} · Calculated available ${plain(a.limit-s.recorded(a))}",muted=true)}}
@Composable private fun TransactionsPanel(s:BState,month:String,selection:TransactionSelection,busy:Boolean,onMonth:(String)->Unit,open:(BTx)->Unit){
 var search by remember{mutableStateOf("")};var account by remember{mutableStateOf("")};var status by remember{mutableStateOf("")};var type by remember{mutableStateOf("")}
 val accountOptions=listOf("" to "All accounts")+s.accounts.map{it.id to accountPickerLabel(it,s.accounts)}
 val statusOptions=listOf("" to "All statuses","posted" to "Posted","pending" to "Pending")
 val typeOptions=listOf("" to "All types","expense" to "Expenses","income" to "Income","transfer" to "Transfers","payment" to "Payments","refund" to "Refunds")
 CompactHeading("Transactions")
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
  ArcticMonthControl(month,Modifier.weight(1f)){selection.exit();onMonth(it)}
  TextButton(onClick={selection.exit();account="";status="";type="";search=""}){Text("Reset",fontSize=12.sp)}
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
  CompactChoice("Filter account",account,accountOptions,Modifier.weight(1.1f)){selection.exit();account=it}
  CompactChoice("Status filter",status,statusOptions,Modifier.weight(1f)){selection.exit();status=it}
  CompactChoice("Type filter",type,typeOptions,Modifier.weight(1f)){selection.exit();type=it}
 }
 BField("Search transactions",search,{selection.exit();search=it})
 val rows=s.transactions.filter{it.date.startsWith(month)&&(search.isBlank()||(it.description+it.notes).contains(search,true))&&(account.isBlank()||it.account==account||it.to==account)&&(status.isBlank()||it.status==status)&&(type.isBlank()||it.kind==type)}.sortedByDescending{it.date}
 OverviewDisclosure("Spending by week"){WeeklySpending(s,rows,month)}
 if(LocalBudget.current.orbit&&rows.isEmpty())ArcticEmptyTransactions(search.isNotBlank()||account.isNotBlank()||status.isNotBlank()||type.isNotBlank())
 BText("${rows.size} transactions",muted=true)
 TransactionList(rows,s,"transactions",selection,busy,open)
}

@Composable private fun AccountArrangeList(state:BState,modifier:Modifier,onOpen:(String)->Unit,onScan:(String)->Unit,onAdd:()->Unit,onOrder:(List<String>)->Unit,onFinance:(String)->Unit={},onAddFinance:()->Unit={},onSubscription:(String)->Unit={},onAddSubscription:()->Unit={},onAddFinancePlan:(String)->Unit={},onEditFinanceAccount:(String)->Unit={}){
 val financeCollapsed=rememberAccountGroupCollapsed("section:finance",false)
 val subscriptionsCollapsed=rememberAccountGroupCollapsed("section:subscriptions")
 LazyColumn(modifier.fillMaxWidth().semantics{contentDescription="Accounts content"},contentPadding=PaddingValues(start=14.dp,end=14.dp,top=8.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  item("heading"){
   if(LocalBudget.current.orbit){CompactHeading("Accounts")
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Tap a header to expand or hide",Modifier.weight(1f),color=LocalBudget.current.muted,fontSize=11.sp);BAction("Add account",icon=16,onClick=onAdd)}}
   else{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){BText("Accounts",large=true)};BAction("Add account",icon=16,onClick=onAdd)};BText("Tap a header to expand or hide its rows.",muted=true)}
  }
  item("banks-heading"){ArcticSection("Banks","Cash and credit-card balances")}
  item("totals"){CompactBankTotals(state)}
  items(bankGroups(state.accounts),key={"bank-"+it.key}){group->BankAccountGroup(group,state,onOpen,onScan){ids->val remaining=ids.iterator();onOrder(state.accounts.map{if(it.id in ids)remaining.next()else it.id})}}
  item("finance-heading"){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Row(Modifier.weight(1f).clickable{financeCollapsed.value=!financeCollapsed.value}.semantics{contentDescription="${if(financeCollapsed.value)"Expand"else"Collapse"} Finance section";stateDescription=if(financeCollapsed.value)"Collapsed"else"Expanded"},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     AccountGroupChevron(financeCollapsed.value)
     Column{ArcticSection("Finance","${state.financeAccounts.size} providers · ${state.financing.size} plans")}
    }
    BAction("Add finance",icon=16){financeCollapsed.value=false;onAddFinance()}
   }
   if(financeCollapsed.value)state.financing.map{it.currency}.distinct().forEach{currency->BText("${bmoney(state.financeSummary(state.financing,currency).remaining,currency)} remaining",muted=true)}
  }
  if(!financeCollapsed.value){
   if(state.financeAccounts.isEmpty()&&state.financing.isEmpty())item("no-finance"){BText("Add a provider such as Affirm, then keep each purchase as its own plan.",muted=true)}
   items(state.financeAccounts,key={"financing-account-"+it.id}){a->AccountFinanceGroup(state,a,onFinance,onAddFinancePlan,onEditFinanceAccount)}
   if(state.financing.any{it.financeAccount.isBlank()})item("unassigned-financing"){AccountFinanceGroup(state,null,onFinance,onAddFinancePlan,onEditFinanceAccount)}
  }
  item("subscriptions-heading"){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Row(Modifier.weight(1f).clickable{subscriptionsCollapsed.value=!subscriptionsCollapsed.value}.semantics{contentDescription="${if(subscriptionsCollapsed.value)"Expand"else"Collapse"} Subscriptions section";stateDescription=if(subscriptionsCollapsed.value)"Collapsed"else"Expanded"},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     AccountGroupChevron(subscriptionsCollapsed.value)
     Column{ArcticSection("Subscriptions","${state.subscriptions.size} entries · ${state.subscriptions.count{it.status=="active"}} active")}
    }
    BAction("Add subscription",icon=16){subscriptionsCollapsed.value=false;onAddSubscription()}
   }
   state.subscriptions.filter{it.status=="active"}.map{it.currency}.distinct().forEach{currency->val total=state.subscriptions.filter{it.status=="active"&&it.currency==currency}.sumOf{it.annualEstimate()};BText("${bmoney((total+6)/12,currency)} / month equivalent · scheduled",muted=true)}
  }
  if(!subscriptionsCollapsed.value){
   if(state.subscriptions.isEmpty())item("no-subscriptions"){BText("Track memberships and services, including annual fees.",muted=true)}
   items(state.subscriptions,key={"subscription-account-"+it.id}){sub->AccountSubscriptionRow(sub,onSubscription)}
  }
 }
}
@Composable private fun WidgetPanel(s:BState,add:(String,String,String)->Unit){var type by remember{mutableStateOf("budget_account")};var account by remember{mutableStateOf(s.accounts.firstOrNull()?.id.orEmpty())};var size by remember{mutableStateOf("half")};BChoice("Widget type",type,listOf("budget_account" to "Account balance","budget_credit" to "Credit summary","budget_due" to "Payment due","budget_remaining" to "Monthly budget","budget_chart" to "Category spending","budget_recent" to "Recent transactions")){type=it;if(it=="budget_credit"&&s.accounts.firstOrNull{a->a.id==account}?.type!="credit")account=s.accounts.firstOrNull{a->a.type=="credit"}?.id.orEmpty()};BChoice("Widget account",account,listOf("" to "All matching accounts")+s.accounts.map{it.id to it.name}){account=it};BChoice("Widget size",size,listOf("half" to "Small","wide" to "Wide","compact" to "Compact")){size=it};BCard{BText("Preview");val a=s.accounts.firstOrNull{it.id==account};if(a!=null){BText(a.name);BText(bmoney(s.recorded(a),a.currency),large=true)}else BText("Combined ${s.settings.currency} summary");BText("${type.removePrefix("budget_")} · $size",muted=true)};BAction("Add to JC Hub",icon=0){add(type,account,size)}}
