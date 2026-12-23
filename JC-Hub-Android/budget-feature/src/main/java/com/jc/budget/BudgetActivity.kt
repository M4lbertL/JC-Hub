package com.jc.budget

import android.os.*
import android.content.*
import android.hardware.biometrics.BiometricPrompt
import android.app.*
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.jc.hub.data.*
import com.jc.hub.ui.ensureHubEntry
import com.jc.hub.ui.pluginHubIntent
import java.time.*

internal fun standaloneBudget(c:Context):Boolean =
 c.packageManager.getApplicationInfo(c.packageName,PackageManager.GET_META_DATA).metaData?.getBoolean("com.jc.budget.STANDALONE",false)==true

class BudgetActivity:ComponentActivity(){
 private val revision=mutableIntStateOf(0)
 private var locked by mutableStateOf(false)
 private var authError by mutableStateOf<String?>(null)
 private var authentication:CancellationSignal?=null
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(!standaloneBudget(this)&&!ensureHubEntry(this))return;locked=getSharedPreferences("budget-security",0).getBoolean("lock",false)
  setContent{
   Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF061321)).windowInsetsPadding(WindowInsets.safeDrawing)){
    Box(Modifier.fillMaxSize().then(if(locked)Modifier.clearAndSetSemantics{}else Modifier)){
     BudgetScreen(revision.intValue,authenticate={done->authenticate(done)},requestAlerts={if(Build.VERSION.SDK_INT>=33)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),6)})
    }
    if(locked)BudgetTheme(BSettings()){
     Surface(onClick={},modifier=Modifier.fillMaxSize()){
      Column(Modifier.padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){if(com.jc.hub.ui.trustedHubInstalled(this@BudgetActivity))com.jc.hub.ui.ReturnToHubButton();BLogo();Spacer(Modifier.height(24.dp));BText("JC Budget is locked",large=true);authError?.let{BText(it,muted=true)};Spacer(Modifier.height(16.dp));BAction("Unlock Budget",icon=14){authenticate{locked=false}}}
     }
    }
   }
  }
 }
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);revision.intValue++}
 override fun onResume(){super.onResume();if(!standaloneBudget(this)&&!ensureHubEntry(this))return;revision.intValue++;if(getSharedPreferences("budget-security",0).getBoolean("lock",false))window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)}
 override fun onStop(){super.onStop();if(getSharedPreferences("budget-security",0).getBoolean("lock",false))locked=true}
 override fun onDestroy(){authentication?.cancel();super.onDestroy()}
 fun authenticate(done:()->Unit){
  val ready=if(Build.VERSION.SDK_INT>=29)getSystemService(android.hardware.biometrics.BiometricManager::class.java).canAuthenticate()==android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS else @Suppress("DEPRECATION") (getSystemService(android.hardware.fingerprint.FingerprintManager::class.java)?.let{it.isHardwareDetected&&it.hasEnrolledFingerprints()}==true)
  if(!ready){authError="Set up device biometrics before enabling Budget lock.";return}
  val builder=BiometricPrompt.Builder(this).setTitle("Unlock JC Budget").setSubtitle("Verify using your device security")
  if(Build.VERSION.SDK_INT>=29)builder.setDeviceCredentialAllowed(true)else builder.setNegativeButton("Cancel",mainExecutor){_,_->}
  authentication?.cancel();val signal=CancellationSignal();authentication=signal
  builder.build().authenticate(signal,mainExecutor,object:BiometricPrompt.AuthenticationCallback(){override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){authError=null;done()};override fun onAuthenticationError(code:Int,message:CharSequence){authError=message.toString()}})
 }
}

object BudgetReminders{
 fun schedule(c:Context,s:BState){
  val manager=c.getSystemService(AlarmManager::class.java)
  val alerts=c.getSharedPreferences("bill-alerts",0)
  val subscriptions=subscriptionBillsForScheduling(s){bill->alerts.getBoolean(bill.id+bill.due,false)}
  (s.bills+financeReminderBills(s)+subscriptions).forEach{bill->
   val intent=Intent(c,BudgetReminderReceiver::class.java).setAction(bill.id).putExtra("bill",bill.id).putExtra("due",bill.due)
   val pending=PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   manager.cancel(pending)
   if(bill.reminder&&!bill.paid&&!c.getSharedPreferences("bill-alerts",0).getBoolean(bill.id+bill.due,false)){val due=LocalDate.parse(bill.due)
    val at=due.minusDays(bill.daysBefore.toLong()).atTime(9,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val whenAt=if(at<=System.currentTimeMillis())System.currentTimeMillis()+60000 else at
    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,whenAt,pending)
   }
  }
 }
}
class BudgetReminderReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action==Intent.ACTION_BOOT_COMPLETED){BudgetStore(context).use{BudgetReminders.schedule(context,it.state())};return}
  val state=BudgetStore(context).use{it.state()}
  val expectedDue=intent.getStringExtra("due")
  val reference=runCatching{LocalDate.parse(expectedDue?:LocalDate.now().toString())}.getOrElse{LocalDate.now()}
  val bill=(state.bills+financeReminderBills(state)+subscriptionReminderBills(state,reference)).firstOrNull{it.id==intent.getStringExtra("bill")}?:return
  if(bill.paid||!bill.reminder||expectedDue!=null&&bill.due!=expectedDue)return
  if(context.getSharedPreferences("bill-alerts",0).getBoolean(bill.id+bill.due,false)){BudgetReminders.schedule(context,state);return}
  if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
  val manager=context.getSystemService(NotificationManager::class.java)
  manager.createNotificationChannel(NotificationChannel("budget-bills","Budget reminders",NotificationManager.IMPORTANCE_DEFAULT))
  val action=when{bill.id.startsWith("finance:")->"financing";bill.id.startsWith("subscription:")->"subscriptions";else->"bills"}
  val intentToOpen=if(standaloneBudget(context))Intent(context,BudgetActivity::class.java).putExtra("budget_action",action) else pluginHubIntent("budget",Intent().putExtra("budget_action",action))
  val launch=PendingIntent.getActivity(context,bill.id.hashCode(),intentToOpen,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  manager.notify(bill.id.hashCode(),Notification.Builder(context,"budget-bills").setSmallIcon(android.R.drawable.ic_menu_my_calendar).setContentTitle("Budget reminder").setContentText(if(bill.id.endsWith(":trial"))"A saved subscription trial is ending. Open Budget to review."else"A saved bill is approaching its due date. Open Budget to review.").setContentIntent(launch).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
  context.getSharedPreferences("bill-alerts",0).edit().putBoolean(bill.id+bill.due,true).apply()
  BudgetReminders.schedule(context,state)

 }
}

internal fun financeReminderBills(s:BState):List<BBill> = s.financing.mapNotNull{p->
 val d=p.schedule().firstOrNull{s.financeOutstanding(p,it)>0}?:return@mapNotNull null
 BBill(id="finance:${p.id}",name=p.name,account=p.account,amount=s.financeOutstanding(p,d),due=d.date,daysBefore=3,reminder=p.reminder)
}
