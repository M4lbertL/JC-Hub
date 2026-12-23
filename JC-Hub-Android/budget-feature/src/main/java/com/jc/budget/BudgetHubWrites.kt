package com.jc.budget

import android.content.*
import android.net.Uri
import android.os.*
import com.jc.hub.data.*
import org.json.*
import java.io.File

/** Only signed Hub can reach this add-only interface, enforced by BudgetProvider. */
internal class BudgetHubWrites(private val c:Context){
 private fun folder(id:String):File{require(id.matches(Regex("[a-f0-9-]{36}"))){"Invalid request"};return File(c.cacheDir,"hub-inbox/$id").apply{mkdirs()}}
 fun open(uri:Uri,mode:String):ParcelFileDescriptor{
  require(mode in listOf("w","wt"));val p=uri.pathSegments;require(p.size==3&&p[0]=="hub-inbox")
  require(p[2]=="request.json"||p[2].matches(Regex("image-[0-9]\\.png")))
  return ParcelFileDescriptor.open(File(folder(p[1]),p[2]),ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE)
 }
 private fun same(a:BTx,b:BTx)=a.copy(batch="",attachment="",updated=0)==b.copy(batch="",attachment="",updated=0)
 fun commit(id:String):Bundle{
  val dir=folder(id);val attachments=mutableListOf<File>();var committed=false
  try{
   val file=File(dir,"request.json");require(file.isFile&&file.length() in 1..24_000_000){"Invalid request size"};val request=JSONObject(file.readText())
   val count=BudgetStore(c).use{store->when(request.getString("operation")){
    "transaction"->{val tx=draftTx(request.getJSONObject("tx"));require(tx.source=="JC Hub");store.change{s->
     val existing=s.transactions.firstOrNull{it.id==tx.id};if(existing!=null){require(same(existing,tx)){"Hub cannot change an existing transaction"};s}else s.saveUniqueTransaction(tx.copy(updated=System.currentTimeMillis()),request.optBoolean("repeat"))
    };1}
    "scan"->{val reviewed=draftRows(request.getJSONArray("rows"));val account=request.getString("account");val state=store.state();state.account(account)
     require(reviewed.all{it.tx.account==account}){"Review the selected account again"}
     require(reviewed.isNotEmpty()&&reviewed.all{it.selected&&it.issue.isBlank()&&!it.replace&&it.pending.isBlank()}&&!request.optBoolean("saveBalance")){"Hub adds new transactions only. Manage existing entries and balances in Budget."}
     val existing=reviewed.mapNotNull{r->state.transactions.firstOrNull{it.id==r.tx.id}}
     if(existing.isNotEmpty()){require(existing.size==reviewed.size&&reviewed.all{r->existing.any{same(it,r.tx)}}){"Some entries already exist or changed"};reviewed.size}
     else{
      val names=mutableMapOf<Int,String>()
      if(state.settings.retainScreenshots)reviewed.map{it.sourceIndex}.distinct().forEach{i->require(i in 0..9);val source=File(dir,"image-$i.png");require(source.isFile&&source.length() in 1..24_000_000){"Upload the reviewed screenshot again"};val saved=File(File(c.filesDir,"budget-screens").apply{mkdirs()},"${bid()}.png");source.copyTo(saved);attachments+=saved;names[i]=saved.name}
      store.importTransactions(reviewed.map{it.tx.copy(attachment=names[it.sourceIndex].orEmpty())},allowMatchingPurchases=reviewed.filter{it.duplicate.isNotBlank()}.map{it.tx.id}.toSet());reviewed.size
     }
    }
    else->error("Unsupported Hub write")
   }}
   committed=true;runCatching{BudgetStore(c).use{BudgetReminders.schedule(c,it.state())}}
   listOf("budget","hub-editor","entries/budget").forEach{c.contentResolver.notifyChange(Uri.parse("content://${c.packageName}.panels/$it"),null)}
   return Bundle().apply{putInt("saved",count);putBoolean("committed",true)}
  }finally{if(!committed)attachments.forEach{it.delete()};dir.deleteRecursively()}
 }
}
