package com.jc.hub

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.*
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.jc.budget.*
import com.jc.hub.data.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal fun editorActivity(c:Context):Activity?=when(c){is Activity->c;is ContextWrapper->editorActivity(c.baseContext);else->null}
private val budgetUri=Uri.parse("content://com.jc.tools.budget.panels")
private val vaultUri=Uri.parse("content://com.jc.tools.passwords.shortcuts")
internal fun readHubBudgetEditor(c:Context):BState{
 require(trustedInstalled(c,"com.jc.tools.budget")){"Install the signed Budget update to add inside Hub"}
 require(c.contentResolver.call(budgetUri,"hub_inline",null,null)?.getInt("protocol")==1){"Update Budget to use inline adding"}
 return c.contentResolver.query(budgetUri.buildUpon().appendPath("hub-editor").build(),null,null,null,null)?.use{check(it.moveToFirst());BudgetJson.decode(it.getString(0))}?:error("Budget is unavailable")
}
internal fun submitHubBudget(c:Context,document:JSONObject,images:List<File> = emptyList()):Int{
 val id=UUID.randomUUID().toString();fun target(name:String)=budgetUri.buildUpon().appendPath("hub-inbox").appendPath(id).appendPath(name).build()
 c.contentResolver.openFileDescriptor(target("request.json"),"wt").use{p->requireNotNull(p);ParcelFileDescriptor.AutoCloseOutputStream(p).use{it.write(document.toString().toByteArray())}}
 images.forEachIndexed{i,f->c.contentResolver.openFileDescriptor(target("image-$i.png"),"wt").use{p->requireNotNull(p);ParcelFileDescriptor.AutoCloseOutputStream(p).use{out->f.inputStream().use{it.copyTo(out)}}}}
 val response=c.contentResolver.call(budgetUri,"hub_commit",id,null);check(response?.getBoolean("committed")==true){"Budget did not confirm this save"};return response.getInt("saved")
}

@Composable internal fun InlineBudgetEditor(action:String,account:String,onBusy:(Boolean)->Unit,onSaved:(String)->Unit){
 val c=LocalContext.current;val activity=editorActivity(c);val scope=rememberCoroutineScope()
 var state by remember{mutableStateOf<BState?>(null)};var error by remember{mutableStateOf<String?>(null)};var busy by remember{mutableStateOf(false)};var scanning by remember{mutableStateOf(false)};var unlocked by remember{mutableStateOf(false)}
 var revision by remember{mutableIntStateOf(0)}
 val draftPrefs=remember{c.getSharedPreferences("hub-budget-drafts",0)};val draftScope="$action:$account"
 var draft by remember{mutableStateOf(draftPrefs.getString(draftScope,null)?:"hub-$action-$account-0")}
 fun newDraft(){draft="hub-$action-$account-${UUID.randomUUID()}";draftPrefs.edit().putString(draftScope,draft).apply()}
 var choosingDraft by remember{mutableStateOf(false)}
 var authentication by remember{mutableStateOf<CancellationSignal?>(null)}
 LaunchedEffect(revision){try{state=withContext(Dispatchers.IO){readHubBudgetEditor(c)};unlocked=state?.settings?.biometric!=true;error=null}catch(e:Exception){error=e.message?:"Could not read Budget"}}
 DisposableEffect(activity){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP){if(state?.settings?.biometric==true)unlocked=false;authentication?.cancel()}else if(event==Lifecycle.Event.ON_RESUME&&state?.settings?.biometric==true)revision++};(activity as? LifecycleOwner)?.lifecycle?.addObserver(observer);onDispose{authentication?.cancel();(activity as? LifecycleOwner)?.lifecycle?.removeObserver(observer)}}
 SideEffect{onBusy(busy||scanning)}
 DisposableEffect(Unit){onDispose{onBusy(false)}}
 fun submit(document:JSONObject,images:List<File>){if(busy||!unlocked)return;busy=true;scope.launch{try{val n=withContext(Dispatchers.IO){submitHubBudget(c,document,images)};runCatching{completeHubBudgetDraft(c.applicationContext,draft,document)};onSaved("Added $n ${if(n==1)"transaction"else"transactions"}")}catch(e:Exception){error=e.message?:"Save failed. Your draft is kept."}finally{busy=false}}}
 error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
 val s=state
 if(s==null){if(error==null)LinearProgressIndicator(Modifier.fillMaxWidth());return}
 if(!unlocked){
  Text("Unlock Budget to add here")
  Button(onClick={
   if(activity==null){error="Could not open device authentication";return@Button}
   val signal=CancellationSignal();authentication=signal
   val builder=BiometricPrompt.Builder(activity).setTitle("Unlock JC Budget").setSubtitle("Verify to add inside JC Hub")
   if(Build.VERSION.SDK_INT>=29)builder.setDeviceCredentialAllowed(true)else builder.setNegativeButton("Cancel",activity.mainExecutor){_,_->}
   builder.build().authenticate(signal,activity.mainExecutor,object:BiometricPrompt.AuthenticationCallback(){override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){unlocked=true;error=null};override fun onAuthenticationError(code:Int,message:CharSequence){error=message.toString()}})
  }){Text("Unlock Budget")}
 }
 if(s.accounts.none{it.id==account}){Text("This account is unavailable. Close and choose an existing account.");return}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 Column(if(!unlocked)Modifier.height(0.dp).clipToBounds().clearAndSetSemantics{}else Modifier){
 val savedDrafts=hubBudgetDrafts(c.applicationContext,action,account)
 if(savedDrafts.isNotEmpty()){
  TextButton(onClick={choosingDraft=!choosingDraft},enabled=!busy&&!scanning){Text(if(choosingDraft)"Hide drafts"else"Saved drafts (${savedDrafts.size})")}
  if(choosingDraft)savedDrafts.forEach{(id,label)->OutlinedButton(onClick={draft=id;draftPrefs.edit().putString(draftScope,id).apply();choosingDraft=false},enabled=!busy&&!scanning,modifier=Modifier.fillMaxWidth()){Text(label)}}
 }
 key(draft){if(action=="scan")HubScreenshotForm(s,account,draft,busy,{scanning=it},{newDraft()}){submit(it.document,it.images)}else HubTransactionForm(s,account,action,draft){submit(it,emptyList())}}
 }
}

@Composable internal fun InlineVaultEditor(generate:Boolean,onBusy:(Boolean)->Unit,onSaved:(String)->Unit){
 val c=LocalContext.current;val activity=editorActivity(c);val view=LocalView.current;val scope=rememberCoroutineScope()
 var ready by remember{mutableStateOf(false)};var exists by remember{mutableStateOf(true)};var error by remember{mutableStateOf<String?>(null)};var busy by remember{mutableStateOf(false)}
 var title by remember{mutableStateOf("")};var username by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var website by remember{mutableStateOf("")};var notes by remember{mutableStateOf("")};var master by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")};var favourite by remember{mutableStateOf(false)};var reveal by remember{mutableStateOf(false)}
 val request=remember{UUID.randomUUID().toString()}
 fun generated():String{val random=java.security.SecureRandom();val pool="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#%+-_";return buildString{repeat(20){append(pool[random.nextInt(pool.length)])}}}
 LaunchedEffect(Unit){try{require(trustedInstalled(c,"com.jc.tools.passwords")){"Install the signed Vault update to add inside Hub"};val status=withContext(Dispatchers.IO){c.contentResolver.call(vaultUri,"hub_inline",null,null)};require(status?.getInt("protocol")==1){"Update Vault to add inside Hub"};exists=status.getBoolean("exists");ready=true;if(generate)password=generated()}catch(e:Exception){error=e.message?:"Vault is unavailable"}}
 DisposableEffect(activity,view){
  val secure=activity?.window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE)!=0;activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  val previous=view.importantForAutofill;view.importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP){password="";master="";confirm="";notes="";reveal=false}}
  (activity as? LifecycleOwner)?.lifecycle?.addObserver(observer)
  onDispose{(activity as? LifecycleOwner)?.lifecycle?.removeObserver(observer);if(!secure)activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);view.importantForAutofill=previous;password="";master="";confirm="";notes=""}
 }
 SideEffect{onBusy(busy)};DisposableEffect(Unit){onDispose{onBusy(false)}}
 Text("Save to your existing Vault. Hub adds new passwords only.")
 error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
 if(!ready){if(error==null)LinearProgressIndicator(Modifier.fillMaxWidth());return}
 fun bundle()=Bundle().apply{putString("request",request);putString("title",title);putString("username",username);putString("password",password);putString("website",website);putString("notes",notes);putBoolean("favourite",favourite);putCharArray("master",master.toCharArray());putBoolean("create_new",!exists);if(!exists)putCharArray("confirm_master",confirm.toCharArray())}
 OutlinedTextField(title,{title=it.take(120)},label={Text("Login title")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
 OutlinedTextField(username,{username=it.take(512)},label={Text("Username")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
 OutlinedTextField(password,{password=it.take(4096)},label={Text("Password")},visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),modifier=Modifier.fillMaxWidth(),enabled=!busy)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){TextButton(onClick={reveal=!reveal},enabled=!busy){Text(if(reveal)"Hide password"else"Show password")};TextButton(onClick={password=generated()},enabled=!busy){Text("Generate")}}
 OutlinedTextField(website,{website=it.take(2048)},label={Text("Website")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
 OutlinedTextField(notes,{notes=it.take(16000)},label={Text("Notes")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
 Row{Checkbox(favourite,{favourite=it},enabled=!busy);Text("Favourite")}
 OutlinedTextField(master,{master=it.take(256)},label={Text(if(exists)"Vault master password"else"Create master password")},visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),modifier=Modifier.fillMaxWidth(),enabled=!busy)
 if(!exists)OutlinedTextField(confirm,{confirm=it.take(256)},label={Text("Confirm master password")},visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),modifier=Modifier.fillMaxWidth(),enabled=!busy)
 Text("Saved credentials and keys stay with Vault. Secret fields clear when Hub backgrounds.",style=MaterialTheme.typography.bodySmall)
 Button(onClick={val extras=bundle();busy=true;scope.launch{try{val result=withContext(Dispatchers.IO){c.contentResolver.call(vaultUri,"hub_add_login",null,extras)};check(result?.getBoolean("saved")==true);password="";master="";confirm="";notes="";onSaved("Password added to Vault")}catch(e:Exception){master="";confirm="";error=e.message?:"Could not save password"}finally{extras.getCharArray("master")?.fill('\u0000');extras.getCharArray("confirm_master")?.fill('\u0000');extras.clear();busy=false}}},enabled=!busy&&title.isNotBlank()&&password.isNotEmpty()&&master.length>=8&& (exists||confirm==master),modifier=Modifier.fillMaxWidth()){Text(if(busy)"Saving…"else"Add password")}
}
