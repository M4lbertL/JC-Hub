package com.jc.budget

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jc.hub.data.*
import java.time.*
import java.math.BigDecimal
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import org.json.*

internal fun plain(n:Long)=BigDecimal.valueOf(n,2).toPlainString()
@Composable internal fun FormSave(label:String="Save",save:()->Unit){val focusManager=LocalFocusManager.current;var error by remember{mutableStateOf<String?>(null)};error?.let{Text(it,color=LocalBudget.current.red)};BAction(label,Modifier.fillMaxWidth(),primary=true){try{focusManager.clearFocus();save();error=null}catch(e:Exception){error=e.message?:"Check the fields"}}}
@Composable internal fun AccountForm(old:BAccount?,state:BState,save:(BAccount)->Unit){
 var iconStyle by remember{mutableStateOf(old?.iconStyle?:"auto")}
 var bank by remember{mutableStateOf(old?.bank.orEmpty())};var name by remember{mutableStateOf(old?.name.orEmpty())};var type by remember{mutableStateOf(old?.type?:"chequing")};var currency by remember{mutableStateOf(old?.currency?:state.settings.currency)};var last by remember{mutableStateOf(old?.last4.orEmpty())}
 var opening by remember{mutableStateOf(plain(old?.opening?:0))};var since by remember{mutableStateOf(old?.openingDate?:LocalDate.now().toString())};var limit by remember{mutableStateOf(plain(old?.limit?:0))};var statement by remember{mutableStateOf(plain(old?.statement?:0))};var minimum by remember{mutableStateOf(plain(old?.minimum?:0))};var due by remember{mutableStateOf(old?.due.orEmpty())};var snapshot by remember{mutableStateOf(old?.snapshot?.let(::plain).orEmpty())};var snapKind by remember{mutableStateOf(old?.snapshotKind?:if(type=="credit")"Amount owed"else"Account balance")};var hidden by remember{mutableStateOf(old?.hidden?:false)}
 BField("Bank / institution",bank,{bank=it});BField("Account name",name,{name=it.take(80)})
 val editable=old==null||state.transactions.none{it.account==old.id||it.to==old.id}&&state.financing.none{it.account==old.id||it.payments.any{pay->pay.account==old.id}}&&state.statements.none{it.account==old.id}
 if(editable){BChoice("Account type",type,listOf("chequing" to "Chequing","credit" to "Credit card","savings" to "Savings","cash" to "Cash")){type=it};BChoice("Currency",currency,budgetCurrencies.map{it to it}){currency=it}}
 else BText("${old?.type} · $currency · Type and currency are fixed while transactions exist",muted=true)
 BField("Last four digits (optional)",last,{last=it.filter(Char::isDigit).take(4)})
 CardIconPicker(iconStyle,type,initiallyExpanded=false,onSelect={iconStyle=it})
 BField(if(type=="credit")"Opening amount owed"else"Opening balance",opening,{opening=it},number=true);BDateField("Opening date (YYYY-MM-DD)",since,{since=it})
 BText("Ledger balance includes posted transactions on or after the opening date. Bank snapshots stay separate.",muted=true)
 if(type=="credit"){BField("Credit limit",limit,{limit=it},true);if(old!=null&&state.statements.any{it.account==old.id})BText("Manage statement amounts and dates in Credit card statements.",muted=true)else{BField("Statement balance",statement,{statement=it},true);BField("Minimum payment",minimum,{minimum=it},true);BDateField("Payment due (YYYY-MM-DD, optional)",due,{due=it})}}
 BField("Recorded bank balance (optional)",snapshot,{snapshot=it},true)
 BChoice("Recorded balance label",snapKind,listOf("Account balance","Available balance","Current balance","Amount owed").map{it to it}){snapKind=it}
 BToggle("Hide on Overview",hidden,{hidden=it})
 FormSave("Save account"){
  val signed=opening.trim().startsWith('-');val value=inputAmount(opening.trim().removePrefix("-"),true)*(if(signed)-1 else 1)
  val updated=BAccount(old?.id?:bid(),bank.trim(),name.trim(),type,currency,value,LocalDate.parse(since).toString(),if(type=="credit")inputAmount(limit,true)else 0,last,snapshot.takeIf{it.isNotBlank()}?.let{val neg=it.startsWith('-');inputAmount(it.removePrefix("-"),true)*(if(neg)-1 else 1)},snapKind,if(snapshot!=old?.snapshot?.let(::plain).orEmpty())LocalDateTime.now().toString()else old?.snapshotDate.orEmpty(),if(type=="credit")inputAmount(statement,true)else 0,if(type=="credit")inputAmount(minimum,true)else 0,due,hidden,old?.balanceThrough.orEmpty(),old?.reconciledBalance,iconStyle)
  state.copy(accounts=state.accounts.filterNot{it.id==updated.id}+updated).validate();save(updated)
 }
}

@Composable internal fun EntryForm(state:BState,old:BTx?=null,preferred:String="",initialKind:String="expense",onConfirmedRepeat:((BTx)->Unit)?=null,onCreateCategory:((BCategory,()->Unit)->Unit)?=null,draftKey:String?=null,draftParent:String="",saveLabel:String="Save transaction",showAccountSummary:Boolean=false,save:(BTx)->Unit){
 val draftContext=LocalContext.current
 val draftStore=remember{BudgetDraftStore(draftContext.applicationContext)}
 val restored=remember(draftKey){draftKey?.let{draftStore.read(it)?.data}}
 val transactionId=remember{restored?.optString("txId")?.takeIf{it.isNotBlank()}?:old?.id?:bid()}
 fun restoredText(key:String,fallback:String)=if(restored?.has(key)==true)restored.optString(key)else fallback
 var draftError by remember{mutableStateOf<String?>(null)}
 var account by remember{mutableStateOf(restoredText("account",old?.account?:preferred.ifBlank{state.accounts.firstOrNull()?.id.orEmpty()}))};var target by remember{mutableStateOf(restoredText("target",old?.to.orEmpty()))};var funding by remember{mutableStateOf(restoredText("funding",""))};var kind by remember{mutableStateOf(restoredText("kind",old?.kind?.takeIf{it!="review"}?:if(old==null)initialKind else ""))};var amount by remember{mutableStateOf(restoredText("amount",old?.amount?.let(::plain).orEmpty()))};var date by remember{mutableStateOf(restoredText("date",old?.date?:LocalDate.now().toString()))};var description by remember{mutableStateOf(restoredText("description",old?.description.orEmpty()))};var category by remember{mutableStateOf(restoredText("category",old?.category?:"Other"))};var notes by remember{mutableStateOf(restoredText("notes",old?.notes.orEmpty()))};var status by remember{mutableStateOf(restoredText("status",old?.status?:"posted"))}
 var flow by remember{mutableStateOf(restoredText("flow",old?.direction?.ifBlank{"out"}?:"out"))}
 var forecast by remember{mutableStateOf(restoredText("forecast",old?.forecast.orEmpty()))}
 var splits by remember{mutableStateOf<List<Pair<String,String>>>(restored?.optJSONArray("splits")?.let{j->List(j.length()){i->j.getJSONArray(i).let{it.getString(0) to it.getString(1)}}}?:old?.splits?.entries?.map{it.key to plain(it.value)}?:emptyList())}
 var confirmRepeat by remember{mutableStateOf(false)}
 var addingCategory by remember{mutableStateOf(false)}
 val payload=JSONObject().put("txId",transactionId).put("account",account).put("target",target).put("funding",funding).put("kind",kind).put("amount",amount).put("date",date).put("description",description).put("category",category).put("notes",notes).put("status",status).put("forecast",forecast).put("flow",flow).put("splits",JSONArray().apply{splits.forEach{put(JSONArray(listOf(it.first,it.second)))}})
 if(old!=null)payload.put("original",draftTx(old))
 val originalPayload=remember{payload.toString()}
 val initialWasRestored=remember{restored!=null}
 if(draftKey!=null){
  SideEffect{if(payload.toString()!=originalPayload||initialWasRestored||draftParent.isNotBlank())runCatching{draftStore.save(draftKey,if(draftParent.isBlank())"entry"else"row",account,description.ifBlank{"Manual transaction"},payload,draftParent)}.onFailure{draftError="Could not save draft: ${it.message}. Keep this window open."}}
  Text(draftError?:"Draft stays saved on this phone when you close. Saving commits the transaction.",color=if(draftError!=null)LocalBudget.current.red else LocalBudget.current.muted,fontSize=12.sp)
 }
 if(LocalBudget.current.orbit)ArcticSection(if(old==null)"Transaction details"else"Review the details","Amount, date and category")

 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Box(Modifier.weight(1f)){BChoice("Transaction type",kind,listOf("expense" to "Expense","income" to "Income","refund" to "Refund","interest" to "Interest","transfer" to "Transfer","payment" to "Credit payment").filter{it.first!="interest"||state.accounts.firstOrNull{a->a.id==account}?.type!="credit"}){kind=it}}
  Box(Modifier.weight(1f)){ BChoice("Account",account,state.accounts.map{it.id to accountPickerLabel(it,state.accounts)}){account=it;target=""}}
 }
 val source=state.accounts.firstOrNull{it.id==account}
 if(showAccountSummary)HubTargetSummary(source)
 BField("Amount (${source?.currency?:state.settings.currency})",amount,{amount=it},true)
 if(kind=="payment"&&source?.type=="credit"){
  BText("Payment received by this card. It reduces debt and is excluded from income and spending.",muted=true)
  BChoice("Paid from",funding,listOf("" to "Untracked account · card only")+state.accounts.filter{it.type!="credit"&&it.currency==source.currency}.map{it.id to accountPickerLabel(it,state.accounts)}){funding=it}
  BText("Link the paying account only if this payment is not already recorded there.",muted=true)
 }else if(kind=="transfer"){
  BText("Transfers do not count as income or spending. Track this account only, or link the other account.",muted=true)
  BChoice("Transfer direction",flow,listOf("in" to "Money in", "out" to "Money out")){flow=it;target=""}
  BChoice("Other account",target,listOf("" to "Untracked account · this side only")+state.accounts.filter{it.id!=account&&it.currency==source?.currency&&(flow=="out"||it.type!="credit")}.map{it.id to accountPickerLabel(it,state.accounts)}){target=it}
 }else if(kind=="payment"){
  BText("Record a transfer or payment already made. This does not send money or count as spending.",muted=true)
  BChoice("Destination account",target,state.accounts.filter{it.id!=account&&it.currency==source?.currency&&if(kind=="payment")it.type=="credit"else it.type!="credit"}.map{it.id to accountPickerLabel(it,state.accounts)}){target=it}
  if(source?.type=="credit")BText("Choose the cash account used to make this payment as the source.",muted=true)
 }
 BDateField("Date (YYYY-MM-DD)",date,{date=it});Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(onClick={date=LocalDate.now().toString()}){Text("Today")};TextButton(onClick={date=LocalDate.now().minusDays(1).toString()}){Text("Yesterday")}}
 BField("Description",description,{description=it.take(240)})
 if(kind !in listOf("transfer","payment")){
  IllustratedCategoryChoice("Category",category,state.categories.filter{it.currency==source?.currency}){category=it}
  if(onCreateCategory!=null&&source!=null){
   TextButton(onClick={addingCategory=!addingCategory}){Text(if(addingCategory)"Cancel custom category"else"+ Add custom category")}
   if(addingCategory)ArcticPanel(Modifier.fillMaxWidth()){
    CategoryForm(null,source.currency){created->onCreateCategory(created){category=created.name;addingCategory=false}}
   }
  }
 }
 if(kind=="expense"){
  val matches=remember(date,account,state.subscriptions){runCatching{
   val whenDue=LocalDate.parse(date)
   val charges=state.subscriptions.filter{it.currency==state.account(account).currency&&(it.account.isBlank()||it.account==account)}.flatMap{it.chargesBetween(whenDue.minusDays(7),whenDue.plusDays(7))}
   charges.map{subscriptionForecastKey(it) to "${it.name} · ${it.date} · ${if(it.component=="annual")"annual fee"else"regular"} · ${bmoney(it.amount,it.currency)}"}+charges.groupBy{it.subscription to it.date}.filterValues{it.size>1}.map{(id,rows)->subscriptionCombinedKey(id.first,id.second) to "${rows.first().name} · ${id.second} · regular + annual fee · ${bmoney(rows.sumOf{it.amount},rows.first().currency)}"}
  }.getOrDefault(emptyList())}
  if(matches.isNotEmpty()||forecast.isNotBlank()){
   BChoice("Subscription forecast (optional)",forecast,listOf("" to "Separate purchase / no match")+matches+if(forecast.isNotBlank()&&matches.none{it.first==forecast})listOf(forecast to "Previous match · schedule changed")else emptyList()){forecast=it}
   BText("Match only if this expense pays that subscription charge. It replaces the same forecast in Projected; no new transaction is created.",muted=true)
  }
 }
 BChoice("Status",status,listOf("posted" to "Posted","pending" to "Pending")){status=it};BField("Notes",notes,{notes=it})
 if(kind in listOf("expense","refund")){
  BText("Split purchase (optional)",muted=true)
  splits.forEachIndexed{i,pair->BCard{BChoice("Split category ${i+1}",pair.first,(state.categories.map{it.name}+"Other").distinct().map{it to it}){v->splits=splits.toMutableList().apply{set(i,v to pair.second)}};BField("Split amount ${i+1}",pair.second,{v->splits=splits.toMutableList().apply{set(i,pair.first to v)}},true);TextButton(onClick={splits=splits.filterIndexed{j,_->j!=i}}){Text("Remove split")}}}
  if(splits.size<10)TextButton(onClick={splits=splits+("Other" to "")}){Text("Add split")}
 }
 if(onConfirmedRepeat!=null&&kind in listOf("expense","income","refund","interest"))BCheck("Allow an identical separate transaction only if intentional",confirmRepeat,{confirmRepeat=it})
 FormSave(saveLabel){
  val splitMap=if(kind in listOf("expense","refund"))splits.groupBy{it.first}.mapValues{it.value.sumOf{p->inputAmount(p.second)}}else emptyMap()
  val cardPayment=kind=="payment"&&source?.type=="credit"
  val txAccount=if(kind=="transfer"&&flow=="in"&&target.isNotBlank())target else if(cardPayment&&funding.isNotBlank())funding else account
  val txTarget=if(cardPayment){if(funding.isNotBlank())account else ""}else if(kind=="transfer"&&flow=="in"&&target.isNotBlank())account else if(kind in listOf("transfer","payment"))target else ""
  val tx=BTx(transactionId,txAccount,txTarget,LocalDate.parse(date).toString(),description.trim(),inputAmount(amount),if(kind=="transfer"&&txTarget.isNotBlank()&&state.account(txTarget).type=="credit")"payment"else kind,category,status,notes,old?.source?:"Manual",old?.batch.orEmpty(),old?.attachment.orEmpty(),System.currentTimeMillis(),splitMap,if(kind=="transfer"&&target.isEmpty())flow else "",if(kind=="expense")forecast else "")
  state.copy(transactions=state.transactions.filterNot{it.id==tx.id}+tx).validate();if(confirmRepeat&&onConfirmedRepeat!=null)onConfirmedRepeat(tx)else save(tx)
 }
}

@Composable internal fun CategoryForm(old:BCategory?,currency:String,save:(BCategory)->Unit){var name by remember{mutableStateOf(old?.name.orEmpty())};var limit by remember{mutableStateOf(plain(old?.limit?:0))};var iconStyle by remember{mutableStateOf(old?.iconStyle?:"auto")};val icon=old?.icon?:4;var color by remember{mutableIntStateOf(old?.color?:0)};var rollover by remember{mutableStateOf(old?.rollover?:false)}
 BField("Category name",name,{name=it.take(80)});BField("Monthly limit ($currency)",limit,{limit=it},true)
 CategoryIconPicker(iconStyle,name){iconStyle=it}
 BChoice("Accent",color.toString(),listOf("0" to "Cyan","1" to "Mint","2" to "Violet","3" to "Amber")){color=it.toInt()};BToggle("Carry last month's unused budget",rollover,{rollover=it});BText("Carryover adds unused base budget from the immediately previous month.",muted=true)
 FormSave("Save category"){require(name.isNotBlank());save(BCategory(old?.id?:bid(),name.trim(),currency,inputAmount(limit,true),icon,color,rollover,iconStyle))}
}
@Composable internal fun ProfileForm(account:BAccount,old:BProfile?,save:(BProfile)->Unit){var name by remember{mutableStateOf(old?.name?:"${account.bank} ${account.type}")};var layout by remember{mutableStateOf(old?.layout?:if(account.bank.contains(Regex("(?i)^(TD|Toronto.*Dominion)$")))if(account.type=="credit")"td_credit"else"td_deposit" else "auto")};var unsigned by remember{mutableStateOf(old?.unsigned?:"review")};var field by remember{mutableStateOf(old?.balanceField?:if(account.type=="credit")"Amount owed"else"Account balance")};var format by remember{mutableStateOf(old?.dateFormat?:"MMM d, yyyy")}
 BText(account.name,large=true);BText(if(account.type=="credit")"Purchases increase debt. Payments and refunds reduce it."else"Deposits increase cash. Spending decreases it.",muted=true)
 BField("Profile name",name,{name=it})
 BText("Saved only for ${account.name}. Other accounts keep their own layout and amount rules.",muted=true)
 BChoice("Bank transaction layout",layout,listOf("auto" to "Use selected account institution", "generic" to "Other bank · use my amount rules")+if(account.type=="credit")listOf("td_credit" to "TD credit card · purchases and payments", "ws_credit" to "Wealthsimple Credit · purchases, payments and pending badges")else listOf("td_deposit" to "TD chequing / savings · running balances", "ws_spending" to "Wealthsimple spending / chequing · running balances")){layout=it}
 BChoice("Unsigned transaction amounts mean",unsigned,listOf("review" to "Always ask me","money_in" to "Money received (chequing/savings)","purchase" to "Purchase (credit card)")){unsigned=it}
 BChoice("Header balance maps to",field,listOf("Account balance","Available balance","Current balance","Amount owed").map{it to it}){field=it}
 BChoice("Date format",format,listOf("MMM d, yyyy","MMMM d, yyyy","yyyy-MM-dd","MM/dd/yyyy","dd/MM/yyyy").map{it to it}){format=it}
 BText("Date headers apply to the rows below them. Smaller running balances are not imported as transactions. TD Visa purchases and payment acknowledgements are recognized automatically. Wealthsimple spending reads the large transaction amount and ignores the smaller balance next to its subtitle. Direct deposits are income; credit-card repayments are money-out transfers until explicitly linked to a card. TD chequing reads transaction blocks and ignores smaller running balances; e-transfers are always transfers. Recognized transfers retain their money-in or money-out direction without counting as income or spending. Unclear rows still need review.",muted=true)
 FormSave("Save scanner profile"){require(name.isNotBlank());save(BProfile(account.id,name,unsigned,field,format,layout))}
}
@Composable internal fun RuleForm(old:BRule?,state:BState,save:(BRule)->Unit){
 var term by remember{mutableStateOf(old?.contains.orEmpty())};var category by remember{mutableStateOf(old?.category?:"Other")};var enabled by remember{mutableStateOf(old?.enabled?:true)};var account by remember{mutableStateOf(old?.account.orEmpty())}
 var kind by remember{mutableStateOf(old?.kind.orEmpty())};var direction by remember{mutableStateOf(old?.direction.orEmpty())};var peer by remember{mutableStateOf(old?.peer.orEmpty())}
 BChoice("Rule account",account,listOf("" to "All accounts · categories only")+state.accounts.map{it.id to accountPickerLabel(it,state.accounts)}){account=it;kind="";peer="";direction=""}
 BField("Description contains",term,{term=it.take(120)})
 BChoice("Suggest category",category,(state.categories.map{it.name}+"Other").distinct().map{it to it}){category=it}
 val a=state.accounts.firstOrNull{it.id==account}
 if(a!=null){
  BChoice("Transaction behavior",kind,listOf("" to "Keep detected type","expense" to "Expense","income" to "Income","refund" to "Refund","transfer" to "Transfer","payment" to "Credit payment").filter{it.first!="transfer"||a.type!="credit"}){kind=it;peer="";direction=""}
  if(kind=="transfer")BChoice("Transfer direction",direction,listOf("" to "Use screenshot direction","in" to "Money in","out" to "Money out")){direction=it}
  if(kind in listOf("transfer","payment"))BChoice("Linked account",peer,listOf("" to "Untracked · this account only")+state.accounts.filter{it.id!=a.id&&it.currency==a.currency&&(kind!="payment"||if(a.type=="credit")it.type!="credit"else it.type=="credit")}.map{it.id to accountPickerLabel(it,state.accounts)}){peer=it}
 }
 BToggle("Enabled",enabled,{enabled=it})
 BText("Behavior rules apply only to the selected account. E-transfers stay transfers; choose a linked account only when it is yours.",muted=true)
 FormSave("Save merchant rule"){
  require(term.isNotBlank());val rule=BRule(old?.id?:bid(),term.trim(),category,enabled,account,kind,direction,peer)
  state.copy(rules=state.rules.filterNot{it.id==rule.id}+rule).validate();save(rule)
 }
}
@Composable internal fun BillForm(old:BBill?,state:BState,save:(BBill)->Unit){var name by remember{mutableStateOf(old?.name.orEmpty())};var account by remember{mutableStateOf(old?.account?:state.accounts.firstOrNull()?.id.orEmpty())};var amount by remember{mutableStateOf(old?.amount?.let(::plain).orEmpty())};var due by remember{mutableStateOf(old?.due?:LocalDate.now().plusDays(7).toString())};var monthly by remember{mutableStateOf(old?.monthly?:false)};var reminder by remember{mutableStateOf(old?.reminder?:false)};var days by remember{mutableStateOf((old?.daysBefore?:3).toString())};var matched by remember{mutableStateOf(old?.matchedTx.orEmpty())}
 BField("Bill name",name,{name=it});BChoice("Account",account,state.accounts.map{it.id to accountPickerLabel(it,state.accounts)}){account=it};BField("Amount",amount,{amount=it},true);BDateField("Due date (YYYY-MM-DD)",due,{due=it});BToggle("Repeat monthly after marking paid",monthly,{monthly=it});BToggle("Reminder notification",reminder,{reminder=it});BChoice("Remind before due",days,listOf(0,1,3,7).map{it.toString() to "$it days"}){days=it}
 BChoice("Link existing transaction (optional)",matched,listOf("" to "No linked transaction")+state.transactions.filter{it.status=="posted"&&(it.account==account||it.to==account)&&it.kind in listOf("expense","payment","transfer")}.sortedByDescending{it.date}.take(100).map{it.id to "${it.date} · ${it.description} · ${plain(it.amount)}"}){matched=it};BText("Link a transaction already recorded, then mark the bill paid. This avoids counting it twice.",muted=true)
 FormSave("Save bill"){require(name.isNotBlank());save(BBill(old?.id?:bid(),name.trim(),account,inputAmount(amount),LocalDate.parse(due).toString(),monthly,days.toInt(),reminder,old?.paid?:false,matched))}
}
