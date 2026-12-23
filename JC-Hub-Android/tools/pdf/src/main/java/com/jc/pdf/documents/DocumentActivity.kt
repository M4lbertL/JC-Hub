package com.jc.pdf.documents

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.text.*
import android.text.style.ForegroundColorSpan
import android.view.*
import android.widget.*
import com.jc.pdf.PdfWorkspaceActivity
import com.jc.pdf.returnToHub
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** All external entries are explicitly user-selected content URIs. No code is ever executed. */
open class DocumentActivity:Activity(){
 protected open val external=false
 private lateinit var root:LinearLayout
 private val bg=0xff101b24.toInt();private val card=0xff20313f.toInt();private val accent=0xff65d9e9.toInt();private val muted=0xff9db4c4.toInt()
 private var name="";private var mime="";private var kind=DocKind.UNKNOWN
 private var selected:Uri?=null
 private var editor:EditText?=null
 private var decoded=DocumentEngine.Decoded("","UTF-8",byteArrayOf())
 private var initial="";private var history=TextHistory("")
 private var editing=false;private var changing=false;private var preview=false;private var wrap=true
 private var pendingBytes:ByteArray?=null
 private var pendingMarksSaved=true
 private var captureName:String?=null
 private var scan:ScanWorkspace?=null
 private var archive:ArchiveWorkspace?=null
 private val handler=Handler(Looper.getMainLooper())
 private var workDirty=false
 private var draft=File("")
 private var draftRunnable=Runnable{saveDraft()}
 private var workBack:(()->Unit)?=null
 private var activeDispose:(()->Unit)?=null
 private var windowAlive=true
 private val prefs by lazy{getSharedPreferences("jc_documents",MODE_PRIVATE)}
 override fun onCreate(b:Bundle?){super.onCreate(b);draft=File(noBackupFilesDir,"documents-draft.json");captureName=b?.getString("capture")
  if(external){val uri=intent.data
   if(intent.action!=Intent.ACTION_VIEW||uri?.scheme!="content"||uri.authority.isNullOrBlank()){finish();return}
   dashboard();openUri(uri,intent.type,false)
  }else if(b?.getString("scanSession")!=null){startScan(b.getString("scanSession"))}else dashboard()
 }
 internal fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 internal fun label(s:String,size:Int=15,color:Int=Color.WHITE)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(color);setPadding(dp(2),dp(5),dp(2),dp(5))}
 internal fun action(s:String,primary:Boolean=false,click:()->Unit)=IconButton(this).apply{
  text=s;isAllCaps=false;textSize=13f;minHeight=dp(48);minimumHeight=dp(48);minimumWidth=0;gravity=Gravity.CENTER;setPadding(dp(10),dp(5),dp(10),dp(5))
  setTextColor(if(primary)bg else accent);background=android.graphics.drawable.InsetDrawable(android.graphics.drawable.GradientDrawable().apply{setColor(if(primary)accent else card);cornerRadius=dp(10).toFloat()},dp(2));setOnClickListener{safe(click)}
  if(s=="‹"||s=="›"||s=="⋮"){contentDescription=s;JcIcon.attach(this@DocumentActivity,this,JcIcon.forLabel(s)!!,accent,only=true)}
 }
 private fun tile(s:String,symbol:String,click:()->Unit)=action(s,false,click).apply{
  gravity=Gravity.CENTER;setPadding(dp(4),dp(6),dp(4),dp(6));textSize=13f;setTextColor(Color.WHITE);JcIcon.attach(this@DocumentActivity,this,symbol,JcIcon.color(symbol),vertical=true,size=26)
 }
 private fun tiles(parent:LinearLayout,vararg items:Triple<String,String,()->Unit>){
  val line=LinearLayout(this);items.forEach{(title,icon,click)->line.addView(tile(title,icon,click).apply{minimumHeight=dp(76);minHeight=dp(76)},LinearLayout.LayoutParams(0,-2,1f))};parent.addView(line)
 }
 internal fun safe(block:()->Unit){try{block()}catch(e:Exception){notice(e.message?.take(160)?:"Could not complete action")}catch(_:OutOfMemoryError){notice("This file is too large for the current device.")}}
 internal fun notice(s:String){if(!isFinishing)AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK",null).show()}
 internal fun row(parent:LinearLayout,vararg actions:Pair<String,()->Unit>){
  val r=LinearLayout(this);actions.forEach{(s,a)->val b=action(s,false,a);val icon=JcIcon.forLabel(s);if(icon!=null){JcIcon.attach(this,b,icon,accent,vertical=true,size=17);b.textSize=11f};b.setPadding(dp(4),dp(6),dp(4),dp(6));b.minHeight=dp(if(actions.any{JcIcon.forLabel(it.first)!=null})56 else 48);b.minimumHeight=b.minHeight;r.addView(b,LinearLayout.LayoutParams(0,-2,1f))};parent.addView(r)
 }
 internal fun base(title:String,back:()->Unit={onBackPressed()}){
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(bg);setPadding(dp(10),dp(6),dp(10),dp(6))}
  setContentView(root);root.setOnApplyWindowInsetsListener{v,i->v.setPadding(dp(10),i.systemWindowInsetTop+dp(4),dp(10),i.systemWindowInsetBottom+dp(4));i};root.requestApplyInsets()
  val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  head.addView(action("‹",false,back).apply{contentDescription="Back"},LinearLayout.LayoutParams(dp(48),dp(48)))
  head.addView(label(title,19).apply{typeface=Typeface.DEFAULT_BOLD;maxLines=2;ellipsize=TextUtils.TruncateAt.END},LinearLayout.LayoutParams(0,-2,1f))
  head.addView(action("Open",true){guard{pick("*/*")}}.apply{setPadding(dp(6),dp(4),dp(6),dp(4));JcIcon.attach(this@DocumentActivity,this,"folder",bg,size=18)},LinearLayout.LayoutParams(dp(94),dp(48)));root.addView(head)
 }
 internal fun content()=root
 private fun exitDocument(){
  if(external)finish()else returnToHub(this)
 }
 private fun dashboard(){
  activeDispose?.invoke();activeDispose=null;archive=null;scan?.dispose();scan=null;editor=null;editing=false;workDirty=false;workBack=null;selected=null
  base("JC Documents"){exitDocument()}
  root.addView(label("Files & tools",14,muted))
  tiles(root,Triple("Create","new",{newFile()}),Triple("Scan","scan",{startScan()}),Triple("PDF tools","pdf",{startActivity(Intent(this,PdfWorkspaceActivity::class.java))}),Triple("Create ZIP","archive",{pickMultiple()}))
  val search=EditText(this).apply{hint="Search recent documents";setSingleLine(true);textSize=15f};root.addView(search)
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  root.addView(ScrollView(this).apply{addView(panel)},LinearLayout.LayoutParams(-1,0,1f))
  fun redraw(){
   panel.removeAllViews()
   panel.addView(label("Browse by format",16))
   tiles(panel,Triple("PDF","pdf",{pick("application/pdf")}),Triple("Word","word",{pick("application/vnd.openxmlformats-officedocument.wordprocessingml.document")}),Triple("Excel","sheet",{pick("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")}))
   tiles(panel,Triple("Slides","slides",{pick("application/vnd.openxmlformats-officedocument.presentationml.presentation")}),Triple("Text / code","code",{pick("text/*")}),Triple("Images","image",{pick("image/*")}))
   tiles(panel,Triple("Archives","archive",{pick("*/*")}),Triple("Other","file",{pick("*/*")}))

   tiles(panel,Triple("E-books","book",{pick("application/epub+zip")}),Triple("Comics","image",{pick("*/*")} ),Triple("Google Workspace","cloud",{workspace()}))
   if(draft.exists())panel.addView(action("Recover unsaved text draft",true){restoreDraft()})
   panel.addView(label("Recent files",16))
   val arr=runCatching{JSONArray(prefs.getString("recent","[]"))}.getOrDefault(JSONArray())
   val query=search.text.toString()
   var count=0
   for(i in 0 until arr.length()){
    val item=arr.optJSONObject(i)?:continue
    val n=item.optString("name");if(!n.contains(query,true))continue
    count++;val k=item.optString("kind");val symbol=when(DocumentEngine.kind(n,null)){DocKind.PDF->"pdf";DocKind.WORD->"word";DocKind.SHEET,DocKind.CSV->"sheet";DocKind.SLIDES->"slides";DocKind.IMAGE->"image";DocKind.ZIP->"archive";DocKind.CODE->"code";DocKind.BOOK->"book";DocKind.COMIC->"image";else->"text"};panel.addView(action(n+"  ·  "+k){openUri(Uri.parse(item.optString("uri")),null,false)}.apply{gravity=Gravity.CENTER_VERTICAL or Gravity.START;setPadding(dp(12),dp(6),dp(12),dp(6));maxLines=2;ellipsize=TextUtils.TruncateAt.END;JcIcon.attach(this@DocumentActivity,this,symbol,JcIcon.color(symbol),size=22)})
   }
   if(count==0)panel.addView(label("Open a document to start. Only files with retained access appear here.",13,muted))
  }
  search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,a:Int,c:Int,b:Int){};override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){redraw()};override fun afterTextChanged(s:Editable?){} });redraw()
 }
 private fun workspace(){
  selected=null;editor=null;editing=false;workBack={dashboard()};base("Google Workspace")
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  root.addView(ScrollView(this).apply{addView(panel)},LinearLayout.LayoutParams(-1,0,1f))
  panel.addView(label("Import from Drive",18))
  panel.addView(label("Choose Drive in the Android file picker. For native Google files, first export a Word, Excel or PowerPoint copy from Google’s app.",14,muted))
  tiles(panel,Triple("Docs · Word","word",{pick(WorkspaceTransfer.DOCX)}),Triple("Sheets · Excel","sheet",{pick(WorkspaceTransfer.XLSX)}),Triple("Slides · PPTX","slides",{pick(WorkspaceTransfer.PPTX)}))
  panel.addView(action("Browse Drive or device"){pick("*/*")}.apply{JcIcon.attach(this@DocumentActivity,this,"folder",accent)})
  panel.addView(label("Export a copy",18))
  panel.addView(label("Save copy in an editor lets you choose Drive if your provider supports writing. Or choose an existing file to copy to another location (25 MB maximum).",14,muted))
  panel.addView(action("Choose file to copy",true){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),15)}.apply{JcIcon.attach(this@DocumentActivity,this,"save",bg)})
  panel.addView(label("No direct Google sign-in or live synchronization. The original stays unchanged.",13,muted))
 }
 private fun transferCopy(uri:Uri){
  require(uri.scheme=="content"&&!uri.authority.isNullOrBlank())
  val n=WorkspaceTransfer.copyName(displayName(uri));val type=contentResolver.getType(uri)?:"application/octet-stream"
  require(!WorkspaceTransfer.nativeLink(n,type)){"Export the native Google document to a real Office file first."}
  val progress=ProgressDialog(this).apply{setMessage("Reading selected file…");setCancelable(false);show()}
  Thread{
   val result=runCatching{DocumentEngine.readBounded(contentResolver.openInputStream(uri)?:error("Cannot read selected file"),WorkspaceTransfer.MAX_COPY)}
   runOnUiThread{if(windowAlive&&!isFinishing){progress.dismiss();safe{saveBytes(result.getOrThrow(),n,WorkspaceTransfer.exportMime(n,type),false)}}}
  }.start()
 }
 internal fun pick(type:String){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),10)}
 internal fun saveBytes(bytes:ByteArray,filename:String,type:String,markSaved:Boolean=true){
  require(bytes.size<=100_000_000){"Export too large"};pendingBytes=bytes;pendingMarksSaved=markSaved
  startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,filename),11)
 }
 private fun startScan(session:String?=null){
  scan=if(session==null)ScanWorkspace(this)else ScanWorkspace(this,session);setBack{dashboard()};scan?.render();if(session!=null)markDirty()
 }
 internal fun captureScan(){capture()}
 internal fun pickScanImages(){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),14)}
 private fun capture(){
  val n="capture-"+java.util.UUID.randomUUID()+".jpg";captureName=n
  val u=Uri.parse("content://com.jc.tools.pdf.capture/$n");File(cacheDir,n).createNewFile()
  try{startActivityForResult(Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT,u).apply{clipData=ClipData.newRawUri("Camera output",u)}.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION),12)}
  catch(e:Exception){File(cacheDir,n).delete();captureName=null;throw e}
 }
 private fun pickMultiple(){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),13)}
 private fun makeZip(data:Intent){
  val clips=data.clipData;val uris=if(clips==null)listOfNotNull(data.data)else (0 until clips.itemCount).map{clips.getItemAt(it).uri}
  require(uris.size in 1..50){"Select 1–50 files"}
  var total=0;val files=linkedMapOf<String,ByteArray>()
  for(u in uris){require(u.scheme=="content");val n=displayName(u).replace(Regex("[^a-zA-Z0-9._ -]"),"_").take(100).let{if(it.isBlank()||it=="."||it=="..")"Document"else it};var key=n;var counter=2;while(files.containsKey(key))key="${counter++}-$n"
   val bytes=DocumentEngine.readBounded(contentResolver.openInputStream(u)?:error("Cannot read file"),minOf(ArchiveCodec.MAX_ENTRY,ArchiveCodec.MAX_TOTAL-total).coerceAtLeast(1));total+=bytes.size;require(total<=ArchiveCodec.MAX_TOTAL);files[key]=bytes
  };saveBytes(ArchiveCodec.write(files),"JC-Archive.zip","application/zip",false)
 }
 private fun newFile(){
  val options=arrayOf("Text (.txt)","Markdown (.md)","Python (.py)","JSON (.json)","CSV (.csv)","Word (.docx)","Excel (.xlsx)","Presentation (.pptx)")
  AlertDialog.Builder(this).setTitle("Create document").setItems(options){_,i->safe{
   val ext=listOf("txt","md","py","json","csv","docx","xlsx","pptx")[i]
   val f=EditText(this).apply{setText("Untitled.$ext");setSingleLine(true)}
   val d=AlertDialog.Builder(this).setTitle("File name").setView(f).setPositiveButton("Create",null).setNegativeButton("Cancel",null).create()
   d.show();d.getButton(-1).setOnClickListener{safe{val n=f.text.toString().trim();require(n.isNotBlank()&&n.length<=100&&!n.contains('/')&&!n.contains('\\')){"Choose a simple file name"};d.dismiss();name=n;mime="text/plain";kind=DocumentEngine.kind(n,mime);selected=null;when(kind){DocKind.WORD,DocKind.SHEET,DocKind.SLIDES->OfficeWorkspace(this).office(kind,assets.open("templates/new.$ext").use{it.readBytes()});DocKind.CSV->OfficeWorkspace(this).csv(byteArrayOf());else->openText(DocumentEngine.Decoded(if(ext=="json")"{}" else "", "UTF-8",byteArrayOf()),false)};setBack{dashboard()};markDirty()}}
  }}.setNegativeButton("Cancel",null).show()
 }
 private fun displayName(uri:Uri):String=runCatching{
  contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}
 }.getOrNull()?.take(150)?:uri.lastPathSegment?.substringAfterLast('/')?.take(150)?:"Document"
 private fun remember(uri:Uri){
  if(contentResolver.persistedUriPermissions.none{it.uri==uri&&it.isReadPermission})return
  val old=runCatching{JSONArray(prefs.getString("recent","[]"))}.getOrDefault(JSONArray());val next=JSONArray()
  next.put(JSONObject().put("uri",uri.toString()).put("name",name).put("kind",kind.label))
  for(i in 0 until old.length()){val x=old.optJSONObject(i)?:continue;if(x.optString("uri")!=uri.toString()&&next.length()<15)next.put(x)}
  prefs.edit().putString("recent",next.toString()).apply()
 }
 internal fun openUri(uri:Uri,provided:String?,persist:Boolean)=safe{
  require(uri.scheme=="content"&&!uri.authority.isNullOrBlank()){"Only selected Android documents can be opened"}
  if(persist)runCatching{contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
  val n=displayName(uri);val type=provided?:contentResolver.getType(uri)?:"application/octet-stream"
  if(WorkspaceTransfer.nativeLink(n,type)){notice("This is a native Google Workspace document. Export it in Google Docs, Sheets or Slides as DOCX, XLSX or PPTX, then open that copy in JC Documents.");return@safe}
  val k=DocumentEngine.kind(n,type)
  if(k==DocKind.PDF){name=n;kind=k;remember(uri);startActivity(Intent(this,PdfWorkspaceActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(uri,"application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));return@safe}
  if(k==DocKind.ZIP){activeDispose?.invoke();activeDispose=null;scan?.dispose();scan=null;editor=null;editing=false;workDirty=false;selected=uri;name=n;mime=type;kind=k;remember(uri);archive=ArchiveWorkspace(this,n,uri){dashboard()};archive!!.start();return@safe}
  val cap=if(k in setOf(DocKind.TEXT,DocKind.CODE,DocKind.DATA,DocKind.MARKDOWN,DocKind.CSV))2_000_000 else 50_000_000
  val bytes=DocumentEngine.readBounded(contentResolver.openInputStream(uri)?:error("Cannot read file"),cap)
  activeDispose?.invoke();activeDispose=null;archive=null;scan?.dispose();scan=null;editor=null;editing=false;workDirty=false;workBack=null;selected=uri;name=n;mime=type;kind=k;remember(uri)
  when(k){
   DocKind.TEXT,DocKind.CODE,DocKind.MARKDOWN,DocKind.DATA->openText(DocumentEngine.decode(bytes),false)
   DocKind.CSV->OfficeWorkspace(this).csv(bytes)
   DocKind.WORD,DocKind.SHEET,DocKind.SLIDES->OfficeWorkspace(this).office(k,bytes)
   DocKind.IMAGE->MediaWorkspace(this).image(bytes)
   DocKind.ZIP->error("Archive must use disk-backed viewer")
   DocKind.BOOK->ReaderWorkspace(this).book(bytes)
   DocKind.COMIC->ReaderWorkspace(this).comic(bytes)
   else->openOther(k,bytes)
  }
 }
 private fun openText(value:DocumentEngine.Decoded,recover:Boolean){
  decoded=value;initial=if(recover)"" else value.text;history=TextHistory(value.text);editing=true;workDirty=recover;preview=false;renderText(value.text)
 }
 private fun renderText(value:String){
  base(name);editing=true;val editorMode=kind==DocKind.CODE||kind==DocKind.DATA
  val controls=LinearLayout(this);root.addView(controls)
  controls.addView(action("Undo"){history.undo()?.let{setEdit(it)}} ,LinearLayout.LayoutParams(0,dp(48),1f))
  controls.addView(action("Redo"){history.redo()?.let{setEdit(it)}} ,LinearLayout.LayoutParams(0,dp(48),1f))
  controls.addView(action("Find"){findReplace()},LinearLayout.LayoutParams(0,dp(48),1f))
  controls.addView(action("Save copy",true){exportText()},LinearLayout.LayoutParams(0,dp(48),1.4f))
  if(kind==DocKind.MARKDOWN)row(root,"Editor" to {preview=false;renderText(history.current)},"Preview" to {preview=true;renderText(history.current)},"Export HTML" to {saveBytes(("<!doctype html><meta charset=\"utf-8\">"+DocumentEngine.markdownHtml(history.current)).toByteArray(),name.substringBeforeLast('.')+".html","text/html",false)})
  if(editorMode)row(root,(if(wrap)"Wrap on"else"Wrap off") to {wrap=!wrap;renderText(history.current)},"Go to line" to {ask("Line number","1"){s->val n=s.toInt();val v=history.current;require(n in 1..v.lines().size);editor?.setSelection(v.lines().take(n-1).sumOf{it.length+1}.coerceAtMost(v.length))}})
  if(name.endsWith(".json",true)||mime=="application/json")row(root,"Format JSON" to {val s=history.current.trim();setEdit(if(s.startsWith("["))JSONArray(s).toString(2)else JSONObject(s).toString(2))})
  if(name.endsWith(".xml",true)||name.endsWith(".svg",true)||mime in setOf("application/xml","text/xml","image/svg+xml"))row(root,"Validate XML" to {ReaderCodec.xml(history.current.toByteArray());notice("XML is well-formed. External definitions are disabled.")})
  if(name.endsWith(".html",true)||name.endsWith(".htm",true)||name.endsWith(".svg",true))root.addView(label("Source editor · scripts and remote content are never run",12,muted))
  if(preview){
   editor=null;val view=label("",16).apply{text=Html.fromHtml(DocumentEngine.markdownHtml(value),Html.FROM_HTML_MODE_LEGACY);setTextIsSelectable(true)}
   root.addView(ScrollView(this).apply{addView(view)},LinearLayout.LayoutParams(-1,0,1f))
  }else{
   val status=label("",12,muted);val box=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
   val lineNumbers=if(editorMode&&!wrap)label("",15,muted).apply{typeface=Typeface.MONOSPACE;gravity=Gravity.END;setPadding(0,dp(12),dp(6),0)}else null
   val e=EditText(this).apply{setTextColor(Color.WHITE);textSize=15f;gravity=Gravity.TOP;typeface=if(editorMode)Typeface.MONOSPACE else Typeface.DEFAULT;setBackgroundColor(0xff14232e.toInt());setPadding(dp(6),dp(12),dp(6),dp(12));inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;typeface=if(editorMode)Typeface.MONOSPACE else Typeface.DEFAULT;setHorizontallyScrolling(!wrap&&editorMode);setText(value)}
   editor=e;if(lineNumbers!=null){box.addView(lineNumbers,LinearLayout.LayoutParams(dp(38),-1));e.setOnScrollChangeListener{_,_,y,_,_->lineNumbers.scrollTo(0,y)}}
   box.addView(e,LinearLayout.LayoutParams(0,-1,1f));root.addView(box,LinearLayout.LayoutParams(-1,0,1f))
   fun stats(){val s=e.text.toString();status.text="${s.lines().size} lines · ${s.length} chars · ${decoded.encoding}"+if(workDirty)" · Unsaved"else"";lineNumbers?.text=(1..minOf(s.lines().size,3000)).joinToString("\n");if(editorMode)highlight(e.text)}
   e.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,a:Int,c:Int,b:Int){};override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){if(!changing){history.push(s.toString());workDirty=history.current!=initial;scheduleDraft()}};override fun afterTextChanged(s:Editable?){stats()}})
   if(editorMode)row(root,"Tab" to {insertText("    ")},"{ }" to {insertText("{}")},"( )" to {insertText("()")},"[ ]" to {insertText("[]")})
   root.addView(status);stats()
  }
 }
 private fun highlight(e:Editable){e.getSpans(0,e.length,ForegroundColorSpan::class.java).forEach(e::removeSpan);if(e.length>90000)return
  val patterns=listOf(Regex("\\b(class|def|fun|return|if|else|for|while|import|from|val|var|let|const|public|private|true|false|null|None)\\b") to 0xffc4a7f4.toInt(),Regex("(#|//)[^\\n]*") to 0xff829ba9.toInt(),Regex("\"[^\"\\n]*\"|'[^'\\n]*'") to 0xffa6d189.toInt(),Regex("\\b[0-9]+(\\.[0-9]+)?\\b") to 0xffeac58b.toInt())
  for((p,c)in patterns)p.findAll(e).take(4000).forEach{e.setSpan(ForegroundColorSpan(c),it.range.first,it.range.last+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)}
 }
 private fun insertText(s:String){val e=editor?:return;val a=minOf(e.selectionStart,e.selectionEnd).coerceAtLeast(0);val b=maxOf(e.selectionStart,e.selectionEnd).coerceAtLeast(a);e.text.replace(a,b,s);e.setSelection((a+s.length).coerceAtMost(e.length()))}
 private fun setEdit(s:String){if(editor==null){history.push(s);workDirty=history.current!=initial;renderText(s)}else{changing=true;editor?.setText(s);editor?.setSelection(s.length);changing=false;history.push(s);workDirty=s!=initial;scheduleDraft()}}
 private fun findReplace(){
  val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),0,dp(16),0)}
  val query=EditText(this).apply{hint="Find text";setSingleLine(true)};val repl=EditText(this).apply{hint="Replace with";setSingleLine(true)}
  panel.addView(query);panel.addView(repl)
  val d=AlertDialog.Builder(this).setTitle("Find / replace").setView(panel).setPositiveButton("Find",null).setNeutralButton("Replace all",null).setNegativeButton("Cancel",null).create();d.show()
  d.getButton(-1).setOnClickListener{safe{val q=query.text.toString();require(q.isNotEmpty());val v=history.current;val start=(editor?.selectionEnd?:0).coerceAtLeast(0);val i=v.indexOf(q,start,true).let{if(it<0)v.indexOf(q,0,true)else it};if(i<0)notice("No match")else{if(preview){preview=false;renderText(v)};editor?.setSelection(i,i+q.length);editor?.requestFocus();d.dismiss()}}}
  d.getButton(-3).setOnClickListener{safe{val q=query.text.toString();require(q.isNotEmpty());setEdit(history.current.replace(q,repl.text.toString(),ignoreCase=true));d.dismiss()}}
 }
 internal fun ask(title:String,value:String="",multiline:Boolean=false,doIt:(String)->Unit){val f=EditText(this).apply{setText(value);setSingleLine(!multiline);if(multiline){minLines=3;maxLines=8;gravity=Gravity.TOP;inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE}}
  val d=AlertDialog.Builder(this).setTitle(title).setView(f).setPositiveButton("OK",null).setNegativeButton("Cancel",null).create();d.show();d.getButton(-1).setOnClickListener{safe{doIt(f.text.toString());d.dismiss()}}
 }
 private fun exportText(){saveBytes(decoded.encode(history.current),name,mime.takeIf{it.startsWith("text/")||it in setOf("application/json","application/xml")}?: "text/plain")}
 private fun scheduleDraft(){handler.removeCallbacks(draftRunnable);handler.postDelayed(draftRunnable,600)}
 private fun saveDraft(){if(!editing||!workDirty)return;runCatching{val text=history.current;require(text.toByteArray().size<=2_000_000);val a=android.util.AtomicFile(draft);val out=a.startWrite();try{out.write(JSONObject().put("name",name).put("mime",mime).put("encoding",decoded.encoding).put("bom",android.util.Base64.encodeToString(decoded.bom,android.util.Base64.NO_WRAP)).put("text",text).toString().toByteArray());a.finishWrite(out)}catch(e:Exception){a.failWrite(out);throw e}}}
 private fun restoreDraft(){safe{val obj=JSONObject(DocumentEngine.readBounded(draft.inputStream(),4_000_000).toString(Charsets.UTF_8));name=obj.getString("name");mime=obj.getString("mime");kind=DocumentEngine.kind(name,mime);openText(DocumentEngine.Decoded(obj.getString("text"),obj.optString("encoding","UTF-8"),android.util.Base64.decode(obj.optString("bom",""),android.util.Base64.DEFAULT)),true)}}
 internal fun guard(next:()->Unit){if(!workDirty){next();return};AlertDialog.Builder(this).setTitle("Unsaved changes").setMessage("Save a copy before replacing this document.").setPositiveButton("Discard"){_,_->workDirty=false;if(editing)draft.delete();next()}.setNegativeButton("Keep editing",null).show()}
 internal fun markDirty(){workDirty=true}
 internal fun setDispose(dispose:()->Unit){activeDispose=dispose}
 internal fun setBack(back:()->Unit){workBack=back}
 internal fun currentName()=name
 internal fun readPosition(type:String)=prefs.getInt("reader-$type-${selected?.toString()?.hashCode()?:name.hashCode()}",0)
 internal fun storeReadPosition(type:String,index:Int){prefs.edit().putInt("reader-$type-${selected?.toString()?.hashCode()?:name.hashCode()}",index).apply()}
 internal fun showOtherPage(title:String){base(title);editing=false}
 private fun openOther(k:DocKind,bytes:ByteArray){
  showOtherPage(name);root.addView(label("${k.label} · ${bytes.size} bytes",14,muted))
  val status=label("",13,muted);root.addView(status)
  val t=label("",12).apply{typeface=Typeface.MONOSPACE;setTextIsSelectable(true)}
  root.addView(ScrollView(this).apply{addView(HorizontalScrollView(this@DocumentActivity).apply{addView(t)})},LinearLayout.LayoutParams(-1,0,1f))
  var offset=0
  fun refresh(){val end=minOf(offset+1024,bytes.size);status.text="Read-only hex · bytes $offset–$end of ${bytes.size}";t.text=DocumentEngine.hex(bytes.copyOfRange(offset,end),1024,offset)}
  row(root,"‹" to {offset=(offset-1024).coerceAtLeast(0);refresh()},"Offset" to {ask("Byte offset (decimal)",offset.toString()){val n=it.toInt();require(n in 0..bytes.size);offset=n;refresh()}},"›" to {if(offset+1024<bytes.size){offset+=1024;refresh()}})
  row(root,"Save raw copy" to {saveBytes(bytes,name,mime,false)})
  refresh()
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK){if(requestCode==16)archive?.cancelDestination();if(requestCode==11)pendingBytes=null;if(requestCode==12){captureName?.let{File(cacheDir,it).delete()};captureName=null};return}
  safe{if(requestCode==12){val n=captureName?:return@safe;captureName=null;val f=File(cacheDir,n);try{val u=Uri.parse("content://com.jc.tools.pdf.capture/$n");revokeUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION);val b=DocumentEngine.readBounded(f.inputStream(),50_000_000);require(b.isNotEmpty()){"Camera returned no photo"};if(scan!=null){scan?.add(b);scan?.render()}else{name="Scan.jpg";kind=DocKind.IMAGE;selected=u;MediaWorkspace(this).image(b)}}finally{f.delete()};return@safe}
   if(requestCode==13){makeZip(requireNotNull(data));return@safe}
   if(requestCode==14){val d=requireNotNull(data);val uris=d.clipData?.let{c->(0 until c.itemCount).map{c.getItemAt(it).uri}}?:listOfNotNull(d.data);try{uris.take(20).forEach{u->require(u.scheme=="content");scan?.add(DocumentEngine.readBounded(contentResolver.openInputStream(u)?:error("Cannot read image"),50_000_000))}}finally{scan?.render()};return@safe}
   val uri=data?.data?:return@safe;when(requestCode){16->archive?.destination(uri);15->transferCopy(uri);10->openUri(uri,null,true);11->{val bytes=pendingBytes?:return@safe;contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)}?:error("Cannot save copy");pendingBytes=null;if(pendingMarksSaved){workDirty=false;if(editing){initial=history.current;draft.delete()}};Toast.makeText(this,"Copy saved",Toast.LENGTH_SHORT).show()}}}
 }
 override fun onBackPressed(){guard{if(editor!=null||editing||selected!=null||workBack!=null){workBack?.invoke()?:dashboard()}else exitDocument()}}
 override fun onSaveInstanceState(out:Bundle){out.putString("capture",captureName);out.putString("scanSession",scan?.session);super.onSaveInstanceState(out)}
 override fun onStop(){saveDraft();super.onStop()}
 override fun onDestroy(){windowAlive=false;handler.removeCallbacks(draftRunnable);activeDispose?.invoke();scan?.dispose(!isChangingConfigurations&&isFinishing);super.onDestroy()}
}
class ExternalDocumentActivity:DocumentActivity(){override val external=true}
