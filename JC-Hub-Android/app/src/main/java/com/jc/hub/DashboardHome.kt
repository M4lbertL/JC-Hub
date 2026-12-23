package com.jc.hub

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import com.jc.hub.model.Money
import com.jc.hub.ui.ProSymbol
import com.jc.hub.ui.ProfessionalIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class HomeColors(val back:Color,val card:Color,val raised:Color,val text:Color,val muted:Color,val accent:Color,val depth:Boolean)
internal fun colors(s:HomeStyle):HomeColors{
 val accent=when(s.accent){"blue"->Color(0xFF419DFF);"mint"->Color(0xFF35D9AD);"violet"->Color(0xFFB79AFF);"amber"->Color(0xFFF5C25D);else->Color(0xFF35D6F4)}
 return when(s.palette){
  "light"->HomeColors(Color(0xFFFAFAF8),Color.White,Color(0xFFF0F0EE),Color(0xFF202326),Color(0xFF626970),when(s.accent){"blue"->Color(0xFF1666AF);"mint"->Color(0xFF087C65);"violet"->Color(0xFF6C4DB0);"amber"->Color(0xFF8A5A05);else->Color(0xFF007F9D)},s.raised)
  "charcoal"->HomeColors(Color(0xFF141719),Color(0xFF1C2023),Color(0xFF24292D),Color(0xFFF4F8FF),Color(0xFFAEB4BA),accent,s.raised)
  else->HomeColors(Color(0xFF202326),Color(0xFF262A2E),Color(0xFF30363B),Color(0xFFF4F8FF),Color(0xFFAEB4BA),accent,s.raised)
 }
}
internal val LocalHome=staticCompositionLocalOf{colors(HomeStyle())}
@Composable private fun PanelCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
 val c=LocalHome.current
 WidgetTile(modifier,content)
}
@Composable private fun Action(text:String,description:String=text,onClick:()->Unit){val c=LocalHome.current
 TextButton(onClick=onClick,modifier=Modifier.heightIn(min=44.dp).semantics{contentDescription=description}){Text(text,color=c.accent,maxLines=1)}
}
@Composable private fun IconAction(icon:Int,description:String,onClick:()->Unit){val c=LocalHome.current
 IconButton(onClick=onClick,modifier=Modifier.size(44.dp).semantics{contentDescription=description}){ProfessionalIcon(when(icon){7->ProSymbol.EDIT;10->ProSymbol.CLOSE;5->ProSymbol.PLUS;11->ProSymbol.GRIP;else->ProSymbol.CHEVRON},24.dp,c.muted)}
}
private fun panelRows(cards:List<Panel>):List<List<Panel>>{val rows=mutableListOf<List<Panel>>();var i=0;while(i<cards.size){val w=cards[i];if(w.size=="half"&&cards.getOrNull(i+1)?.size=="half"){rows.add(listOf(w,cards[i+1]));i+=2}else{rows.add(listOf(w));i++}};return rows}

@Composable internal fun DashboardHome(refresh:Int,installer:GameInstaller,open:(String)->Unit){
 val context=LocalContext.current;val repo=remember{HomeLayouts(context)};val active=repo.active()
 var draft by remember(active){mutableStateOf(active)}
 var editing by remember{mutableStateOf(false)};var sheet by remember{mutableStateOf("")}
 var selectedLayout by remember{mutableStateOf(active.id)}
 var nameTarget by remember{mutableStateOf<HomeLayout?>(null)};var nameAction by remember{mutableStateOf("")};var name by remember{mutableStateOf("")}
 var error by remember{mutableStateOf<String?>(null)}
 var data by remember{mutableStateOf(DashboardData())};var loaded by remember{mutableStateOf(false)};var reload by remember{mutableIntStateOf(0)}
 var inlineAction by remember{mutableStateOf("")};var inlineAccount by remember{mutableStateOf("")};var inlineBusy by remember{mutableStateOf(false)};var inlineNotice by remember{mutableStateOf<String?>(null)}
 var adding by remember{mutableStateOf<String?>(null)};var busy by remember{mutableStateOf(false)}
 val scope=rememberCoroutineScope()
 LaunchedEffect(refresh,reload){data=withContext(Dispatchers.IO){loadDashboard(context)};loaded=true}
 LaunchedEffect(Unit){while(true){kotlinx.coroutines.delay(60_000);reload++}}
 fun nameSheet(action:String,target:HomeLayout){nameTarget=target;nameAction=action;name=if(action=="new")""else target.name;error=null;sheet="name"}
 fun tryAction(block:()->Unit){try{block();error=null}catch(e:Exception){error=e.message?:"Could not save changes"}}
 fun launchTool(route:String){
  if(route=="quick:expand"){sheet="quicktools";return}
  budgetWidgetAction(route)?.let{(action,account)->
   inlineAction=action;inlineAccount=account
   sheet=if(account.isNotBlank()&&data.budget?.accounts?.any{it.id==account}==true)"inline-budget"else"inline-account";return
  }
  if(route in listOf("passwords:add","passwords:generator")){inlineAction=route.substringAfter(":");sheet="inline-vault";return}
  val pieces=route.split(":",limit=3);val id=pieces[0];val app=optionalCatalog.firstOrNull{it.id==id}?:return
  ToolUsage(context).record(id)
  when(id){
   "budget"->if(pieces.getOrNull(1)=="action")installer.openPlugin(app,budgetAction=pieces.getOrElse(2){""})else installer.openTool(app,budgetAccount=route.substringAfter(":",""))
   "passwords"->installer.openPlugin(app,vaultAction=pieces.getOrElse(1){"search"},vaultEntry=pieces.getOrElse(2){""})
   else->installer.openTool(app,helper=id=="autoscroll")
  }
 }
 fun closeEdit(){if(draft!=active)sheet="discard"else editing=false}
 BackHandler(sheet.isNotEmpty()||editing||adding!=null){when{busy||inlineBusy->Unit;adding!=null->adding=null;sheet.isNotEmpty()->sheet="";else->closeEdit()}}
 val shown=if(editing)draft else active
 val c=colors(shown.style)
 CompositionLocalProvider(LocalHome provides c){
 MaterialTheme(colorScheme=if(shown.style.palette=="light")lightColorScheme(primary=c.accent,onPrimary=Color.White,secondary=c.accent,secondaryContainer=c.accent.copy(alpha=.12f),onSecondaryContainer=c.accent,background=c.back,surface=c.card,onSurface=c.text,onSurfaceVariant=c.muted)else darkColorScheme(primary=c.accent,onPrimary=c.back,secondary=c.accent,secondaryContainer=c.accent.copy(alpha=.12f),onSecondaryContainer=c.accent,background=c.back,surface=c.card,onSurface=c.text,onSurfaceVariant=c.muted)){
 Box(Modifier.fillMaxSize().background(c.back)){
  Column(Modifier.fillMaxSize().then(if(sheet.isNotEmpty()||adding!=null)Modifier.clearAndSetSemantics{} else Modifier)){
   Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    BrandMark(Modifier.size(width=54.dp,height=36.dp))
    Column(Modifier.weight(1f)){Text(if(editing)"Customize Home"else"JC Hub",fontSize=21.sp,fontWeight=FontWeight.Bold,color=c.text)
}
    if(!editing){TextButton(onClick={selectedLayout=active.id;sheet="layouts"},modifier=Modifier.semantics{contentDescription="Switch layout"}){Text(active.name.take(16),color=c.accent,maxLines=1)};IconAction(7,"Customize Home"){draft=active;editing=true}}
    else TextButton(onClick={closeEdit()}){Text("Close")}
   }
   inlineNotice?.let{Text(it,Modifier.padding(horizontal=16.dp),color=c.accent,fontSize=12.sp)}
   installer.notice?.let{Text(it,Modifier.padding(horizontal=16.dp,vertical=4.dp),color=c.muted,fontSize=12.sp)}
   if(installer.working)LinearProgressIndicator(Modifier.fillMaxWidth())
   error?.let{Text(it,Modifier.padding(horizontal=16.dp),color=MaterialTheme.colorScheme.error)}
   if(editing){
    WidgetStudio(draft,data,Modifier.weight(1f),onChange={draft=it},onAdd={sheet="widgets"},onTheme={sheet="theme"},onSave={tryAction{repo.save(draft);editing=false}},onSaveNew={nameSheet("new",draft)})
   }else{
    val cards=active.widgets.filter{w->widgetCatalog.firstOrNull{it.type==w.type}?.app.let{it=="hub"||it in data.installed}}
    LazyColumn(Modifier.weight(1f).fillMaxWidth().semantics{contentDescription="Home cards"},contentPadding=PaddingValues(horizontal=14.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     val shortcuts=ToolUsage(context).ranked().filter{it in active.shortcuts&&it in data.installed}.take(4)
     if(shortcuts.isNotEmpty())item{Column(Modifier.fillMaxWidth().semantics{contentDescription="Quick shortcuts"},verticalArrangement=Arrangement.spacedBy(6.dp)){
      Text("Shortcuts",fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=c.text)
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){shortcuts.forEach{id->val app=optionalCatalog.first{it.id==id};Column(Modifier.weight(1f).clickable{ToolUsage(context).record(id);installer.openTool(app)}.semantics{contentDescription="Open ${app.title}"}.padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){CatalogAppIcon(id,30.dp);Spacer(Modifier.height(4.dp));Text(app.title,fontSize=12.sp,color=c.text,maxLines=1)}}}
      HorizontalDivider(color=c.muted.copy(alpha=.17f))
     }}
     if(cards.none{it.type=="quick_tools"})item{OrbitQuickDock(data.installed,::launchTool){sheet="quicktools"}}
     if(!loaded)item{Text("Loading your widgets…",color=c.muted)}
     if(loaded&&cards.isEmpty())item{PanelCard(Modifier.fillMaxWidth()){
      Text(if(data.installed.isEmpty())"Make JC Hub yours"else"Build your dashboard",style=MaterialTheme.typography.titleLarge,color=c.text)
      Text(if(data.installed.isEmpty())"Install an optional tool or game to unlock its Home widgets."else"Add widgets from your installed apps.",color=c.muted)
      Action(if(data.installed.isEmpty())"Explore tools"else"Add widgets"){if(data.installed.isEmpty())open("tools")else{draft=active;editing=true;sheet="widgets"}}
     }}
     items(panelRows(cards),key={row->row.joinToString{it.id}}){row->
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
       row.forEach{panel->WidgetPanel(panel,data,Modifier.weight(1f),onOpen={kind->
        if(kind=="pocketpipes")installer.play(gameCatalog.first())else launchTool(kind)
       },onAdd={kind->if(kind=="budget"){launchTool(budgetActionRoute("expense"))}else adding=kind},onDone={e,checked->if(!busy){busy=true;scope.launch{try{withContext(Dispatchers.IO){check(context.contentResolver.update(toolUri("tasks"),entryValues(e.copy(done=checked)),null,null)==1)};reload++}catch(ex:Exception){error="Could not update the task. Open Tasks to retry."}finally{busy=false}}}},enabled=!busy)}
       if(row.size==1&&row.first().size=="half")Spacer(Modifier.weight(1f))
      }
     }
     item{Spacer(Modifier.height(8.dp))}
    }

   }
   Row(Modifier.fillMaxWidth().background(c.card).padding(horizontal=10.dp,vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    listOf(Triple("Home","home",3),Triple("Tools","tools",4),Triple("Games","games",5)).forEach{(label,key,icon)->Surface(onClick={if(!editing&&key!="home")open(key)},modifier=Modifier.weight(1f).semantics{contentDescription="$label tab"},shape=RoundedCornerShape(18.dp),color=Color.Transparent){Column(Modifier.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){ProfessionalIcon(when(key){"home"->ProSymbol.HOME;"tools"->ProSymbol.GRID;else->ProSymbol.GAME},25.dp,if(key=="home")c.accent else c.muted);Text(label,color=if(key=="home")c.accent else c.muted,fontSize=11.sp)}}}
   }
  }
  if(adding!=null)EntryEditor(adding!!,null,busy,{if(!busy)adding=null}){title,body,amount->val kind=adding!!;busy=true;scope.launch{try{withContext(Dispatchers.IO){context.contentResolver.insert(toolUri(kind),android.content.ContentValues().apply{put("title",title);put("body",body);put("amount",amount)})?:throw IllegalStateException("Tool unavailable")};adding=null;reload++}catch(e:Exception){error="Could not save. Please retry or open the app."}finally{busy=false}}}
  when(sheet){
   "inline-account"->DashboardSheet("Choose account",{sheet=""}){
    Text("Choose the card or account for this new entry.")
    if(data.budget?.accounts.isNullOrEmpty())Text("Add an account in Budget first.")
    data.budget?.accounts?.forEach{a->OutlinedButton(onClick={inlineAccount=a.id;sheet="inline-budget"},modifier=Modifier.fillMaxWidth()){Text(widgetAccountLabel(a))}}
   }
   "inline-budget"->DashboardSheet(if(inlineAction=="scan")"Import screenshots"else"Add transaction",{if(!inlineBusy)sheet=""},enabled=!inlineBusy,secure=true){
    InlineBudgetEditor(inlineAction,inlineAccount,{inlineBusy=it}){inlineNotice=it;sheet="";reload++}
   }
   "inline-vault"->DashboardSheet("Add password",{if(!inlineBusy)sheet=""},enabled=!inlineBusy,secure=true){
    InlineVaultEditor(inlineAction=="generator",{inlineBusy=it}){inlineNotice=it;sheet="";reload++}
   }

   "quicktools"->DashboardSheet("Quick Tools",{sheet=""}){
    listOf("budget" to listOf("Add expense" to "expense","Add income" to "income","Scan receipt / statement" to "scan","Payment calendar" to "calendar","Subscriptions" to "subscriptions","Financing" to "financing"),"passwords" to listOf("Search Vault" to "search","New login" to "add","Password generator" to "generator")).forEach{(id,actions)->
     Text(if(id=="budget")"Budget"else"Vault",color=c.text,fontWeight=FontWeight.Bold)
     if(id !in data.installed)Text("Install this tool to use its shortcuts.",color=c.muted)
     else actions.forEach{(label,action)->Action(label){sheet="";launchTool(if(id=="budget")"budget:action:$action"else"passwords:$action")}}
    }
   }
   "layouts"->DashboardSheet("Your layouts",{sheet=""}){
    Text("Save and switch your widgets, shortcuts and theme.",color=c.muted)
    val choice=repo.all().firstOrNull{it.id==selectedLayout}?:active
    MiniLayout(choice)
    if(choice.id!=active.id)Action("Apply ${choice.name}"){tryAction{repo.apply(choice.id);sheet=""}}
    repo.all().forEach{layout->
     PanelCard(Modifier.fillMaxWidth().clickable{selectedLayout=layout.id}.semantics{contentDescription="Preview ${layout.name}"}){
      Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(layout.name,color=c.text,fontWeight=FontWeight.Bold);Text(if(layout.id==active.id)"Current layout"else"${layout.widgets.size} widgets",color=c.muted,fontSize=12.sp)};RadioButton(layout.id==selectedLayout,{selectedLayout=layout.id})}
      if(layout.id==selectedLayout)Row(Modifier.horizontalScroll(rememberScrollState())){
       TextButton(onClick={tryAction{repo.duplicate(layout.id);selectedLayout=repo.active().id}}){Text("Duplicate")}
       TextButton(onClick={nameSheet("rename",layout)}){Text("Rename")}
       if(repo.all().size>1)TextButton(onClick={nameTarget=layout;sheet="delete"}){Text("Delete")}
      }
     }
    }
    Action("Save current as new"){nameSheet("new",active)}
    Text("Start from preset",color=c.text,fontWeight=FontWeight.Bold)
    Row(Modifier.horizontalScroll(rememberScrollState())){listOf("Everyday","Focus","Gaming","Budget","Orbit Flow").forEach{preset->TextButton(onClick={nameSheet("preset",newPreset(preset))}){Text(preset)}}}
   }
   "name"->DashboardSheet(if(nameAction=="rename")"Rename layout"else"Save layout",{sheet=""}){
    OutlinedTextField(name,{name=it.take(32)},label={Text("Layout name")},singleLine=true,modifier=Modifier.fillMaxWidth())
    error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    Action("Save layout"){tryAction{val target=requireNotNull(nameTarget).copy(name=name);repo.save(target,asNew=nameAction!="rename");editing=false;sheet=""}}
   }
   "delete"->DashboardSheet("Delete layout?",{sheet="layouts"}){Text("Delete ${nameTarget?.name}? App data will stay on this device.",color=c.text);Action("Delete layout"){tryAction{repo.delete(requireNotNull(nameTarget).id);selectedLayout=repo.active().id;sheet="layouts"}}}
   "discard"->DashboardSheet("Unsaved changes",{sheet=""}){Text("Save your layout or discard these edits.",color=c.text);Action("Save changes"){tryAction{repo.save(draft);editing=false;sheet=""}};TextButton(onClick={draft=active;editing=false;sheet=""}){Text("Discard edits")}}
   "widgets"->DashboardSheet("Add widget",{sheet=""}){
    if(data.installed.isEmpty())Text("Install a tool or game first to unlock its widgets.",color=c.muted)
    widgetCatalog.filter{it.app=="hub"||it.app in data.installed}.groupBy{it.app}.forEach{(app,widgets)->
     Text(if(app=="hub")"JC Hub"else if(app=="pocketpipes")"Pocket Pipes"else optionalCatalog.first{it.id==app}.title,color=c.accent,fontWeight=FontWeight.Bold)
     widgets.forEach{spec->OutlinedButton(onClick={draft=draft.copy(widgets=draft.widgets+Panel(type=spec.type,size=spec.defaultSize));sheet=""},modifier=Modifier.fillMaxWidth().semantics{contentDescription="Add ${spec.title} widget"}){Text(spec.title,Modifier.weight(1f));ProfessionalIcon(ProSymbol.PLUS,22.dp,c.muted)}}
    }
   }
   "theme"->DashboardSheet("Theme preview",{sheet=""}){
    Text("Background",color=c.text)
    Row{listOf("navy","charcoal","light").forEach{palette->FilterChip(draft.style.palette==palette,{draft=draft.copy(style=draft.style.copy(palette=palette))},label={Text(palette.replaceFirstChar{it.uppercase()})},modifier=Modifier.padding(end=6.dp))}}
    Text("Accent",color=c.text)
    Row(Modifier.horizontalScroll(rememberScrollState())){listOf("cyan","blue","mint","violet","amber").forEach{accent->FilterChip(draft.style.accent==accent,{draft=draft.copy(style=draft.style.copy(accent=accent))},label={Text(accent.replaceFirstChar{it.uppercase()})},modifier=Modifier.padding(end=6.dp))}}
    Row(verticalAlignment=Alignment.CenterVertically){Text("Subtle dialog depth",Modifier.weight(1f),color=c.text);Switch(draft.style.raised,{draft=draft.copy(style=draft.style.copy(raised=it))})}
    MiniLayout(draft)
    Action("Done"){sheet=""}
    TextButton(onClick={draft=draft.copy(style=HomeStyle())}){Text("Reset theme")}
   }
  }
 }
 }
 }
}

@Composable private fun ToolIcon(id:String,size:Dp){CatalogAppIcon(id,size)}

@Composable internal fun WidgetPanel(panel:Panel,data:DashboardData,modifier:Modifier,onOpen:(String)->Unit,onAdd:(String)->Unit,onDone:(Entry,Boolean)->Unit,enabled:Boolean){
 val spec=widgetCatalog.first{it.type==panel.type};val c=LocalHome.current;val compact=panel.size=="compact";val half=panel.size=="half"
 if(panel.type=="budget_quick"){AccountActionWidget(panel,data,modifier,onOpen);return}
 if(panel.type=="vault_actions"){VaultActionWidget(panel,modifier,onOpen);return}
 if(panel.type=="quick_tools"){Box(modifier){OrbitQuickDock(data.installed,{route->onOpen(budgetWidgetAction(route)?.let{budgetActionRoute(it.first,panel.account)}?:route)},panel.size){onOpen("quick:expand")}};return}
 if(panel.type in orbitWidgetTypes){OrbitWidgetCard(panel,data,modifier,onOpen);return}
 PanelCard(modifier.heightIn(min=if(half)120.dp else 0.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
   ToolIcon(spec.app,if(half)20.dp else 24.dp)
   Text(spec.title,Modifier.weight(1f),fontWeight=FontWeight.Bold,color=c.text,fontSize=if(half)13.sp else 16.sp,maxLines=2)
   if(!half)IconAction(0,"Open ${spec.title}"){onOpen(spec.app)}
  }
  val error=data.errors[spec.app]
  if(error!=null){Text(error,color=c.muted);Action("Open app"){onOpen(spec.app)}}else when(panel.type){
   "tasks_list"->{val rows=data.rows("tasks").filterNot{it.done};if(rows.isEmpty())Text("All caught up",color=c.muted)else rows.take(if(compact||half)1 else 3).forEach{e->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(e.done,{onDone(e,it)},enabled=enabled,modifier=Modifier.semantics{contentDescription="Complete ${e.title}"});Text(e.title,color=c.text,maxLines=2,overflow=TextOverflow.Ellipsis)}};Action("Add task"){onAdd("tasks")}}
   "tasks_summary"->{Text("${data.rows("tasks").count{!it.done}}",fontSize=32.sp,fontWeight=FontWeight.Bold,color=c.text);Text("tasks remaining",color=c.muted);Action("View tasks"){onOpen("tasks")}}
   "tasks_add"->Action("Add task"){onAdd("tasks")}
   "budget_week","budget_month","budget_upcoming","budget_balance","budget_chart","budget_recent","budget_account","budget_credit","budget_due","budget_remaining"->BudgetHomePanel(panel,data,compact,half,onOpen,onAdd)
   "vault_frequent"->{
    Text("Login titles only · unlock to access credentials",color=c.muted,fontSize=12.sp)
    if(data.vaultShortcuts.isEmpty())Text("Open and unlock Vault to refresh your shortcuts.",color=c.muted)
    data.vaultShortcuts.take(if(compact||half)2 else 4).forEach{login->Action(login.title){onOpen("passwords:entry:${login.id}")}}
    Action("Search Vault"){onOpen("passwords:search")}
   }
   "notes_recent","notes_pinned"->{val rows=data.rows("notes");if(rows.isEmpty())Text("Capture your first idea",color=c.muted)else rows.take(if(panel.type=="notes_pinned"||compact||half)1 else 3).forEach{e->Column{Text(e.title,color=c.text,fontWeight=FontWeight.Medium,maxLines=1);if(e.body.isNotBlank())Text(e.body,color=c.muted,maxLines=if(half)2 else 3,overflow=TextOverflow.Ellipsis)}};Action("Capture an idea"){onAdd("notes")}}
   "notes_add"->Action("Capture an idea"){onAdd("notes")}
   "game_continue"->{Text("Pocket Pipes",color=c.text,fontWeight=FontWeight.Bold);Text("${durationLabel(data.totalMs)} total playtime",color=c.muted);Action("Continue playing"){onOpen("pocketpipes")}}
   "game_time"->{Text(durationLabel(data.totalMs),fontSize=30.sp,color=c.text,fontWeight=FontWeight.Bold);Text("Total · ${durationLabel(data.todayMs)} today",color=c.muted);Action("Play"){onOpen("pocketpipes")}}
   "scroll_status"->{Text(if(data.scrolling)"Scrolling"else if(data.scrollConnected)"Paused"else"Service off",color=c.text);Text("${data.scrollMode} · ${data.scrollSpeed} ${if(data.scrollMode=="Smooth")"dp/s"else"steps/min"}",color=c.muted);Action("Open helper"){onOpen("autoscroll")}}
  }
 }
}

@Composable private fun DashboardSheet(title:String,close:()->Unit,enabled:Boolean=true,secure:Boolean=false,content:@Composable ColumnScope.()->Unit){
 val c=LocalHome.current
 com.jc.hub.ui.JcModalSheet(onDismissRequest=close,enabled=enabled,secure=secure,containerColor=c.card,maxHeightFraction=.87f){dismiss->
  Column(Modifier.fillMaxHeight(.87f).padding(horizontal=18.dp).padding(bottom=18.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,color=c.text);IconAction(10,"Close panel",dismiss)}
   Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
  }
 }
}
@Composable private fun MiniLayout(layout:HomeLayout){
 val c=colors(layout.style)
 Column(Modifier.fillMaxWidth().background(c.back,RoundedCornerShape(16.dp)).border(1.dp,c.accent.copy(alpha=.4f),RoundedCornerShape(16.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text(layout.name,color=c.text,fontWeight=FontWeight.Bold)
  panelRows(layout.widgets).take(5).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{panel->val spec=widgetCatalog.first{it.type==panel.type};Box(Modifier.weight(1f).height(if(panel.size=="compact")28.dp else 40.dp).background(c.raised,RoundedCornerShape(8.dp)).padding(6.dp),contentAlignment=Alignment.CenterStart){Text(spec.title,fontSize=10.sp,color=c.text,maxLines=1)}}}}
  Text("${layout.widgets.size} widgets · ${layout.shortcuts.size} shortcuts",fontSize=11.sp,color=c.muted)
 }
}

@Composable private fun WidgetStudio(layout:HomeLayout,data:DashboardData,modifier:Modifier,onChange:(HomeLayout)->Unit,onAdd:()->Unit,onTheme:()->Unit,onSave:()->Unit,onSaveNew:()->Unit){
 val c=LocalHome.current;val list=rememberLazyListState();val density=LocalDensity.current
 val current by rememberUpdatedState(layout);val changeLayout by rememberUpdatedState(onChange)
 var dragged by remember{mutableStateOf<String?>(null)};var center by remember{mutableFloatStateOf(0f)};var moved by remember{mutableStateOf(false)}
 var before by remember{mutableStateOf(layout)}
 val edge=with(density){56.dp.toPx()}
 fun reorder(){
  val id=dragged?:return
  val other=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key is String&&it.key!=id&&(it.key as String).substringBefore(":")==id.substringBefore(":")&&center in it.offset.toFloat()..(it.offset+it.size).toFloat()}?.key as? String?:return
  val old=current
  val updated=if(id.startsWith("widget:")){val from=old.widgets.indexOfFirst{it.id==id.substringAfter(":")};val to=old.widgets.indexOfFirst{it.id==other.substringAfter(":")};if(from<0||to<0)return;old.copy(widgets=old.widgets.toMutableList().apply{add(to,removeAt(from))})}
  else{val from=old.shortcuts.indexOf(id.substringAfter(":"));val to=old.shortcuts.indexOf(other.substringAfter(":"));if(from<0||to<0)return;old.copy(shortcuts=old.shortcuts.toMutableList().apply{add(to,removeAt(from))})}
  val index=list.firstVisibleItemIndex;val offset=list.firstVisibleItemScrollOffset;changeLayout(updated);list.requestScrollToItem(index,offset)
 }
 LaunchedEffect(dragged){if(dragged!=null)while(isActive){withFrameNanos{};if(moved){val info=list.layoutInfo;val speed=when{center<info.viewportStartOffset+edge->-8f;center>info.viewportEndOffset-edge->8f;else->0f};if(speed!=0f){list.scrollBy(speed);reorder()}}}}
 Column(modifier){
  LazyColumn(Modifier.weight(1f).fillMaxWidth().semantics{contentDescription="Widget arrangement"}.pointerInput(list){
   detectDragGesturesAfterLongPress(onDragStart={point->val item=list.layoutInfo.visibleItemsInfo.firstOrNull{(it.key as? String)?.let{k->k.startsWith("widget:")||k.startsWith("shortcut:")}==true&&point.y in it.offset.toFloat()..(it.offset+it.size).toFloat()};if(item!=null){before=current;dragged=item.key as String;center=item.offset+item.size/2f;moved=false}},onDragEnd={dragged=null},onDragCancel={changeLayout(before);dragged=null}){event,delta->if(dragged!=null){event.consume();center+=delta.y;moved=true;reorder()}}
  },state=list,userScrollEnabled=dragged==null,contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   item("preview"){MiniLayout(layout)}
   item("hint"){Text("Hold a card and drag to rearrange. Choose its size below.",color=c.muted,fontSize=12.sp)}
   items(layout.widgets,key={"widget:${it.id}"}){panel->
    var options by remember(panel.id){mutableStateOf(false)}
    val spec=widgetCatalog.first{it.type==panel.type};val key="widget:${panel.id}";val moving=dragged==key
    val offset=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key==key}?.let{center-it.offset-it.size/2}?:0f
    val scale by animateFloatAsState(if(moving)1.025f else 1f,label="Widget lift")
    PanelCard(Modifier.fillMaxWidth().animateItem(placementSpec=if(moving)null else spring(stiffness=Spring.StiffnessMediumLow)).zIndex(if(moving)2f else 0f).graphicsLayer{translationY=if(moving)offset else 0f;scaleX=scale;scaleY=scale}.semantics{
     contentDescription="Widget card ${panel.id}";stateDescription=if(moving)"Moving"else"Ready"
     customActions=listOf(CustomAccessibilityAction("Move earlier"){val i=current.widgets.indexOfFirst{it.id==panel.id};if(i>0)changeLayout(current.copy(widgets=current.widgets.toMutableList().apply{add(i-1,removeAt(i))}));true},CustomAccessibilityAction("Move later"){val i=current.widgets.indexOfFirst{it.id==panel.id};if(i>=0&&i<current.widgets.lastIndex)changeLayout(current.copy(widgets=current.widgets.toMutableList().apply{add(i+1,removeAt(i))}));true})
    }){
     Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
      ToolIcon(spec.app,30.dp);Column(Modifier.weight(1f)){Text(spec.title,color=c.text,fontWeight=FontWeight.Bold);Text(if(spec.app=="hub")"JC Hub widget"else if(spec.app in data.installed)"${spec.app.replaceFirstChar{it.uppercase()}} widget"else"Not installed · hidden on Home",color=c.muted,fontSize=11.sp)}
      Box(Modifier.size(40.dp).semantics{contentDescription="Drag ${spec.title}"},contentAlignment=Alignment.Center){ProfessionalIcon(ProSymbol.GRIP,23.dp,c.muted)}
      IconAction(10,"Remove ${spec.title}"){onChange(layout.copy(widgets=layout.widgets.filterNot{it.id==panel.id}))}
     }
     Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("half" to "Small","wide" to "Wide","compact" to "Compact").forEach{(size,label)->FilterChip(panel.size==size,{onChange(layout.copy(widgets=layout.widgets.map{if(it.id==panel.id)it.copy(size=size)else it}))},label={Text(label,fontSize=12.sp)},modifier=Modifier.semantics{contentDescription="$label ${spec.title}"})}}
     TextButton(onClick={options=!options},modifier=Modifier.semantics{contentDescription="Options ${spec.title}"}){Text(if(options)"Less options"else"Options",fontSize=12.sp)}
     if(options){
     Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
      Text("Position",color=c.muted,fontSize=12.sp)
      listOf("Top","Middle","Bottom").forEach{position->TextButton(onClick={val rows=layout.widgets.filterNot{it.id==panel.id}.toMutableList();val at=when(position){"Top"->0;"Middle"->rows.size/2;else->rows.size};rows.add(at,panel);onChange(layout.copy(widgets=rows))},modifier=Modifier.semantics{contentDescription="Move ${spec.title} to $position"}){Text(position,fontSize=12.sp)}}
     }
     if((spec.app=="budget"||panel.type=="quick_tools")&&data.budget!=null){
      Text(if(panel.type=="budget_upcoming")"Currency from account · schedule covers all accounts"else"Account",color=c.muted,fontSize=12.sp)
      WidgetAccountChoice(panel.account,data.budget.accounts){id->onChange(layout.copy(widgets=layout.widgets.map{if(it.id==panel.id)it.copy(account=id)else it}))}
      Row(verticalAlignment=Alignment.CenterVertically){Text("Hide amounts",Modifier.weight(1f),color=c.text);Switch(panel.hideBalances,{hide->onChange(layout.copy(widgets=layout.widgets.map{if(it.id==panel.id)it.copy(hideBalances=hide)else it}))})}
     }
     }
    }
   }
   item("shortcuts-title"){Text("Quick shortcuts",color=c.text,fontWeight=FontWeight.Bold);Text("Choose up to four. Hold and drag to change their order.",color=c.muted,fontSize=12.sp)}
   val shortcutOrder=layout.shortcuts+optionalCatalog.map{it.id}.filterNot{it in layout.shortcuts}
   items(shortcutOrder,key={"shortcut:$it"}){id->
    val key="shortcut:$id";val moving=dragged==key;val offset=list.layoutInfo.visibleItemsInfo.firstOrNull{it.key==key}?.let{center-it.offset-it.size/2}?:0f
    PanelCard(Modifier.fillMaxWidth().animateItem(placementSpec=if(moving)null else spring()).zIndex(if(moving)2f else 0f).graphicsLayer{translationY=if(moving)offset else 0f}){
     Row(verticalAlignment=Alignment.CenterVertically){ToolIcon(id,26.dp);Text(optionalCatalog.first{it.id==id}.title,Modifier.weight(1f).padding(start=10.dp),color=c.text);Checkbox(id in layout.shortcuts,{checked->onChange(layout.copy(shortcuts=if(checked)(layout.shortcuts+id).distinct().take(4)else layout.shortcuts-id))},modifier=Modifier.semantics{contentDescription="Shortcut $id"});ProfessionalIcon(ProSymbol.GRIP,22.dp,c.muted)}
    }
   }
  }
  Column(Modifier.fillMaxWidth().background(c.card).padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){Action("Add widget",onClick=onAdd);Action("Theme",onClick=onTheme);Action("Save",onClick=onSave)}
   TextButton(onClick=onSaveNew,modifier=Modifier.fillMaxWidth()){Text("Save as new layout")}
  }
 }
}

@Composable private fun BudgetHomePanel(panel:Panel,data:DashboardData,compact:Boolean,half:Boolean,onOpen:(String)->Unit,onAdd:(String)->Unit){
 val c=LocalHome.current;val s=data.budget
 if(s==null){val rows=data.rows("budget");if(panel.type=="budget_balance"){Text(Money.format(rows.sumOf{it.amount}),fontSize=24.sp,color=c.text);Text("Previous Budget entries",color=c.muted);BudgetWidgetActions(panel,onOpen)}else{Text("Open the updated Budget app for account widgets.",color=c.muted);Action("Open Budget"){onOpen("budget")}};return}
 val selected=s.accounts.firstOrNull{it.id==panel.account};val currency=selected?.currency?:s.settings.currency
 val accounts=s.accounts.filter{!it.hidden&&it.currency==currency&&(selected==null||it.id==selected.id)}
 val month=java.time.YearMonth.now().toString()
 fun money(n:Long)=if(panel.hideBalances)"••••"else bmoney(n,currency)
 if(panel.account.isNotEmpty()&&selected==null){Text("This account was removed. Choose another in Customize Home.",color=c.muted);return}
 when(panel.type){
  "budget_week","budget_month"->{
   val window=paymentWindow(if(panel.type=="budget_week")"week"else"month")
   Text(money(hubRecordedSpending(s,window,currency,panel.account)),fontSize=25.sp,color=c.text,fontWeight=FontWeight.Bold)
   Text("${window.from} – ${window.through} · $currency",color=c.muted,fontSize=12.sp)
   Text("Posted expenses less refunds",color=c.muted,fontSize=12.sp)
   Action("Add expense"){onOpen(budgetActionRoute("expense",panel.account))}
  }
  "budget_upcoming"->{
   val rows=hubUpcomingPayments(s,currency)
   Text(money(rows.sumOf{it.amount}),fontSize=25.sp,color=c.text,fontWeight=FontWeight.Bold)
   Text("Next 30 days · $currency · forecasts, separate from spending",color=c.muted,fontSize=12.sp)
   if(rows.isEmpty())Text("No scheduled subscription or financing payments",color=c.muted)
   rows.take(if(compact||half)2 else 4).forEach{event->Row{Column(Modifier.weight(1f)){Text(event.title,color=c.text,maxLines=1);Text("${event.date} · ${event.source}",color=c.muted,fontSize=12.sp)};Text(money(event.amount),color=c.text)}}
   Action("Payment calendar"){onOpen("budget:action:calendar")}
  }
  "budget_balance"->{Text(money(accounts.filter{it.type!="credit"}.sumOf{s.recorded(it)}),fontSize=if(half)21.sp else 29.sp,color=c.text,fontWeight=FontWeight.Bold);Text("Cash balances · $currency",color=c.muted,fontSize=12.sp);if(accounts.any{it.type=="credit"})Text("Credit owed ${money(accounts.filter{it.type=="credit"}.sumOf{s.recorded(it)})}",color=c.muted,fontSize=12.sp);BudgetWidgetActions(panel,onOpen)}
  "budget_account","budget_credit"->{val a=selected?.takeIf{panel.type!="budget_credit"||it.type=="credit"}?:accounts.firstOrNull{(panel.type!="budget_credit"||it.type=="credit")};if(a==null)Text("Choose an account in Customize Home.",color=c.muted)else{Text("${a.bank} · ${a.name}",color=c.text);Text(money(s.recorded(a)),fontSize=25.sp,fontWeight=FontWeight.Bold,color=c.text);Text(if(a.type=="credit")"Amount owed"else a.snapshotKind,color=c.muted);if(a.type=="credit"&&!compact){Text("Available credit ${money(a.limit-s.recorded(a))}",color=c.muted);Text("Minimum ${money(a.minimum)} · due ${a.due.ifBlank{"not set"}}",color=c.muted)}};BudgetWidgetActions(panel,onOpen)}
  "budget_recent"->{val rows=s.transactions.filter{it.account in accounts.map{a->a.id}||it.to in accounts.map{a->a.id}}.sortedWith(compareByDescending<BTx>{it.date}.thenByDescending{it.updated}).take(if(compact)1 else 3);if(rows.isEmpty())Text("No transactions yet",color=c.muted);rows.forEach{t->Row{Column(Modifier.weight(1f)){Text(t.description,color=c.text,maxLines=1);Text("${t.kind} · ${t.status}",fontSize=11.sp,color=c.muted)};Text(money(t.amount),color=c.muted)}};BudgetWidgetActions(panel,onOpen)}
  "budget_chart"->{val scope=s.copy(transactions=s.transactions.filter{it.account in accounts.map{a->a.id}});val categories=scope.categories.filter{it.currency==currency}.map{it.name to scope.categorySpent(it.name,month,currency)}.filter{it.second>0}.sortedByDescending{it.second};if(categories.isEmpty())Text("No spending this month",color=c.muted);categories.take(if(compact)2 else 5).forEach{(name,value)->Row{Text(name,Modifier.weight(1f),color=c.text);Text(money(value),color=c.muted)};LinearProgressIndicator(progress={value.toFloat()/categories.first().second},modifier=Modifier.fillMaxWidth(),color=c.accent,trackColor=c.accent.copy(alpha=.1f))};Text("$month · posted purchases less refunds",fontSize=11.sp,color=c.muted)}
  "budget_remaining"->{val limit=s.limits["$currency|$month"]?:0;val spent=s.spending(month,currency,panel.account);Text(if(limit==0L)"Set a monthly budget"else money(limit-spent),fontSize=23.sp,color=c.text,fontWeight=FontWeight.Bold);Text("$month · $currency · remaining",color=c.muted);if(panel.account.isNotBlank())Text("Monthly limit minus this account’s spending",fontSize=11.sp,color=c.muted);Action("Open Budget"){onOpen("budget")}}
  "budget_due"->{val bills=s.bills.filter{!it.paid&&it.account in accounts.map{a->a.id}}.sortedBy{it.due}.take(if(compact)1 else 3);val cards=accounts.filter{it.type=="credit"&&it.due.isNotBlank()}.sortedBy{it.due}.take(if(compact)1 else 3);if(bills.isEmpty()&&cards.isEmpty())Text("No upcoming bills",color=c.muted);cards.forEach{a->Row{Column(Modifier.weight(1f)){Text(a.name,color=c.text);Text("Minimum due ${a.due}",fontSize=12.sp,color=c.muted)};Text(money(a.minimum),color=c.muted)}};bills.forEach{b->Row{Column(Modifier.weight(1f)){Text(b.name,color=c.text);Text(b.due,fontSize=12.sp,color=c.muted)};Text(money(b.amount),color=c.muted)}};Action("Open Budget"){onOpen("budget")}}
 }
}
