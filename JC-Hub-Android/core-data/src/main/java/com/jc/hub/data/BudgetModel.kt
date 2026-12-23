package com.jc.hub.data

import org.json.*
import java.time.*
import java.util.UUID
import java.math.BigDecimal

fun bid()=UUID.randomUUID().toString()
val budgetCurrencies=listOf("CAD","USD","PHP","EUR","GBP")
val budgetCategoryIconStyles=listOf("auto","grocery","coffee","fuel","shopping","home","health","games","receipt","income","bank","subscriptions","utilities","phone","insurance","education","travel","gifts","clothing","pets","personal","pharmacy","car","tax","restaurant","entertainment","financing")
val budgetCardIconStyles=listOf("auto","ice","graphite","platinum","gold","emerald","purple","copper","frost","constellation","coral","wallet","savings")
data class BAccount(val id:String=bid(),val bank:String="",val name:String,val type:String="chequing",val currency:String="CAD",val opening:Long=0,val openingDate:String=LocalDate.now().toString(),val limit:Long=0,val last4:String="",val snapshot:Long?=null,val snapshotKind:String="Account balance",val snapshotDate:String="",val statement:Long=0,val minimum:Long=0,val due:String="",val hidden:Boolean=false,val balanceThrough:String="",val reconciledBalance:Long?=null,val iconStyle:String="auto")
data class BTx(val id:String=bid(),val account:String,val to:String="",val date:String=LocalDate.now().toString(),val description:String,val amount:Long,val kind:String="expense",val category:String="Other",val status:String="posted",val notes:String="",val source:String="Manual",val batch:String="",val attachment:String="",val updated:Long=System.currentTimeMillis(),val splits:Map<String,Long> = emptyMap(),val direction:String="",val forecast:String="")
data class BCategory(val id:String=bid(),val name:String,val currency:String="CAD",val limit:Long=0,val icon:Int=0,val color:Int=0,val rollover:Boolean=false,val iconStyle:String="auto")
data class BRule(val id:String=bid(),val contains:String,val category:String,val enabled:Boolean=true,val account:String="",val kind:String="",val direction:String="",val peer:String="")
data class BProfile(val account:String,val name:String,val unsigned:String="review",val balanceField:String="Account balance",val dateFormat:String="MMM d, yyyy",val layout:String="auto")
data class BBill(val id:String=bid(),val name:String,val account:String,val amount:Long,val due:String,val monthly:Boolean=false,val daysBefore:Int=3,val reminder:Boolean=false,val paid:Boolean=false,val matchedTx:String="")
data class BBatch(val id:String,val created:Long,val added:List<String>,val replaced:List<BTx> = emptyList())
data class BSettings(val currency:String="CAD",val palette:String="navy",val accent:String="cyan",val raised:Boolean=true,val biometric:Boolean=false,val retainScreenshots:Boolean=false,val layout:String="orbit",val motion:Boolean=true,val compactOverview:Boolean=true)
data class BState(val accounts:List<BAccount> = emptyList(),val transactions:List<BTx> = emptyList(),val categories:List<BCategory> = listOf(BCategory(name="Food"),BCategory(name="Housing"),BCategory(name="Transport"),BCategory(name="Shopping"),BCategory(name="Other")),val rules:List<BRule> = emptyList(),val profiles:List<BProfile> = emptyList(),val bills:List<BBill> = emptyList(),val batches:List<BBatch> = emptyList(),val limits:Map<String,Long> = emptyMap(),val settings:BSettings=BSettings(),val financing:List<BFinance> = emptyList(),val monthPlans:List<BMonthPlan> = emptyList(),val statements:List<BStatement> = emptyList(),val financeAccounts:List<BFinanceAccount> = emptyList(),val subscriptions:List<BSubscription> = emptyList()){
 fun account(id:String)=accounts.firstOrNull{it.id==id}?:error("Account no longer exists")
 fun balance(a:BAccount):Long=balanceAt(a,"9999-12-31")
 fun balanceAt(a:BAccount,cutoff:String):Long{
  val anchored=a.reconciledBalance!=null&&a.balanceThrough<=cutoff
  val base=if(anchored)requireNotNull(a.reconciledBalance)else a.opening
  return transactions.filter{it.status=="posted"&&it.date<=cutoff&&if(anchored)it.date>a.balanceThrough else it.date>=a.openingDate}.fold(base){total,t->Math.addExact(total,impact(t,a))}
 }
 fun recorded(a:BAccount)=a.snapshot?:balance(a)
 fun spending(month:String,currency:String,accountId:String=""):Long=transactions.filter{it.status=="posted"&&it.date.startsWith(month)&&account(it.account).currency==currency&&(accountId.isEmpty()||it.account==accountId)}.fold(0L){sum,t->Math.addExact(sum,when(t.kind){"expense"->t.amount;"refund"->-t.amount;else->0})}
 fun income(month:String,currency:String)=transactions.filter{it.status=="posted"&&it.date.startsWith(month)&&account(it.account).currency==currency&&it.kind in listOf("income","interest")}.sumOf{it.amount}
 fun categorySpent(name:String,month:String,currency:String):Long=transactions.filter{it.status=="posted"&&it.date.startsWith(month)&&account(it.account).currency==currency&&it.kind in listOf("expense","refund")}.sumOf{t->val amount=if(t.splits.isEmpty()){if(t.category==name)t.amount else 0}else t.splits[name]?:0;amount*(if(t.kind=="refund")-1 else 1)}
 fun effectiveLimit(c:BCategory,month:String):Long{if(!c.rollover)return c.limit;val previous=YearMonth.parse(month).minusMonths(1).toString();return c.limit+maxOf(0,c.limit-categorySpent(c.name,previous,c.currency))}
}
fun impact(t:BTx,a:BAccount):Long=when{
 t.account==a.id->when(t.kind){"expense"->if(a.type=="credit")t.amount else -t.amount;"refund","income","interest"->if(a.type=="credit")-t.amount else t.amount;"transfer"->if(t.direction=="in")t.amount else -t.amount;"payment"->-t.amount;else->0}
 t.to==a.id->if(a.type=="credit")-t.amount else t.amount
 else->0
}
fun bmoney(minor:Long,currency:String="CAD")="$currency ${BigDecimal.valueOf(minor,2).toPlainString()}"
fun bamount(text:String,allowZero:Boolean=false):Long{
 val value=text.trim().replace(",","").removePrefix("$")
 require(value.matches(Regex("[0-9]{1,9}(\\.[0-9]{1,2})?"))){"Enter an amount with up to two decimals"}
 val minor=BigDecimal(value).movePointRight(2).longValueExact();require(minor>0||allowZero&&minor==0L){"Amount must be greater than zero"};return minor
}
fun BState.validate():BState{
 require(accounts.size<=100&&transactions.size<=30000&&categories.size<=200&&rules.size<=500&&profiles.size<=100&&bills.size<=500&&batches.size<=200){"This file exceeds the supported data limits"}
 require(accounts.map{it.id}.distinct().size==accounts.size&&transactions.map{it.id}.distinct().size==transactions.size){"Duplicate record IDs"}
 accounts.forEach{a->require(a.id.isNotBlank()&&a.name.isNotBlank()&&a.name.length<=80&&a.bank.length<=80&&a.type in listOf("chequing","credit","savings","cash")&&a.currency in budgetCurrencies&&(a.last4.isEmpty()||a.last4.matches(Regex("[0-9]{4}")))&&a.limit in 0..99999999999L&&a.opening in -99999999999L..99999999999L&&a.statement in 0..99999999999L&&a.minimum in 0..99999999999L&&(a.snapshot==null||a.snapshot in -99999999999L..99999999999L));LocalDate.parse(a.openingDate);if(a.due.isNotBlank())LocalDate.parse(a.due);require(a.snapshotKind.length<80&&a.snapshotDate.length<80&&a.iconStyle in budgetCardIconStyles);require((a.reconciledBalance==null)==a.balanceThrough.isBlank());if(a.balanceThrough.isNotBlank()){LocalDate.parse(a.balanceThrough);require(requireNotNull(a.reconciledBalance) in -99999999999L..99999999999L)}}
 require(listOf(categories.map{it.id},rules.map{it.id},bills.map{it.id},batches.map{it.id},profiles.map{it.account}).all{ids->ids.none{it.isBlank()}&&ids.distinct().size==ids.size}){"Duplicate or empty IDs"}
 require(categories.map{it.currency+"|"+it.name.lowercase()}.distinct().size==categories.size){"Category names must be unique within a currency"}
 require(settings.currency in budgetCurrencies&&settings.palette in listOf("navy","charcoal","light")&&settings.accent in listOf("cyan","blue","mint","violet","amber")&&settings.layout in listOf("orbit","slate"))
 transactions.forEach{t->val a=account(t.account);require(t.description.isNotBlank()&&t.description.length<=240&&t.notes.length<=20000&&t.amount in 1..99999999999L&&t.kind in listOf("expense","income","refund","interest","transfer","payment")&&t.status in listOf("posted","pending"));LocalDate.parse(t.date);require(t.kind!="interest"||a.type!="credit"){"Record credit-card interest charges as an expense"}
  require(t.forecast.isBlank()||t.kind=="expense"&&t.forecast.startsWith("subscription:")&&t.forecast.length<=260){"Only an expense can match a subscription forecast"}
  // A card-only payment reduces this card's debt without inventing a cash withdrawal.
  if(t.kind=="payment"&&a.type=="credit"&&t.to.isEmpty()){require(t.splits.isEmpty()){"Payments cannot have category splits"}}
  else if(t.kind=="transfer"&&t.to.isEmpty()){require(a.type!="credit"&&t.direction in listOf("in","out")){"Choose transfer direction"};require(t.splits.isEmpty())}
  else if(t.kind in listOf("transfer","payment")){val target=account(t.to);require(target.id!=a.id&&target.currency==a.currency&&a.type!="credit"){"Transfers require different accounts in the same currency; source cannot be credit"};require((t.kind=="payment")== (target.type=="credit")){"Choose Credit payment for a credit-card destination"}}else require(t.to.isEmpty())
  require(t.direction.isEmpty()||t.kind=="transfer"&&t.to.isEmpty()&&t.direction in listOf("in","out"))
  require(t.splits.isEmpty()||t.splits.values.all{it>0}&&t.splits.values.fold(0L,Math::addExact)==t.amount){"Split amounts must equal the transaction amount"}
  require(t.attachment.isEmpty()||t.attachment.matches(Regex("[a-zA-Z0-9-]+\\.png"))){"Invalid screenshot reference"}
 }
 categories.forEach{require(it.name.isNotBlank()&&it.name.length<=80&&it.currency in budgetCurrencies&&it.limit in 0..99999999999L&&it.icon in 0..15&&it.color in 0..10&&it.iconStyle in budgetCategoryIconStyles)}
 rules.forEach{require(it.contains.isNotBlank()&&it.contains.length<=120&&it.category.isNotBlank()&&it.category.length<=80);if(it.account.isNotEmpty())account(it.account)
  require(it.kind in listOf("","expense","income","refund","interest","transfer","payment")&&it.direction in listOf("","in","out"))
  require(it.kind.isBlank()||it.account.isNotBlank()){"Transaction behavior rules must belong to one account"}
  if(it.peer.isNotBlank()){val a=account(it.account);val other=account(it.peer);require(a.id!=other.id&&a.currency==other.currency){"Rule accounts must differ and use the same currency"};require(it.kind in listOf("transfer","payment"))}
 }
 profiles.forEach{val a=account(it.account);require(it.unsigned in listOf("review","money_in","purchase"));require(it.layout in listOf("auto","generic","td_credit","td_deposit","ws_credit","ws_spending"));require(it.layout !in listOf("td_credit","ws_credit")||a.type=="credit");require(it.layout !in listOf("td_deposit","ws_spending")||a.type!="credit")}
 bills.forEach{account(it.account);LocalDate.parse(it.due);require(it.amount in 1..99999999999L&&it.name.isNotBlank()&&it.name.length<=120&&it.daysBefore in 0..30)}
 require(limits.values.all{it in 0..99999999999L});limits.keys.forEach{val parts=it.split("|");require(parts.size==2&&parts[0] in budgetCurrencies);YearMonth.parse(parts[1])};accounts.forEach{balance(it)}
 require(statements.size<=3000 && statements.map{it.id}.distinct().size==statements.size)
 statements.forEach { st ->
  require(account(st.account).type=="credit" && st.id.isNotBlank())
  val opened=LocalDate.parse(st.opened);val closed=LocalDate.parse(st.closed);val due=LocalDate.parse(st.due)
  require(opened<=closed && closed<=due){"Check the statement dates"}
  require(st.previous in -99999999999L..99999999999L && st.balance in 0..99999999999L && st.minimum in 0..st.balance){"Check statement amounts"}
  require(statements.none{it.id!=st.id && it.account==st.account && it.opened<=st.closed && st.opened<=it.closed}){"Statement periods overlap"}
 }
 validateFinancing();validateSubscriptions()
 return this
}

object BudgetJson{
 private fun obj(vararg pairs:Pair<String,Any?>)=JSONObject().apply{pairs.forEach{(k,v)->put(k,v?:JSONObject.NULL)}}
 private fun array(values:List<JSONObject>)=JSONArray().apply{values.forEach{put(it)}}
 private fun map(m:Map<String,Long>)=JSONObject().apply{m.forEach{(k,v)->put(k,v)}}
 private fun longs(o:JSONObject)=o.keys().asSequence().associateWith{o.getLong(it)}
 private fun strings(a:JSONArray)=List(a.length()){a.getString(it)}
 private fun rows(o:JSONObject,key:String)=o.optJSONArray(key)?.let{a->List(a.length()){a.getJSONObject(it)}}?:emptyList()
 private fun account(a:BAccount)=obj("id" to a.id,"bank" to a.bank,"name" to a.name,"type" to a.type,"currency" to a.currency,"opening" to a.opening,"openingDate" to a.openingDate,"limit" to a.limit,"last4" to a.last4,"snapshot" to a.snapshot,"snapshotKind" to a.snapshotKind,"snapshotDate" to a.snapshotDate,"statement" to a.statement,"minimum" to a.minimum,"due" to a.due,"hidden" to a.hidden,"balanceThrough" to a.balanceThrough,"reconciledBalance" to a.reconciledBalance,"iconStyle" to a.iconStyle)
 private fun tx(t:BTx)=obj("id" to t.id,"account" to t.account,"to" to t.to,"date" to t.date,"description" to t.description,"amount" to t.amount,"kind" to t.kind,"category" to t.category,"status" to t.status,"notes" to t.notes,"source" to t.source,"batch" to t.batch,"attachment" to t.attachment,"updated" to t.updated,"splits" to map(t.splits),"direction" to t.direction,"forecast" to t.forecast)
 private fun tx(o:JSONObject)=BTx(o.getString("id"),o.getString("account"),o.optString("to"),o.getString("date"),o.getString("description"),o.getLong("amount"),o.getString("kind"),o.optString("category","Other"),o.optString("status","posted"),o.optString("notes"),o.optString("source","Import"),o.optString("batch"),o.optString("attachment"),o.optLong("updated",0),longs(o.optJSONObject("splits")?:JSONObject()),o.optString("direction"),o.optString("forecast"))
 private fun finance(p:BFinance)=obj("finalDue" to p.finalDue,"exactTerm" to p.exactTerm,"cycle" to p.cycle,"financeAccount" to p.financeAccount,"id" to p.id,"name" to p.name,"currency" to p.currency,"purchase" to p.purchase,"total" to p.total,"monthly" to p.monthly,"months" to p.months,"firstDue" to p.firstDue,"account" to p.account,"reminder" to p.reminder,"payments" to array(p.payments.map{obj("id" to it.id,"installment" to it.installment,"date" to it.date,"amount" to it.amount,"tx" to it.tx,"account" to it.account,"historical" to it.historical,"scheduleAmount" to it.scheduleAmount)}))
 fun encode(s:BState):String= obj("financeAccounts" to array(s.financeAccounts.map{obj("id" to it.id,"provider" to it.provider,"name" to it.name)}),"subscriptions" to array(s.subscriptions.map{obj("id" to it.id,"name" to it.name,"currency" to it.currency,"amount" to it.amount,"cycle" to it.cycle,"nextDate" to it.nextDate,"annualFee" to it.annualFee,"annualDate" to it.annualDate,"status" to it.status,"account" to it.account,"reminder" to it.reminder,"daysBefore" to it.daysBefore,"notes" to it.notes,"trialEnd" to it.trialEnd,"trialReminder" to it.trialReminder,"trialDaysBefore" to it.trialDaysBefore,"priceHistory" to array(it.priceHistory.map{h->obj("id" to h.id,"effective" to h.effective,"amount" to h.amount,"currency" to h.currency,"cycle" to h.cycle,"annualFee" to h.annualFee)}))}),"statements" to array(s.statements.map{obj("id" to it.id,"account" to it.account,"opened" to it.opened,"closed" to it.closed,"due" to it.due,"previous" to it.previous,"balance" to it.balance,"minimum" to it.minimum)}),"financing" to array(s.financing.map(::finance)),"monthPlans" to array(s.monthPlans.map{obj("month" to it.month,"currency" to it.currency,"income" to it.income)}),"schema" to 1,"accounts" to array(s.accounts.map(::account)),"transactions" to array(s.transactions.map(::tx)),"categories" to array(s.categories.map{obj("id" to it.id,"name" to it.name,"currency" to it.currency,"limit" to it.limit,"icon" to it.icon,"color" to it.color,"rollover" to it.rollover,"iconStyle" to it.iconStyle)}),"rules" to array(s.rules.map{obj("id" to it.id,"contains" to it.contains,"category" to it.category,"enabled" to it.enabled,"account" to it.account,"kind" to it.kind,"direction" to it.direction,"peer" to it.peer)}),"profiles" to array(s.profiles.map{obj("account" to it.account,"name" to it.name,"unsigned" to it.unsigned,"balanceField" to it.balanceField,"dateFormat" to it.dateFormat,"layout" to it.layout)}),"bills" to array(s.bills.map{obj("id" to it.id,"name" to it.name,"account" to it.account,"amount" to it.amount,"due" to it.due,"monthly" to it.monthly,"daysBefore" to it.daysBefore,"reminder" to it.reminder,"paid" to it.paid,"matchedTx" to it.matchedTx)}),"batches" to array(s.batches.map{obj("id" to it.id,"created" to it.created,"added" to JSONArray(it.added),"replaced" to array(it.replaced.map(::tx)))}),"limits" to map(s.limits),"settings" to obj("currency" to s.settings.currency,"palette" to s.settings.palette,"accent" to s.settings.accent,"raised" to s.settings.raised,"biometric" to s.settings.biometric,"retainScreenshots" to s.settings.retainScreenshots,"layout" to s.settings.layout,"motion" to s.settings.motion,"compactOverview" to s.settings.compactOverview)).toString()
 fun decode(text:String):BState{
  require(text.length<=20_000_000){"Backup is too large"};val o=JSONObject(text);require(o.getInt("schema")==1){"Unsupported backup version"};val p=o.optJSONObject("settings")?:JSONObject()
  return BState(
   rows(o,"accounts").map{a->BAccount(a.getString("id"),a.optString("bank"),a.getString("name"),a.getString("type"),a.getString("currency"),a.optLong("opening"),a.getString("openingDate"),a.optLong("limit"),a.optString("last4"),if(a.isNull("snapshot"))null else a.getLong("snapshot"),a.optString("snapshotKind","Account balance"),a.optString("snapshotDate"),a.optLong("statement"),a.optLong("minimum"),a.optString("due"),a.optBoolean("hidden"),a.optString("balanceThrough"),if(a.isNull("reconciledBalance"))null else a.getLong("reconciledBalance"),a.optString("iconStyle","auto"))},rows(o,"transactions").map(::tx),
   rows(o,"categories").map{BCategory(it.getString("id"),it.getString("name"),it.getString("currency"),it.optLong("limit"),it.optInt("icon"),it.optInt("color"),it.optBoolean("rollover"),it.optString("iconStyle","auto"))},
   rows(o,"rules").map{BRule(it.getString("id"),it.getString("contains"),it.getString("category"),it.optBoolean("enabled",true),it.optString("account"),it.optString("kind"),it.optString("direction"),it.optString("peer"))},
   rows(o,"profiles").map{BProfile(it.getString("account"),it.getString("name"),it.optString("unsigned","review"),it.optString("balanceField","Account balance"),it.optString("dateFormat","MMM d, yyyy"),it.optString("layout","auto"))},
   rows(o,"bills").map{BBill(it.getString("id"),it.getString("name"),it.getString("account"),it.getLong("amount"),it.getString("due"),it.optBoolean("monthly"),it.optInt("daysBefore",3),it.optBoolean("reminder"),it.optBoolean("paid"),it.optString("matchedTx"))},
   rows(o,"batches").map{BBatch(it.getString("id"),it.getLong("created"),strings(it.getJSONArray("added")),rows(it,"replaced").map(::tx))},longs(o.optJSONObject("limits")?:JSONObject()),
   BSettings(p.optString("currency","CAD"),p.optString("palette","navy"),p.optString("accent","cyan"),p.optBoolean("raised",true),p.optBoolean("biometric"),p.optBoolean("retainScreenshots"),p.optString("layout","orbit"),p.optBoolean("motion",true),p.optBoolean("compactOverview",true)),
   rows(o,"financing").map{f->BFinance(f.getString("id"),f.getString("name"),f.getString("currency"),f.getLong("purchase"),f.getLong("total"),f.getLong("monthly"),f.getInt("months"),f.getString("firstDue"),f.optString("account"),f.optBoolean("reminder"),rows(f,"payments").map{BFinancePayment(it.getString("id"),it.getInt("installment"),it.getString("date"),it.getLong("amount"),it.optString("tx"),it.optString("account"),it.optBoolean("historical"),if(it.has("scheduleAmount")&&!it.isNull("scheduleAmount"))it.getLong("scheduleAmount")else null)},f.optString("financeAccount"),f.optString("cycle","monthly"),f.optString("finalDue"),f.optBoolean("exactTerm"))},
   rows(o,"monthPlans").map{BMonthPlan(it.getString("month"),it.getString("currency"),it.optLong("income"))},rows(o,"statements").map{BStatement(it.getString("id"),it.getString("account"),it.getString("opened"),it.getString("closed"),it.getString("due"),it.getLong("previous"),it.getLong("balance"),it.getLong("minimum"))},
   rows(o,"financeAccounts").map{BFinanceAccount(it.getString("id"),it.getString("provider"),it.getString("name"))},
   rows(o,"subscriptions").map{BSubscription(it.getString("id"),it.getString("name"),it.optString("currency","CAD"),it.getLong("amount"),it.optString("cycle","monthly"),it.getString("nextDate"),it.optLong("annualFee"),it.optString("annualDate"),it.optString("status","active"),it.optString("account"),it.optBoolean("reminder"),it.optInt("daysBefore",3),it.optString("notes"),it.optString("trialEnd"),it.optBoolean("trialReminder"),it.optInt("trialDaysBefore",3),rows(it,"priceHistory").map{h->BSubscriptionPrice(h.getString("id"),h.optString("effective"),h.getLong("amount"),h.getString("currency"),h.getString("cycle"),h.getLong("annualFee"))})}).validate()
 }
}
