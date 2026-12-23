package com.jc.budget

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.font.FontWeight
import com.jc.hub.data.*
import java.time.*

@Composable internal fun MonthlyRoomPanel(s:BState,month:String,currency:String,edit:()->Unit,financing:()->Unit){
 val r=s.monthRoom(month,currency)
 var expanded by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{expanded=!expanded}.semantics{contentDescription="Leeway breakdown";stateDescription=if(expanded)"Expanded"else"Collapsed"},verticalAlignment=Alignment.CenterVertically){
   Text("Monthly leeway",Modifier.weight(1f),color=LocalBudget.current.text,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
   Text(bmoney(r.leeway,currency),color=if(r.leeway<0)LocalBudget.current.red else LocalBudget.current.cyan,fontSize=16.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)
   Text(if(expanded)" ⌃"else" ⌄",color=LocalBudget.current.cyan)
  }
  Text("$month · Cash after financing & saved bills",color=LocalBudget.current.muted,fontSize=12.sp,lineHeight=16.sp)
  if(expanded){
   BText("Ledger cash: ${bmoney(r.cash,currency)}",muted=true)
   BText("Unpaid financing: ${bmoney(r.financingDue,currency)} · bills: ${bmoney(r.billsDue,currency)}",muted=true)
   if(r.unassignedDue>0)BText("Includes ${bmoney(r.unassignedDue,currency)} of financing without an assigned account.",muted=true)
   if(r.cardFinancingDue>0)BText("Financing scheduled to credit cards: ${bmoney(r.cardFinancingDue,currency)} — future debt, excluded from cash withdrawals.",muted=true)
   BText("Income received: ${bmoney(r.income,currency)} · spending: ${bmoney(r.spending,currency)}",muted=true)
   BText("Income still expected: ${bmoney(r.expectedRemaining,currency)}",muted=true)
   BText("Projected leeway with that income: ${bmoney(r.projected,currency)}",muted=true)
   BText("Subscriptions and card statements are reviewed separately. Current credit-card debt and future purchases are not cash.",muted=true)
   Row{TextButton(onClick=edit){Text("Plan income")};TextButton(onClick=financing){Text("Financing tracker")}}
  }
 }
}
@Composable internal fun MonthlyIncomeForm(s:BState,month:String,currency:String,save:(BMonthPlan)->Unit){
 var income by remember{mutableStateOf(plain(s.monthPlans.firstOrNull{it.month==month&&it.currency==currency}?.income?:0))}
 BField("Expected total income ($currency)",income,{income=it},true)
 BText("Your total expected income for $month, including income already received. Remaining expected income falls as posted income arrives. This does not add a transaction.",muted=true)
 FormSave("Save monthly income plan"){save(BMonthPlan(month,currency,inputAmount(income,true)))}
}
@Composable internal fun FinancingPanel(s:BState,onEdit:(String)->Unit,onPayment:(String,Int,String)->Unit,onAddAccount:()->Unit={},onAccount:(String)->Unit={},onPaid:((String,Int,Boolean)->Unit)?=null,onPayments:()->Unit={}){
 BAction("Payments this month",Modifier.fillMaxWidth(),icon=8,primary=true,onClick=onPayments)
 if(LocalBudget.current.orbit)ArcticBanner("Financing","Provider accounts and individual plans",R.drawable.arctic_lighthouse)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  BAction("Add financing account",Modifier.weight(1f),icon=16,onClick=onAddAccount)
  BAction("Add financing plan",Modifier.weight(1f),icon=16){onEdit("")}
 }
 BText("A financing account groups your plans with a lender such as Affirm. Payment accounts are your bank or card used to pay.",muted=true)
 s.financeAccounts.forEach{a->
  ArcticPanel(Modifier.fillMaxWidth().clickable{onAccount(a.id)}.semantics{contentDescription="Open financing account ${financeAccountLabel(a)}"}){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
    ArcticIcon(R.drawable.category_icon_financing,Modifier.size(43.dp))
    Column(Modifier.weight(1f)){BText(a.name,large=true);BText(a.provider,muted=true)}
    Text("›",color=LocalBudget.current.cyan,fontSize=24.sp)
   }
   val plans=s.financing.filter{it.financeAccount==a.id}
   BText("${plans.size} financing plans",muted=true)
   (plans.map{it.currency}.distinct().ifEmpty{listOf(s.settings.currency)}).forEach{currency->
    val total=s.financeSummary(plans,currency)
    BText("${bmoney(total.remaining,currency)} remaining",large=true)
    BText("Due this month: ${bmoney(total.dueThisMonth,currency)}",muted=true)
   }
  }
 }
 val unassigned=s.financing.filter{it.financeAccount.isBlank()}
 if(unassigned.isNotEmpty())ArcticSection("Unassigned plans","Existing plans stay here until you choose a financing account.")
 if(s.financing.isEmpty())BText("Create a financing account, then add each purchase as a separate plan.",muted=true)
 FinancePlanList(s,unassigned,onEdit,onPayment,onPaid)
}

@Composable internal fun FinanceAccountPanel(s:BState,a:BFinanceAccount,edit:()->Unit,add:()->Unit,onEdit:(String)->Unit,onPayment:(String,Int,String)->Unit,onPaid:((String,Int,Boolean)->Unit)?=null){
 val plans=s.financing.filter{it.financeAccount==a.id}
 if(LocalBudget.current.orbit)ArcticBanner(a.name,a.provider,R.drawable.arctic_lighthouse)
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
  BAction("Add plan to this account",Modifier.weight(1f),icon=16,onClick=add)
  BAction("Edit financing account",Modifier.weight(1f),icon=13,onClick=edit)
 }
 (plans.map{it.currency}.distinct().ifEmpty{listOf(s.settings.currency)}).forEach{currency->
  val sum=s.financeSummary(plans,currency)
  ArcticPanel(Modifier.fillMaxWidth()){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
    OrbitGauge(if(sum.paid+sum.remaining>0)sum.paid.toFloat()/(sum.paid+sum.remaining)else null,LocalBudget.current.mint,Modifier.width(80.dp)){
     Column(horizontalAlignment=Alignment.CenterHorizontally){BText(sum.count.toString(),large=true);Text("plans",fontSize=10.sp)}
    }
    Column(Modifier.weight(1f)){BText("Remaining · $currency",muted=true);BText(visualMoney(sum.remaining),large=true)}
   }
   Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
    ArcticMetric("Paid",sum.paid,LocalBudget.current.mint,Modifier.weight(1f))
    ArcticMetric("Due this month",sum.dueThisMonth,LocalBudget.current.cyan,Modifier.weight(1f))
   }
   BText(sum.nextDate?.let{"Next due $it · ${bmoney(sum.nextAmount,currency)}"}?:"No unpaid installments",muted=true)
  }
 }
 if(plans.isEmpty())BText("No plans yet. Add each financed purchase with its own term and payment schedule.",muted=true)
 FinancePlanList(s,plans,onEdit,onPayment,onPaid)
}
@Composable internal fun FinanceAccountForm(s:BState,old:BFinanceAccount?,save:(BFinanceAccount)->Unit,remove:(String)->Unit){
 var provider by remember{mutableStateOf(old?.provider.orEmpty())};var name by remember{mutableStateOf(old?.name.orEmpty())};var deleting by remember{mutableStateOf(false)}
 BField("Provider / lender",provider,{provider=it.take(80)})
 BField("Financing account name (optional)",name,{name=it.take(80)})
 BText("For example: provider Affirm, account Personal. Add multiple plans inside this account.",muted=true)
 FormSave("Save financing account"){save(BFinanceAccount(old?.id?:bid(),provider.trim(),name.trim().ifBlank{provider.trim()}))}
 if(old!=null){
  if(s.financing.any{it.financeAccount==old.id})BText("Move or delete the plans before deleting this financing account.",muted=true)
  else TextButton(onClick={deleting=true}){Text("Delete empty financing account",color=LocalBudget.current.red)}
 }
 if(deleting)AlertDialog(onDismissRequest={deleting=false},title={Text("Delete financing account?")},text={Text("Only this empty provider account will be deleted. Bank accounts and ledger transactions are kept.")},confirmButton={TextButton(onClick={remove(requireNotNull(old).id);deleting=false}){Text("Delete financing account")}},dismissButton={TextButton(onClick={deleting=false}){Text("Cancel")}})
}
@Composable private fun FinancePlanList(s:BState,plans:List<BFinance>,onEdit:(String)->Unit,onPayment:(String,Int,String)->Unit,onPaid:((String,Int,Boolean)->Unit)?){
 plans.forEach{p->key(p.id){
  var expanded by remember{mutableStateOf(false)}
  val schedule=p.schedule();val paid=s.financePaid(p);val next=schedule.firstOrNull{s.financeOutstanding(p,it)>0}
  BCard(Modifier.fillMaxWidth().then(if(LocalBudget.current.orbit)Modifier.clip(RoundedCornerShape(18.dp)).background(LocalBudget.current.panel).border(1.dp,LocalBudget.current.cyan.copy(alpha=.2f),RoundedCornerShape(18.dp)).padding(12.dp)else Modifier)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(p.name,Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.SemiBold,color=LocalBudget.current.text);TextButton(onClick={onEdit(p.id)}){BIcon(13,22.dp);Text("Edit")}}
   BText("${bmoney(maxOf(0,p.total-paid),p.currency)} remaining",large=true)
   LinearProgressIndicator(progress={(paid.toFloat()/p.total).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=LocalBudget.current.mint)
   BText("${bmoney(p.monthly,p.currency)} · ${financeCycleLabel(p.cycle)} · ${schedule.count{s.financeOutstanding(p,it)==0L}} / ${schedule.size} payments completed",muted=true)
   BText(if(next==null)"Fully paid"else"Next unpaid: ${next.date} · ${bmoney(s.financeOutstanding(p,next),p.currency)}",muted=true)
   BText("Final scheduled payment: ${schedule.last().date} · ${bmoney(schedule.last().amount,p.currency)}",muted=true)
   BText(if(p.account.isBlank())"Payment account: unassigned"else"Payment account: ${accountPickerLabel(s.account(p.account),s.accounts)}",muted=true)
   if(next!=null)BAction("Record / match payment",icon=3){onPayment(p.id,next.installment,"")}
   TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide schedule and history"else"Show schedule and history")}
   if(expanded){
    BText("Tick to mark the scheduled amount paid, or choose Custom paid amount. Only the final installment changes. No bank expense is added.",muted=true)
    schedule.forEach{d->val remaining=s.financeOutstanding(p,d);Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){BText("${d.installment+1}. ${d.date}");BText(if(remaining==0L)"Paid"else"${bmoney(remaining,p.currency)} unpaid",muted=true)};if(remaining>0)TextButton(onClick={onPayment(p.id,d.installment,"")}){Text("Record")}}
     if(onPaid!=null){
      BCheck("Already paid installment ${d.installment+1}",remaining==0L,{onPaid(p.id,d.installment,it)},enabled=remaining>0||p.payments.any{it.installment==d.installment&&it.historical})
      if(d.installment<schedule.lastIndex&&(remaining>0||p.payments.any{it.installment==d.installment&&it.historical}))TextButton(onClick={onPayment(p.id,d.installment,"custom-paid")}){Text("Custom paid amount")}
     }
    }
    p.payments.sortedByDescending{it.date}.forEach{payment->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){BText("${payment.date} · ${bmoney(s.financePaymentAmount(p,payment),p.currency)}");BText(if(payment.historical)"Already paid · history only"else if(payment.tx.isBlank())"Tracker-only payment"else if(s.financePaymentAmount(p,payment)==0L)"Linked expense missing or not posted — relink"else"Matched ledger expense",muted=true)};TextButton(onClick={onPayment(p.id,payment.installment,payment.id)}){Text("Edit payment")}}}
   }
   BDivider()
  }
 }}
}
@Composable internal fun FinanceForm(s:BState,old:BFinance?,requestAlerts:()->Unit={},remove:((String)->Unit)?=null,initialFinanceAccount:String="",save:(BFinance)->Unit){
 val planId=remember{old?.id?:bid()}
 var cycle by remember{mutableStateOf(old?.cycle?:"monthly")}
 var paidChanges by remember{mutableStateOf<Map<Int,Boolean>>(emptyMap())}
 var customChanges by remember{mutableStateOf<Map<Int,Long>>(emptyMap())}
 var customIndex by remember{mutableStateOf<Int?>(null)}
 var customText by remember{mutableStateOf("")}
 var paidCount by remember{mutableStateOf("")};var paidThrough by remember{mutableStateOf("")};var priorError by remember{mutableStateOf<String?>(null)}
 var showPrior by remember{mutableStateOf(false)};var visiblePayments by remember{mutableIntStateOf(12)}
 var confirmSchedule by remember{mutableStateOf<BFinance?>(null)}
 var providerAccount by remember{mutableStateOf(old?.financeAccount?:initialFinanceAccount)}
 var name by remember{mutableStateOf(old?.name.orEmpty())};var currency by remember{mutableStateOf(old?.currency?:s.settings.currency)}
 var purchase by remember{mutableStateOf(old?.purchase?.let(::plain).orEmpty())};var monthly by remember{mutableStateOf(old?.monthly?.let(::plain).orEmpty())}
 var term by remember{mutableStateOf((old?.months?:12).toString())};var total by remember{mutableStateOf(old?.total?.let(::plain).orEmpty())}
 var first by remember{mutableStateOf(old?.firstDue?:LocalDate.now().toString())};var finalDate by remember{mutableStateOf(old?.finalDue.orEmpty())}
 var account by remember{mutableStateOf(old?.account.orEmpty())};var reminder by remember{mutableStateOf(old?.reminder?:false)};var deleting by remember{mutableStateOf(false)}
 var auto by remember{mutableStateOf(old==null)};var chosenCycle by remember{mutableStateOf<String?>(null)};var showAllPatterns by remember{mutableStateOf(false)}
 var exactManual by remember{mutableStateOf(old?.exactTerm?:true)}
 var editFinal by remember{mutableStateOf(false)};var finalText by remember{mutableStateOf("")}
 val patterns=remember(total,purchase,first,finalDate,cycle){runCatching{
  if(finalDate.isBlank())emptyList()else financePatterns(inputAmount(total.ifBlank{purchase}),LocalDate.parse(first),LocalDate.parse(finalDate),cycle)
 }.getOrDefault(emptyList())}
 val active=if(auto)patterns.firstOrNull{it.cycle==chosenCycle}?:patterns.firstOrNull()else null
 fun manual(){active?.let{monthly=plain(it.regular);term=it.count.toString();cycle=it.cycle;exactManual=true};auto=false}
 val perText=active?.regular?.let(::plain)?:monthly
 val countText=active?.count?.toString()?:term
 val currentCycle=active?.cycle?:cycle
 BChoice("Financing account",providerAccount,listOf("" to "Unassigned")+s.financeAccounts.map{it.id to financeAccountLabel(it)}){providerAccount=it}
 BField("Plan name",name,{name=it.take(120)})
 if(old==null||old.payments.isEmpty())BChoice("Financing currency",currency,budgetCurrencies.map{it to it}){currency=it;account=""}
 BField("Agreement total to repay ($currency)",total,{manual();total=it;auto=true;chosenCycle=null;editFinal=false},true)
 BText("Enter the agreement's exact total, including any interest or fees. If blank, the purchase amount is used; no rounding difference is added to the total.",muted=true)
 BDateField("First payment due (YYYY-MM-DD)",first,{manual();first=it;auto=true;chosenCycle=null;editFinal=false})
 BDateField("Final payment due (YYYY-MM-DD, optional)",finalDate,{manual();finalDate=it;auto=true;chosenCycle=null;editFinal=false})
 BText("Add a final date to suggest the payment pattern automatically. Leave it blank to enter the regular amount and number of payments yourself.",muted=true)
 if(patterns.isNotEmpty()){
  ArcticSection("Suggested payment patterns","Choose the frequency from your agreement. Different frequencies can fit the same dates.")
  patterns.take(if(showAllPatterns)patterns.size else 3).forEachIndexed{i,pattern->
   ArcticPanel(Modifier.fillMaxWidth().clickable{auto=true;chosenCycle=pattern.cycle;editFinal=false}.semantics{contentDescription="Use pattern ${financeCycleLabel(pattern.cycle)}";selected=auto&&active?.cycle==pattern.cycle}){
    BText("${financeCycleLabel(pattern.cycle)} · ${pattern.count} ${if(pattern.count==1)"payment"else"payments"}${if(auto&&active?.cycle==pattern.cycle)" · selected"else if(i==0)" · suggested"else""}")
    BText(if(pattern.count==1)"One payment ${bmoney(pattern.final,currency)}"else"${pattern.count-1} × ${bmoney(pattern.regular,currency)} + ${bmoney(pattern.final,currency)} final",muted=true)
    BText("Ends ${pattern.last}${if(!pattern.aligned)" · final date adjusted"else""}",muted=true)
   }
  }
  if(patterns.size>3)TextButton(onClick={showAllPatterns=!showAllPatterns}){Text(if(showAllPatterns)"Fewer patterns"else"More payment patterns")}
 }
 BField("Purchase / financed amount ($currency)",purchase,{purchase=it},true)
 BText("Purchase amount is optional; leaving it blank uses the agreement total.",muted=true)
 BChoice("Payment frequency",currentCycle,financeCycles.map{it to financeCycleLabel(it)}){value->if(auto&&patterns.isNotEmpty()){chosenCycle=value}else{manual();cycle=value};editFinal=false}
 BField("Payment amount ($currency)",perText,{manual();monthly=it;editFinal=false},true)
 BField("Number of payments",countText,{manual();term=it;editFinal=false},true,money=false)
 BText(if(active!=null)"Suggested amounts are filled in above. Editing them switches to manual amounts; the final installment still pays off the exact remainder."else"Final payment = agreement total minus all earlier scheduled installments. It may be smaller or larger than a regular payment.",muted=true)
 BChoice("Payment account (optional)",account,listOf("" to "Unassigned")+s.accounts.filter{it.currency==currency}.map{it.id to accountPickerLabel(it,s.accounts)}){account=it}
 BText("This reserves a forecast payment; it does not withdraw money. A credit-card account represents future debt, not a cash withdrawal.",muted=true)
 BToggle("Financing reminders",reminder,{reminder=it;if(it)requestAlerts()})
 val previewResult=runCatching{
  val m=countText.toIntOrNull()?:throw IllegalArgumentException("Enter a whole number of payments")
  require(m in 1..600){"Enter 1–600 payments"}
  val per=inputAmount(perText)
  val repay=if(total.isNotBlank())inputAmount(total)else if(purchase.isNotBlank())inputAmount(purchase)else Math.multiplyExact(per,m.toLong())
  val price=if(purchase.isBlank())repay else inputAmount(purchase)
  val firstDue=runCatching{LocalDate.parse(first)}.getOrElse{throw IllegalArgumentException("Choose a valid first payment date")}
  val last=if(finalDate.isBlank())""else runCatching{LocalDate.parse(finalDate).toString()}.getOrElse{throw IllegalArgumentException("Choose a valid final payment date")}
  if(editFinal)require(repay==per*(m-1)+inputAmount(finalText)){"Check the final payment amount"}
  val base=BFinance(planId,name.trim(),currency,price,repay,per,m,firstDue.toString(),account,reminder,old?.payments.orEmpty(),providerAccount,currentCycle,last,active!=null||exactManual)
  val indices=base.schedule().indices
  val ordinary=paidChanges.filterKeys{it in indices&&it !in customChanges}.entries.fold(base){p,(index,paid)->s.setFinanceInstallmentPaid(p,index,paid)}
  customChanges.filterKeys{it in indices}.entries.sortedBy{it.key}.fold(ordinary){p,(index,amount)->s.setCustomFinancePaid(p,index,amount)}
 }
 val preview=previewResult.getOrNull()
 preview?.let{p->
  val schedule=p.schedule()
  BText("${schedule.size} payments · last ${schedule.last().date}")
  BText("Scheduled total ${bmoney(p.total,currency)} · difference from purchase ${bmoney(p.total-p.purchase,currency)}",muted=true)
  BText("Final installment ${bmoney(schedule.last().amount,currency)}",large=true)
  if(paidChanges.keys.any{it !in schedule.indices})BText("Some unsaved paid ticks are outside this new schedule and will not be saved. Saved payment history is kept.",muted=true)
 }
 if(preview==null&&(monthly.isNotBlank()||total.isNotBlank()||finalDate.isNotBlank()))Text(previewResult.exceptionOrNull()?.message?:"Check the payment amounts and dates",color=LocalBudget.current.red)
 BCheck("Edit final payment",editFinal,{enabled->
  manual();editFinal=enabled
  if(enabled&&preview!=null){term=preview.schedule().size.toString();monthly=plain(preview.monthly);cycle=preview.cycle;exactManual=true;finalText=plain(preview.schedule().last().amount)}
 },enabled=(preview!=null||editFinal)&&preview?.payments?.none{it.scheduleAmount!=null}!=false)
 if(editFinal){
  BField("Final payment ($currency)",finalText,{value->
   finalText=value
   runCatching{val n=term.toInt();val per=inputAmount(monthly);val finalAmount=inputAmount(value);val amount=Math.addExact(Math.multiplyExact(per,n-1L),finalAmount);require(amount in 1..99999999999L);total=plain(amount)}
  },true)
  BText("Editing the final amount updates the agreement total to match. To keep the lender's exact total, leave this off and use the automatic remainder.",muted=true)
 }
 BCheck("Show already-paid installments (optional)",showPrior,{showPrior=it})
 if(showPrior){
  BText("For an ongoing plan, enter its original first due date and tick payments already made. These ticks only update financing history; they do not add bank transactions or expenses. Untick to undo.",muted=true)
  if(preview==null)BText("Enter the payment amount, total and payment dates, or a regular amount and payment count to see the schedule.",muted=true)
  preview?.let{plan->
   val schedule=plan.schedule()
   BField("Number already paid",paidCount,{paidCount=it},number=true,money=false)
   BAction("Mark first payments paid"){
    runCatching{val count=paidCount.toIntOrNull()?:throw IllegalArgumentException("Enter a whole number of payments");require(count in 0..schedule.size){"Enter 0–${schedule.size} payments"};paidChanges=paidChanges+schedule.take(count).associate{it.installment to true};priorError=null}.onFailure{priorError=it.message?:"Enter a payment count"}
   }
   BDateField("Paid through date (optional, YYYY-MM-DD)",paidThrough,{paidThrough=it})
   BAction("Mark payments through date"){
    runCatching{val date=runCatching{LocalDate.parse(paidThrough)}.getOrElse{throw IllegalArgumentException("Enter a date as YYYY-MM-DD, or choose it from the calendar")};require(date<=LocalDate.now()){"Choose today or an earlier date"};paidChanges=paidChanges+schedule.filter{it.date<=date.toString()}.associate{it.installment to true};priorError=null}.onFailure{priorError=it.message?:"Enter a date"}
   }
   TextButton(onClick={paidChanges=emptyMap();customChanges=emptyMap();priorError=null}){Text("Undo unsaved paid selections")}
   priorError?.let{Text(it,color=LocalBudget.current.red)}
   BText("Shortcuts add paid ticks. Undo clears only this form's unsaved choices; saved history stays until you untick it.",muted=true)
   BText("Already paid: ${bmoney(s.financePaid(plan),currency)} · remaining ${bmoney(maxOf(0,plan.total-s.financePaid(plan)),currency)}",large=true)
   schedule.take(visiblePayments).forEach{d->
    val paid=s.financeOutstanding(plan,d)==0L
    BCheck("Paid installment ${d.installment+1} · ${d.date} · ${bmoney(d.amount,currency)}",paid,{customChanges=customChanges-d.installment;paidChanges=paidChanges+(d.installment to it)},enabled=!paid||plan.payments.any{it.installment==d.installment&&it.historical})
    if(d.installment<schedule.lastIndex&&(!paid||plan.payments.any{it.installment==d.installment&&it.historical}))TextButton(onClick={customText=plain(plan.payments.filter{it.installment==d.installment&&it.historical}.sumOf{it.amount}.takeIf{it>0}?:s.financeOutstanding(plan,d));customIndex=d.installment}){Text("Custom amount · #${d.installment+1}")}
   }
   if(visiblePayments<schedule.size)TextButton(onClick={visiblePayments+=12}){Text("Show more installments")}
  }
 }
  customIndex?.let{index->
   AlertDialog(onDismissRequest={customIndex=null},title={Text("Actual payment amount")},text={Column{
    BField("Actual paid amount ($currency)",customText,{customText=it},true)
    BText("Only the final installment will change. No expense is added.",muted=true)
    val next=runCatching{s.setCustomFinancePaid(requireNotNull(preview),index,inputAmount(customText))}
    next.getOrNull()?.let{BText("Final payment: ${bmoney(it.schedule().last().amount,currency)}")}
    next.exceptionOrNull()?.let{Text(it.message?:"Check amount",color=LocalBudget.current.red)}
   }},confirmButton={TextButton(onClick={
    runCatching{val amount=inputAmount(customText);s.setCustomFinancePaid(requireNotNull(preview),index,amount);customChanges=customChanges+(index to amount);paidChanges=paidChanges+(index to true);customIndex=null;priorError=null}.onFailure{priorError=it.message}
   }){Text("Confirm")}},dismissButton={TextButton(onClick={customIndex=null}){Text("Cancel")}})
  }
 FormSave("Save financing plan"){
  val plan=previewResult.getOrThrow()
  s.copy(financing=s.financing.filterNot{it.id==plan.id}+plan).validate()
  if(old!=null&&old.payments.isNotEmpty()&&old.schedule()!=plan.schedule())confirmSchedule=plan else save(plan)
 }
 confirmSchedule?.let{plan->AlertDialog(onDismissRequest={confirmSchedule=null},title={Text("Change payment schedule?")},text={Text("Existing payments stay attached to their installment numbers and keep their recorded dates. Review the new due dates before continuing.")},confirmButton={TextButton(onClick={save(plan);confirmSchedule=null}){Text("Save changed schedule")}},dismissButton={TextButton(onClick={confirmSchedule=null}){Text("Keep editing")}})}
 if(old!=null&&remove!=null)TextButton(onClick={deleting=true}){Text("Delete financing plan",color=LocalBudget.current.red)}
 if(deleting)com.jc.hub.ui.JcModalSheet(onDismissRequest={deleting=false},containerColor=LocalBudget.current.panel){close->
  Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("Delete financing plan?",style=MaterialTheme.typography.titleLarge);Text("Remove this schedule and its tracking history? Matched bank transactions will be kept.")
   Row{TextButton(onClick=close){Text("Cancel")};TextButton(onClick={remove?.invoke(requireNotNull(old).id);deleting=false}){Text("Delete")}}
  }
 }
}
@Composable internal fun FinancePaymentForm(s:BState,p:BFinance,index:Int,old:BFinancePayment?,save:(BFinancePayment)->Unit,remove:(String)->Unit){
 val d=p.schedule().first{it.installment==index};val otherLinks=s.financing.flatMap{it.payments}.filter{it.id!=old?.id}.map{it.tx}.filter{it.isNotBlank()}.toSet()
 var account by remember{mutableStateOf(old?.account?:p.account)}
 val available=s.transactions.filter{it.id !in otherLinks&&it.kind=="expense"&&it.status=="posted"&&it.date<=LocalDate.now().toString()&&s.account(it.account).currency==p.currency&&(account.isBlank()||it.account==account)}.sortedByDescending{it.date}
 var matchSearch by remember{mutableStateOf("")}
 var mode by remember{mutableStateOf(if(old?.historical==true)"history"else if(old?.tx?.isNotBlank()==true||old==null&&available.isNotEmpty())"match"else"manual")}
 var tx by remember{mutableStateOf(old?.tx.orEmpty())};var date by remember{mutableStateOf(old?.date?:LocalDate.now().toString())};var amount by remember{mutableStateOf(plain(old?.amount?:s.financeOutstanding(p,d)))}
 BText("${p.name} · installment ${index+1}",large=true);BText("Due ${d.date} · ${bmoney(d.amount,p.currency)}",muted=true)
 if(mode!="history")BChoice("Payment account",account,listOf("" to "Unassigned / any matching account")+s.accounts.filter{it.currency==p.currency}.map{it.id to accountPickerLabel(it,s.accounts)}){account=it;tx=""}
 BChoice("Payment recording",mode,listOf("match" to "Match existing bank expense","manual" to "Tracker-only payment","history" to "Already paid · history only")){mode=it}
 if(mode=="match"){
  BField("Find bank expense",matchSearch,{matchSearch=it})
  val shown=(available.filter{matchSearch.isBlank()||(it.description+it.date+plain(it.amount)).contains(matchSearch,true)}.take(100)+available.filter{it.id==tx}).distinctBy{it.id}
  BChoice("Bank expense",tx,listOf("" to "Choose an existing posted expense")+shown.map{it.id to "${it.date} · ${it.description} · ${plain(it.amount)} · ${it.id.takeLast(6)}"}){tx=it}
  BText("Search by merchant, date or amount. Up to 100 matches shown. Links the existing expense; no additional transaction or spending is created.",muted=true)
 }else{
  BDateField("Payment date (YYYY-MM-DD)",date,{date=it});BField("Payment amount (${p.currency})",amount,{amount=it},true)
  if(mode=="history")BText("An earlier payment already reflected in your bank balance. Updates financing history only, without changing cash or spending. Match an imported bank expense instead if you want a ledger link.",muted=true)else BText("No bank transaction is created. This payment adjusts this tracker's monthly summary. If you later import the expense, edit this payment and match it to prevent counting both.",muted=true)
 }
 FormSave("Save financing payment"){
  val linked=if(mode=="match")requireNotNull(available.firstOrNull{it.id==tx}){"Choose a posted expense"}else null
  require(linked!=null||LocalDate.parse(date)<=LocalDate.now()){ "A completed payment cannot be in the future" }
  val pay=BFinancePayment(old?.id?:bid(),index,linked?.date?:LocalDate.parse(date).toString(),linked?.amount?:inputAmount(amount),linked?.id.orEmpty(),if(mode=="history")""else linked?.account?:account,historical=mode=="history",scheduleAmount=old?.scheduleAmount)
  s.copy(financing=s.financing.map{if(it.id==p.id)it.copy(payments=it.payments.filterNot{it.id==pay.id}+pay)else it}).validate();save(pay)
 }
 if(old!=null)TextButton(onClick={remove(old.id)}){Text("Remove payment record",color=LocalBudget.current.red)}
}

/** A single plan, reached directly from the inline Accounts list. */
@Composable internal fun FinancePlanPanel(s:BState,p:BFinance,onEdit:()->Unit,onPayment:(Int,String)->Unit,onPaid:(Int,Boolean)->Unit){
 FinancePlanList(s,listOf(p),{onEdit()},{_,index,payment->onPayment(index,payment)},{_,index,paid->onPaid(index,paid)})
}

@Composable internal fun CustomPaidForm(s:BState,p:BFinance,index:Int,save:(Long)->Unit){
 val due=p.schedule()[index]
 val old=p.payments.filter{it.installment==index&&it.historical}.sumOf{it.amount}
 var amount by remember{mutableStateOf(plain(if(old>0)old else s.financeOutstanding(p,due)))}
 BText("Installment ${index+1} · ${due.date}",large=true)
 BText("Enter the actual payment already made. Other regular installments stay unchanged. Only the last installment absorbs the difference. This does not add a bank expense.",muted=true)
 BField("Actual paid amount (${p.currency})",amount,{amount=it},true)
 val preview=runCatching{s.setCustomFinancePaid(p,index,inputAmount(amount))}
 preview.getOrNull()?.let{next->
  BText("Final payment: ${bmoney(p.schedule().last().amount,p.currency)} → ${bmoney(next.schedule().last().amount,p.currency)}",large=true)
  BText("Remaining plan balance: ${bmoney(next.total-s.financePaid(next),p.currency)}",muted=true)
 }
 preview.exceptionOrNull()?.let{Text(it.message?:"Check payment amount",color=LocalBudget.current.red)}
 FormSave("Confirm custom payment"){preview.getOrThrow();save(inputAmount(amount))}
}
