package com.jc.hub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.jc.hub.data.*
import com.jc.hub.model.Money
import com.jc.hub.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val refresh=mutableIntStateOf(0)
    lateinit var games: GameInstaller
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(!ensureHubEntry(this))return
        if(savedInstanceState==null && intent?.getBooleanExtra("auto_scroll",false)==true)ToolUsage(this).record("autoscroll")
        games=GameInstaller(this) { refresh.intValue++ }
        setContent { JCTheme { Surface(Modifier.fillMaxSize()) {
            val kind=optionalKind(this)
            if(kind==null) StartupGate { Hub(refresh.intValue,games) }
            else OptionalToolRoot(kind)
        } } }
    }
    override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);refresh.intValue++}
    override fun onResume() { super.onResume();if(!ensureHubEntry(this))return;AutoScrollService.connected?.enteredHub();refresh.intValue++ }
}

@Composable private fun Hub(refresh:Int,games:GameInstaller){
 val c=androidx.compose.ui.platform.LocalContext.current
 val style=HomeLayouts(c).active().style
 val theme=colors(style)
 CompositionLocalProvider(LocalHome provides theme){
  MaterialTheme(colorScheme=if(style.palette=="light")lightColorScheme(primary=theme.accent,onPrimary=androidx.compose.ui.graphics.Color.White,secondary=theme.accent,secondaryContainer=theme.accent.copy(alpha=.12f),onSecondaryContainer=theme.accent,background=theme.back,surface=theme.card,onSurface=theme.text,onSurfaceVariant=theme.muted)else darkColorScheme(primary=theme.accent,onPrimary=theme.back,secondary=theme.accent,secondaryContainer=theme.accent.copy(alpha=.12f),onSecondaryContainer=theme.accent,background=theme.back,surface=theme.card,onSurface=theme.text,onSurfaceVariant=theme.muted)){
   Surface(Modifier.fillMaxSize(),color=theme.back){HubPages(refresh,games)}
  }
 }
}
@Composable private fun HubPages(refresh: Int, games: GameInstaller) {
    val activity=androidx.activity.compose.LocalActivity.current
    var page by rememberSaveable { mutableStateOf(if(activity?.intent?.getBooleanExtra("auto_scroll",false)==true) "autoscroll" else "home") }
    val context=androidx.compose.ui.platform.LocalContext.current
    val usage=remember{ToolUsage(context)}
    LaunchedEffect(refresh){
        val intent=activity?.intent?:return@LaunchedEffect
        if(intent.getBooleanExtra("hub_home",false)){intent.removeExtra("hub_home");page="home";return@LaunchedEffect}
        val id=intent.getStringExtra("plugin_id")?:return@LaunchedEffect
        val action=intent.getStringExtra("plugin_action").orEmpty()
        val account=intent.getStringExtra("plugin_account").orEmpty()
        val add=intent.getBooleanExtra("plugin_quick_add",false)
        listOf("plugin_id","plugin_action","plugin_account","plugin_quick_add").forEach{intent.removeExtra(it)}
        val app=(optionalCatalog+gameCatalog).firstOrNull{it.id==id&&it.playable}?:return@LaunchedEffect
        page=if(app in optionalCatalog)"tools"else"games"
        usage.record(id)
        games.openPlugin(app,quickAdd=add,budgetAction=action,budgetAccount=account)
    }
    var quickAdd by rememberSaveable{mutableStateOf(false)}
    fun navigate(destination:String){val tool=destination.removeSuffix("_new");if(tool!=page)usage.record(tool);quickAdd=destination.endsWith("_new");page=tool}
    var entryBusy by remember{mutableStateOf(false)}
    BackHandler(page!="home") {if(!entryBusy)page="home"}
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if(page!="home") TextButton(onClick={if(!entryBusy)page="home"},enabled=!entryBusy) { Text("‹ JC Hub") }
        when(page) {
            "home" -> DashboardHome(refresh,games) { navigate(it) }
            "tools" -> OptionalCatalogScreen(refresh,games,false){navigate(it)}
            "notes","tasks","budget","autoscroll","passwords","authenticator","pdf" -> OptionalCatalogScreen(refresh,games,false){navigate(it)}
            "games" -> OptionalCatalogScreen(refresh,games,true){navigate(it)}
            else -> PlannedTool(page)
        }
    }
}

@Composable private fun DirectoryRow(title: String, subtitle: String, action: ()->Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick=action).padding(vertical=12.dp)) {
        Text(title,style=MaterialTheme.typography.titleMedium)
        Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}

@Composable internal fun EntriesScreen(kind: String,initialAdd:Boolean=false,onBusyChanged:(Boolean)->Unit={}) {
    val context=androidx.compose.ui.platform.LocalContext.current
    val store=remember { HubStore(context.applicationContext) }
    val scope=rememberCoroutineScope()
    var entries by remember { mutableStateOf(emptyList<Entry>()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var adding by rememberSaveable(kind) { mutableStateOf(initialAdd) }
    var deleting by remember { mutableStateOf<Entry?>(null) }
    suspend fun reload() { entries=withContext(Dispatchers.IO){store.list(kind)};loaded=true }
    fun mutate(onSuccess: ()->Unit = {}, block: ()->Unit) {
        busy=true;onBusyChanged(true)
        scope.launch {
            try { withContext(Dispatchers.IO) { block() };reload();context.contentResolver.notifyChange(toolUri(kind),null);error=null;onSuccess() }
            catch(e: Exception) { error="Could not save. Your existing entries are kept." }
            finally { busy=false;onBusyChanged(false) }
        }
    }
    LaunchedEffect(kind) { try { withContext(Dispatchers.IO){OptionalMigration.ensure(context);if(kind=="notes")PluginSigningNote.ensure(context,store)};reload() } catch(e: Exception) { error="Could not open local data." } }
    DisposableEffect(store) { onDispose { onBusyChanged(false);store.close() } }
    val heading=when(kind) { "notes"->"Notes";"tasks"->"To-do lists";else->"Budget" }
    Box(Modifier.fillMaxSize()){
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=24.dp).then(if(adding||editing!=null)Modifier.clearAndSetSemantics{} else Modifier),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text(heading,style=MaterialTheme.typography.headlineLarge)
            Text(if(kind=="budget") "Manual entries • currency-neutral units, 2 decimals (provisional)" else "Saved on this device")
            if(kind=="budget") {
                val income=entries.filter { it.amount>0 }.sumOf { it.amount }
                val expense=-entries.filter { it.amount<0 }.sumOf { it.amount }
                Text("Income ${Money.format(income)}   Expenses ${Money.format(expense)}")
                Text("Balance ${Money.format(income-expense)}",style=MaterialTheme.typography.titleLarge,color=JCBlue)
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick={adding=true},enabled=!busy) { Text("Add ${if(kind=="tasks") "task" else if(kind=="budget") "entry" else "note"}") }
            if(kind=="notes") OutlinedTextField(value=query,onValueChange={query=it},label={Text("Search notes")},modifier=Modifier.fillMaxWidth())
            error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
            if(!loaded) Text("Loading…")
            else if(entries.isEmpty()) Text("Nothing here yet. Add your first ${if(kind=="tasks") "task" else "entry"}.")
        }
        items(entries.filter { query.isBlank() || (it.title+" "+it.body).contains(query,true) },key={it.id}) { e->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    if(kind=="tasks") Checkbox(e.done,onCheckedChange={checked->mutate { store.save(e.kind,e.title,e.body,e.amount,checked,e.id) }},enabled=!busy)
                    Column(Modifier.weight(1f).clickable(enabled=!busy) { editing=e }.padding(vertical=8.dp)) {
                        Text(e.title,style=MaterialTheme.typography.titleMedium)
                        if(e.body.isNotBlank()) Text(e.body,maxLines=3,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(kind=="budget") Text(Money.format(e.amount),color=if(e.amount<0)MaterialTheme.colorScheme.onSurfaceVariant else JCBlue)
                    }
                }
                Row {
                    TextButton(onClick={editing=e},enabled=!busy) { Text("Edit") }
                    TextButton(onClick={deleting=e},enabled=!busy) { Text("Delete") }
                }
                HorizontalDivider()
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    if(adding||editing!=null) EntryEditor(kind,editing,busy,onDismiss={adding=false;editing=null}) { title,body,amount->
        val existing=editing
        mutate(onSuccess={adding=false;editing=null}) {
            if(existing==null) store.save(kind,title,body,amount)
            else store.save(kind,title,body,amount,existing.done,existing.id)
        }
    }
    deleting?.let { e->JcModalSheet(onDismissRequest={deleting=null},enabled=!busy){close->
     Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
      Text("Delete this entry?",style=MaterialTheme.typography.titleLarge);Text(e.title)
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick=close){Text("Cancel")};TextButton(onClick={mutate{store.delete(e.id)};deleting=null}){Text("Delete")}}
     }
    }}
    }
}

@Composable internal fun EntryEditor(kind: String, entry: Entry?, busy: Boolean, onDismiss: ()->Unit, save: (String,String,Long)->Unit) {
    var title by rememberSaveable(entry?.id) { mutableStateOf(entry?.title.orEmpty()) }
    var body by rememberSaveable(entry?.id) { mutableStateOf(entry?.body.orEmpty()) }
    var amount by rememberSaveable(entry?.id) { mutableStateOf(entry?.let { Money.format(kotlin.math.abs(it.amount)) }.orEmpty()) }
    var expense by rememberSaveable(entry?.id) { mutableStateOf(entry==null||entry.amount<0) }
    var error by remember { mutableStateOf<String?>(null) }
    JcModalSheet(onDismissRequest=onDismiss,enabled=!busy){close->
        Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(if(entry==null)"Create entry" else "Edit entry",style=MaterialTheme.typography.titleLarge)
            OutlinedTextField(title,{title=it.take(120)},label={Text(if(kind=="budget")"Category / description" else "Title")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(body,{body=it.take(20000)},label={Text(if(kind=="notes")"Note" else "Details")},minLines=2,maxLines=5,modifier=Modifier.fillMaxWidth())
            if(kind=="budget"){
                OutlinedTextField(amount,{amount=it},label={Text("Amount (for example 12.50)")},singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal))
                Row{FilterChip(expense,{expense=true},label={Text("Expense")});Spacer(Modifier.width(8.dp));FilterChip(!expense,{expense=false},label={Text("Income")})}
            }
            error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                TextButton(onClick=close,enabled=!busy){Text("Cancel")}
                Button(onClick={
                    try{require(title.isNotBlank()){"Enter a title"};val minor=if(kind=="budget")Money.parseMinor(amount)*(if(expense)-1 else 1) else 0L;save(title,body,minor)}
                    catch(e:IllegalArgumentException){error=e.message}
                },enabled=!busy){Text(if(busy)"Saving…" else "Save")}
            }
        }
    }
}

@Composable private fun PlannedTool(page: String) {
    Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text(when(page) {"passwords"->"Passwords";"authenticator"->"Authenticator";else->"Dual apps"},style=MaterialTheme.typography.headlineLarge)
        Text("Not implemented",color=MaterialTheme.colorScheme.secondary,style=MaterialTheme.typography.titleLarge)
        Text(when(page) {
            "passwords"->"A cardless directory is the provisional design. Strong biometrics will unlock the vault with a separate master-password fallback. Copying after unlock will be allowed; revealing or editing will require the vault master password each time. Copy/paste can disclose secrets: this is UI step-up behavior, not protection against reading copied credentials. No credentials can be entered in this build."
            "authenticator"->"Planned: standard offline TOTP with encrypted enrollment storage and master unlock plus biometric convenience. QR and manual enrollment come later. This does not provide proprietary Microsoft push/passwordless or Authy cloud services."
            else->"Feasibility only. Android isolates apps by package and user; copying an APK does not create an isolated working clone. Work profiles require managed provisioning; manufacturer features vary. JC Hub will not enroll a profile, request device administration or change security settings."
        })
    }
}
