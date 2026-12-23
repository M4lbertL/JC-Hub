package com.jc.budget

import android.content.Context
import android.util.AtomicFile
import com.jc.hub.data.*
import org.json.*
import java.io.File
import java.security.MessageDigest

internal data class BudgetDraft(val id:String,val kind:String,val account:String,val title:String,val data:JSONObject,val updated:Long=System.currentTimeMillis(),val parent:String="")

/** Private app-only work in progress, separate from the posted ledger and backups. */
internal class BudgetDraftStore(context:Context){
    private companion object { val lock=Any() }
    private val root=File(context.noBackupFilesDir,"budget-drafts").apply{mkdirs()}
    private fun name(id:String)=MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString(""){"%02x".format(it)}
    fun directory(id:String)=File(root,name(id)).apply{mkdirs()}
    fun read(id:String):BudgetDraft?=synchronized(lock){
        val file=File(root,name(id)+"/draft.json")
        if(!file.exists()&&!File(file.path+".bak").exists())return@synchronized null
        val text=AtomicFile(file).openRead().use{input->require(file.length()<24_000_000){"Draft is too large"};input.readBytes().toString(Charsets.UTF_8)}
        val j=JSONObject(text);require(j.getInt("schema")==1&&j.getString("id")==id){"Draft could not be read"}
        BudgetDraft(id,j.getString("kind"),j.optString("account"),j.optString("title"),j.getJSONObject("data"),j.optLong("updated"),j.optString("parent"))
    }
    fun save(id:String,kind:String,account:String,title:String,data:JSONObject,parent:String="")=synchronized(lock){
        val file=File(directory(id),"draft.json")
        val old=runCatching{read(id)}.getOrNull()
        if(old!=null&&old.kind==kind&&old.account==account&&old.title==title&&old.data.toString()==data.toString())return@synchronized
        val j=JSONObject().put("schema",1).put("id",id).put("kind",kind).put("account",account).put("title",title.take(240)).put("updated",System.currentTimeMillis()).put("parent",parent).put("data",data)
        val atomic=AtomicFile(file);val stream=atomic.startWrite()
        try{stream.write(j.toString().toByteArray(Charsets.UTF_8));atomic.finishWrite(stream)}catch(e:Exception){atomic.failWrite(stream);throw e}
    }
    fun list():List<BudgetDraft> = synchronized(lock){root.listFiles().orEmpty().filter{it.isDirectory}.mapNotNull{folder->
        runCatching{
            val f=File(folder,"draft.json")
            val id=JSONObject(AtomicFile(f).openRead().use{it.readBytes().toString(Charsets.UTF_8)}).getString("id")
            read(id)
        }.getOrNull()
    }.filter{it.parent.isBlank()}.sortedByDescending{it.updated}}
    fun delete(id:String)=synchronized(lock){
        // Delete child row-edit journals with their parent scan, never with an unrelated draft.
        root.listFiles().orEmpty().filter{it.isDirectory}.forEach{folder->
            val parent=runCatching{JSONObject(AtomicFile(File(folder,"draft.json")).openRead().use{it.readBytes().toString(Charsets.UTF_8)}).optString("parent")}.getOrNull()
            if(parent==id)folder.deleteRecursively()
        }
        File(root,name(id)).deleteRecursively()
    }
    fun completeScanImport(id:String,imported:Set<String>):Int=synchronized(lock){
        val current=read(id)?:return@synchronized 0
        val remaining=draftRows(current.data.optJSONArray("rows")?:JSONArray()).filterNot{it.tx.id in imported}
        if(remaining.isEmpty()){delete(id);return@synchronized 0}
        current.data.put("rows",draftRows(remaining)).put("snapshot",false).put("editing","")
        save(id,"scan",current.account,current.title,current.data)
        remaining.size
    }
    fun image(id:String,name:String):File{require(name.matches(Regex("(original|scan)-[0-9]+\\.(image|png)")));return File(directory(id),name)}
}
internal fun draftTx(t:BTx)=JSONObject().put("id",t.id).put("account",t.account).put("to",t.to).put("date",t.date).put("description",t.description).put("amount",t.amount).put("kind",t.kind).put("category",t.category).put("status",t.status).put("notes",t.notes).put("source",t.source).put("batch",t.batch).put("attachment",t.attachment).put("updated",t.updated).put("splits",JSONObject(t.splits)).put("direction",t.direction).put("forecast",t.forecast)
internal fun draftTx(j:JSONObject)=BTx(id=j.getString("id"),account=j.getString("account"),to=j.optString("to"),date=j.optString("date"),description=j.optString("description"),amount=j.optLong("amount"),kind=j.optString("kind"),category=j.optString("category","Other"),status=j.optString("status","posted"),notes=j.optString("notes"),source=j.optString("source","Manual"),batch=j.optString("batch"),attachment=j.optString("attachment"),updated=j.optLong("updated"),splits=draftLongs(j.optJSONObject("splits")?:JSONObject()),direction=j.optString("direction"),forecast=j.optString("forecast"))
internal fun draftLongs(j:JSONObject)=j.keys().asSequence().associateWith{j.getLong(it)}
internal fun draftRows(rows:List<ReviewRow>)=JSONArray().apply{rows.forEach{r->put(JSONObject().put("tx",draftTx(r.tx)).put("issue",r.issue).put("selected",r.selected).put("duplicate",r.duplicate).put("pending",r.pending).put("replace",r.replace).put("sourceIndex",r.sourceIndex).put("observedAccount",r.observedAccount))}}
internal fun draftRows(j:JSONArray)=List(j.length()){i->val r=j.getJSONObject(i);ReviewRow(draftTx(r.getJSONObject("tx")),r.optString("issue"),r.optBoolean("selected"),r.optString("duplicate"),r.optString("pending"),r.optBoolean("replace"),r.optInt("sourceIndex"),r.optString("observedAccount"))}
internal fun refreshedDraftRows(rows:List<ReviewRow>,state:BState):List<ReviewRow>{
    val seen=mutableSetOf<String>()
    return rows.map{r->
        val issue=runCatching{scanTransactionIssue(r.tx,state,r.issue)}.getOrElse{"Account changed. Review this entry."}
        val duplicate=if(!seen.add(txKey(r.tx))||importDuplicate(r.tx,state))"Possible duplicate"else""
        val pending=runCatching{pendingMatch(r.tx,state.transactions)?.id.orEmpty()}.getOrDefault("")
        r.copy(issue=issue,duplicate=duplicate,pending=pending,selected=r.selected&&issue.isEmpty()&&!(duplicate.isNotBlank()&&r.duplicate.isBlank())&&pending==r.pending,replace=r.replace&&pending.isNotBlank()&&pending==r.pending)
    }
}
