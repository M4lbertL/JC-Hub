package com.jc.hub.data

import android.content.*
import android.database.sqlite.*
import java.time.*

class BudgetStore(private val c:Context):SQLiteOpenHelper(c,"jc-budget.db",null,1){
 override fun onCreate(db:SQLiteDatabase){
  // Multiple helpers may race to open a newly-created database. Preserve an existing
  // initial document if another connection has already created it.
  db.execSQL("CREATE TABLE IF NOT EXISTS state(id INTEGER PRIMARY KEY CHECK(id=1), document TEXT NOT NULL)")
  db.execSQL("CREATE TABLE IF NOT EXISTS migration(id INTEGER PRIMARY KEY CHECK(id=1))")
  db.insertWithOnConflict("state",null,ContentValues().apply{put("id",1);put("document",BudgetJson.encode(BState()))},SQLiteDatabase.CONFLICT_IGNORE)
 }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int)=error("Deliberate migration required")
 private fun read(db:SQLiteDatabase):BState=db.rawQuery("SELECT document FROM state WHERE id=1",null).use{if(it.moveToFirst())BudgetJson.decode(it.getString(0))else BState()}
 fun state()=read(readableDatabase)
 fun change(block:(BState)->BState):BState{
  val db=writableDatabase;db.beginTransaction()
  try{val next=block(read(db)).validate();val text=BudgetJson.encode(next);require(text.length<=20_000_000){"Data size limit reached"};check(db.insertWithOnConflict("state",null,ContentValues().apply{put("id",1);put("document",text)},SQLiteDatabase.CONFLICT_REPLACE)!=-1L);db.setTransactionSuccessful();return next}finally{db.endTransaction()}
 }
 fun migrateLegacy(){
  val db=writableDatabase;db.beginTransaction()
  try{
   if(db.rawQuery("SELECT id FROM migration",null).use{it.moveToFirst()})return
   val existing=read(db)
   val legacy=HubStore(c).use{it.list("budget").filter{e->e.amount!=0L}}
   if(legacy.isNotEmpty()){
    val dates=legacy.map{Instant.ofEpochMilli(it.updated).atZone(ZoneId.systemDefault()).toLocalDate().toString()}
    val account=BAccount(id="legacy-budget",bank="Imported",name="Previous Budget entries",openingDate=dates.min(),currency="CAD")
    val rows=legacy.mapIndexed{i,e->BTx(id=e.id,account=account.id,date=dates[i],description=e.title,amount=kotlin.math.abs(e.amount),kind=if(e.amount<0)"expense"else"income",category="Other",notes=e.body,source="Legacy migration",updated=e.updated)}
    val next=existing.copy(accounts=existing.accounts+account,transactions=existing.transactions+rows).validate()
    db.insertWithOnConflict("state",null,ContentValues().apply{put("id",1);put("document",BudgetJson.encode(next))},SQLiteDatabase.CONFLICT_REPLACE)
   }
   db.execSQL("INSERT INTO migration(id) VALUES(1)");db.setTransactionSuccessful()
  }finally{db.endTransaction()}
 }
 fun saveAccount(a:BAccount)=change{s->s.copy(accounts=if(s.accounts.any{it.id==a.id})s.accounts.map{if(it.id==a.id)a else it}else s.accounts+a)}
 fun deleteAccount(id:String)=change{s->require(s.transactions.none{it.account==id||it.to==id}&&s.bills.none{it.account==id}&&s.statements.none{it.account==id}){"Remove or move this account's transactions, bills and statements first"};s.copy(subscriptions=s.subscriptions.map{if(it.account==id)it.copy(account="")else it},statements=s.statements.filterNot{it.account==id},financing=s.financing.map{p->p.copy(account=if(p.account==id)""else p.account,payments=p.payments.map{it.copy(account=if(it.account==id)""else it.account)})},accounts=s.accounts.filterNot{it.id==id},profiles=s.profiles.filterNot{it.account==id},rules=s.rules.filterNot{it.account==id||it.peer==id})}
 fun saveTx(t:BTx)=change{s->s.saveUniqueTransaction(t.copy(updated=System.currentTimeMillis()))}
 fun deleteTx(id:String)=change{it.removeTransactions(setOf(id))}
 fun undoImport(id:String)=change{s->val batch=requireNotNull(s.batches.firstOrNull{it.id==id}){"Import can no longer be undone"};require(s.transactions.count{it.id in batch.added}==batch.added.size&&s.transactions.filter{it.id in batch.added}.all{it.updated<=batch.created}){"Some imported entries were edited. Undo is blocked to keep those changes."};s.copy(transactions=s.transactions.filterNot{it.id in batch.added}+batch.replaced,batches=s.batches.filterNot{it.id==id})}
 fun importTransactions(rows:List<BTx>,replacePending:Map<String,String> = emptyMap(),balanceAccount:String="",balance:Long?=null,balanceKind:String="",allowMatchingPurchases:Set<String> = emptySet()):BState=change{s->
  require((rows.isNotEmpty()||balance!=null)&&rows.size<=10000);require(replacePending.keys.all{key->rows.any{it.id==key}}&&replacePending.values.distinct().size==replacePending.size){"Select a pending row only once"};val now=System.currentTimeMillis();val id=bid();val replaced=s.transactions.filter{it.id in replacePending.values}
  require(replaced.size==replacePending.size&&replaced.all{it.status=="pending"}){"Pending entry is no longer available"};replacePending.forEach{(newId,oldId)->require(pendingMatch(rows.first{it.id==newId},replaced.filter{it.id==oldId})!=null){"Pending entry does not match"}};val prepared=rows.map{row->row.copy(batch=id,updated=now,forecast=row.forecast.ifBlank{replaced.firstOrNull{it.id==replacePending[row.id]}?.forecast.orEmpty()})}
  val existing=s.transactions.filterNot{it.id in replacePending.values}
  val next=existing.toMutableList()
  prepared.forEach{tx->
   require(next.none{it.id==tx.id||(sameBudgetTransaction(it,tx)&&!(tx.id in allowMatchingPurchases&&tx.isConfirmedRepeatOf(it)))||pendingMatch(tx,listOf(it))!=null}){"A matching transaction already exists. Remove duplicates or confirm a separate identical purchase in the import review."}
   next.add(tx)
  }
  val feeCurrencies=prepared.filter{it.kind=="expense"&&it.category=="Interest & Fees"}.map{s.account(it.account).currency}.distinct()
  val categories=s.categories+feeCurrencies.filter{currency->s.categories.none{it.currency==currency&&it.name.equals("Interest & Fees",true)}}.map{BCategory(name="Interest & Fees",currency=it)}
  s.copy(categories=categories,accounts=if(balance==null)s.accounts else s.accounts.map{if(it.id==balanceAccount)it.copy(snapshot=balance,snapshotKind=balanceKind,snapshotDate=LocalDateTime.now().toString())else it},transactions=next,batches=if(prepared.isEmpty())s.batches else (s.batches+BBatch(id,now,prepared.map{it.id},replaced)).takeLast(200))
 }
}
