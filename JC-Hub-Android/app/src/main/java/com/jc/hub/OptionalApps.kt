package com.jc.hub

import android.content.*
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jc.hub.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val HUB_PACKAGE="com.jc.hub.preview"
fun optionalKind(context:Context):String?=context.packageName.removePrefix("com.jc.tools.").takeIf{context.packageName.startsWith("com.jc.tools.")&&it in listOf("notes","tasks","budget","autoscroll")}
fun toolPackage(kind:String)="com.jc.tools.$kind"
fun toolUri(kind:String)=Uri.parse("content://${toolPackage(kind)}.panels/entries/$kind")
val entryColumns=arrayOf("id","kind","title","body","amount","done","updated")
fun entriesFrom(cursor:Cursor?):List<Entry> = cursor?.use{c->buildList{while(c.moveToNext())add(Entry(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getLong(4),c.getInt(5)!=0,c.getLong(6)))}}?:emptyList()
fun entryValues(e:Entry)=ContentValues().apply{put("id",e.id);put("title",e.title);put("body",e.body);put("amount",e.amount);put("done",e.done)}

/** Explicit, same-signer bridge. Each tool owns its data; Hub only queries installed tools. */
class ToolPanelsProvider:ContentProvider(){
 override fun onCreate()=true
 private fun trusted(){
  val c=requireNotNull(context)
  val uid=Binder.getCallingUid()
  if(uid!=android.os.Process.myUid()){
   require(c.packageManager.checkSignatures(uid,android.os.Process.myUid())==PackageManager.SIGNATURE_MATCH){"Untrusted caller"}
   val allowed=setOf(HUB_PACKAGE,c.packageName)+optionalCatalog.map{it.packageName}
   check(c.packageManager.getPackagesForUid(uid)?.any{it in allowed}==true){"Caller not permitted"}
  }
 }
 private fun kind(uri:Uri):String{
  val parts=uri.pathSegments
  require(parts.size==2&&parts[0]=="entries")
  val k=parts[1];require(k in listOf("notes","tasks","budget"))
  optionalKind(requireNotNull(context))?.let{require(k==it)}
  return k
 }
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
  trusted();val c=requireNotNull(context)
  if(c.packageName==HUB_PACKAGE&&Binder.getCallingUid()!=android.os.Process.myUid()){
   val required=if(uri.pathSegments.firstOrNull()=="preferences")"autoscroll"else uri.lastPathSegment
   check(c.packageManager.getPackagesForUid(Binder.getCallingUid())?.contains(toolPackage(requireNotNull(required)))==true){"Wrong migration source"}
  }
  if(uri.path=="/scroll"){
   require(optionalKind(c)=="autoscroll")
   OptionalMigration.ensure(c)
   val o=ScrollOptions(c)
   return MatrixCursor(arrayOf("mode","speed","connected","running")).apply{addRow(arrayOf<Any>(if(o.pages)"Step-by-step" else "Smooth",o.rate,if(AutoScrollService.connected!=null)1 else 0,if(AutoScrollService.connected?.isScrolling()==true)1 else 0))}
  }
  if(uri.pathSegments.firstOrNull()=="preferences"){
   require(c.packageName==HUB_PACKAGE&&uri.path=="/preferences/autoscroll")
   return MatrixCursor(arrayOf("key","type","value")).apply{(if(c.getSharedPreferences("migration-exports",0).getBoolean("autoscroll",false))emptyMap<String,Any>()else c.getSharedPreferences("scroll-options",0).all).forEach{(k,v)->if(v!=null&&v !is Set<*>)addRow(arrayOf(k,v.javaClass.simpleName,v.toString()))}}
  }
  val k=kind(uri)
  if(optionalKind(c)!=null)OptionalMigration.ensure(c)
  val entries=if(c.packageName==HUB_PACKAGE&&c.getSharedPreferences("migration-exports",0).getBoolean(k,false))emptyList() else HubStore(c).use{it.list(k)}
  return MatrixCursor(entryColumns).apply{entries.forEach{e->addRow(arrayOf<Any>(e.id,e.kind,e.title,e.body,e.amount,if(e.done)1 else 0,e.updated))};setNotificationUri(c.contentResolver,uri)}
 }
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int{
  trusted();val c=requireNotNull(context)
  if(c.packageName==HUB_PACKAGE&&uri.pathSegments.firstOrNull()=="migrated"){
   val k=uri.lastPathSegment;require(k in listOf("notes","tasks","budget","autoscroll"));if(Binder.getCallingUid()!=android.os.Process.myUid())check(c.packageManager.getPackagesForUid(Binder.getCallingUid())?.contains(toolPackage(k!!))==true);c.getSharedPreferences("migration-exports",0).edit().putBoolean(k,true).commit();return 1
  }
  require(optionalKind(c)!=null){"Legacy backup is read-only"}
  val k=kind(uri);OptionalMigration.ensure(c);val v=requireNotNull(values);val id=requireNotNull(v.getAsString("id"))
  HubStore(c).use{store->val old=store.list(k).firstOrNull{it.id==id}?:return 0;store.save(k,old.title,old.body,old.amount,v.getAsBoolean("done")?:old.done,id)}
  c.contentResolver.notifyChange(uri,null);return 1
 }
 override fun insert(uri:Uri,values:ContentValues?):Uri{
  trusted();val c=requireNotNull(context)
  if(c.packageName==HUB_PACKAGE&&uri.path=="/widgets"){
   check(Binder.getCallingUid()==android.os.Process.myUid()||c.packageManager.getPackagesForUid(Binder.getCallingUid())?.contains(toolPackage("budget"))==true)
   val v=requireNotNull(values);val type=requireNotNull(v.getAsString("type"));require(widgetCatalog.any{it.type==type&&it.app=="budget"})
   val account=v.getAsString("account").orEmpty();require(account.length<=100)
   val size=v.getAsString("size")?:"wide";require(size in listOf("half","wide","compact"))
   val repo=HomeLayouts(c);val current=repo.active();val card=Panel(type=type,size=size,account=account)
   repo.save(current.copy(widgets=current.widgets+card));return uri.buildUpon().appendPath(card.id).build()
  }
  require(optionalKind(c)!=null)
  val k=kind(uri);OptionalMigration.ensure(c);val v=requireNotNull(values)
  HubStore(c).use{it.save(k,requireNotNull(v.getAsString("title")),v.getAsString("body").orEmpty(),v.getAsLong("amount")?:0L)}
  c.contentResolver.notifyChange(uri,null);return uri
 }
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
 override fun getType(uri:Uri)="vnd.android.cursor.dir/vnd.jc.panel"
}

object OptionalMigration{
 @Synchronized fun ensure(c:Context){
  val k=optionalKind(c)?:return
  val p=c.getSharedPreferences("optional-migration",0)
  if(p.getBoolean("complete",false))return
  if(c.packageManager.resolveContentProvider("$HUB_PACKAGE.panels",0)==null)return
  // Provider callbacks retain the remote Binder identity; restore our own identity for Hub access.
  val identity=Binder.clearCallingIdentity()
  try{
   if(k=="autoscroll"){
    c.contentResolver.query(Uri.parse("content://$HUB_PACKAGE.panels/preferences/autoscroll"),null,null,null,null)?.use{cursor->
     val edit=c.getSharedPreferences("scroll-options",0).edit()
     while(cursor.moveToNext()){
      val key=cursor.getString(0);val value=cursor.getString(2)
      when(cursor.getString(1)){"Integer"->edit.putInt(key,value.toInt());"Long"->edit.putLong(key,value.toLong());"Float"->edit.putFloat(key,value.toFloat());"Boolean"->edit.putBoolean(key,value.toBoolean());"String"->edit.putString(key,value)}
     };check(edit.commit())
    }?:error("Migration source unavailable")
   }else{
    val rows=entriesFrom(requireNotNull(c.contentResolver.query(Uri.parse("content://$HUB_PACKAGE.panels/entries/$k"),null,null,null,null)){"Migration source unavailable"})
    HubStore(c).use{it.importEntries(rows)}
   }
   check(c.contentResolver.update(Uri.parse("content://$HUB_PACKAGE.panels/migrated/$k"),ContentValues(),null,null)==1)
   check(p.edit().putBoolean("complete",true).commit())
  }finally{Binder.restoreCallingIdentity(identity)}
 }
}

@Composable private fun OptionalToolRootBody(kind:String){
 val context=LocalContext.current
 LaunchedEffect(kind){if(kind=="autoscroll"&&(context as? MainActivity)?.intent?.getBooleanExtra("open_helper",false)==true){AutoScrollService.connected?.let{service->val options=ScrollOptions(context);service.configure("com.jc.global",options.direction,options.rate);service.showControls()}}}
 var busy by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
  Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),horizontalArrangement=Arrangement.SpaceBetween){
   com.jc.hub.ui.ReturnToHubButton(enabled=!busy)
   Text(optionalCatalog.first{it.id==kind}.title,Modifier.padding(12.dp),style=MaterialTheme.typography.titleMedium)
  }
  if(kind=="autoscroll")AutoScrollScreen() else EntriesScreen(kind,(context as? MainActivity)?.intent?.getBooleanExtra("quick_add",false)==true){busy=it}
 }
}
@Composable fun OptionalToolRoot(kind:String){
 val c=LocalContext.current;var ready by remember{mutableStateOf(false)};var error by remember{mutableStateOf(false)};var retry by remember{mutableIntStateOf(0)}
 LaunchedEffect(retry){error=false;try{withContext(Dispatchers.IO){OptionalMigration.ensure(c)};ready=true}catch(e:Exception){error=true}}
 if(ready)OptionalToolRootBody(kind) else Column(Modifier.padding(24.dp)){Text(if(error)"Could not copy existing data. Your original data is still in JC Hub." else "Preparing your app…");if(error)Button(onClick={retry++}){Text("Retry")}}
}
