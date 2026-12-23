package com.jc.budget

import android.graphics.*
import android.net.Uri
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.*
import com.jc.hub.data.*
import org.json.*
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate
import android.media.ExifInterface

internal data class ReviewRow(val tx:BTx,val issue:String="",val selected:Boolean=false,val duplicate:String="",val pending:String="",val replace:Boolean=false,val sourceIndex:Int=0,val observedAccount:String="")
// Match both representations of a card repayment without guessing its funding account.
internal fun importDuplicate(tx:BTx,state:BState):Boolean=state.transactions.any{existing->
 (existing.status=="posted"||existing.status==tx.status)&&sameBudgetTransaction(existing,tx)
}
internal fun reviewRows(raw:List<ScanRow>,account:String,state:BState):List<ReviewRow>{val seen=mutableSetOf<String>();val posted=raw.filter{it.status=="posted"&&it.date!=null&&it.amount!=null}.map{txKey(applyScanRule(it.tx(account),account,state))}.toSet();return raw.map{row->
 val rawTx=BTx(id=row.id,account=account,date=row.date.orEmpty(),description=row.description,amount=row.amount?:0,kind=row.kind,category=state.rules.firstOrNull{it.enabled&&(it.account.isBlank()||it.account==account)&&row.description.contains(it.contains,true)}?.category?:row.category,source=row.source,status=row.status,to=row.to,notes=row.notes,direction=row.direction)
 val tx=applyScanRule(rawTx,account,state)
 val issue=scanTransactionIssue(tx,state,row.issue)
 val duplicate=if(txKey(tx)in seen||tx.status=="pending"&&txKey(tx)in posted||importDuplicate(tx,state))"Possible duplicate"else ""
 if(!(tx.status=="pending"&&txKey(tx)in posted))seen.add(txKey(tx));val pending=if(row.date!=null)pendingMatch(tx,state.transactions)?.id.orEmpty()else ""
 ReviewRow(tx,issue,(row.selected||row.kind=="review"&&tx.kind!="review")&&issue.isEmpty()&&duplicate.isEmpty()&&pending.isEmpty(),duplicate,pending,sourceIndex=row.sourceIndex,observedAccount=account)
}}
@Composable internal fun ReviewRows(rows:List<ReviewRow>,state:BState,onRemember:((BRule)->Unit)?=null,draftParent:String="",initialEdit:String?=null,onEditState:((String?)->Unit)?=null,onSource:((Int)->Unit)?=null,addOnly:Boolean=false,onChange:(List<ReviewRow>)->Unit){
 val draftContext=LocalContext.current
 val drafts=remember{BudgetDraftStore(draftContext)}
 var edit by remember{mutableStateOf(initialEdit)}
 var discardEdit by remember{mutableStateOf(false)}
 var filter by remember{mutableStateOf("All")}
 var bulk by remember{mutableStateOf(false)};var bulkCategory by remember{mutableStateOf("Other")};var bulkUndo by remember{mutableStateOf<Map<String,String>>(emptyMap())};var bulkDraftUndo by remember{mutableStateOf<Map<String,String>>(emptyMap())}
 fun updateCategories(changes:Map<String,String>){
  if(draftParent.isNotBlank())changes.forEach{(id,category)->drafts.read("row-$draftParent-$id")?.let{saved->drafts.save(saved.id,saved.kind,saved.account,saved.title,saved.data.put("category",category),saved.parent)}}
  onChange(rows.map{r->changes[r.tx.id]?.let{r.copy(tx=r.tx.copy(category=it))}?:r})
 }
 fun editing(id:String?){if(id!=null)bulkUndo=emptyMap();edit=id;onEditState?.invoke(id)}
 if(LocalBudget.current.orbit)ArcticSection("Extracted transactions","Select the rows you want to import")
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Needs review","Selected").forEach{name->TextButton(onClick={filter=name}){Text(name+if(name=="Selected")" (${rows.count{it.selected}})"else"")}}}
 Row{TextButton(onClick={onChange(rows.map{it.copy(selected=it.issue.isBlank()&&it.duplicate.isBlank()&&it.pending.isBlank())})}){Text("Select ready entries")};TextButton(onClick={onChange(rows.map{it.copy(selected=false)})}){Text("Clear selection")}}
 TextButton(onClick={bulk=!bulk}){Text(if(bulk)"Hide bulk categories"else"Bulk categories")}
 if(bulk){
  val eligible=rows.filter{it.selected&&it.tx.splits.isEmpty()}
  val currencies=eligible.mapNotNull{r->state.accounts.firstOrNull{it.id==r.tx.account}?.currency}.distinct()
  LaunchedEffect(currencies){bulkCategory="Other"}
  IllustratedCategoryChoice("Category for selected rows",bulkCategory,state.categories.filter{it.currency==currencies.singleOrNull()}){bulkCategory=it}
  BText("${eligible.size} selected unsplit rows. Split entries keep their allocations. Use one currency at a time. This changes this review only; duplicate warnings and selections are kept.",muted=true)
  BAction("Apply category to selected rows",enabled=eligible.isNotEmpty()&&currencies.size==1&&eligible.all{r->state.accounts.any{it.id==r.tx.account}}&&(bulkCategory=="Other"||state.categories.any{it.name==bulkCategory&&it.currency==currencies.singleOrNull()})){bulkDraftUndo=if(draftParent.isBlank())emptyMap()else eligible.mapNotNull{r->drafts.read("row-$draftParent-${r.tx.id}")?.let{r.tx.id to it.data.optString("category","Other")}}.toMap();bulkUndo=eligible.associate{it.tx.id to it.tx.category};updateCategories(eligible.associate{it.tx.id to bulkCategory})}
  if(bulkUndo.isNotEmpty())TextButton(onClick={updateCategories(bulkUndo);bulkDraftUndo.forEach{(id,category)->drafts.read("row-$draftParent-$id")?.let{saved->drafts.save(saved.id,saved.kind,saved.account,saved.title,saved.data.put("category",category),saved.parent)}};bulkUndo=emptyMap();bulkDraftUndo=emptyMap()}){Text("Undo bulk category change")}
 }
 rows.forEachIndexed{i,r->
  if(filter=="All"||filter=="Selected"&&r.selected||filter=="Needs review"&&(r.issue.isNotBlank()||r.duplicate.isNotBlank()||r.pending.isNotBlank()))BCard(Modifier.fillMaxWidth().then(if(LocalBudget.current.orbit)Modifier.clip(RoundedCornerShape(16.dp)).background(LocalBudget.current.bg.copy(alpha=.55f)).border(1.dp,LocalBudget.current.cyan.copy(alpha=.15f),RoundedCornerShape(16.dp)).padding(10.dp)else Modifier)){
   Row(verticalAlignment=Alignment.CenterVertically){if(state.accounts.any{it.id==r.tx.account})ArcticTransactionIcon(r.tx,state,Modifier.size(32.dp))else ArcticIcon(R.drawable.arctic_icon_receipt,Modifier.size(32.dp));Text("Screenshot ${r.sourceIndex+1}",Modifier.weight(1f).padding(start=8.dp),color=LocalBudget.current.muted,fontSize=11.sp);if(onSource!=null)TextButton(onClick={onSource(r.sourceIndex)}){Text("View source",fontSize=11.sp)}}
   BCheck("Import ${r.tx.description}",r.selected,{v->onChange(rows.toMutableList().apply{set(i,r.copy(selected=v))})},enabled=r.issue.isEmpty()&&(!addOnly||r.pending.isBlank()))
   BText(r.tx.date.ifBlank{"Date missing"},muted=true)
   Text("${if(r.tx.kind=="expense")"−"else""}${bmoney(r.tx.amount,state.accounts.firstOrNull{it.id==r.tx.account}?.currency?:"CAD")} · ${r.tx.kind}${if(r.tx.direction.isNotBlank())" · money ${r.tx.direction}"else""}",color=transactionColor(r.tx.kind),style=MaterialTheme.typography.titleMedium)
   key(r.tx.id){
    if(r.tx.splits.isEmpty())IllustratedCategoryChoice("Category",r.tx.category,state.categories.filter{it.currency==(state.accounts.firstOrNull{a->a.id==r.tx.account}?.currency?:state.settings.currency)}){category->
     bulkUndo=emptyMap();updateCategories(mapOf(r.tx.id to category))
    }else BText("Split categories · use Review / edit",muted=true)
   }
   r.tx.notes.lineSequence().firstOrNull{it.startsWith("Bank detail:")}?.let{BText(it,muted=true)}
   if(isBankETransfer(r.tx.description)||isBankETransfer(r.tx.notes.substringAfter("Bank detail: ").substringBefore('\n'))){
    BField("From / to note (optional)",transferNote(r.tx.notes),{note->onChange(rows.toMutableList().apply{set(i,r.copy(tx=r.tx.copy(notes=withTransferNote(r.tx.notes,note))))})})
   }
   if(r.issue.isNotEmpty())Text(r.issue,color=LocalBudget.current.red)
   if(r.duplicate.isNotEmpty())BText("Possible duplicate — select only if this is a separate identical transaction",muted=true)
   if(r.pending.isNotEmpty()&&addOnly)BText("Matched existing entry · manage in Budget",muted=true)
   if(r.pending.isNotEmpty()&&!addOnly)BCheck("Replace matched pending transaction",r.replace,{v->onChange(rows.toMutableList().apply{set(i,r.copy(replace=v,selected=v))})})
   TextButton(onClick={editing(r.tx.id)}){Text("Review / edit")}
  }
 }
 edit?.let{id->
  val index=rows.indexOfFirst{it.tx.id==id}
  if(index>=0){
   val ruleKey="rule-$draftParent-$id"
   val ruleDraft=remember(id){if(draftParent.isBlank())null else drafts.read(ruleKey)?.data}
   var rememberCorrection by remember(id){mutableStateOf(ruleDraft?.optBoolean("remember")?:false)}
   var ruleTerm by remember(id){mutableStateOf(ruleDraft?.optString("term")?:rows[index].tx.description)}
   if(draftParent.isNotBlank())SideEffect{drafts.save(ruleKey,"row-rule",rows[index].tx.account,"Correction rule",JSONObject().put("remember",rememberCorrection).put("term",ruleTerm),draftParent)}

   val colors=LocalBudget.current
   val maxHeight=LocalConfiguration.current.screenHeightDp.dp*.86f
   BSheet("Edit imported transaction",close={editing(null)},protectDismiss=true){
       if(draftParent.isNotBlank())BText("Edits are kept as a draft. Apply them to this review before importing.",muted=true)
       if(onRemember!=null){
        BCheck("Remember this correction for this account",rememberCorrection,{rememberCorrection=it})
        if(rememberCorrection)BField("Future descriptions containing",ruleTerm,{ruleTerm=it})
       }
       key(id){EntryForm(state,rows[index].tx,draftKey=if(draftParent.isBlank())null else "row-$draftParent-$id",draftParent=draftParent,saveLabel=if(draftParent.isBlank())"Save transaction"else"Apply to review",save={tx->
        val old=rows[index];val match=pendingMatch(tx,state.transactions)
        val duplicate=if(importDuplicate(tx,state)||rows.any{it.tx.id!=id&&txKey(it.tx)==txKey(tx)})"Possible duplicate"else ""
        val scope=old.observedAccount.ifBlank{old.tx.account}
        val learned=if(rememberCorrection&&onRemember!=null){
         require(tx.account==scope||tx.to==scope){"Remembered corrections must include the scanned account"}
         require(ruleTerm.isNotBlank()){"Enter a description pattern to remember"}
         val linked=tx.to.isNotBlank()
         BRule(contains=ruleTerm.trim().take(120),category=tx.category,account=scope,kind=tx.kind,direction=if(tx.kind=="transfer")if(linked)if(tx.account==scope)"out"else"in"else tx.direction else "",peer=if(linked)if(tx.account==scope)tx.to else tx.account else "")
        }else null
        if(learned!=null)state.copy(rules=state.rules.filterNot{it.account==learned.account&&it.contains.equals(learned.contains,true)}+learned).validate()
        var next=rows.toMutableList().apply{set(index,old.copy(tx=tx,issue="",selected=match==null&&duplicate.isEmpty(),duplicate=duplicate,pending=match?.id.orEmpty(),replace=false))}.toList()
        if(learned!=null){next=applyRememberedRule(next,learned,state);onRemember?.invoke(learned)}
        onChange(next)
        if(draftParent.isNotBlank()){drafts.delete("row-$draftParent-$id");drafts.delete(ruleKey)}
        editing(null)
       })}
       if(draftParent.isNotBlank())TextButton(onClick={discardEdit=true}){Text("Discard this row edit",color=LocalBudget.current.red)}
   }
   if(discardEdit)AlertDialog(onDismissRequest={discardEdit=false},title={Text("Discard this row edit?")},text={Text("The extracted row will stay in the review. Only these unapplied edits will be removed.")},confirmButton={TextButton(onClick={drafts.delete("row-$draftParent-$id");drafts.delete(ruleKey);discardEdit=false;editing(null)}){Text("Discard edit")}},dismissButton={TextButton(onClick={discardEdit=false}){Text("Keep editing")}})
  }
 }
}
internal data class ScanCommit(val account:String,val rows:List<ReviewRow>,val fields:Map<String,Long>,val saveBalance:Boolean,val images:List<File>)
@Composable internal fun ScannerFlow(state:BState,initialAccount:String,rememberRule:((BRule)->Unit)?=null,draftKey:String?=null,onWorking:((Boolean)->Unit)?=null,newBatch:(()->Unit)?=null,importBusy:Boolean=false,addOnly:Boolean=false,showAccountSummary:Boolean=false,commit:(ScanCommit)->Unit){
 val c=LocalContext.current;val scope=rememberCoroutineScope();val drafts=remember{BudgetDraftStore(c.applicationContext)}
 val id=remember{draftKey?:"scan-${bid()}"}
 val restored=remember(id){drafts.read(id)?.data}
 var accountId by remember{mutableStateOf(restored?.optString("account",initialAccount)?:initialAccount)};val account=state.accounts.firstOrNull{it.id==accountId}
 var images by remember{mutableStateOf(restored?.optJSONArray("images")?.let{j->List(j.length()){j.getString(it)}}?:emptyList<String>())}
 var index by remember{mutableIntStateOf(restored?.optInt("index")?:0)}
 var bitmap by remember{mutableStateOf<Bitmap?>(null)}
 var bounds by remember{mutableStateOf(restored?.optJSONArray("bounds")?.let{RectF(it.getDouble(0).toFloat(),it.getDouble(1).toFloat(),it.getDouble(2).toFloat(),it.getDouble(3).toFloat())}?:RectF(0f,0f,1f,1f))}
 var turns by remember{mutableIntStateOf(restored?.optInt("turns")?:0)}
 var recognized by remember{mutableStateOf<List<Triple<List<OcrLine>,Int,File>>>(restored?.optJSONArray("recognized")?.let{j->List(j.length()){i->val p=j.getJSONObject(i);val lines=p.getJSONArray("lines");Triple(List(lines.length()){n->val a=lines.getJSONArray(n);OcrLine(a.getString(0),a.getInt(1),a.getInt(2),a.getInt(3),a.getInt(4))},p.getInt("height"),drafts.image(id,p.getString("file")))}}?:emptyList())}
 var rows by remember{mutableStateOf(restored?.optJSONArray("rows")?.let{refreshedDraftRows(draftRows(it),state).map{r->if(addOnly)r.copy(selected=r.selected&&r.pending.isBlank(),replace=false)else r}}?:emptyList<ReviewRow>())}
 var fields by remember{mutableStateOf(restored?.optJSONObject("fields")?.let(::draftLongs)?:emptyMap<String,Long>())}
 var mismatch by remember{mutableStateOf(restored?.optString("mismatch").orEmpty())}
 fun dateMap(key:String)=restored?.optJSONObject(key)?.let{j->j.keys().asSequence().associate{it.toInt() to j.getString(it)}}?:emptyMap()
 var captureDates by remember{mutableStateOf(dateMap("captureDates"))};var appliedDates by remember{mutableStateOf(dateMap("appliedDates"))}
 var stage by remember{mutableStateOf(restored?.optString("stage","choose")?:"choose")}
 var activeEdit by remember{mutableStateOf(restored?.optString("editing")?.takeIf{it.isNotBlank()})}
 var loading by remember{mutableStateOf(false)};var error by remember{mutableStateOf<String?>(null)}
 var draftError by remember{mutableStateOf<String?>(null)};var lastSaved by remember{mutableStateOf("")}
 var confirmed by remember{mutableStateOf(false)};var snapshot by remember{mutableStateOf(restored?.optBoolean("snapshot")?:false)}
 var rebuildRequest by remember{mutableStateOf<String?>(null)};var chooseAgain by remember{mutableStateOf(false)}
 var sourcePreview by remember{mutableStateOf<Int?>(null)}
 var showDates by remember{mutableStateOf(false)}
 val directory=remember(id){drafts.directory(id)}
 val dateInvalid=captureDates.values.any{it.isNotBlank()&&runCatching{LocalDate.parse(it)}.isFailure}
 val datesDirty=captureDates!=appliedDates
 fun profile(a:BAccount)=state.profiles.firstOrNull{it.account==a.id}?:BProfile(a.id,"Review required",balanceField=if(a.type=="credit")"Amount owed"else"Account balance")
 fun rebuild(accountKey:String){
  val a=state.account(accountKey)
  val parsed=recognized.mapIndexed{i,p->BankScreenshotParser.parse(p.first,a,profile(a),p.second,i,runCatching{LocalDate.parse(captureDates[i].orEmpty())}.getOrNull())}
  rows.forEach{drafts.delete("row-$id-${it.tx.id}")}
  accountId=accountKey;rows=reviewRows(parsed.flatMap{it.rows},accountKey,state);fields=parsed.firstOrNull()?.fields.orEmpty()
  mismatch=parsed.map{it.mismatch}.firstOrNull{it.isNotBlank()}.orEmpty();confirmed=false;appliedDates=captureDates.toMap()
  activeEdit=null
 }
 val payload=JSONObject().put("account",accountId).put("images",JSONArray(images)).put("index",index).put("bounds",JSONArray(listOf(bounds.left,bounds.top,bounds.right,bounds.bottom))).put("turns",turns).put("stage",stage)
  .put("recognized",JSONArray().apply{recognized.forEach{p->put(JSONObject().put("height",p.second).put("file",p.third.name).put("lines",JSONArray().apply{p.first.forEach{put(JSONArray(listOf(it.text,it.left,it.top,it.right,it.bottom)))}}))}})
  .put("rows",draftRows(rows)).put("fields",JSONObject(fields)).put("mismatch",mismatch).put("captureDates",JSONObject(captureDates.mapKeys{it.key.toString()})).put("appliedDates",JSONObject(appliedDates.mapKeys{it.key.toString()})).put("snapshot",snapshot).put("editing",activeEdit.orEmpty())
 val signature=payload.toString()
 SideEffect{
  onWorking?.invoke(loading)
  if((images.isNotEmpty()||rows.isNotEmpty())&&lastSaved!=signature)runCatching{drafts.save(id,"scan",accountId,"Screenshot review",payload);lastSaved=signature;draftError=null}.onFailure{draftError="Draft could not be saved: ${it.message}. Keep this window open."}
 }
 DisposableEffect(Unit){onDispose{onWorking?.invoke(false)}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){chosen->
  if(chosen.isNotEmpty()){
   loading=true;error=null
   scope.launch{try{
    val names=mutableListOf<String>();val dates=mutableMapOf<Int,String>()
    withContext(Dispatchers.IO){
     chosen.take(10).forEachIndexed{i,uri->
      val file=drafts.image(id,"original-$i.image");val temp=File(directory,"copy-$i.tmp")
      try{
       c.contentResolver.openInputStream(uri).use{input->requireNotNull(input);temp.outputStream().use{out->
        val buffer=ByteArray(16384);var size=0L
        while(true){val n=input.read(buffer);if(n<0)break;size+=n;require(size<=40_000_000){"Screenshot exceeds 40 MB"};out.write(buffer,0,n)}
       }}
       require(temp.renameTo(file)){"Could not keep the selected screenshot"}
       runCatching{parseOriginalCaptureDate(ExifInterface(file.path).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))}.getOrNull()?.let{dates[i]=it}
       names+=file.name
       drafts.save(id,"scan",accountId,"Screenshot review",JSONObject().put("account",accountId).put("images",JSONArray(names)).put("stage","crop").put("captureDates",JSONObject(dates.mapKeys{it.key.toString()})))
      }finally{temp.delete()}
     }
    }
    images=names;captureDates=dates;appliedDates=emptyMap();index=0;turns=0;bounds=RectF(0f,0f,1f,1f);recognized=emptyList();rows=emptyList();stage="crop";confirmed=false
   }catch(e:CancellationException){throw e}catch(e:Exception){error="Could not keep these screenshots: ${e.message}. Choose them again."}finally{loading=false}}
  }
 }
 LaunchedEffect(images,index){
  val fileName=images.getOrNull(index)?:return@LaunchedEffect
  if(stage!="crop")return@LaunchedEffect
  loading=true;error=null;bitmap=null
  try{
   val image=withContext(Dispatchers.IO){ImageDecoder.decodeBitmap(ImageDecoder.createSource(drafts.image(id,fileName))){decoder,info,_->
    decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
    val max=maxOf(info.size.width,info.size.height)
    if(max>4096){val factor=4096f/max;decoder.setTargetSize((info.size.width*factor).toInt().coerceAtLeast(1),(info.size.height*factor).toInt().coerceAtLeast(1))}
   }}
   bitmap=if(turns%4==0)image else Bitmap.createBitmap(image,0,0,image.width,image.height,android.graphics.Matrix().apply{postRotate(turns*90f)},true)
  }catch(e:Exception){error="Could not open the saved screenshot. Your extracted review is kept."}finally{loading=false}
 }
 BChoice("Target account",accountId,state.accounts.map{it.id to accountPickerLabel(it,state.accounts)}){key->
  if(recognized.isNotEmpty()&&key!=accountId)rebuildRequest=key else accountId=key
 }
 if(showAccountSummary)HubTargetSummary(account)
 if(LocalBudget.current.orbit)ArcticSection(if(stage=="review")"Review screenshots"else if(stage=="crop")"Prepare screenshot"else"Add from screenshots",if(stage=="review")"Check source images and extracted transactions"else"Choose → crop → review → import")
 BText("Draft screenshots and edits stay private on this phone until import or discard. Closing keeps your draft.",muted=true)
 draftError?.let{Text(it,color=LocalBudget.current.red)}
 account?.let{a->BText("Parser: ${scannerLayoutName(resolvedScannerLayout(a,profile(a)))}",muted=true)}
 error?.let{Text(it,color=LocalBudget.current.red)}
 if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
 when(stage){
  "choose"->{
   BText("Choose bank transaction-history screenshots. Up to 10 images per batch.",muted=true)
   BAction("Choose bank screenshots",icon=3,enabled=account!=null&&!loading){picker.launch(arrayOf("image/*"))}
  }
  "crop"->{
   BText("Screenshot ${index+1} of ${images.size}")
   ScreenshotDateField(index,captureDates[index].orEmpty()){captureDates=captureDates+(index to it)}
   bitmap?.let{image->
    CropPreview(image,bounds){bounds=it}
    BText("Keep the date headings and full transaction rows inside the crop.",muted=true)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     TextButton(onClick={bitmap=Bitmap.createBitmap(image,0,0,image.width,image.height,android.graphics.Matrix().apply{postRotate(90f)},true);turns=(turns+1)%4;bounds=RectF(0f,0f,1f,1f)},enabled=!loading){Text("Rotate")}
     TextButton(onClick={bounds=RectF(0f,0f,1f,1f)},enabled=!loading){Text("Reset crop")}
    }
    BAction(if(index<images.lastIndex)"Read and next"else"Read and review",icon=3,enabled=!loading&&account!=null&&!dateInvalid){
     loading=true;error=null
     scope.launch{try{
      val left=(bounds.left*image.width).toInt().coerceIn(0,image.width-1);val top=(bounds.top*image.height).toInt().coerceIn(0,image.height-1)
      val crop=Bitmap.createBitmap(image,left,top,((bounds.right-bounds.left)*image.width).toInt().coerceIn(1,image.width-left),((bounds.bottom-bounds.top)*image.height).toInt().coerceIn(1,image.height-top))
      val lines=recognizeBankImage(crop);val file=drafts.image(id,"scan-$index.png")
      withContext(Dispatchers.IO){file.outputStream().use{crop.compress(Bitmap.CompressFormat.PNG,100,it)}}
      recognized=recognized.take(index)+Triple(lines,crop.height,file)
      if(index<images.lastIndex){turns=0;bounds=RectF(0f,0f,1f,1f);index++}else{rebuild(accountId);stage="review"}
     }catch(e:CancellationException){throw e}catch(e:Exception){error="Could not read this screenshot: ${e.message}. Your draft is kept."}finally{loading=false}}
    }
   }
  }
  else->{
   ArcticPanel(Modifier.fillMaxWidth()){
    BText("${rows.count{it.selected}} selected · ${rows.count{it.issue.isNotBlank()||it.pending.isNotBlank()}} need review · ${rows.count{it.duplicate.isNotBlank()}} possible duplicates")
    BText("Only selected entries are imported. Unselected rows stay in Drafts.",muted=true)
    if(recognized.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     recognized.forEachIndexed{i,_->BAction("View screenshot ${i+1}"){sourcePreview=i}}
    }
   }
   if(recognized.isNotEmpty())BAction(if(showDates)"Hide screenshot dates"else"Review screenshot dates"){showDates=!showDates}
   if(showDates||datesDirty)BCard{
    recognized.indices.forEach{i->ScreenshotDateField(i,captureDates[i].orEmpty()){captureDates=captureDates+(i to it)}}
    if(datesDirty){BText("Review date changes before applying them. Re-parsing replaces extracted row edits.",muted=true);BAction("Apply screenshot dates",enabled=!dateInvalid&&!loading){rebuildRequest=accountId}}
   }
   if(mismatch.isNotEmpty())Text(mismatch,color=LocalBudget.current.red)
   if(fields.isNotEmpty())ArcticPanel(Modifier.fillMaxWidth()){
    BText("Balance snapshot · not a transaction");fields.forEach{(label,value)->BText("$label: ${bmoney(value,account?.currency?:"CAD")}")}
    if(!addOnly)BCheck("Save ${account?.let{profile(it).balanceField}?:"bank balance"} separately",snapshot,{snapshot=it},enabled=account?.let{fields.containsKey(profile(it).balanceField)}==true)else BText("Balance is read-only here. Manage it in Budget.",muted=true)
    BText("No income or expense is created from this balance.",muted=true)
   }
   if(rows.isEmpty())BText("No complete rows found. Your screenshots are kept; choose a crop with date headings and full rows.",muted=true)
   ReviewRows(rows,state,onRemember=rememberRule,draftParent=id,initialEdit=activeEdit,onEditState={activeEdit=it},onSource={sourcePreview=it},addOnly=addOnly){rows=if(addOnly)it.map{r->r.copy(selected=r.selected&&r.pending.isBlank(),replace=false)}else it}
   BCheck("I confirm this screenshot belongs to the selected account",confirmed,{confirmed=it})
   val valid=rows.filter{it.selected&&it.issue.isEmpty()&&(!addOnly||it.pending.isBlank())}
   val pendingEdits=rows.any{drafts.read("row-$id-${it.tx.id}")!=null}
   ImportImpactPreview(valid,state)
   if(pendingEdits)Text("Finish or discard saved row edits before importing.",color=LocalBudget.current.red)
   BText("${valid.size} selected · ${rows.count{it.issue.isNotBlank()}} need review",muted=true)
   BAction("Import reviewed entries",enabled=!loading&&!importBusy&&!pendingEdits&&draftError==null&&!datesDirty&&!dateInvalid&&confirmed&&mismatch.isEmpty()&&(valid.isNotEmpty()||!addOnly&&snapshot&&fields.isNotEmpty())){
    commit(ScanCommit(accountId,valid,fields,!addOnly&&snapshot,recognized.map{it.third}))
   }
   TextButton(enabled=!loading&&!importBusy,onClick={chooseAgain=true}){Text("Choose different screenshots")}
  }
 }
 rebuildRequest?.let{key->
  AlertDialog(onDismissRequest={rebuildRequest=null},title={Text("Rebuild the extracted preview?")},text={Text("This re-reads the saved screenshots with the chosen account and dates. Extracted row edits and selections will be replaced.")},confirmButton={TextButton(onClick={rebuild(key);rebuildRequest=null}){Text("Rebuild preview")}},dismissButton={TextButton(onClick={rebuildRequest=null}){Text("Keep current review")}})
 }
 if(chooseAgain)AlertDialog(onDismissRequest={chooseAgain=false},title={Text("Start a new screenshot batch?")},text={Text("Your current review stays saved in Drafts. A new batch starts separately.")},confirmButton={TextButton(onClick={chooseAgain=false;newBatch?.invoke()}){Text("Keep draft & start new")}},dismissButton={TextButton(onClick={chooseAgain=false}){Text("Continue review")}})
 sourcePreview?.let{i->recognized.getOrNull(i)?.third?.let{file->ScreenshotSourceViewer(file,i){sourcePreview=null}}}
}

@Composable private fun ScreenshotSourceViewer(file:File,index:Int,close:()->Unit){
 val image=remember(file.path){BitmapFactory.decodeFile(file.path)}
 var scale by remember{mutableFloatStateOf(1f)};var offset by remember{mutableStateOf(Offset.Zero)}
 Dialog(onDismissRequest=close,properties=DialogProperties(dismissOnClickOutside=false,usePlatformDefaultWidth=false)){
  Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).background(LocalBudget.current.bg).padding(12.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    BText("Screenshot ${index+1}");Spacer(Modifier.weight(1f));TextButton(onClick=close){Text("Close source")}
   }
   BText("Pinch to zoom and drag to compare details.",muted=true)
   if(image!=null)Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))){
    Image(image.asImageBitmap(),"Source bank screenshot ${index+1}",Modifier.fillMaxSize().pointerInput(Unit){
     detectTransformGestures{_,pan,zoom,_->scale=(scale*zoom).coerceIn(1f,5f);offset=if(scale==1f)Offset.Zero else Offset((offset.x+pan.x).coerceIn(-size.width*(scale-1)/2,size.width*(scale-1)/2),(offset.y+pan.y).coerceIn(-size.height*(scale-1)/2,size.height*(scale-1)/2))}
    }.graphicsLayer{scaleX=scale;scaleY=scale;translationX=offset.x;translationY=offset.y},contentScale=ContentScale.Fit)
   }else BText("Source image unavailable. Your extracted review is still saved.",muted=true)
   Row{TextButton(onClick={scale=(scale+1f).coerceAtMost(5f)}){Text("Zoom in")};TextButton(onClick={scale=(scale-1f).coerceAtLeast(1f);offset=Offset.Zero}){Text("Zoom out")};TextButton(onClick={scale=1f;offset=Offset.Zero}){Text("Reset zoom")}}
  }
 }
}

@Composable private fun CropPreview(bitmap:Bitmap,bounds:RectF,onBounds:(RectF)->Unit){
 var extent by remember{mutableStateOf(IntSize.Zero)};var handle by remember{mutableIntStateOf(0)}
 val latest by rememberUpdatedState(bounds)
 Box(Modifier.fillMaxWidth().height(360.dp)){
  Image(bitmap.asImageBitmap(),"Selected bank screenshot",Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
  Canvas(Modifier.fillMaxSize().pointerInput(bitmap){
   detectDragGestures(onDragStart={point->val scale=minOf(size.width.toFloat()/bitmap.width,size.height.toFloat()/bitmap.height);val w=bitmap.width*scale;val h=bitmap.height*scale;val x=(size.width-w)/2;val y=(size.height-h)/2;val b=latest;val points=listOf(Offset(x+b.left*w,y+b.top*h),Offset(x+b.right*w,y+b.top*h),Offset(x+b.right*w,y+b.bottom*h),Offset(x+b.left*w,y+b.bottom*h));handle=points.indices.minBy{(points[it]-point).getDistance()}}){event,delta->event.consume();val scale=minOf(size.width.toFloat()/bitmap.width,size.height.toFloat()/bitmap.height);val dx=delta.x/(bitmap.width*scale);val dy=delta.y/(bitmap.height*scale);val b=RectF(latest);when(handle){0->{b.left=(b.left+dx).coerceIn(0f,b.right-.08f);b.top=(b.top+dy).coerceIn(0f,b.bottom-.08f)};1->{b.right=(b.right+dx).coerceIn(b.left+.08f,1f);b.top=(b.top+dy).coerceIn(0f,b.bottom-.08f)};2->{b.right=(b.right+dx).coerceIn(b.left+.08f,1f);b.bottom=(b.bottom+dy).coerceIn(b.top+.08f,1f)};else->{b.left=(b.left+dx).coerceIn(0f,b.right-.08f);b.bottom=(b.bottom+dy).coerceIn(b.top+.08f,1f)}};onBounds(b)}
  }){
   val scale=minOf(size.width/bitmap.width,size.height/bitmap.height);val w=bitmap.width*scale;val h=bitmap.height*scale;val x=(size.width-w)/2;val y=(size.height-h)/2;val left=x+bounds.left*w;val top=y+bounds.top*h;val right=x+bounds.right*w;val bottom=y+bounds.bottom*h
   drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha=.45f),Offset(x,y),androidx.compose.ui.geometry.Size(w,(top-y).coerceAtLeast(0f)));drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha=.45f),Offset(x,bottom),androidx.compose.ui.geometry.Size(w,(y+h-bottom).coerceAtLeast(0f)))
   drawRect(androidx.compose.ui.graphics.Color.Cyan,Offset(left,top),androidx.compose.ui.geometry.Size(right-left,bottom-top),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
   listOf(Offset(left,top),Offset(right,top),Offset(right,bottom),Offset(left,bottom)).forEach{drawCircle(androidx.compose.ui.graphics.Color.Cyan,8.dp.toPx(),it);drawCircle(androidx.compose.ui.graphics.Color.White,4.dp.toPx(),it)}
  }
 }
}

private fun scanMetadata(line:String)=listOf("Bank detail:","Screenshot taken on:","Date heading:").any{line.startsWith(it)}
internal fun transferNote(notes:String)=notes.lineSequence().filterNot(::scanMetadata).joinToString("\n").trim().removePrefix("From / to: ")
internal fun withTransferNote(notes:String,note:String):String=listOf(notes.lineSequence().filter(::scanMetadata).joinToString("\n"),note.trim().takeIf{it.isNotBlank()}?.let{"From / to: $it"}.orEmpty()).filter{it.isNotBlank()}.joinToString("\n")
internal fun applyRememberedRule(rows:List<ReviewRow>,rule:BRule,state:BState):List<ReviewRow>{
 val next=state.copy(rules=listOf(rule)+state.rules.filterNot{it.account==rule.account&&it.contains.equals(rule.contains,true)})
 val seen=mutableSetOf<String>()
 val posted=rows.filter{it.tx.status=="posted"}.map{r->val scope=r.observedAccount.ifBlank{r.tx.account};txKey(if(scope==rule.account&&r.tx.description.contains(rule.contains,true))applyScanRule(r.tx,scope,next)else r.tx)}.toSet()
 return rows.map{r->
  val scope=r.observedAccount.ifBlank{r.tx.account}
  val matches=scope==rule.account&&r.tx.description.contains(rule.contains,true)
  val tx=if(matches)applyScanRule(r.tx,scope,next)else r.tx
  val issue=if(matches)scanTransactionIssue(tx,next,r.issue)else r.issue
  val duplicate=if(tx.status=="pending"&&txKey(tx)in posted||!seen.add(txKey(tx))||importDuplicate(tx,next))"Possible duplicate"else ""
  val pending=if(runCatching{java.time.LocalDate.parse(tx.date)}.isSuccess)pendingMatch(tx,next.transactions)?.id.orEmpty()else ""
  r.copy(tx=tx,issue=issue,selected=(r.selected||matches&&r.issue.isNotBlank())&&issue.isEmpty()&&duplicate.isEmpty()&&pending.isEmpty(),duplicate=duplicate,pending=pending,replace=false)
 }
}
@Composable internal fun ImportImpactPreview(rows:List<ReviewRow>,state:BState){
 if(rows.isEmpty())return
 BCard(Modifier.fillMaxWidth()){
  BText("Balance after import")
  importBalancePreview(state,rows.map{it.tx},rows.filter{it.replace}.map{it.pending}.toSet()).forEach{(a,before,after)->
   BText("${a.name}: ${bmoney(before,a.currency)} → ${bmoney(after,a.currency)}")
   val earlier=rows.count{(it.tx.account==a.id||it.tx.to==a.id)&&it.tx.date<a.openingDate}
   if(earlier>0)Text("$earlier entries predate ${a.openingDate}. They are saved as history and do not change this ledger balance.",color=LocalBudget.current.red)
   a.snapshot?.let{snapshot->BText("Recorded bank snapshot stays separate: ${bmoney(snapshot,a.currency)}",muted=true)}
  }
  BText("Preview of ledger balances. Transfers are excluded from income and spending.",muted=true)
 }
}

@Composable internal fun ScreenshotDateField(index:Int,value:String,onChange:(String)->Unit){
 BDateField("Screenshot ${index+1} taken on (YYYY-MM-DD)",value,onChange)
 BText("Used for Today / Yesterday headings. Leave blank only when the screenshot shows full dates.",muted=true)
 if(value.isNotBlank()&&runCatching{LocalDate.parse(value)}.isFailure)Text("Enter a valid date as YYYY-MM-DD",color=LocalBudget.current.red)
 TextButton(onClick={onChange(LocalDate.now().toString())}){Text("Screenshot ${index+1}: taken today")}
}
