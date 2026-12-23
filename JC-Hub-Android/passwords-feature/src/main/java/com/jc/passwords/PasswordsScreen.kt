package com.jc.passwords

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.jc.hub.ui.*
import kotlinx.coroutines.delay

private val Back=Color(0xFF151B21);private val Panel=Color(0xFF202A33);private val Ink=Color(0xFFF3F4F5);private val Muted=Color(0xFF9CAAB7)
private fun accent(name:String)=when(name){"cyan"->Color(0xFF3BC7DA);"mint"->Color(0xFF63C7AA);"violet"->Color(0xFFB49BEF);"amber"->Color(0xFFE1B86C);else->Color(0xFF58ABF7)}
@Composable internal fun PasswordsScreen(a:PasswordsActivity){key(a.lockGeneration){
 val rev=a.revision;val contents=if(a.unlocked)runCatching{a.vault.read()}.getOrNull()else null
 val savedAccent=remember{a.getSharedPreferences("vault-appearance",0).getString("accent","blue")?:"blue"}
 SideEffect{contents?.accent?.let{a.getSharedPreferences("vault-appearance",0).edit().putString("accent",it).apply()}}
 LaunchedEffect(rev){if(contents!=null)VaultShortcuts.publish(a,contents)}
 var page by remember{mutableStateOf("vault")};var focusSearch by remember{mutableStateOf(false)};var lockedGenerator by remember{mutableStateOf(false)}
 LaunchedEffect(a.pendingAction,contents!=null){
  if(contents!=null)when(a.pendingAction){
   "generator"->{page="generator";a.pendingAction=""}
   "search"->{page="vault";focusSearch=true;a.pendingAction=""}
   "add"->{page="vault"}
   "entry"->{page="vault"}
  }
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=accent(contents?.accent?:savedAccent),onPrimary=Back,background=Back,surface=Back,surfaceContainer=Panel,onSurface=Ink,onSurfaceVariant=Muted)){
  BackHandler(page!="vault"){page="vault"}
  Surface(Modifier.fillMaxSize(),color=Back){Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()){
   ReturnToHubButton(beforeReturn={a.lockVault()})
   Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
    Text(when{!a.unlocked->"JC Passwords";page=="generator"->"Password generator";page=="settings"->"Settings";else->"Vault"},Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
    if(a.unlocked){IconButton(onClick={a.lockVault()},modifier=Modifier.semantics{contentDescription="Lock vault"}){ProfessionalIcon(ProSymbol.LOCK,22.dp)};IconButton(onClick={page=if(page=="settings")"vault"else"settings"},modifier=Modifier.semantics{contentDescription="Vault settings"}){ProfessionalIcon(ProSymbol.SETTINGS,23.dp)}}
   }
   if(a.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
   if(a.notice.isNotEmpty())Row(Modifier.padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically){Text(a.notice,Modifier.weight(1f),color=Muted,style=MaterialTheme.typography.bodySmall);TextButton(onClick={a.message("")}){Text("Dismiss")}}
   if(contents==null)LockedScreen(a){lockedGenerator=true}
   else when(page){
    "settings"->VaultSettings(a,contents){page="vault"}
    "generator"->{Column(Modifier.weight(1f).padding(horizontal=20.dp).verticalScroll(rememberScrollState())){GeneratorFields(contents.generator,use=null,canSave=true,save={o->a.perform(action={a.vault.save(a.vault.read().copy(generator=o))})})};VaultDock(search={focusSearch=true;page="vault"},add={page="vault";a.quickAdd=true},generator={})}
    else->VaultDirectory(a,contents,focusSearch,{focusSearch=false},{page="generator"})
   }
  }}
  if(lockedGenerator)GeneratorDialog(GeneratorOptions(),{lockedGenerator=false},use=null,canSave=false,save={})
  if(a.restoreData!=null&&(!a.hasVault||a.unlocked))RestoreDialog(a)
  if(a.jceeEncrypted!=null&&a.unlocked)JceeImportDialog(a,requireNotNull(contents))
 }
}}
@Composable private fun LockedScreen(a:PasswordsActivity,generator:()->Unit){
 var master by remember{mutableStateOf("")};var repeat by remember{mutableStateOf("")};var showMaster by remember{mutableStateOf(!a.biometricEnabled)}
 Column(Modifier.fillMaxWidth().padding(horizontal=28.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
  Spacer(Modifier.height(20.dp));ProfessionalIcon(ProSymbol.LOCK,46.dp,MaterialTheme.colorScheme.primary)
  Text(if(a.hasVault)"Your vault is locked"else"Create your private vault",style=MaterialTheme.typography.headlineMedium)
  Text(if(a.hasVault)"Your logins. Securely with you."else"Choose a unique master password of at least 8 characters. It cannot be reset. Encrypted backups still require their original master password.",color=Muted)
  if(a.hasVault&&a.biometricEnabled){
   FilledTonalButton(onClick={a.authenticateBiometric(true,"Unlock JC Passwords",fallback={showMaster=true})},enabled=!a.busy,modifier=Modifier.fillMaxWidth().heightIn(min=68.dp)){ProfessionalIcon(ProSymbol.BIOMETRIC,28.dp);Spacer(Modifier.width(10.dp));Text("Unlock with biometrics")}
   TextButton(onClick={showMaster=!showMaster}){Text("Use master password")}
  }
  if(showMaster||a.masterFallback||!a.hasVault){
   SecretField("Master password",master,{master=it})
   if(!a.hasVault)SecretField("Confirm master password",repeat,{repeat=it})
   Button(onClick={if(!a.hasVault&&(master.length !in 8..256||master!=repeat))a.message("Use 8–256 characters and matching master passwords")else{val chars=master.toCharArray();master="";repeat="";a.perform(action={try{if(a.hasVault)a.vault.unlock(chars)else a.vault.create(chars)}finally{chars.fill('\u0000')}})}},enabled=!a.busy&&master.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text(if(a.hasVault)"Unlock vault"else"Create vault")}
  }
  Text("Minimum master password: 8 characters",color=Muted,style=MaterialTheme.typography.bodySmall)
  Row{TextButton(onClick=generator){Text("Generator")};TextButton(onClick={a.chooseRestore()},enabled=!a.busy){Text("Restore backup")}}
 }
}
@Composable private fun VaultDirectory(a:PasswordsActivity,contents:VaultContents,focusSearch:Boolean,focused:()->Unit,generator:()->Unit){
 var query by remember{mutableStateOf("")};var filter by remember{mutableStateOf("All")};val focus=remember{FocusRequester()}
 var detail by remember{mutableStateOf<String?>(null)};var editor by remember{mutableStateOf<Login?>(null)};var add by remember{mutableStateOf(a.quickAdd)}
 var gate by remember{mutableStateOf<Pair<String,String>?>(null)};var reveal by remember{mutableStateOf<String?>(null)}
 LaunchedEffect(a.quickAdd){if(a.quickAdd){add=true;a.quickAdd=false}}
 LaunchedEffect(a.pendingAction,a.pendingEntry){if(a.pendingAction=="add"){add=true;a.pendingAction=""}else if(a.pendingAction=="entry"){
  val id=a.pendingEntry
  if(contents.logins.any{it.id==id}){detail=id;a.openedLogin(id)}else a.message("This login no longer exists. Search your vault instead.")
  a.pendingAction="";a.pendingEntry=""
 }}
 LaunchedEffect(focusSearch){if(focusSearch){focus.requestFocus();focused()}}
 LaunchedEffect(reveal){if(reveal!=null){delay(15_000);reveal=null}}
 BackHandler(detail!=null){detail=null;reveal=null}
 val selected=contents.logins.firstOrNull{it.id==detail}
 if(selected!=null)LoginDetails(selected,contents,reveal==selected.id,back={detail=null;reveal=null},copy={a.copySecret(it)},reveal={if(reveal==selected.id)reveal=null else gate="reveal" to selected.id},edit={gate="edit" to selected.id},delete={gate="delete" to selected.id})
 else Column(Modifier.fillMaxSize()){
  OutlinedTextField(query,{query=it;a.touch()},Modifier.fillMaxWidth().padding(horizontal=20.dp).focusRequester(focus),label={Text("Search logins")},singleLine=true,shape=RoundedCornerShape(20.dp))
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   (listOf("All","Favourites")+contents.logins.map{it.folder}.filter{it.isNotBlank()}.distinct().sorted()).forEach{label->FilterChip(selected=filter==label,onClick={filter=label},label={Text(label)})}
  }
  val rows=contents.logins.filter{(filter=="All"||filter=="Favourites"&&it.favourite||filter==it.folder)&&listOf(it.title,it.username,it.website,it.folder).any{s->s.contains(query,true)}}.sortedBy{it.title.lowercase()}
  LazyColumn(Modifier.weight(1f).padding(horizontal=20.dp)){
   if(rows.isEmpty())item{Text(if(contents.logins.isEmpty())"No logins yet. Tap New login to start."else"No matching logins",Modifier.padding(vertical=32.dp),color=Muted)}
   rows.groupBy{it.title.firstOrNull()?.uppercaseChar()?.takeIf(Char::isLetter)?.toString()?:"#"}.forEach{(letter,group)->
    item(key="section-$letter"){Text(letter,Modifier.padding(top=14.dp,bottom=5.dp),color=Muted,style=MaterialTheme.typography.labelLarge)}
    items(group,key={it.id}){login->
     Row(Modifier.fillMaxWidth().clickable{detail=login.id;reveal=null;a.openedLogin(login.id)}.padding(vertical=12.dp).semantics{contentDescription="Open login ${login.title}"},verticalAlignment=Alignment.CenterVertically){SiteBadge(login);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(login.title,fontWeight=FontWeight.Medium);Text(login.username.ifBlank{login.website}.ifBlank{"No username"},color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=1)};if(login.favourite)Text("★",color=MaterialTheme.colorScheme.primary);ProfessionalIcon(ProSymbol.CHEVRON,19.dp,Muted)}
     HorizontalDivider(color=Muted.copy(alpha=.12f))
    }
   }
  }
  VaultDock(search={focus.requestFocus()},add={add=true},generator=generator)
 }
 if(add||editor!=null)LoginEditor(editor,contents.generator,dismiss={add=false;editor=null},busy=a.busy,error=a.notice,save={login->a.perform(action={a.vault.put(login)},done={add=false;editor=null})},savedOptions={o->a.perform(action={a.vault.save(a.vault.read().copy(generator=o))})})
 gate?.let{(action,id)->
  fun finish(){when(action){"reveal"->reveal=id;"edit"->{editor=contents.logins.firstOrNull{it.id==id};detail=null};"delete"->detail=null};gate=null}
  fun approved(){if(action=="delete")a.perform(action={a.vault.delete(id)},done={finish()})else finish()}
  AuthorizationGate(a,"Confirm to $action",contents.confirmBiometrics,dismiss={gate=null},master={chars->a.perform(action={try{a.vault.verify(chars);if(action=="delete")a.vault.delete(id)}finally{chars.fill('\u0000')}},done={finish()})},biometric={a.authenticateBiometric(false,"Confirm to $action",done={approved()})})
 }
}
@Composable private fun SiteBadge(login:Login){
 val context=LocalContext.current
 val art=remember(login.website){siteIconPackage(login.website)?.let{pkg->runCatching{val drawable=context.packageManager.getApplicationIcon(pkg);val size=(34*context.resources.displayMetrics.density).toInt().coerceIn(64,256);android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888).also{drawable.setBounds(0,0,size,size);drawable.draw(android.graphics.Canvas(it))}.asImageBitmap()}.getOrNull()}}
 if(art!=null)Image(art,null,Modifier.size(34.dp))else Surface(shape=RoundedCornerShape(9.dp),color=MaterialTheme.colorScheme.onSurface.copy(alpha=.09f),modifier=Modifier.size(34.dp)){Box(contentAlignment=Alignment.Center){Text(login.title.take(1).uppercase(),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)}}
}
@Composable private fun LoginDetails(l:Login,contents:VaultContents,visible:Boolean,back:()->Unit,copy:(String)->Unit,reveal:()->Unit,edit:()->Unit,delete:()->Unit){
 Column(Modifier.fillMaxSize().padding(horizontal=20.dp)){
  TextButton(onClick=back){Text("‹ Back to vault")}
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)){
   Spacer(Modifier.height(8.dp));SiteBadge(l);Text(l.title,style=MaterialTheme.typography.headlineMedium)
   Text(l.folder.ifBlank{"Login"},color=Muted)
   HorizontalDivider(color=Muted.copy(alpha=.15f))
   Text("Username",color=Muted,style=MaterialTheme.typography.labelLarge);Text(l.username.ifBlank{"—"})
   TextButton(onClick={copy(l.username)},enabled=l.username.isNotEmpty()){Text("Copy username")}
   Text("Password",color=Muted,style=MaterialTheme.typography.labelLarge);Text(if(visible)l.password else"••••••••••••",style=MaterialTheme.typography.titleLarge)
   Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){OutlinedButton(onClick={copy(l.password)},modifier=Modifier.weight(1f)){Text("Copy password")};Button(onClick=reveal,modifier=Modifier.weight(1f)){Text(if(visible)"Hide"else"Reveal")}}
   if(contents.logins.count{it.password==l.password}>1)Text("This password is reused in another saved login.",color=MaterialTheme.colorScheme.primary)
   if(l.website.isNotBlank()){Text("Website",color=Muted);Text(l.website)}
   if(l.notes.isNotBlank()){Text("Notes",color=Muted);Text(l.notes)}
  }
  Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){OutlinedButton(onClick=edit,modifier=Modifier.weight(1f)){Text("Edit")};TextButton(onClick=delete){Text("Delete",color=Color(0xFFF18C9B))}}
 }
}
@Composable internal fun VaultDock(search:()->Unit,add:()->Unit,generator:()->Unit){Column{
 HorizontalDivider(color=Muted.copy(alpha=.12f))
 Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp),horizontalArrangement=Arrangement.SpaceAround,verticalAlignment=Alignment.CenterVertically){
  TextButton(onClick=search){Column(horizontalAlignment=Alignment.CenterHorizontally){ProfessionalIcon(ProSymbol.SEARCH,23.dp);Text("Search",style=MaterialTheme.typography.labelSmall)}}
  Column(Modifier.clickable(onClick=add),horizontalAlignment=Alignment.CenterHorizontally){Button(onClick=add,shape=CircleShape,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(44.dp).semantics{contentDescription="Add login"}){ProfessionalIcon(ProSymbol.PLUS,24.dp)};Text("New login",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelSmall)}
  TextButton(onClick=generator){Column(horizontalAlignment=Alignment.CenterHorizontally){ProfessionalIcon(ProSymbol.GRID,22.dp);Text("Generator",style=MaterialTheme.typography.labelSmall)}}
 }
}}
@Composable private fun VaultSettings(a:PasswordsActivity,contents:VaultContents,back:()->Unit){
 var change by remember{mutableStateOf(false)};var enrol by remember{mutableStateOf(false)}
 fun update(block:(VaultContents)->VaultContents){a.perform(action={a.vault.save(block(a.vault.read()))})}
 Column(Modifier.fillMaxSize().padding(horizontal=20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)){
  TextButton(onClick=back){Text("‹ Back to vault")};Text("Security",color=Muted,style=MaterialTheme.typography.labelLarge)
  SettingSwitch("Biometric unlock",a.biometricEnabled,enabled=!a.busy){if(it)enrol=true else a.disableBiometrics()}
  SettingSwitch("Confirm sensitive actions with biometrics",contents.confirmBiometrics,enabled=a.biometricEnabled){v->update{it.copy(confirmBiometrics=v)}}
  Text("Reveal, edit and delete accept enrolled biometrics or your master password. Copying is available after unlock.",color=Muted,style=MaterialTheme.typography.bodySmall)
  Row(verticalAlignment=Alignment.CenterVertically){Text("Auto-lock",Modifier.weight(1f));listOf(30 to "30s",60 to "1m",300 to "5m").forEach{(seconds,label)->FilterChip(contents.autoLockSeconds==seconds,{update{it.copy(autoLockSeconds=seconds)}},label={Text(label)})}}
  TextButton(onClick={change=true}){Text("Change master password")};HorizontalDivider(color=Muted.copy(alpha=.15f))
  var hubTitles by remember{mutableStateOf(VaultShortcuts.enabled(a))}
  SettingSwitch("Show login titles in JC Hub",hubTitles){value->hubTitles=value;VaultShortcuts.setEnabled(a,value);if(value)VaultShortcuts.publish(a,contents)}
  Text("Hub shortcuts show up to four most-used login titles. Usernames, passwords and notes stay in Vault. Unlock is always required to access them.",color=Muted,style=MaterialTheme.typography.bodySmall)
  Text("Data",color=Muted,style=MaterialTheme.typography.labelLarge)
  TextButton(onClick={a.chooseExport()},enabled=!a.busy){Text("Export encrypted backup")};TextButton(onClick={a.chooseRestore()},enabled=!a.busy){Text("Merge encrypted backup")}
  TextButton(onClick={a.chooseJceeImport()},enabled=!a.busy){Text("Import from JCEE Pass")}
  Text("Backups need the master password used when created. Merge adds missing entries without overwriting matching IDs. Biometric enrollment stays on this device.",color=Muted,style=MaterialTheme.typography.bodySmall)
  HorizontalDivider(color=Muted.copy(alpha=.15f));Text("Appearance",color=Muted,style=MaterialTheme.typography.labelLarge)
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("blue","cyan","mint","violet","amber").forEach{color->FilterChip(contents.accent==color,{update{it.copy(accent=color)}},label={Text(color.replaceFirstChar{it.uppercase()})})}}
  Text("Clipboard clearing is best effort after 30 seconds. Autofill, passkeys and cloud sync are not enabled.",color=Muted,style=MaterialTheme.typography.bodySmall)
 }
 if(enrol){var password by remember{mutableStateOf("")};VaultDialog("Enable biometric unlock",{enrol=false}){Text("Confirm your master password once, then authenticate using Android biometrics.",color=Muted);SecretField("Confirm master password",password,{password=it});Button(onClick={val chars=password.toCharArray();password="";a.enableBiometrics(chars){enrol=false}},enabled=!a.busy&&password.isNotEmpty()){Text("Enable biometrics")};if(a.notice.isNotEmpty())Text(a.notice)}}
 if(change){var old by remember{mutableStateOf("")};var new by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")}
  VaultDialog("Change master password",{change=false}){SecretField("Current master password",old,{old=it});SecretField("New master password",new,{new=it});SecretField("Confirm new master password",confirm,{confirm=it});Text("Minimum 8 characters. Changing the master password disables biometric enrollment until you enable it again.",color=Muted)
   Button(onClick={if(new!=confirm||new.length !in 8..256)a.message("Use matching new passwords of 8–256 characters")else{val previous=old.toCharArray();val next=new.toCharArray();old="";new="";confirm="";a.perform(action={try{a.vault.changeMaster(previous,next)}finally{previous.fill('\u0000');next.fill('\u0000')}},done={a.disableBiometrics();change=false})}},enabled=!a.busy){Text("Change password")};if(a.notice.isNotEmpty())Text(a.notice)
  }
 }
}
@Composable private fun SettingSwitch(title:String,value:Boolean,enabled:Boolean=true,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth().toggleable(value,enabled=enabled,role=Role.Switch,onValueChange=onChange).semantics{contentDescription=title},verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f));Switch(value,null,enabled=enabled)}}
@Composable private fun RestoreDialog(a:PasswordsActivity){var password by remember{mutableStateOf("")};val bytes=a.restoreData?:return
 VaultDialog(if(a.hasVault)"Merge backup"else"Restore vault",{a.dismissRestore()}){Text("Enter this backup's master password. Existing matching entries are kept.",color=Muted);SecretField("Backup master password",password,{password=it});Button(onClick={val chars=password.toCharArray();val copy=bytes.copyOf();password="";a.perform(action={try{a.vault.restore(copy,chars)}finally{chars.fill('\u0000');copy.fill(0)}},done={a.dismissRestore()})},enabled=!a.busy&&password.isNotEmpty()){Text("Restore encrypted backup")};if(a.notice.isNotEmpty())Text(a.notice)}
}
@Composable private fun AuthorizationGate(a:PasswordsActivity,title:String,useBio:Boolean,dismiss:()->Unit,master:(CharArray)->Unit,biometric:()->Unit){
 var password by remember{mutableStateOf("")}
 LaunchedEffect(Unit){if(useBio&&a.biometricEnabled)biometric()}
 VaultDialog(title,dismiss){
  if(useBio&&a.biometricEnabled){Button(onClick=biometric,enabled=!a.busy,modifier=Modifier.fillMaxWidth()){Text("Confirm with biometrics")};Text("or use your master password",color=Muted)}
  SecretField("Confirm master password",password,{password=it});Button(onClick={val chars=password.toCharArray();password="";master(chars)},enabled=!a.busy&&password.isNotEmpty()){Text("Confirm")};if(a.notice.isNotEmpty())Text(a.notice,color=Muted)
 }
}
@Composable internal fun SecretField(label:String,value:String,change:(String)->Unit,allowReveal:Boolean=false){val context=LocalContext.current;var show by remember{mutableStateOf(false)}
 OutlinedTextField(value,{change(it);(context as? PasswordsActivity)?.touch()},Modifier.fillMaxWidth().semantics{contentDescription=label},label={Text(label)},visualTransformation=if(show)VisualTransformation.None else PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),singleLine=true,trailingIcon=if(allowReveal){{TextButton(onClick={show=!show}){Text(if(show)"Hide"else"Show")}}}else null)
}
@Composable internal fun VaultDialog(title:String,dismiss:()->Unit,body:@Composable ColumnScope.()->Unit){VaultSheet(title,dismiss,body)}
@Composable internal fun VaultSheet(title:String,dismiss:()->Unit,body:@Composable ColumnScope.()->Unit){val context=LocalContext.current
 JcModalSheet(onDismissRequest=dismiss,enabled=(context as? PasswordsActivity)?.busy!=true,secure=true,containerColor=Panel,maxHeightFraction=.90f){close->
  Column(Modifier.padding(horizontal=20.dp).padding(bottom=20.dp).pointerInput(context){awaitPointerEventScope{while(true){awaitPointerEvent(PointerEventPass.Initial);(context as? PasswordsActivity)?.touch()}}}){
   Row(verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick=close,enabled=(context as? PasswordsActivity)?.busy!=true){Text("Close")}}
   Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp),content=body)
  }
 }
}
