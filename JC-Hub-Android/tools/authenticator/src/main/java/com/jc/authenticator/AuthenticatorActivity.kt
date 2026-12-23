package com.jc.authenticator

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.RectF
import android.text.TextUtils
import android.content.res.ColorStateList
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import java.util.UUID
import android.Manifest
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import javax.crypto.Cipher
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory

class AuthenticatorActivity:Activity(){
 private lateinit var store:AuthStore
 private lateinit var root:LinearLayout
 private var tokens=emptyList<Token>()
 private var unlocked=false
 private var masterSession=false
 private lateinit var biometrics:AuthBiometrics
 private var biometricSignal:CancellationSignal?=null
 private var biometricEpoch=0
 private var promptOnResume=true
 private var scanner:AlertDialog?=null
 private var cameraView:DecoratedBarcodeView?=null
 private var pendingQr:Uri?=null
 private var search=""
 private val handler=Handler(Looper.getMainLooper())
 private data class CodeBinding(val token:Token,val value:TextView,val time:TextView?,val ring:CountdownRing?)
 private val codes=mutableListOf<CodeBinding>()
 private var commonProgress:ProgressBar?=null
 private var commonTime:TextView?=null
 private var commonPeriod:Int?=null
 private val paletteBackground=Color.rgb(10,20,32)
 private val paletteCard=Color.rgb(18,34,51)
 private val paletteStroke=Color.rgb(38,59,78)
 private val paletteAccent=Color.rgb(67,221,234)
 private val paletteMuted=Color.rgb(164,188,207)
 private var gridMode=false
 private var form:AlertDialog?=null
 private val tick=object:Runnable{
  override fun run(){
   if(!unlocked)return
   val now=System.currentTimeMillis()/1000
   codes.forEach{b->
    val remaining=b.token.period-(now%b.token.period).toInt()
    val code=b.token.code(now);b.value.text=code.chunked(code.length/2).joinToString(" ")
    if(b.ring!=null)b.value.contentDescription="Verification code ${code.chunked(1).joinToString(" ")}. Tap to copy."
    val color=if(remaining<=5)Color.rgb(255,188,108)else Color.rgb(240,249,255)
    b.value.setTextColor(color);b.time?.text="${remaining}s";b.ring?.update(remaining,b.token.period)
   }
   commonPeriod?.let{p->val remain=p-(now%p).toInt();commonProgress?.max=p;commonProgress?.progress=remain;commonTime?.text="${remain}s"}
   handler.postDelayed(this,500)
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(!ensureHubEntry(this))return;window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);store=AuthStore(java.io.File(filesDir,"authenticator.jca"));biometrics=AuthBiometrics(this);gridMode=getSharedPreferences("auth_layout",MODE_PRIVATE).getBoolean("grid",false);lockedScreen()}
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun text(s:String,size:Int=16)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(Color.rgb(235,241,245));setPadding(0,dp(6),0,dp(6))}
 private fun button(s:String,action:()->Unit)=Button(this).apply{text=s;isAllCaps=false;textSize=13f;minHeight=dp(48);minimumHeight=dp(48);setPadding(dp(5),dp(5),dp(5),dp(5))
  val primary=text.toString() in setOf("Scan QR","Unlock with fingerprint","Unlock","Create")
  setTextColor(if(primary)Color.rgb(13,31,36)else Color.rgb(101,217,238))
  val shape=android.graphics.drawable.GradientDrawable().apply{cornerRadius=dp(12).toFloat();setColor(if(primary)Color.rgb(101,217,238)else Color.rgb(41,53,61))}
  background=android.graphics.drawable.InsetDrawable(android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3375D9EE),shape,null),dp(3),dp(4),dp(3),dp(4));setOnClickListener{runCatching(action).onFailure{message(it.message?:"Unable to complete action")}}}
 private fun field(hint:String,secret:Boolean=false)=EditText(this).apply{this.hint=hint;isSingleLine=true;inputType=if(secret)InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT;importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO}
 private fun message(s:String){AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK",null).show()}
 private fun screen(title:String,showHeader:Boolean=true){root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(36),dp(16),dp(20));setBackgroundColor(paletteBackground);importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS};setContentView(root);root.setOnApplyWindowInsetsListener{v,insets->v.setPadding(dp(12),insets.systemWindowInsetTop+dp(8),dp(12),insets.systemWindowInsetBottom+dp(8));insets};root.requestApplyInsets();if(showHeader){root.addView(button("‹ JC Hub"){returnToHub(this)});root.addView(text(title,23))}}
 private fun lockedScreen(){
  if(!::store.isInitialized)return
  screen("JC Authenticator")
  root.addView(text(if(store.exists)"Unlock your verification codes"else"Create an encrypted authenticator"))
  if(store.exists&&biometrics.enabled)root.addView(button("Unlock with fingerprint"){biometricUnlock()})
  val password=field("Master password",true);root.addView(password)
  val confirm=field("Confirm master password",true);if(!store.exists)root.addView(confirm)
  root.addView(button(if(store.exists)"Unlock"else"Create"){
   val pass=password.text.toString()
   if(!store.exists)require(pass==confirm.text.toString()&&pass.length>=8){"Choose a matching password of at least eight characters"}
   password.text.clear();confirm.text.clear();cancelBiometric()
   tokens=store.unlock(pass.toCharArray());masterSession=true;unlocked=true;home();pendingQr?.let{pendingQr=null;importQr(it)}
  })
  if(!store.exists)root.addView(button("Restore encrypted backup"){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE),3)})
  root.addView(text("Offline verification codes. Keep your master password and service recovery codes.",13))
 }
 private fun cancelBiometric(){biometricEpoch++;biometricSignal?.cancel();biometricSignal=null}
 private fun biometricPrompt(cipher:Cipher,title:String,success:(Cipher)->Unit){
  cancelBiometric()
  val epoch=biometricEpoch;val signal=CancellationSignal();biometricSignal=signal
  val builder=BiometricPrompt.Builder(this).setTitle(title).setSubtitle("JC Authenticator")
   .setNegativeButton("Use master password",mainExecutor){_,_->cancelBiometric()}
  if(Build.VERSION.SDK_INT>=30)builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
  builder.build().authenticate(BiometricPrompt.CryptoObject(cipher),signal,mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
   override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){
    if(epoch!=biometricEpoch||isFinishing||isDestroyed)return
    biometricSignal=null
    val authenticated=result.cryptoObject?.cipher?:return
    runCatching{success(authenticated)}.onFailure{message("Fingerprint unlock is unavailable. Use your master password and enable fingerprint again.")}
   }
   override fun onAuthenticationError(errorCode:Int,errString:CharSequence){
    if(epoch==biometricEpoch)biometricSignal=null
   }
  })
 }
 private fun biometricUnlock(){
  if(unlocked||!store.exists||!biometrics.enabled||biometricSignal!=null)return
  runCatching{
   val salt=store.saltForUnlock()
   biometricPrompt(biometrics.unlockCipher(salt),"Unlock verification codes"){cipher->
    val raw=biometrics.authenticatedKey(cipher,salt)
    try{tokens=store.unlockWithKey(raw,salt)}finally{raw.fill(0)}
    masterSession=false;unlocked=true;home();pendingQr?.let{pendingQr=null;importQr(it)}
   }
  }.onFailure{message("Fingerprint unlock is unavailable. Use your master password and enable fingerprint again.")}
 }
 private fun enableBiometrics(){
  require(unlocked&&masterSession){"Unlock with your master password before enabling fingerprint"}
  val salt=store.saltForUnlock()
  val enrollment=try{biometrics.enrollmentCipher(salt)}catch(e:android.security.keystore.KeyPermanentlyInvalidatedException){biometrics.disable();biometrics.enrollmentCipher(salt)}
  biometricPrompt(enrollment,"Enable fingerprint unlock"){cipher->
   require(unlocked&&masterSession)
   val raw=store.keyForBiometrics()
   try{biometrics.storeAuthenticated(cipher,raw,salt)}finally{raw.fill(0)}
   Toast.makeText(this,"Fingerprint unlock enabled",Toast.LENGTH_SHORT).show();home()
  }
 }
 private fun scanQr(){
  if(!unlocked)return
  if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(arrayOf(Manifest.permission.CAMERA),21);return
  }
  showScanner()
 }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==21&&unlocked){
   if(grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)showScanner()
   else message("Camera access is needed to scan QR codes. You can still use image import or manual setup.")
  }
 }
 private fun showScanner(){
  if(!unlocked||scanner!=null)return
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(6),dp(10),dp(6))}
  val camera=DecoratedBarcodeView(this)
  camera.decoderFactory=DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
  camera.setStatusText("Place the setup QR code inside the frame")
  panel.addView(camera,LinearLayout.LayoutParams(-1,dp(320)))
  var torch=false
  panel.addView(button("Flashlight"){torch=!torch;if(torch)camera.setTorchOn()else camera.setTorchOff()})
  val d=AlertDialog.Builder(this).setTitle("Scan setup QR").setView(panel).setNegativeButton("Cancel",null).create()
  scanner=d;cameraView=camera
  d.setOnDismissListener{camera.pause();if(scanner===d){scanner=null;cameraView=null}}
  d.show();d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  camera.decodeContinuous(object:BarcodeCallback{
   override fun barcodeResult(result:BarcodeResult){
    if(!unlocked||scanner!==d)return
    val token=runCatching{parseTotpUri(result.text)}.getOrNull()
    if(token==null){camera.setStatusText("Not a supported TOTP code — try again");return}
    d.dismiss();reviewScan(token)
   }
   override fun possibleResultPoints(points:MutableList<ResultPoint>?) {}
  })
  camera.resume()
 }
 private fun reviewScan(token:Token){
  if(!unlocked)return
  if(tokens.any{it.secret.equals(token.secret,true)&&it.account.equals(token.account,true)&&it.algorithm==token.algorithm&&it.period==token.period&&it.digits==token.digits}){
   message("This verification account is already saved.");return
  }
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),0,dp(18),0)}
  val service=field("Service").apply{setText(token.issuer)};val account=field("Account").apply{setText(token.account)}
  panel.addView(service);panel.addView(account)
  panel.addView(text("Your setup secret stays encrypted on this device.",13))
  val d=AlertDialog.Builder(this).setTitle("Add verification account").setView(panel).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create()
  form=d;d.setOnDismissListener{if(form===d)form=null};d.show();d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  d.getButton(-1).setOnClickListener{if(unlocked)runCatching{commit(tokens+token.copy(issuer=service.text.toString().trim(),account=account.text.toString().trim()).validate());d.dismiss()}.onFailure{account.error="Enter a valid account name"}}
 }
 private fun accountMenu(){
  val labels=mutableListOf("Scan QR with camera","Import QR image","Enter setup key manually","Encrypted backup")
  if(masterSession)labels.add(if(biometrics.enabled)"Re-enable fingerprint unlock"else"Enable fingerprint unlock")
  if(biometrics.enabled)labels.add("Disable fingerprint unlock")
  val settingsDialog=AlertDialog.Builder(this).setTitle("Authenticator settings").setItems(labels.toTypedArray()){_,i->
   if(!unlocked)return@setItems
   runCatching{when(labels[i]){
    "Scan QR with camera"->scanQr()
    "Import QR image"->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),1)
    "Enter setup key manually"->edit(null)
    "Encrypted backup"->startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"JC-Authenticator.jca"),2)
    "Disable fingerprint unlock"->{biometrics.disable();home()}
    else->enableBiometrics()
   }}.onFailure{message(it.message?:"Unable to complete action")}
  }.setNegativeButton("Cancel",null).create()
  form=settingsDialog;settingsDialog.setOnDismissListener{if(form===settingsDialog)form=null};settingsDialog.show()
 }
 private fun panelBackground(selected:Boolean=false)=android.graphics.drawable.GradientDrawable().apply{
  cornerRadius=dp(13).toFloat();setColor(if(selected)Color.rgb(17,54,67)else paletteCard)
  setStroke(dp(1),if(selected)paletteAccent else paletteStroke)
 }
 private fun codeText(size:Int)=text("",size).apply{
  typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD);gravity=Gravity.CENTER
  setSingleLine(true);includeFontPadding=false
  setTextColor(Color.rgb(240,249,255));setPadding(dp(4),dp(6),dp(4),dp(6))
 }
 private fun shrinkLabel(t:TextView){t.maxLines=1;t.ellipsize=TextUtils.TruncateAt.END}
 private fun makeListCard(t:Token):LinearLayout {
  val card=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(10),dp(7),dp(4),dp(7));minimumHeight=dp(74);background=panelBackground()}
  val detail=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  val name=text((if(t.favourite)"★ "else"")+t.issuer.ifBlank{t.account},15).apply{typeface=Typeface.DEFAULT_BOLD;setPadding(0,0,0,0)};shrinkLabel(name);detail.addView(name)
  if(t.issuer.isNotBlank()){val acct=text(t.account,12).apply{setTextColor(paletteMuted);setPadding(0,dp(3),0,0)};shrinkLabel(acct);detail.addView(acct)}
  card.addView(detail,LinearLayout.LayoutParams(0,-2,1f))
  val codePanel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;minimumHeight=dp(48);contentDescription="Copy verification code for ${t.issuer.ifBlank{t.account}}";isClickable=true;isFocusable=true;setOnClickListener{copy(t)}}
  val code=codeText(if(t.digits==8)18 else 22)
  val time=text("",12).apply{setTextColor(paletteAccent);gravity=Gravity.CENTER;setPadding(0,0,0,0)}
  codePanel.addView(code);codePanel.addView(time)
  card.addView(codePanel,LinearLayout.LayoutParams(dp(if(t.digits==8)119 else 105),-2))
  val more=button("⋮"){edit(t)}.apply{contentDescription="Manage ${t.issuer.ifBlank{t.account}}";textSize=21f;minimumWidth=0}
  card.addView(more,LinearLayout.LayoutParams(dp(48),dp(48)))
  codes.add(CodeBinding(t,code,time,null));return card
 }
 private fun makeGridCard(t:Token):LinearLayout{
  val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(7),dp(6),dp(7),dp(8));minimumHeight=dp(168);background=panelBackground()}
  val header=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  val name=text((if(t.favourite)"★ "else"")+t.issuer.ifBlank{t.account},14).apply{typeface=Typeface.DEFAULT_BOLD;setPadding(0,0,0,0)};shrinkLabel(name)
  header.addView(name,LinearLayout.LayoutParams(0,-2,1f))
  header.addView(button("⋮"){edit(t)}.apply{contentDescription="Manage ${t.issuer.ifBlank{t.account}}";minimumWidth=0;textSize=18f},LinearLayout.LayoutParams(dp(48),dp(48)))
  card.addView(header,LinearLayout.LayoutParams(-1,-2))
  val acct=text(t.account,12).apply{setTextColor(paletteMuted);gravity=Gravity.CENTER;setPadding(0,0,0,0)};shrinkLabel(acct);card.addView(acct,LinearLayout.LayoutParams(-1,-2))
  val code=codeText(if(t.digits==8)18 else 23).apply{minimumHeight=dp(48);contentDescription="Copy code for ${t.issuer.ifBlank{t.account}}";isClickable=true;isFocusable=true;setOnClickListener{copy(t)}}
  card.addView(code,LinearLayout.LayoutParams(-1,-2))
  val timer=CountdownRing();card.addView(timer,LinearLayout.LayoutParams(dp(52),dp(52)))
  codes.add(CodeBinding(t,code,null,timer));return card
 }
 private inner class CountdownRing:View(this@AuthenticatorActivity){
  private val paint=Paint(Paint.ANTI_ALIAS_FLAG);private var seconds=30;private var period=30
  init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES}
  fun update(remain:Int,total:Int){seconds=remain;period=total;contentDescription="${remain} seconds remaining";invalidate()}
  override fun onDraw(canvas:Canvas){
   super.onDraw(canvas);val centerX=width/2f;val centerY=height/2f;val radius=minOf(width,height)/2f-dp(4)
   val oval=RectF(centerX-radius,centerY-radius,centerX+radius,centerY+radius)
   paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(4).toFloat();paint.strokeCap=Paint.Cap.ROUND;paint.color=paletteStroke;canvas.drawOval(oval,paint)
   paint.color=if(seconds<=5)Color.rgb(255,188,108)else paletteAccent;canvas.drawArc(oval,-90f,360f*seconds/period,false,paint)
   paint.style=Paint.Style.FILL;paint.textSize=dp(13).toFloat();paint.typeface=Typeface.DEFAULT_BOLD;paint.textAlign=Paint.Align.CENTER
   canvas.drawText("${seconds}s",centerX,centerY-(paint.ascent()+paint.descent())/2,paint)
  }
 }
 private fun home(){
  screen("JC Authenticator",false)
  val actions=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};root.addView(actions)
  actions.addView(button("‹ Hub"){returnToHub(this)}.apply{minimumWidth=0},LinearLayout.LayoutParams(dp(56),dp(48)))
  val header=text("JC Authenticator",18).apply{typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD);maxLines=2}
  actions.addView(header,LinearLayout.LayoutParams(0,-2,1f))
  actions.addView(button("⚙"){accountMenu()}.apply{contentDescription="Settings";textSize=22f;minimumWidth=0},LinearLayout.LayoutParams(dp(48),dp(48)))
  actions.addView(button("Lock"){lock()}.apply{minimumWidth=0},LinearLayout.LayoutParams(dp(48),dp(48)))
  val searchField=field("Search accounts");searchField.setText(search);root.addView(searchField)
  val modes=LinearLayout(this);root.addView(modes)
  fun modeButton(name:String,isGrid:Boolean)=button(name){gridMode=isGrid;getSharedPreferences("auth_layout",MODE_PRIVATE).edit().putBoolean("grid",gridMode).apply();home()}.apply{background=panelBackground(gridMode==isGrid);isSelected=gridMode==isGrid}
  modes.addView(modeButton("List",false),LinearLayout.LayoutParams(0,dp(48),1f))
  modes.addView(modeButton("Grid",true),LinearLayout.LayoutParams(0,dp(48),1f))
  val countdown=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(dp(8),dp(2),dp(8),dp(2))}
  commonTime=text("",13).apply{setTextColor(paletteAccent);setPadding(0,0,dp(8),0)};countdown.addView(commonTime)
  commonProgress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{progressTintList=ColorStateList.valueOf(paletteAccent);progressBackgroundTintList=ColorStateList.valueOf(paletteStroke)}
  countdown.addView(commonProgress,LinearLayout.LayoutParams(0,dp(8),1f));root.addView(countdown)
  root.addView(button("Scan QR"){scanQr()})
  val scroll=ScrollView(this);val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  scroll.addView(list);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  if(masterSession&&!biometrics.enabled)root.addView(button("Enable fingerprint unlock"){enableBiometrics()})
  fun redraw(){
   codes.clear();list.removeAllViews()
   val filtered=tokens.sortedWith(compareByDescending<Token>{it.favourite}.thenBy{it.issuer.lowercase()}.thenBy{it.account.lowercase()}).filter{(it.issuer+" "+it.account).contains(search,true)}
   commonPeriod=filtered.map{it.period}.distinct().singleOrNull()
   countdown.visibility=if(!gridMode&&commonPeriod!=null)View.VISIBLE else View.GONE
   if(gridMode){
    filtered.chunked(2).forEach{pair->
     val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
     pair.forEachIndexed{i,t->row.addView(makeGridCard(t),LinearLayout.LayoutParams(0,-2,1f).apply{if(i==0)rightMargin=dp(5)else leftMargin=dp(5)})}
     if(pair.size==1)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f).apply{leftMargin=dp(5)})
     list.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
    }
   }else filtered.forEach{t->list.addView(makeListCard(t),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(7)})}
   if(codes.isEmpty())list.addView(text("No matching accounts. Scan a setup QR to add an account."))
   handler.removeCallbacks(tick);tick.run()
  }
  searchField.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){search=s.toString();redraw()};override fun afterTextChanged(s:android.text.Editable?){} })
  redraw()
 }
 private fun copy(t:Token){
  val code=t.code(System.currentTimeMillis()/1000);val cm=getSystemService(ClipboardManager::class.java);val clip=ClipData.newPlainText("Verification code",code);clip.description.extras=PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true)};cm.setPrimaryClip(clip)
  Toast.makeText(this,"Code copied",Toast.LENGTH_SHORT).show()
  handler.postDelayed({if(cm.primaryClip?.getItemAt(0)?.text?.toString()==code)cm.clearPrimaryClip()},30000)
 }
 private fun commit(next:List<Token>){store.save(next);tokens=next;home()}
 private fun edit(old:Token?,draft:Token?=old){
  val fields=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),0,dp(18),0)}
  val issuer=field("Service / issuer");issuer.setText(draft?.issuer.orEmpty());fields.addView(issuer);val account=field("Account");account.setText(draft?.account.orEmpty());fields.addView(account);val secret=field("Base32 setup secret",true);secret.setText(draft?.secret.orEmpty());fields.addView(secret)
  val algo=Spinner(this);algo.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf("SHA1","SHA256","SHA512"));algo.setSelection(listOf("SHA1","SHA256","SHA512").indexOf(draft?.algorithm?:"SHA1"));fields.addView(algo)
  val digits=field("Digits (6 or 8)");digits.inputType=InputType.TYPE_CLASS_NUMBER;digits.setText((draft?.digits?:6).toString());fields.addView(digits);val period=field("Refresh seconds");period.inputType=InputType.TYPE_CLASS_NUMBER;period.setText((draft?.period?:30).toString());fields.addView(period);val fav=CheckBox(this).apply{text="Favourite";isChecked=draft?.favourite?:false};fields.addView(fav)
  val sc=ScrollView(this).apply{addView(fields)};val dialog=AlertDialog.Builder(this).setTitle(if(old==null)"Add verification account"else"Edit account").setView(sc).setPositiveButton("Save",null).setNegativeButton("Cancel",null).apply{if(old!=null)setNeutralButton("Delete"){_,_->AlertDialog.Builder(this@AuthenticatorActivity).setMessage("Remove this verification account? Make sure you have recovery access.").setPositiveButton("Remove"){_,_->commit(tokens.filterNot{it.id==old.id})}.setNegativeButton("Cancel",null).show()}}.create()
  form=dialog;dialog.setOnDismissListener{secret.text.clear();if(form===dialog)form=null};dialog.show();dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{runCatching{val t=Token(old?.id?:UUID.randomUUID().toString(),issuer.text.toString().trim(),account.text.toString().trim(),secret.text.toString().trim(),algo.selectedItem.toString(),digits.text.toString().toInt(),period.text.toString().toInt(),fav.isChecked).validate();commit(tokens.filterNot{it.id==t.id}+t);dialog.dismiss()}.onFailure{secret.error=it.message?:"Invalid setup"}}
 }
 private fun importQr(uri:Uri){
  if(!unlocked)return
  runCatching{val bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE;val max=maxOf(info.size.width,info.size.height);if(max>2048)decoder.setTargetSampleSize((max+2047)/2048)}
   val pixels=IntArray(bitmap.width*bitmap.height);val value=try{bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height);val source=RGBLuminanceSource(bitmap.width,bitmap.height,pixels);MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text}finally{bitmap.recycle();pixels.fill(0)};reviewScan(parseTotpUri(value))
  }.onFailure{message("Could not read a supported TOTP QR code. Check the image or use manual setup.")}
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK)return;val uri=data?.data?:return;when(requestCode){1->{pendingQr=uri;if(unlocked){pendingQr=null;importQr(uri)}};3->{val pass=field("Backup master password",true);val d=AlertDialog.Builder(this).setTitle("Restore encrypted backup").setView(pass).setNegativeButton("Cancel",null).setPositiveButton("Restore",null).create();form=d;d.setOnDismissListener{pass.text.clear();if(form===d)form=null};d.show();d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.getButton(-1).setOnClickListener{runCatching{val bytes=contentResolver.openInputStream(uri)!!.use{val buffer=ByteArray(8192);val out=java.io.ByteArrayOutputStream();while(true){val n=it.read(buffer);if(n<0)break;require(out.size()+n<=2_000_000){"Backup is too large"};out.write(buffer,0,n)};out.toByteArray()};require(bytes.size<=2_000_000){"Backup is too large"};tokens=store.restoreNew(bytes,pass.text.toString().toCharArray());pass.text.clear();d.dismiss();masterSession=true;unlocked=true;home()}.onFailure{pass.error="Incorrect password or invalid backup"}}};2->runCatching{contentResolver.openOutputStream(uri,"wt")!!.use{it.write(store.backup())};Toast.makeText(this,"Encrypted backup saved",Toast.LENGTH_SHORT).show()}.onFailure{message("Backup failed")}}}
 private fun lock(){cancelBiometric();scanner?.dismiss();form?.dismiss();masterSession=false;handler.removeCallbacks(tick);codes.clear();commonProgress=null;commonTime=null;commonPeriod=null;tokens=emptyList();search="";unlocked=false;store.lock();lockedScreen()}
 override fun onResume(){
  super.onResume()
  if(::store.isInitialized&&promptOnResume){
   promptOnResume=false
   if(!unlocked&&store.exists&&biometrics.enabled)handler.post{if(!isFinishing&&!isDestroyed&&!unlocked)biometricUnlock()}
  }
 }
 override fun onPause(){cameraView?.pause();scanner?.dismiss();super.onPause()}
 override fun onStop(){super.onStop();promptOnResume=true;cancelBiometric();if(::store.isInitialized){if(unlocked)lock()else{form?.dismiss();lockedScreen()}}}
 override fun onDestroy(){cancelBiometric();scanner?.dismiss();handler.removeCallbacks(tick);if(::store.isInitialized)store.lock();super.onDestroy()}
}
