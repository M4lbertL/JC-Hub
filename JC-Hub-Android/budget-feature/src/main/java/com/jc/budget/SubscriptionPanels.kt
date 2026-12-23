package com.jc.budget

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import java.time.LocalDate

internal fun subscriptionCycleLabel(cycle:String)=when(cycle){"weekly"->"Weekly";"biweekly"->"Every 2 weeks";"monthly"->"Monthly";"quarterly"->"Every 3 months";"semiannual"->"Every 6 months";else->"Yearly"}
@Composable internal fun SubscriptionsPanel(s:BState,add:()->Unit,edit:(String)->Unit){
 val c=LocalBudget.current
 if(c.orbit)ArcticBanner("Subscriptions","Regular payments and separate annual fees",R.drawable.arctic_cafe)
 BAction("Add subscription",icon=16,primary=true,onClick=add)
 BText("Schedules are forecasts. They never create ledger expenses automatically. Record or import actual payments once.",muted=true)
 (s.subscriptions.map{it.currency}.distinct().ifEmpty{listOf(s.settings.currency)}).forEach{currency->
  val active=s.subscriptions.filter{it.status=="active"&&it.currency==currency}
  val annual=active.sumOf{it.annualEstimate()}
  ArcticPanel(Modifier.fillMaxWidth()){
   Text("${active.size} active · $currency",color=c.muted,fontSize=12.sp)
   Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
    ArcticMetric("Monthly equivalent",(annual+6)/12,c.cyan,Modifier.weight(1f))
    ArcticMetric("Annual estimate",annual,c.mint,Modifier.weight(1f))
   }
   BText("Includes additional annual fees. Estimates use 52 weekly or 26 fortnightly payments per year.",muted=true)
  }
 }
 val charges=s.subscriptions.flatMap{it.nextCharges()}.sortedBy{it.date}
 if(charges.isNotEmpty()){
  ArcticSection("Upcoming charges","Regular payments and annual fees are shown separately.")
  charges.take(6).forEach{charge->
   Row(Modifier.fillMaxWidth().clickable{edit(charge.subscription)}.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
    ArcticIcon(if(charge.component=="annual")R.drawable.category_icon_utilities else R.drawable.category_icon_subscriptions,Modifier.size(36.dp))
    Column(Modifier.weight(1f)){Text(charge.name,color=c.text,fontWeight=FontWeight.SemiBold);BText("${if(charge.component=="annual")"Annual fee"else"Regular payment"} · ${charge.date}",muted=true)}
    Text(bmoney(charge.amount,charge.currency),color=c.cyan,fontWeight=FontWeight.Bold)
   }
  }
 }
 ArcticSection("Your subscriptions")
 if(s.subscriptions.isEmpty())BText("Add a membership such as Fit4Less with its regular payment and yearly fee.",muted=true)
 s.subscriptions.forEach{sub->
  ArcticPanel(Modifier.fillMaxWidth().clickable{edit(sub.id)}.semantics{contentDescription="Edit subscription ${sub.name}"}){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
    ArcticIcon(R.drawable.category_icon_subscriptions,Modifier.size(43.dp))
    Column(Modifier.weight(1f)){BText(sub.name,large=true);BText(sub.status.replaceFirstChar{it.uppercase()},muted=true)}
    Text("›",color=c.cyan,fontSize=24.sp)
   }
   BText("${bmoney(sub.amount,sub.currency)} · ${subscriptionCycleLabel(sub.cycle)}")
   if(sub.annualFee>0)BText("Additional annual fee: ${bmoney(sub.annualFee,sub.currency)} · yearly")
   BText(if(sub.account.isBlank())"Payment account: unassigned"else"Paid from: ${accountPickerLabel(s.account(sub.account),s.accounts)}",muted=true)
   if(sub.trialEnd.isNotBlank())BText("Trial ends: ${sub.trialEnd}",muted=true)
   if(sub.status=="active")sub.nextCharges().forEach{BText("${if(it.component=="annual")"Annual fee"else"Next payment"}: ${it.date}",muted=true)}
  }
 }
}
@Composable internal fun SubscriptionForm(s:BState,old:BSubscription?,requestAlerts:()->Unit={},save:(BSubscription)->Unit,remove:(String)->Unit){
 var trial by remember{mutableStateOf(old?.trialEnd?.isNotBlank()==true)};var trialEnd by remember{mutableStateOf(old?.trialEnd.orEmpty())};var trialReminder by remember{mutableStateOf(old?.trialReminder?:false)};var trialDays by remember{mutableStateOf((old?.trialDaysBefore?:3).toString())}
 var name by remember{mutableStateOf(old?.name.orEmpty())};var currency by remember{mutableStateOf(old?.currency?:s.settings.currency)}
 var amount by remember{mutableStateOf(old?.amount?.let(::plain).orEmpty())};var cycle by remember{mutableStateOf(old?.cycle?:"monthly")}
 var next by remember{mutableStateOf(old?.nextDate?:LocalDate.now().toString())};var annual by remember{mutableStateOf((old?.annualFee?:0)>0)}
 var annualAmount by remember{mutableStateOf(plain(old?.annualFee?:0))};var annualDate by remember{mutableStateOf(old?.annualDate?.takeIf{it.isNotBlank()}?:LocalDate.now().plusYears(1).toString())}
 var status by remember{mutableStateOf(old?.status?:"active")};var account by remember{mutableStateOf(old?.account.orEmpty())}
 var reminder by remember{mutableStateOf(old?.reminder?:false)};var days by remember{mutableStateOf((old?.daysBefore?:3).toString())};var notes by remember{mutableStateOf(old?.notes.orEmpty())};var deleting by remember{mutableStateOf(false)}
 BField("Subscription name",name,{name=it.take(120)})
 BChoice("Subscription currency",currency,budgetCurrencies.map{it to it}){currency=it;account=""}
 BField("Regular payment ($currency)",amount,{amount=it},true)
 BChoice("Billing frequency",cycle,subscriptionCycles.map{it to subscriptionCycleLabel(it)}){cycle=it}
 BDateField("Next regular payment (YYYY-MM-DD)",next,{next=it})
 BToggle("Additional annual fee",annual,{annual=it})
 if(annual)ArcticPanel(Modifier.fillMaxWidth()){
  ArcticSection("Once each year","Separate from the regular payment")
  BField("Additional annual fee ($currency)",annualAmount,{annualAmount=it},true)
  BDateField("Next annual fee (YYYY-MM-DD)",annualDate,{annualDate=it})
 }
 BChoice("Subscription status",status,subscriptionStatuses.map{it to it.replaceFirstChar{c->c.uppercase()}}){status=it}
 BText("Pause or cancel tracking here; this does not cancel a membership with its provider.",muted=true)
 BChoice("Subscription payment account",account,listOf("" to "Unassigned")+s.accounts.filter{it.currency==currency}.map{it.id to accountPickerLabel(it,s.accounts)}){account=it}
 BToggle("Subscription reminders",reminder,{reminder=it;if(it)requestAlerts()})
 if(reminder)BChoice("Remind before charge",days,listOf(0,1,3,7,14).map{it.toString() to "$it days"}){days=it}
 BToggle("Track trial ending",trial,{trial=it})
 if(trial){
  BDateField("Trial ends (YYYY-MM-DD)",trialEnd,{trialEnd=it})
  BToggle("Trial-ending reminder",trialReminder,{trialReminder=it;if(it)requestAlerts()})
  if(trialReminder)BChoice("Remind before trial ends",trialDays,listOf(0,1,3,7,14).map{it.toString() to "$it days"}){trialDays=it}
  BText("Set the first paid charge date above from your agreement. A trial end does not create a charge or cancel the membership.",muted=true)
 }
 BField("Notes",notes,{notes=it})
 if(old!=null){
  ArcticSection("Price history","Saving an amount, frequency, currency or annual-fee change records a new dated price. Ledger transactions stay unchanged.")
  if(old.priceHistory.isEmpty())BText("No dated price changes yet. Your current price will be kept when it changes.",muted=true)
  old.priceHistory.asReversed().take(24).forEach{h->BText("${h.effective.ifBlank{"Earlier price · date unknown"}} · ${bmoney(h.amount,h.currency)} · ${subscriptionCycleLabel(h.cycle)} · annual fee ${bmoney(h.annualFee,h.currency)}",muted=true)}
  if(old.priceHistory.size>24)BText("Showing the latest 24 prices. Full history is retained in backups.",muted=true)
 }
 val preview=runCatching{BSubscription(old?.id?:bid(),name.trim(),currency,inputAmount(amount.ifBlank{"0"},true),cycle,LocalDate.parse(next).toString(),if(annual)inputAmount(annualAmount)else 0,if(annual)LocalDate.parse(annualDate).toString()else"",status,account,reminder,days.toInt(),notes,if(trial)LocalDate.parse(trialEnd).toString()else"",trial&&trialReminder,trialDays.toInt(),old?.priceHistory.orEmpty())}.getOrNull()
 preview?.let{sub->ArcticPanel(Modifier.fillMaxWidth()){
  BText("Cost if active · $currency",muted=true)
  BText("${bmoney(sub.monthlyEstimate(),currency)} / month equivalent",large=true)
  BText("${bmoney(sub.annualEstimate(),currency)} per year, including annual fee",muted=true)
 }}
 FormSave("Save subscription"){val sub=requireNotNull(preview){"Enter valid amounts and dates"};s.saveSubscription(sub);save(sub)}
 if(old!=null)TextButton(onClick={deleting=true}){Text("Delete subscription",color=LocalBudget.current.red)}
 if(deleting)AlertDialog(onDismissRequest={deleting=false},title={Text("Delete this subscription?")},text={Text("This removes this saved schedule and its reminders. Bank transactions are kept and your actual membership is not cancelled.")},confirmButton={TextButton(onClick={remove(requireNotNull(old).id);deleting=false}){Text("Delete subscription schedule")}},dismissButton={TextButton(onClick={deleting=false}){Text("Cancel")}})
}
internal fun subscriptionReminderBills(s:BState,today:LocalDate=LocalDate.now()):List<BBill> = s.subscriptions.filter{it.reminder||it.trialReminder}.flatMap{sub->
 (if(sub.reminder)sub.nextCharges(today)else emptyList()).map{charge->BBill(id="subscription:${sub.id}:${charge.component}",name=sub.name+(if(charge.component=="annual")" · Annual fee"else""),account=sub.account,amount=charge.amount,due=charge.date,daysBefore=sub.daysBefore,reminder=true)}+
 if(sub.trialReminder&&sub.status=="active"&&sub.trialEnd.isNotBlank()&&sub.trialEnd>=today.toString())listOf(BBill(id="subscription:${sub.id}:trial",name=sub.name+" · Trial ends",account=sub.account,amount=0,due=sub.trialEnd,daysBefore=sub.trialDaysBefore,reminder=true))else emptyList()
}

internal fun subscriptionBillsForScheduling(s:BState,today:LocalDate=LocalDate.now(),alreadySent:(BBill)->Boolean):List<BBill> =
 subscriptionReminderBills(s,today).map{first->
  var current=first;var attempts=0
  while(alreadySent(current)&&attempts++<1000){
   val next=subscriptionReminderBills(s,LocalDate.parse(current.due).plusDays(1)).firstOrNull{it.id==current.id}?:break
   current=next
  }
  current
 }
