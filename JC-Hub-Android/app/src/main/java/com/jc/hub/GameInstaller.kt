package com.jc.hub

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.jc.hub.ui.ProSymbol
import com.jc.hub.ui.ProfessionalIcon
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import com.jc.hub.ui.JCBlue
import com.jc.hub.ui.Plugins
import com.jc.hub.ui.pluginScreenIntent
import com.jc.hub.model.ArtifactPolicy
import androidx.core.content.edit
import androidx.core.net.toUri

data class Game(val title: String,val packageName: String,val playable: Boolean,val id:String=packageName.substringAfterLast("."))
val optionalCatalog=listOf(Game("Notes","com.jc.tools.notes",true),Game("Tasks","com.jc.tools.tasks",true),Game("Budget","com.jc.tools.budget",true),Game("Auto Scroll","com.jc.tools.autoscroll",true),Game("Passwords","com.jc.tools.passwords",true),Game("Authenticator","com.jc.tools.authenticator",true),Game("PDF","com.jc.tools.pdf",true))
data class WipTool(val title:String,val summary:String)
val wipTools=listOf(
    WipTool("Dual Apps","Experimental app workspace")
)
val gameCatalog=listOf(
    Game("Pocket Pipes","com.jc.games.pocketpipes",true),
    Game("Rooftop Rush","com.jc.games.rooftoprush",true),
    Game("Shadow Vault","com.jc.games.shadowvault",true),
    Game("Flip District","com.jc.games.flipdistrict",true),
    Game("Shift Yard","com.jc.games.swipegarage",true),
    Game("Echo Steps","com.jc.games.echosteps",true)
)
data class GameState(val installed: Boolean,val available: Boolean,val update: Boolean,val text: String,val requiresConversion:Boolean=false)

/** Only user-selected local, single APKs matching package AND this build's signer are accepted. */
internal const val PLUGIN_APK_MAX_BYTES=512L*1024*1024

class GameInstaller(private val activity: ComponentActivity,private val changed: ()->Unit) {
    internal var budgetUpdateRequest:((Game)->Unit)?=null
    private val pm=activity.packageManager
    private val prefs=activity.getSharedPreferences("installation-state",0)
    private val executor=Executors.newSingleThreadExecutor()
    private var choosing: Game?=null
    private var installing: Game?=null
    private var afterBudgetUpdate:(()->Unit)?=null
    private var pending:Game?=null
    private val bundled:Map<String,Int> = runCatching{val o=org.json.JSONObject(activity.assets.open("optional/index.json").bufferedReader().use{it.readText()});o.keys().asSequence().associateWith{o.getInt(it)}}.getOrDefault(emptyMap())
    var working by mutableStateOf(false);private set
    var notice by mutableStateOf<String?>(null);private set
    private val picker=activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri->
        val game=choosing
        if(uri==null||game==null) {notice="APK selection cancelled";changed()}
        else {
            working=true
            executor.execute {
                val result=runCatching { importApk(game,uri) }
                activity.runOnUiThread {
                    working=false
                    notice=if(result.isSuccess)"Verified local APK for ${game.title}. Tap Install to continue." else "APK rejected: ${result.exceptionOrNull()?.message}"
                    changed()
                }
            }
        }
    }
    private val installer=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result->
        val game=installing
        if(game!=null) {
            val installed=installed(game)
            val requested=local(game)?.longVersionCode ?: Long.MAX_VALUE
            val text=ArtifactPolicy.installationResult(installed?.longVersionCode,requested,result.resultCode==Activity.RESULT_CANCELED)
            prefs.edit {putString(game.packageName,text)}
            notice=text
        }
        installing=null;changed()
        if(game?.id=="budget"){
            val continuation=afterBudgetUpdate;afterBudgetUpdate=null
            if((installed(game)?.longVersionCode?:0)>=requiredBudgetVersion())continuation?.invoke()
        }
    }
    private val settings=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        notice=if(pm.canRequestPackageInstalls())"Permission allowed. Tap Install to continue." else "Install permission denied or unchanged."
        changed()
        val next=pending;pending=null
        if(next!=null&&permissionAllowed())install(next)else if(next?.id=="budget")afterBudgetUpdate=null
    }
    private fun file(game: Game)=File(activity.filesDir,"managed-apks/${game.packageName}.apk")
    @Suppress("DEPRECATION")
    private fun archive(f: File)=pm.getPackageArchiveInfo(f.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA)
    @Suppress("DEPRECATION")
    private fun own()=pm.getPackageInfo(activity.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
    private fun signer(info: PackageInfo): List<String> {
        val signing=info.signingInfo ?: error("Signing certificate missing")
        return signing.apkContentsSigners.map { s->MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.sorted()
    }
    private fun trusted(info: PackageInfo,game: Game): Boolean =
        ArtifactPolicy.trusted(game.packageName,info.packageName,signer(own()),signer(info))
    @Suppress("DEPRECATION")
    private fun conflictingPackage(game: Game): Boolean = try {
        !trusted(pm.getPackageInfo(game.packageName,PackageManager.GET_SIGNING_CERTIFICATES),game)
    } catch(e: PackageManager.NameNotFoundException) { false }
    @Suppress("DEPRECATION")
    private fun installed(game: Game): PackageInfo? = try {
        pm.getPackageInfo(game.packageName,PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA).takeIf { trusted(it,game) }
    } catch(e: Exception) { null }
    private fun local(game: Game): PackageInfo? = runCatching {
        archive(file(game))?.takeIf { trusted(it,game) }
    }.getOrNull()
    private fun importApk(game: Game,uri: Uri) {
        require(game.playable) {"This game has no playable build yet"}
        val target=file(game);target.parentFile!!.mkdirs()
        val temporary=File(target.parentFile,"incoming.apk")
        try {
            activity.contentResolver.openInputStream(uri).use { input->
                requireNotNull(input) {"Cannot read selected file"}
                temporary.outputStream().use { output->
                    val buf=ByteArray(64*1024);var total=0L
                    while(true) {
                        val read=input.read(buf);if(read<0)break
                        total+=read;require(total<=PLUGIN_APK_MAX_BYTES) {"APK exceeds 512 MB limit"}
                        output.write(buf,0,read)
                    }
                }
            }
            val info=archive(temporary) ?: error("Invalid or unsupported APK (split bundles are not supported)")
            val spec=Plugins.byId(game.id)?:error("Unknown plugin")
            require(info.longVersionCode>=spec.minimumVersion){"Choose a newer plugin build compatible with this JC Hub version"}
            require(info.activities.orEmpty().any{it.name==spec.activityName&&it.exported&&(it.permission==Plugins.OPEN_PERMISSION||(game.id=="budget"&&info.applicationInfo?.metaData?.getBoolean("com.jc.budget.STANDALONE",false)==true))}){"This build does not provide a protected JC Hub plugin entry"}
            require(trusted(info,game)) {"Package or signing certificate does not match this JC Hub build"}
            require(!conflictingPackage(game)) {"An installed package uses a different signing certificate"}
            val existing=installed(game)
            val minimumSdk=info.applicationInfo?.minSdkVersion ?: error("APK metadata missing")
            val incompatibility=ArtifactPolicy.incompatibility(minimumSdk,android.os.Build.VERSION.SDK_INT,info.longVersionCode,existing?.longVersionCode ?: 0)
            require(incompatibility==null) {incompatibility!!}
            check(temporary.renameTo(target)) {"Could not retain verified APK"}
            prefs.edit {remove(game.packageName)}
        } finally { temporary.delete() }
    }
    fun select(game: Game) { if(working)return;choosing=game;picker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream")) }
    fun permissionAllowed()=pm.canRequestPackageInstalls()
    fun openPermissionSettings() {
        runCatching { settings.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,"package:${activity.packageName}".toUri())) }
            .onFailure {notice="Install settings are unavailable on this device";changed()}
    }
    private fun requiredBudgetVersion():Long=maxOf(14L,bundled["com.jc.tools.budget"]?.toLong()?:0L)
    fun state(game: Game): GameState {
        val installed=installed(game);val local=local(game)
        val availableVersion=maxOf(local?.longVersionCode?:0,bundled[game.packageName]?.toLong()?:0)
        // Plugin format is a manifest property, not a release/version threshold.
        val spec=Plugins.byId(game.id)
        val standaloneBudget=game.id=="budget"&&installed?.applicationInfo?.metaData?.getBoolean("com.jc.budget.STANDALONE",false)==true
        val conversion=installed!=null&&spec!=null&&!standaloneBudget&&!installed.activities.orEmpty().any{
            it.name==spec.activityName&&it.exported&&it.permission==Plugins.OPEN_PERMISSION
        }
        val update=installed!=null&&(availableVersion>installed.longVersionCode||conversion||installed.longVersionCode<(spec?.minimumVersion?:0))
        val text=when {
            !game.playable->"Not implemented • no playable APK"
            conflictingPackage(game)->"Installed package has an unexpected signing certificate • blocked"
            conversion->"Update needed · convert to Hub plugin"
            update->"Installed ${installed?.versionName?:installed?.longVersionCode} · plugin update available"
            installed!=null->"Plugin added"
            prefs.getString(game.packageName,null)!=null->prefs.getString(game.packageName,null)!!.let {
                if(it.startsWith("Installation pending")&&installing==null)
                    "Installation not confirmed • previous attempt may be interrupted or cancelled"
                else it
            }
            local==null&&game.packageName !in bundled->"Not installed • build unavailable"
            else->"Not installed • verified APK ready"
        }
        return GameState(installed!=null,(local!=null||game.packageName in bundled)&&!conflictingPackage(game),update,text,conversion)
    }
    @Suppress("DEPRECATION")
    fun install(game: Game) {
        if(!permissionAllowed()) {notice="Android permission is needed. Use Allow installs to review it in system settings.";changed();return}
        if(local(game)==null) {notice="A verified local APK is required";changed();return}
        if(conflictingPackage(game)) {notice="An installed package has a different signer. Installation blocked.";changed();return}
        try {
            val uri=FileProvider.getUriForFile(activity,"${activity.packageName}.gamefiles",file(game))
            installing=game
            prefs.edit {putString(game.packageName,"Installation pending • awaiting Android confirmation")}
            installer.launch(Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(Intent.EXTRA_RETURN_RESULT,true))
            notice="Complete or cancel installation in Android's installer."
        } catch(e: Exception) {
            installing=null;prefs.edit {putString(game.packageName,"Installation unavailable or denied")}
            notice="Android could not open installation. The game was not confirmed installed."
        }
        changed()
    }
    fun requestInstall(game:Game){
        if(working)return
        if(game.packageName !in bundled){install(game);return}
        working=true;notice="Preparing ${game.title}…";changed()
        executor.execute{
            val result=runCatching{
                val source=File(activity.cacheDir,"${game.packageName}.apk")
                try{activity.assets.open("optional/${game.packageName}.apk").use{input->source.outputStream().use{input.copyTo(it)}};importApk(game,Uri.fromFile(source))}finally{source.delete()}
            }
            activity.runOnUiThread{working=false
                if(result.isSuccess){if(permissionAllowed())install(game)else{pending=game;notice="Allow JC Hub to install apps, then return here.";openPermissionSettings()}}
                else{if(game.id=="budget")afterBudgetUpdate=null;notice="Could not prepare app: ${result.exceptionOrNull()?.message}"}
                changed()
            }
        }
    }
    fun remove(game:Game){
        if(installed(game)==null)return
        runCatching{activity.startActivity(Intent(Intent.ACTION_DELETE,Uri.parse("package:${game.packageName}")))}
            .onFailure{notice="Android could not open app removal.";changed()}
    }
    fun openTool(game:Game,quickAdd:Boolean=false,helper:Boolean=false,budgetAccount:String="")=
        openPlugin(game,quickAdd,helper,if(budgetAccount.isNotBlank())"account"else"",budgetAccount)
    fun play(game:Game)=openPlugin(game)
    fun openPlugin(game:Game,quickAdd:Boolean=false,helper:Boolean=false,budgetAction:String="",budgetAccount:String="",vaultAction:String="",vaultEntry:String=""){
        val info=installed(game)
        if(info==null){notice="Add ${game.title} from ${if(game in optionalCatalog)"Tools"else"Games"} first.";changed();return}
        val spec=Plugins.byId(game.id)
        if(spec==null||!game.playable){notice="This plugin is not available yet.";changed();return}
        // Every Hub entry route shares this gate, including shortcuts, widgets and reminders.
        if(game.id=="budget"&&info.longVersionCode<requiredBudgetVersion()){
            if(working)return
            afterBudgetUpdate={openPlugin(game,quickAdd,helper,budgetAction,budgetAccount)}
            val update=budgetUpdateRequest
            if(update!=null)update(game)else requestInstall(game)
            return
        }
        if(info.longVersionCode<spec.minimumVersion){notice="Update ${game.title} to its Hub plugin from ${if(game in optionalCatalog)"Tools"else"Games"}.";changed();return}
        val intent=pluginScreenIntent(spec).putExtra("quick_add",quickAdd).putExtra("open_helper",helper)
        if(game.id=="budget"){
            if(budgetAction in setOf("account","scan","bills","financing","subscriptions","calendar","income","expense"))intent.putExtra("budget_action",budgetAction)
            if(budgetAccount.length<=100)intent.putExtra("budget_account",budgetAccount)
        }
        if(game.id=="passwords"){
            if(vaultAction in setOf("search","add","generator","entry"))intent.putExtra("vault_action",vaultAction)
            if(vaultEntry.length<=80)intent.putExtra("vault_entry",vaultEntry)
        }
        runCatching{activity.startActivity(intent)}.onFailure{notice="Could not open ${game.title}. Update its plugin in JC Hub.";changed()}
    }

}

@Composable fun GamesScreen(refresh:Int,installer:GameInstaller){OptionalCatalogScreen(refresh,installer,true)}

@Composable fun OptionalCatalogScreen(refresh:Int,installer:GameInstaller,games:Boolean,onNavigate:((String)->Unit)?=null){
    val list=if(games)gameCatalog else optionalCatalog
    Column(Modifier.fillMaxSize()){
    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(vertical=12.dp)){
        item{Text(if(games)"Game plugins" else "Tool plugins",style=MaterialTheme.typography.headlineLarge)
            Text("Add only what you use. Open every plugin here in JC Hub.",color=MaterialTheme.colorScheme.onSurfaceVariant)
            installer.notice?.let{Text(it,color=MaterialTheme.colorScheme.secondary)}
            if(installer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        items(list,key={it.packageName}){app->
            val state=remember(refresh,installer.working){installer.state(app)}
            Column(Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){CatalogAppIcon(app.id,48.dp);Text(app.title,style=MaterialTheme.typography.titleLarge)}
                    Text(if(!app.playable)"Coming later" else (if(games && app.id !in setOf("pocketpipes","flipdistrict","swipegarage"))"Playable prototype · "else "")+state.text,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(state.requiresConversion)Text("Update once to remove its standalone launcher icon. Your saved data is kept.",style=MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        if(state.installed&&!state.requiresConversion)Button(onClick={if(games)installer.play(app)else installer.openTool(app)}){Text(if(app.id=="budget"&&state.update)"Update and open"else if(games)"Play" else "Open")}
                        if(app.playable&&state.available&&(!state.installed||state.update))Button(onClick={installer.requestInstall(app)},enabled=!installer.working,modifier=Modifier.semantics{contentDescription="Install ${app.title}"}){Text(if(state.requiresConversion)"Convert to plugin"else if(state.update)"Update" else "Add plugin")}
                        TextButton(onClick={installer.select(app)},enabled=!installer.working){Text("Choose APK")}
                        if(state.installed)TextButton(onClick={installer.remove(app)}){Text("Uninstall",maxLines=1)}
                    }
                }
                HorizontalDivider(color=MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.16f))
            }
        }
        if(!games){
            item{Text("Work in progress",style=MaterialTheme.typography.titleLarge)}
            items(wipTools,key={it.title}){tool->
                Column(Modifier.fillMaxWidth().semantics{
                    contentDescription="Locked tool ${tool.title}"
                    stateDescription="Locked · Work in progress"
                    disabled()
                }){
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                            Text(tool.title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                            ProfessionalIcon(ProSymbol.LOCK,20.dp,MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Locked · WIP",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(tool.summary,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Work in progress · not available yet",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item{Spacer(Modifier.height(16.dp))}
    }
    if(onNavigate!=null)Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=8.dp)){
     listOf(Triple("Home","home",ProSymbol.HOME),Triple("Tools","tools",ProSymbol.GRID),Triple("Games","games",ProSymbol.GAME)).forEach{(label,key,symbol)->
      val selected=key==if(games)"games"else"tools"
      TextButton(onClick={onNavigate(key)},modifier=Modifier.weight(1f).semantics{contentDescription="$label tab"}){
       Column(horizontalAlignment=Alignment.CenterHorizontally){ProfessionalIcon(symbol,24.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant);Text(label,color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}
      }
     }
    }
    }
}
