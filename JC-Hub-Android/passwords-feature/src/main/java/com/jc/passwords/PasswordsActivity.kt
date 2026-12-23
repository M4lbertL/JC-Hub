package com.jc.passwords

import android.content.ClipData
import android.content.ClipboardManager
import android.os.*
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import com.jc.hub.ui.ensureHubEntry
import kotlinx.coroutines.*
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class PasswordsActivity:ComponentActivity(){
 internal lateinit var vault:VaultStore
 internal lateinit var biometrics:VaultBiometrics
 internal var biometricEnabled by mutableStateOf(false);private set
 private var biometricCancel:CancellationSignal?=null
 private var pendingBiometricKey:ByteArray?=null
 internal var quickAdd by mutableStateOf(false)
 internal var pendingAction by mutableStateOf("")
 internal var pendingEntry by mutableStateOf("")
 internal fun readShortcut(){
  pendingAction=intent.getStringExtra("vault_action").orEmpty().takeIf{it in setOf("search","add","generator","entry")}?:if(intent.getBooleanExtra("quick_add",false))"add"else""
  pendingEntry=intent.getStringExtra("vault_entry").orEmpty().take(80)
  listOf("vault_action","vault_entry","quick_add").forEach{intent.removeExtra(it)}
 }
 override fun onNewIntent(next:android.content.Intent){super.onNewIntent(next);setIntent(next);readShortcut()}
 internal fun openedLogin(id:String){VaultShortcuts.used(this,id);runCatching{VaultShortcuts.publish(this,vault.read())}}
 internal var masterFallback by mutableStateOf(false);private set
 private var promptedThisVisit=false
 internal var unlocked by mutableStateOf(false);private set
 internal var hasVault by mutableStateOf(false);private set
 internal var busy by mutableStateOf(false);private set
 internal var notice by mutableStateOf("");private set
 internal var revision by mutableIntStateOf(0);private set
 internal var lockGeneration by mutableIntStateOf(0);private set
 internal var restoreData by mutableStateOf<ByteArray?>(null);private set
 private var exportData:ByteArray?=null
 private val epoch=AtomicInteger(0)
 private val job=SupervisorJob();private val scope=CoroutineScope(job+Dispatchers.Main.immediate)
 private val handler=Handler(Looper.getMainLooper());private val timeout=Runnable{lockVault()}
 private var clipToken:String?=null;private var clipExpires=0L
 internal var jceeEncrypted by mutableStateOf<ByteArray?>(null);private set
 private val importJcee=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)scope.launch{
   val result=withContext(Dispatchers.IO){runCatching{contentResolver.openInputStream(uri)?.use{input->java.io.ByteArrayOutputStream().use{out->val b=ByteArray(8192);var n=input.read(b);while(n>=0){out.write(b,0,n);require(out.size()<=VaultCrypto.MAX_BYTES){"Export is too large"};n=input.read(b)};out.toByteArray().also{JceeImport.envelope(it)}}}?:error("Could not read export")}}
   result.onSuccess{jceeEncrypted?.fill(0);jceeEncrypted=it;notice="Unlock or create your JC vault, then enter the JCEE Pass master password"}.onFailure{notice=it.message?:"Could not read this JCEE Pass export"}
  }
 }
 internal fun chooseJceeImport(){importJcee.launch(arrayOf("application/json","text/plain","application/octet-stream","*/*"))}
 internal fun dismissJceeImport(){jceeEncrypted?.fill(0);jceeEncrypted=null}
 private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
  val data=exportData;exportData=null
  if(uri!=null&&data!=null)scope.launch{val ok=withContext(Dispatchers.IO){runCatching{contentResolver.openOutputStream(uri,"wt")?.use{it.write(data)}?:error("Could not open backup file")}.isSuccess};data.fill(0);notice=if(ok)"Encrypted backup saved"else"Could not save backup"}else data?.fill(0)
 }
 private val restore=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)scope.launch{
   val result=withContext(Dispatchers.IO){runCatching{contentResolver.openInputStream(uri)?.use{input->java.io.ByteArrayOutputStream().use{out->val buffer=ByteArray(8192);var n=input.read(buffer);while(n>=0){out.write(buffer,0,n);require(out.size()<=VaultCrypto.MAX_BYTES+100){"Backup is too large"};n=input.read(buffer)};out.toByteArray().also{VaultCrypto.header(it)}}}?:error("Could not read backup")}}
   result.onSuccess{restoreData?.fill(0);restoreData=it;notice=if(hasVault&&!unlocked)"Unlock your current vault to merge the backup"else"Enter the backup's master password"}.onFailure{notice="Not a readable encrypted JC vault backup"}
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);window.decorView.importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS;if(!ensureHubEntry(this))return
  readShortcut();vault=VaultStore(this);biometrics=VaultBiometrics(this);biometricEnabled=biometrics.enabled;hasVault=vault.exists;setContent{PasswordsScreen(this)};resetTimeout()
 }
 override fun onUserInteraction(){super.onUserInteraction();resetTimeout()}
 override fun onResume(){super.onResume();if(!ensureHubEntry(this))return;clearOwnedClipboardIfExpired();if(::vault.isInitialized){hasVault=vault.exists;unlocked=vault.unlocked;resetTimeout()}}
 override fun onPostResume(){super.onPostResume()
  if(!::vault.isInitialized||promptedThisVisit||!hasVault||!biometricEnabled||unlocked)return
  promptedThisVisit=true
  window.decorView.post{
   if(!isFinishing&&lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)&&!unlocked&&!busy){
    authenticateBiometric(true,"Unlock JC Passwords",fallback={masterFallback=true})
   }
  }
 }
 override fun onStop(){promptedThisVisit=false;if(::vault.isInitialized)lockVault();super.onStop()}
 override fun onDestroy(){epoch.incrementAndGet();if(::vault.isInitialized)vault.lock();job.cancel();handler.removeCallbacks(timeout);exportData?.fill(0);restoreData?.fill(0);jceeEncrypted?.fill(0);super.onDestroy()}
 internal fun touch(){resetTimeout()}
 private fun resetTimeout(){handler.removeCallbacks(timeout);if(unlocked)handler.postDelayed(timeout,(runCatching{vault.read().autoLockSeconds}.getOrDefault(60))*1000L)}
 internal fun lockVault(){epoch.incrementAndGet();biometricCancel?.cancel();biometricCancel=null;pendingBiometricKey?.fill(0);pendingBiometricKey=null;vault.lock();hasVault=vault.exists;unlocked=false;busy=false;revision++;lockGeneration++;handler.removeCallbacks(timeout)}
 internal fun dismissRestore(){restoreData?.fill(0);restoreData=null}
 internal fun message(value:String){notice=value}
 internal fun perform(action:()->Unit,done:()->Unit={}){
  if(busy)return;val ticket=epoch.get();busy=true;notice=""
  scope.launch{
   val result=withContext(Dispatchers.IO){synchronized(vault){
    if(epoch.get()!=ticket)return@synchronized Result.failure<Unit>(IllegalStateException("Vault was locked"))
    val r=runCatching(action);if(epoch.get()!=ticket)vault.lock();r
   }}
   if(epoch.get()==ticket){busy=false;hasVault=vault.exists;unlocked=vault.unlocked;revision++;result.onFailure{notice=it.message?:"Could not complete the operation"}.onSuccess{done()};resetTimeout()}
  }
 }

 internal fun disableBiometrics(){biometrics.disable();biometricEnabled=false;message("Biometric unlock disabled")}
 internal fun enableBiometrics(master:CharArray,done:()->Unit){
  var key:ByteArray?=null
  perform(action={try{key=vault.biometricKey(master)}finally{master.fill('\u0000')}},done={
   val raw=key?:return@perform;pendingBiometricKey=raw
   try{val salt=vault.biometricSalt();val cipher=biometrics.enrollmentCipher(salt)
    prompt(cipher,"Enable biometric unlock",{approved->
     try{check(vault.unlocked);biometrics.storeAuthenticated(approved,raw,salt);biometricEnabled=true;message("Biometric unlock enabled");done()}finally{raw.fill(0);pendingBiometricKey=null}
    },{raw.fill(0);pendingBiometricKey=null})
   }catch(e:Exception){raw.fill(0);pendingBiometricKey=null;message("Biometrics unavailable. Keep using your master password.")}
  })
 }
 internal fun authenticateBiometric(unlock:Boolean,title:String,done:()->Unit={},fallback:()->Unit={}){
  if(busy)return
  if(unlock)masterFallback=false
  try{val salt=vault.biometricSalt();val cipher=biometrics.unlockCipher(salt)
   prompt(cipher,title,{approved->
    val raw=biometrics.authenticatedKey(approved,salt)
    try{if(unlock)vault.unlockBiometric(raw)else vault.verifyBiometric(raw);unlocked=vault.unlocked;hasVault=vault.exists;revision++;resetTimeout();done()}finally{raw.fill(0)}
   },fallback)
  }catch(e:Exception){busy=false;biometricCancel?.cancel();biometricCancel=null;message("Use your master password. Biometric unlock may need to be enabled again.");fallback()}
 }
 private fun prompt(cipher:javax.crypto.Cipher,title:String,success:(javax.crypto.Cipher)->Unit,fallback:()->Unit){
  val ticket=epoch.get();busy=true;biometricCancel?.cancel();val signal=CancellationSignal();biometricCancel=signal
  val builder=android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle(title).setSubtitle("JC Passwords").setNegativeButton("Use master password",mainExecutor){_,_->if(epoch.get()==ticket){busy=false;fallback()}}
  if(Build.VERSION.SDK_INT>=30)builder.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)
  builder.build().authenticate(android.hardware.biometrics.BiometricPrompt.CryptoObject(cipher),signal,mainExecutor,object:android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
   override fun onAuthenticationSucceeded(result:android.hardware.biometrics.BiometricPrompt.AuthenticationResult){
    if(epoch.get()!=ticket)return
    busy=false;biometricCancel=null
    runCatching{success(result.cryptoObject?.cipher?:error("Biometric cipher is unavailable"))}.onFailure{message("Biometric verification could not unlock the vault. Use your master password.");fallback()}
   }
   override fun onAuthenticationError(code:Int,message:CharSequence){if(epoch.get()!=ticket)return;busy=false;biometricCancel=null;fallback()}
  })
 }
 internal fun chooseExport(){try{exportData=vault.export();export.launch("JC-Passwords-encrypted.jcv")}catch(e:Exception){notice=e.message?:"Unlock the vault first"}}
 internal fun chooseRestore(){restore.launch(arrayOf("application/octet-stream","application/zip","*/*"))}
 internal fun copySecret(text:String){
  val token=UUID.randomUUID().toString();val clip=ClipData.newPlainText("JC Passwords",text)
  clip.description.extras=PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true);putString("jc.clip.token",token)}
  getSystemService(ClipboardManager::class.java).setPrimaryClip(clip);clipToken=token;clipExpires=SystemClock.elapsedRealtime()+30_000
  handler.postDelayed({clearOwnedClipboardIfExpired()},30_000);notice="Copied · clipboard clearing is best effort after 30 seconds"
 }
 private fun clearOwnedClipboardIfExpired(){
  val token=clipToken?:return;if(SystemClock.elapsedRealtime()<clipExpires)return
  runCatching{val cb=getSystemService(ClipboardManager::class.java);if(cb.primaryClipDescription?.extras?.getString("jc.clip.token")==token)cb.clearPrimaryClip()}
 }
}
