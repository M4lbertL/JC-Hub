package com.jc.pdf.documents

import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.DocumentsContract
import android.text.*
import android.view.*
import android.widget.*
import java.io.*
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** Disk-backed archive session, folder rows recycled by ListView, actual SAF extraction. */
class ArchiveWorkspace(private val a:DocumentActivity,private val filename:String,private val uri:Uri,private val onExit:()->Unit){
 private val cache=File(a.cacheDir,"archive-"+java.util.UUID.randomUUID()+".bin")
 private var source:ArchiveSource?=null
 private val stopped=AtomicBoolean(false);private val closed=AtomicBoolean(false)
 private var running=false
 private var folder="";private var query="";private var sort=0;private var selecting=false
 private val selected=hashSetOf<String>()
 private val cyan=0xff65d9e9.toInt();private val muted=0xff9db4c4.toInt()
 private var rows=emptyList<ArchiveRow>();private lateinit var listing:ListView;private lateinit var status:TextView
 private lateinit var bread:LinearLayout;private lateinit var selectButton:Button;private lateinit var extract:Button
 private lateinit var adapter:BaseAdapter
 private fun check(){if(stopped.get()||closed.get())throw InterruptedIOException("Cancelled")}
 private fun task(message:String,work:()->Unit,done:(Throwable?)->Unit){
  if(running)return;running=true;stopped.set(false)
  val progress=ProgressDialog(a).apply{setMessage(message);setCancelable(false);setButton(ProgressDialog.BUTTON_NEGATIVE,"Cancel"){_,_->stopped.set(true)};show()}
  Thread{
   val failure=try{work();null}catch(t:Exception){t}catch(t:LinkageError){IOException("Archive engine unavailable on this device",t)}catch(t:OutOfMemoryError){IOException("Not enough memory for this archive",t)}
   a.runOnUiThread{running=false;progress.dismiss();if(closed.get()){cache.delete()}else if(!a.isFinishing&&!a.isDestroyed)done(failure)}
  }.start()
 }
 fun start(){
  a.showOtherPage("Archives");a.setBack{back()};a.setDispose{close()}
  a.content().addView(a.label("Opening $filename",16))
  task("Indexing archive…",{
   val cap=ArchiveIndex.MAX_FILE
   require(cache.parentFile?.usableSpace?:0L>16_000_000L){"Not enough free storage"}
   a.contentResolver.openInputStream(uri)?.use{input->cache.outputStream().use{out->copyBounded(input,out,::check)}}?:error("Cannot read archive")
   require(cache.length()<=cap)
   source=try{ZipArchiveSource(cache)}catch(e:java.util.zip.ZipException){NativeArchiveSource(cache,filename,::check)}
  }){e->if(e!=null){a.notice(e.message?:"Archive could not be opened");onExit()}else render()}
 }
 fun close(){closed.set(true);stopped.set(true);if(!running)cache.delete()}
 private fun back(){if(running){stopped.set(true);return};if(selecting){selecting=false;selected.clear();refresh();return};if(query.isNotBlank()){query="";render();return};if(folder.isNotEmpty()){folder=folder.substringBeforeLast('/',"");render();return};onExit()}
 private fun index()=requireNotNull(source).index
 private fun size(n:Long):String=when{n<0->"Unknown size";n<1024->"$n B";n<1048576->"%.1f KB".format(Locale.ROOT,n/1024.0);n<1073741824->"%.1f MB".format(Locale.ROOT,n/1048576.0);else->"%.2f GB".format(Locale.ROOT,n/1073741824.0)}
 private fun symbol(r:ArchiveRow)=if(r.directory)"folder"else when(DocumentEngine.kind(r.name,null)){DocKind.PDF->"pdf";DocKind.WORD->"word";DocKind.SHEET,DocKind.CSV->"sheet";DocKind.SLIDES->"slides";DocKind.IMAGE->"image";DocKind.ZIP,DocKind.COMIC->"archive";DocKind.CODE,DocKind.DATA->"code";DocKind.BOOK->"book";DocKind.TEXT,DocKind.MARKDOWN->"text";else->"file"}
 private fun render(){
  a.showOtherPage("Archive browser");a.setBack{back()};val root=a.content()
  root.addView(a.label(filename,16).apply{maxLines=2;ellipsize=TextUtils.TruncateAt.END;typeface=Typeface.DEFAULT_BOLD})
  val fileCount=index().members.count{!it.directory};root.addView(a.label("$fileCount files · ${size(cache.length())} compressed"+if(index().skipped>0)" · ${index().skipped} unsafe/duplicate entries skipped"else "",12,muted))
  bread=LinearLayout(a).apply{gravity=Gravity.CENTER_VERTICAL}
  val horizontal=HorizontalScrollView(a).apply{isHorizontalScrollBarEnabled=false;addView(bread)};root.addView(horizontal)
  fun crumb(label:String,p:String){bread.addView(a.action(label){folder=p;query="";render()}.apply{setSingleLine();minWidth=a.dp(54)})}
  crumb("Root","");var path="";for(part in folder.split('/').filter{it.isNotEmpty()}){path=if(path.isEmpty())part else "$path/$part";crumb(part,path)}
  horizontal.post{horizontal.fullScroll(View.FOCUS_RIGHT)}
  val search=EditText(a).apply{hint="Search files in archive";textSize=14f;setSingleLine(true);setText(query);setTextColor(Color.WHITE);setHintTextColor(muted);setPadding(a.dp(10),a.dp(4),a.dp(10),a.dp(4))}
  root.addView(search,LinearLayout.LayoutParams(-1,a.dp(48)))
  val controls=LinearLayout(a)
  selectButton=a.action("Select"){selecting=!selecting;if(!selecting)selected.clear();refresh()}.apply{JcIcon.attach(a,this,"select",cyan,size=18)}
  controls.addView(selectButton,LinearLayout.LayoutParams(0,a.dp(48),1f))
  controls.addView(a.action("Sort"){AlertDialog.Builder(a).setTitle("Sort files").setSingleChoiceItems(arrayOf("Name A–Z","Largest first","Name Z–A"),sort){d,i->sort=i;d.dismiss();refresh()}.setNegativeButton("Cancel",null).show()}.apply{JcIcon.attach(a,this,"sort",cyan,size=18)},LinearLayout.LayoutParams(0,a.dp(48),1f))
  controls.addView(a.action("Select all"){selecting=true;val scope=index().scope(rows);if(scope.all{it in selected})selected.removeAll(scope)else selected.addAll(scope);refresh()}.apply{JcIcon.attach(a,this,"selectAll",cyan,size=18)},LinearLayout.LayoutParams(0,a.dp(48),1f))
  root.addView(controls)
  status=a.label("",12,muted);root.addView(status)
  listing=ListView(a).apply{divider=android.graphics.drawable.ColorDrawable(0xff2a3d49.toInt());dividerHeight=a.dp(1);setBackgroundColor(0xff101b24.toInt());isFocusableInTouchMode=true}
  adapter=object:BaseAdapter(){
   override fun getCount()=rows.size
   override fun getItem(p:Int)=rows[p]
   override fun getItemId(p:Int)=p.toLong()
   override fun getView(p:Int,recycled:View?,parent:ViewGroup?):View{
    val row=rows[p];val holder=(recycled as? LinearLayout)?.takeIf{it.childCount==4}?:LinearLayout(a).apply{
     gravity=Gravity.CENTER_VERTICAL;minimumHeight=a.dp(62);setPadding(a.dp(3),a.dp(5),a.dp(3),a.dp(5))
     addView(CheckBox(a).apply{buttonTintList=ColorStateList.valueOf(cyan)},LinearLayout.LayoutParams(a.dp(42),a.dp(48)))
     addView(ImageView(a).apply{scaleType=ImageView.ScaleType.CENTER;setPadding(a.dp(9),a.dp(9),a.dp(9),a.dp(9))},LinearLayout.LayoutParams(a.dp(44),a.dp(44)))
     addView(LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(a.dp(10),0,a.dp(4),0);addView(a.label("",15).apply{setPadding(0,0,0,0);maxLines=2;ellipsize=TextUtils.TruncateAt.END});addView(a.label("",12,muted).apply{setPadding(0,0,0,0);maxLines=1;ellipsize=TextUtils.TruncateAt.START})},LinearLayout.LayoutParams(0,-2,1f))
     addView(a.label("",20,muted).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(a.dp(25),a.dp(48)))
    }
    val checkBox=holder.getChildAt(0) as CheckBox
    val members=if(selecting)index().matching(row)else emptyList()
    checkBox.setOnCheckedChangeListener(null);checkBox.visibility=if(selecting)View.VISIBLE else View.GONE;checkBox.isChecked=members.isNotEmpty()&&members.all{it.path in selected};checkBox.contentDescription="Select ${row.name}"
    checkBox.setOnClickListener{toggle(row)};checkBox.isFocusable=false
    val icon=holder.getChildAt(1) as ImageView;val sym=symbol(row);val color=if(row.directory)0xffe7c184.toInt()else JcIcon.color(sym)
    icon.background=GradientDrawable().apply{cornerRadius=a.dp(11).toFloat();setColor(0xff243645.toInt())};icon.setImageDrawable(JcIcon(sym,color,a.dp(25)))
    val labels=holder.getChildAt(2) as LinearLayout;(labels.getChildAt(0) as TextView).text=row.name
    (labels.getChildAt(1) as TextView).text=(if(row.directory)"${row.count} files"else size(row.size)+(if(row.member?.locked==true)" · Locked"else ""))+(if(query.isNotBlank())" · "+row.path.substringBeforeLast('/',"Root")else "")
    (holder.getChildAt(3) as TextView).text=if(row.directory)"›"else if(row.member?.locked==true)"•"else "›"
    holder.setOnClickListener{if(selecting)toggle(row)else if(row.directory){folder=row.path;query="";render()}else preview(row)}
    holder.setOnLongClickListener{selecting=true;toggle(row);true}
    return holder
   }
  }
  listing.adapter=adapter;root.addView(listing,LinearLayout.LayoutParams(-1,0,1f))
  val bottom=LinearLayout(a)
  bottom.addView(a.action("Clear"){selected.clear();selecting=false;refresh()}.apply{JcIcon.attach(a,this,"clear",cyan,size=18)},LinearLayout.LayoutParams(0,a.dp(56),1f))
  extract=a.action("Extract all",true){
   val choices=if(selecting)selected.toSet()else index().members.map{it.path}.toSet()
   if(choices.isEmpty()){a.notice("No files to extract");return@action}
   val count=index().members.count{it.path in choices&&!it.directory}
   AlertDialog.Builder(a).setTitle("Extract $count files").setMessage("Choose a destination folder. JC Documents creates a new subfolder, preserving archive folders without overwriting existing files.").setPositiveButton("Choose folder"){_,_->pending=choices;a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION),16)}.setNegativeButton("Cancel",null).show()
  }.apply{JcIcon.attach(a,this,"extract",0xff101b24.toInt(),size=20)}
  bottom.addView(extract,LinearLayout.LayoutParams(0,a.dp(56),2f));root.addView(bottom)
  search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){query=s.toString();refresh()};override fun afterTextChanged(s:Editable?){} })
  refresh()
 }
 private fun toggle(row:ArchiveRow){val matches=index().matching(row).map{it.path};if(matches.all{it in selected})selected.removeAll(matches.toSet())else selected.addAll(matches);refresh()}
 private fun refresh(){rows=index().list(folder,query,sort);adapter.notifyDataSetChanged();val n=index().members.count{!it.directory&&it.path in selected};status.text="${rows.size} items"+if(selecting)" · $n files selected · ${size(index().total(selected))}"else "";selectButton.text=if(selecting)"Done"else"Select";extract.text=if(selecting)"Extract selected"else"Extract all";extract.isEnabled=!selecting||selected.isNotEmpty()}
 private var pending:Set<String>?=null
 fun cancelDestination(){pending=null}
 fun destination(tree:Uri){
  val choices=pending?:return;pending=null
  var completed=0;var bytes=0L;var rootName=""
  task("Extracting files…",{
   require(tree.scheme=="content")
   require(index().total(choices)<=ArchiveIndex.MAX_OUTPUT){"Selected output exceeds 4 GiB limit"}
   require(index().members.none{it.path in choices&&(it.locked||it.size>ArchiveIndex.MAX_FILE)}){"Selection contains an encrypted or oversized file"}
   val resolver=a.contentResolver;val target=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
   val dirMime=DocumentsContract.Document.MIME_TYPE_DIR
   val safeName=WorkspaceTransfer.copyName(filename.substringBeforeLast('.')).take(80).ifBlank{"Archive"}
   // Always create fresh root; suffix avoids conflict, provider may rename.
   rootName="$safeName-extracted-"+java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(java.util.Date())
   val base=DocumentsContract.createDocument(resolver,target,dirMime,rootName)?:error("Destination does not support creating folders")
   val dirs=hashMapOf("" to base)
   fun directory(path:String):Uri{
    dirs[path]?.let{return it}
    check();val parent=directory(path.substringBeforeLast('/',""));val name=path.substringAfterLast('/')
    return (DocumentsContract.createDocument(resolver,parent,dirMime,name)?:error("Cannot create folder $name")).also{dirs[path]=it}
   }
   source!!.stream(choices,::check){m,copy->
    check();if(m.directory){directory(m.path)}else{
     require(!m.locked){"Encrypted files are not supported"};require(m.size<=ArchiveIndex.MAX_FILE){"File exceeds 1 GiB extraction limit"}
     val parent=directory(m.path.substringBeforeLast('/',""))
     val type=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(m.path.substringAfterLast('.',"").lowercase(Locale.ROOT))?:"application/octet-stream"
     val output=DocumentsContract.createDocument(resolver,parent,type,m.path.substringAfterLast('/'))?:error("Cannot create file")
     try{resolver.openOutputStream(output,"w")?.use{raw->val capped=object:OutputStream(){override fun write(b:Int){require(bytes<ArchiveIndex.MAX_OUTPUT){"Output limit reached"};raw.write(b);bytes++};override fun write(b:ByteArray,off:Int,len:Int){require(len<=ArchiveIndex.MAX_OUTPUT-bytes){"Output limit reached"};raw.write(b,off,len);bytes+=len}};copy(capped)}?:error("Cannot write file");completed++}
     catch(e:Exception){runCatching{DocumentsContract.deleteDocument(resolver,output)};throw e}
    }
   }
  }){e->if(e==null){selected.clear();selecting=false;refresh();a.notice("Extracted $completed files into $rootName.")}else a.notice("Extraction stopped after $completed files. ${e.message?:"Unknown error"}. Any completed files remain in the newly created folder.")}
 }
 private fun preview(row:ArchiveRow){
  val m=row.member?:return
  if(m.locked){a.notice("Encrypted file. Password extraction is not available in this release.");return}
  if(m.size>12_000_000){a.notice("This file is too large for inline preview. Long-press it and extract to a folder.");return}
  var data=byteArrayOf()
  task("Opening ${row.name}…",{
   source!!.stream(setOf(m.path),::check){_,copy->
    val tmp=ByteArrayOutputStream();copy(object:OutputStream(){override fun write(b:Int){require(tmp.size()<12_000_000);tmp.write(b)};override fun write(b:ByteArray,off:Int,len:Int){require(len<=12_000_000-tmp.size()){"Preview limit reached"};tmp.write(b,off,len)}});data=tmp.toByteArray()
   }
  }){e->if(e!=null){a.notice(e.message?:"Unable to preview");return@task}
   val kind=DocumentEngine.kind(row.name,null)
   val panel=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(a.dp(12),a.dp(8),a.dp(12),a.dp(8))}
   panel.addView(a.label("${kind.label} · ${size(m.size)}",12,muted))
   if(kind==DocKind.IMAGE){
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,bounds);var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2048)sample*=2
    val image=BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=sample})
    if(image!=null)panel.addView(ImageView(a).apply{setImageBitmap(image);scaleType=ImageView.ScaleType.FIT_CENTER;adjustViewBounds=true},LinearLayout.LayoutParams(-1,a.dp(280)))else panel.addView(a.label("Image preview unavailable"))
   }else{
    val text=if(kind in setOf(DocKind.TEXT,DocKind.CODE,DocKind.MARKDOWN,DocKind.DATA,DocKind.CSV))runCatching{DocumentEngine.decode(data).text.take(20000)}.getOrDefault("Unsupported text encoding")else "Extract this file and open it in its dedicated viewer."
    panel.addView(ScrollView(a).apply{addView(a.label(text,14).apply{setTextIsSelectable(true);if(kind==DocKind.CODE||kind==DocKind.DATA)typeface=Typeface.MONOSPACE})},LinearLayout.LayoutParams(-1,a.dp(300)))
   }
   AlertDialog.Builder(a).setTitle(row.name).setView(panel).setPositiveButton("Close",null).setNeutralButton("Select"){_,_->selecting=true;selected.add(m.path);refresh()}.setNegativeButton("Save copy"){_,_->a.saveBytes(data,row.name,"application/octet-stream",false)}.show()
  }
 }
}
