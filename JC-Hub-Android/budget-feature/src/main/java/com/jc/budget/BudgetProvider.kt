package com.jc.budget

import android.content.*
import android.content.pm.PackageManager
import android.database.*
import android.net.Uri
import android.os.Binder
import com.jc.hub.data.*
import java.time.*

const val HUB="com.jc.hub.preview"
object BudgetMigration{
 @Synchronized fun ensure(c:Context){
  val prefs=c.getSharedPreferences("optional-migration",0)
  if(!prefs.getBoolean("complete",false)&&c.packageManager.resolveContentProvider("$HUB.panels",0)!=null){
   val token=Binder.clearCallingIdentity()
   try{
    val rows=c.contentResolver.query(Uri.parse("content://$HUB.panels/entries/budget"),null,null,null,null)?.use{cursor->buildList<Entry>{while(cursor.moveToNext())add(Entry(cursor.getString(0),cursor.getString(1),cursor.getString(2),cursor.getString(3),cursor.getLong(4),cursor.getInt(5)!=0,cursor.getLong(6)))}}?:error("Legacy data unavailable")
    HubStore(c).use{it.importEntries(rows)}
    BudgetStore(c).use{it.migrateLegacy()}
    check(c.contentResolver.update(Uri.parse("content://$HUB.panels/migrated/budget"),ContentValues(),null,null)==1)
    check(prefs.edit().putBoolean("complete",true).commit())
   }finally{Binder.restoreCallingIdentity(token)}
  }
  if(prefs.getBoolean("complete",false)||HubStore(c).use{it.list("budget").isNotEmpty()})BudgetStore(c).use{it.migrateLegacy()}
 }
}
class BudgetProvider:ContentProvider(){
 override fun onCreate()=true
 private fun trusted(){val c=requireNotNull(context);val uid=Binder.getCallingUid();if(uid!=android.os.Process.myUid()){check(c.packageManager.checkSignatures(uid,android.os.Process.myUid())==PackageManager.SIGNATURE_MATCH);check(c.packageManager.getPackagesForUid(uid)?.contains(HUB)==true)}}
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
  trusted();val c=requireNotNull(context);BudgetMigration.ensure(c);val state=BudgetStore(c).use{it.state()}
  if(uri.path=="/hub-editor")return MatrixCursor(arrayOf("document")).apply{addRow(arrayOf(BudgetJson.encode(state)));setNotificationUri(c.contentResolver,uri)}
  if(uri.path=="/budget"){
   // Older Hub widgets read opening balance and opening date. Project the reconciled
   // balance into those fields for compatibility without modifying the stored account.
   val compatibleAccounts=state.accounts.map{a->
    if(a.reconciledBalance==null)a else a.copy(opening=requireNotNull(a.reconciledBalance),openingDate=LocalDate.parse(a.balanceThrough).plusDays(1).toString())
   }
   val summary=state.copy(accounts=compatibleAccounts,transactions=state.transactions.map{it.copy(notes="",attachment="")},rules=emptyList(),profiles=emptyList(),batches=emptyList())
   return MatrixCursor(arrayOf("document")).apply{addRow(arrayOf(BudgetJson.encode(summary)));setNotificationUri(c.contentResolver,uri)}
  }
  require(uri.path=="/entries/budget")
  return MatrixCursor(arrayOf("id","kind","title","body","amount","done","updated")).apply{
   state.transactions.filter{it.kind in listOf("expense","income","refund","interest")&&it.status=="posted"}.forEach{addRow(arrayOf<Any>(it.id,"budget",it.description,"${state.account(it.account).name} · ${it.category}",it.amount*(if(it.kind=="expense")-1 else 1),0,it.updated))}
   setNotificationUri(c.contentResolver,uri)
  }
 }
 override fun insert(uri:Uri,values:ContentValues?):Uri{
  trusted();require(uri.path=="/entries/budget");val c=requireNotNull(context);BudgetMigration.ensure(c)
  BudgetStore(c).use{store->val s=store.state();require(s.accounts.size==1){"Choose an account in JC Budget"};val amount=requireNotNull(values).getAsLong("amount")?:error("Amount missing");require(amount!=0L)
   store.saveTx(BTx(account=s.accounts.single().id,description=values.getAsString("title")?:"Entry",notes=values.getAsString("body").orEmpty(),amount=kotlin.math.abs(amount),kind=if(amount<0)"expense"else"income",source="JC Hub"))}
  c.contentResolver.notifyChange(uri,null);return uri
 }
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
 override fun call(method:String,arg:String?,extras:android.os.Bundle?):android.os.Bundle{
  trusted();val c=requireNotNull(context);BudgetMigration.ensure(c)
  return when(method){
   "hub_inline"->android.os.Bundle().apply{putInt("protocol",1);putBoolean("can_add",true);putBoolean("can_update",false);putBoolean("can_delete",false);putBoolean("can_replace_pending",false)}
   "hub_commit"->BudgetHubWrites(c).commit(requireNotNull(arg))
   else->throw UnsupportedOperationException()
  }
 }
 override fun openFile(uri:Uri,mode:String):android.os.ParcelFileDescriptor{trusted();return BudgetHubWrites(requireNotNull(context)).open(uri,mode)}
 override fun getType(uri:Uri)="vnd.android.cursor.item/vnd.jc.budget"
}
