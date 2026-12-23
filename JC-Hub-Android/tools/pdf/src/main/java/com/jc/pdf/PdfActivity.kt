package com.jc.pdf

import android.app.*
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import com.jc.pdf.documents.JcIcon
import com.jc.pdf.documents.IconButton
import com.jc.pdf.documents.IconMenu
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.*
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.*
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import java.io.*

/** A local PDF workspace. All exports create a separate document via Android's document picker. */
open class PdfActivity:Activity(){
 protected open val externalEntry = false
 protected open val internalEntry = false
 private var doc:PDDocument?=null
 private var page=0
 private var zoom=1f
 private var dirty=false
 private var sourceProtected=false
 private var newPassword:String?=null
 private var exportRange:Pair<Int,Int>?=null
 private var title="Untitled"
 private lateinit var root:LinearLayout
 private lateinit var canvas:PageImage
 private lateinit var pageScroll:HorizontalScrollView
 private lateinit var counter:TextView
 private lateinit var info:TextView
 private var bmp:Bitmap?=null
 private var exportImage=false
 private val redactions=linkedMapOf<Int,MutableList<PdfMask>>()
 private var advancedJob:PdfAdvanced.Job?=null
 @Volatile private var exporting=false
 @Volatile private var destroyed=false
 private var exportDialog:ProgressDialog?=null

 private var activeDialog:AlertDialog?=null
 private var currentMode=""
 private var pendingText=""
 private var inkColor=Color.rgb(15,41,100)
 private var inkWidth=2f
 private var textSize=12f
 private val undo=ArrayDeque<ByteArray>()
 private val redo=ArrayDeque<ByteArray>()
 private class LimitedSnapshot:ByteArrayOutputStream(){
  override fun write(b:Int){require(size()<8_000_000);super.write(b)}
  override fun write(b:ByteArray,off:Int,len:Int){require(len<=8_000_000-size());super.write(b,off,len)}
 }
 private fun snapshot():ByteArray?{
  val d=doc?:return null;if(sourceProtected||newPassword!=null||d.isEncrypted)return null
  return runCatching{LimitedSnapshot().use{d.save(it);it.toByteArray()}}.getOrNull()
 }
 private fun rememberEdit(){redo.clear();val b=snapshot();if(b==null){undo.clear();return};undo.addLast(b);while(undo.size>5||undo.sumOf{it.size}>20_000_000)undo.removeFirst()}
 private fun clearHistory(){undo.clear();redo.clear()}
 private fun historyStep(back:Boolean){require(redactions.isEmpty()){"Clear or export redaction marks before using history"};requireEdit();val from=if(back)undo else redo;val to=if(back)redo else undo
  if(from.isEmpty()){notice("No "+if(back)"undo available"else"redo available");return}
  val current=snapshot()?:error("History unavailable for protected or large PDFs");val replacement=PDDocument.load(from.last());from.removeLast();to.addLast(current);while(to.size>5||to.sumOf{it.size}>20_000_000)to.removeFirst()
  doc?.close();doc=replacement;page=page.coerceIn(0,replacement.numberOfPages-1);dirty=true;currentMode="";points.clear();render()
 }
 private val points=mutableListOf<Pair<Float,Float>>()
 override fun onCreate(b:Bundle?){
  super.onCreate(b)
  // The public viewer accepts only the user's explicitly opened content URI, not
  // Hub routes, file paths, arbitrary extras or implicit access to another app.
  val incoming=if(externalEntry || internalEntry && intent.action==Intent.ACTION_VIEW) runCatching{externalPdfUri(intent){contentResolver.getType(it)}}.getOrNull() else null
  if((externalEntry || internalEntry && intent.action==Intent.ACTION_VIEW) && incoming==null){finish();return}
  if(!externalEntry && !internalEntry){if(!ensureHubEntry(this))return;startActivity(Intent(this,com.jc.pdf.documents.DocumentActivity::class.java));finish();return}
  PDFBoxResourceLoader.init(applicationContext)
  home()
  if(incoming!=null){try{open(incoming)}catch(e:Exception){notice("Could not open this PDF. Check that the sending app granted read access and that the file is valid.")}catch(e:OutOfMemoryError){notice("Document or page is too large to process on this device")}}
 }
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun txt(s:String,size:Int=15)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(Color.rgb(235,241,245));setPadding(0,dp(5),0,dp(5))}
 private fun button(label:String,action:()->Unit)=IconButton(this).apply{text=label;isAllCaps=false;textSize=13f;minHeight=dp(48);minimumHeight=dp(48);gravity=Gravity.CENTER;setPadding(dp(6),dp(5),dp(6),dp(5))
  val primary=text.toString() in setOf("Add account","Open PDF","Save copy","Unlock","Create")
  setTextColor(if(primary)Color.rgb(13,31,36)else Color.rgb(101,217,238))
  val shape=android.graphics.drawable.GradientDrawable().apply{cornerRadius=dp(12).toFloat();setColor(if(primary)Color.rgb(101,217,238)else Color.rgb(41,53,61))}
  background=android.graphics.drawable.InsetDrawable(android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3375D9EE),shape,null),dp(3),dp(4),dp(3),dp(4));setOnClickListener{safe(action)};JcIcon.forLabel(label)?.let{symbol->val only=label in setOf("‹","›","⋮");contentDescription=label;JcIcon.attach(this@PdfActivity,this,symbol,if(primary)Color.rgb(13,31,36)else Color.rgb(101,217,238),vertical=!only,only=only,size=18);textSize=11f;setPadding(dp(5),dp(5),dp(5),dp(5))}}
 private fun safe(action:()->Unit){try{action()}catch(e:Exception){notice(e.message?:"Could not complete PDF operation") }catch(e:OutOfMemoryError){notice("Document or page is too large to process on this device")}}
 private fun notice(s:String){AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK",null).show()}
 private fun pick(code:Int,type:String,multi:Boolean=false){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multi),code)}
 private fun output(code:Int,type:String,name:String){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name),code)}
 private fun row(parent:LinearLayout,vararg actions:Pair<String,()->Unit>){val line=LinearLayout(this);parent.addView(line);actions.forEach{(l,a)->line.addView(button(l,a),LinearLayout.LayoutParams(0,-2,1f))}}
 private fun confirmDiscard(next:()->Unit){if(exporting)return;if(!dirty&&redactions.isEmpty()){next();return};AlertDialog.Builder(this).setTitle("Unsaved PDF edits").setMessage("Save a copy or export pending redactions before replacing or closing this document.").setPositiveButton("Discard"){_,_->next()}.setNegativeButton("Cancel",null).show()}
 private fun home(){
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(24,29,33));setPadding(dp(10),dp(33),dp(10),dp(18))};setContentView(root)
  root.setOnApplyWindowInsetsListener{v,insets->v.setPadding(dp(10),insets.systemWindowInsetTop+dp(8),dp(10),insets.systemWindowInsetBottom+dp(8));insets};root.requestApplyInsets()
  if(doc==null){row(root,"‹ Back" to {finish()},"Open PDF" to {pick(1,"application/pdf")});root.addView(txt("PDF tools",22));root.addView(button("Images to PDF"){pick(3,"image/*",true)});return}
  val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  head.addView(button("‹"){confirmDiscard{finish()}}.apply{contentDescription="Back"},LinearLayout.LayoutParams(dp(48),dp(48)))
  info=txt(title,14).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END};head.addView(info,LinearLayout.LayoutParams(0,-2,1f))
  head.addView(button("⋮"){choose("PDF options",listOf("Open another PDF","Find text","Zoom in","Zoom out","Fit width","Convert / export","Recognize current page")){when(it){0->confirmDiscard{pick(1,"application/pdf")};1->find();2->{zoom=(zoom*1.25f).coerceAtMost(3f);render()};3->{zoom=(zoom/1.25f).coerceAtLeast(1f);render()};4->{zoom=1f;render()};5->conversionMenu();6->recognizePage()}}}.apply{contentDescription="PDF options"},LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(head)
  val nav=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  nav.addView(button("‹"){go(page-1)}.apply{contentDescription="Previous page"},LinearLayout.LayoutParams(dp(48),dp(48)))
  counter=txt("",14).apply{gravity=Gravity.CENTER;setOnClickListener{safe{jump()}};contentDescription="Page number, tap to jump"};nav.addView(counter,LinearLayout.LayoutParams(0,dp(48),1f))
  nav.addView(button("›"){go(page+1)}.apply{contentDescription="Next page"},LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(nav)
  val vertical=ScrollView(this);pageScroll=HorizontalScrollView(this);canvas=PageImage()
  pageScroll.addView(canvas,FrameLayout.LayoutParams(-2,-2));vertical.addView(pageScroll,FrameLayout.LayoutParams(-1,-2));root.addView(vertical,LinearLayout.LayoutParams(-1,0,1f))
  val strip=LinearLayout(this)
  listOf<Pair<String,()->Unit>>("Edit" to {editMenu()},"Undo" to {historyStep(true)},"Redo" to {historyStep(false)},"Pages" to {pageMenu()},"Save copy" to {saveCopy()}).forEach{(l,a)->strip.addView(button(l,a).apply{if(l=="Save copy"){text="Save";contentDescription="Save copy"}},LinearLayout.LayoutParams(0,dp(58),1f))}
  root.addView(strip)
  render()
 }
 private fun requireDoc()=requireNotNull(doc){"Open a PDF first"}
 private fun go(n:Int){page=n.coerceIn(0,requireDoc().numberOfPages-1);currentMode="";points.clear();render()}
 private fun render(){
  val d=requireDoc();require(d.numberOfPages>0){"The PDF is empty"}
  val p=d.getPage(page);val width=if(p.rotation%180==0)p.cropBox.width else p.cropBox.height;val height=if(p.rotation%180==0)p.cropBox.height else p.cropBox.width
  require(width.isFinite()&&height.isFinite()&&width>0&&height>0){"Invalid PDF page size"}
  val scale=minOf((resources.displayMetrics.widthPixels-dp(20))*zoom/width,2500f/maxOf(width,height))
  val next=PDFRenderer(d).renderImage(page,scale);canvas.bitmap=next;canvas.layoutParams=FrameLayout.LayoutParams(next.width,next.height);pageScroll.minimumHeight=next.height;pageScroll.layoutParams=FrameLayout.LayoutParams(-1,next.height);canvas.requestLayout();canvas.invalidate();bmp?.recycle();bmp=next
  counter.text="Page ${page+1} of ${d.numberOfPages}  ·  ${(zoom*100).toInt()}%";info.text=title+(if(dirty)" · Unsaved edits"else"")+(if(redactions.isNotEmpty())" · ${redactions.values.sumOf{it.size}} redaction marks"else"")+(if(currentMode.isNotBlank())" · $currentMode mode (tap Edit to finish)"else"")
 }
 private fun load(uri:Uri,password:String=""):PDDocument{
  val size=contentResolver.openAssetFileDescriptor(uri,"r")?.use{it.length}?:-1
  require(size<100_000_000){"PDF exceeds the 100 MB limit"}
  val stream=contentResolver.openInputStream(uri)?:error("Cannot open file")
  val temp=File.createTempFile("pdf-open-",".pdf",cacheDir)
  try{
   stream.use{input->temp.outputStream().use{out->val buffer=ByteArray(65536);var count=0L;while(true){val n=input.read(buffer);if(n<0)break;count+=n;require(count<=100_000_000){"PDF exceeds the 100 MB limit"};out.write(buffer,0,n)}}}
   // Load via bounded stream; keep only the PDFBox document in the working session.
   return temp.inputStream().use{PDDocument.load(it,password)}.also{if(it.numberOfPages !in 1..500){it.close();error("Use a PDF with 1–500 pages")}}
  }finally{temp.delete()}
 }
 private fun open(uri:Uri,password:String=""){
  try{val next=load(uri,password);doc?.close();doc=next;clearHistory();redactions.clear();currentMode="";sourceProtected=next.isEncrypted;newPassword=null;dirty=false;page=0;zoom=1f;title=runCatching{contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}}.getOrNull()?.take(100)?:uri.lastPathSegment?.substringAfterLast('/')?.take(100)?:"PDF document";home()}
  catch(e:InvalidPasswordException){ask("PDF password","",true){open(uri,it)}}
 }
 private fun requireEdit(){val d=requireDoc();require(d.currentAccessPermission.canModify()){"The PDF permissions restrict editing"}}
 private fun ask(label:String,initial:String="",secret:Boolean=false,action:(String)->Unit){
  val f=EditText(this);f.setSingleLine(true);f.setText(initial);if(secret)f.inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;f.importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
  val dialog=AlertDialog.Builder(this).setTitle(label).setView(f).setNegativeButton("Cancel",null).setPositiveButton("OK",null).create();activeDialog=dialog;dialog.setOnDismissListener{f.text.clear();if(activeDialog===dialog)activeDialog=null};dialog.show();if(secret)dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.getButton(-1).setOnClickListener{safe{val value=f.text.toString();action(value);dialog.dismiss()}}
 }
 private fun choose(label:String,items:List<String>,action:(Int)->Unit){IconMenu.show(this,label,items){i->safe{action(i)}}}
 private fun jump(){ask("Go to page (1–${requireDoc().numberOfPages})",(page+1).toString()){val n=it.toInt();require(n in 1..requireDoc().numberOfPages);go(n-1)}}
 private fun find(){require(redactions.isEmpty()){"Clear or export pending redaction marks before searching"};require(requireDoc().currentAccessPermission.canExtractContent()){"PDF permissions restrict text extraction"};ask("Find selectable text"){q->require(q.isNotBlank());val d=requireDoc();val matches=(0 until d.numberOfPages).filter{i->PDFTextStripper().apply{startPage=i+1;endPage=i+1}.getText(d).contains(q,true)};if(matches.isEmpty())notice("No matching selectable text. Scanned images need OCR.")else choose("Matches",matches.map{"Page ${it+1}"}){go(matches[it])}}}

 private fun redactionMenu(){
  choose("Redaction",listOf("Mark sensitive areas","Export redacted copy","Remove marks on this page","Clear all marks")){i->when(i){
   0->{requireEdit();require(requireDoc().numberOfPages<=150){"Redaction supports up to 150 pages"};begin("redact","Drag a rectangle around each sensitive region. Navigate pages to mark more. Tap Edit or Save to export; the original remains unchanged.")}
   1->redactionExport()
   2->{redactions.remove(page);currentMode="";render()}
   3->{AlertDialog.Builder(this).setMessage("Clear all pending redaction marks? No original content is changed.").setPositiveButton("Clear"){_,_->redactions.clear();currentMode="";render()}.setNegativeButton("Cancel",null).show()}
  }}
 }
 private fun redactionExport(){
  require(redactions.isNotEmpty()){"Mark at least one sensitive area first"}
  currentMode="";points.clear();render()
  AlertDialog.Builder(this).setTitle("Burn redactions into a new PDF").setMessage("All pages will become images. Marked pixels are permanently covered in the exported copy; selectable text, links, forms, signatures, layers and attachments are not carried over. Check every sensitive area in the preview. The source and its existing copies are not changed.").setPositiveButton("Export copy"){_,_->safe{queueAdvanced(PdfAdvanced.Job("redact",masks=redactions.mapValues{it.value.toList()},quality=94),"JC-Redacted.pdf","application/pdf")}}.setNegativeButton("Cancel",null).show()
 }
 private fun conversionMenu(){
  require(redactions.isEmpty()){"Export or clear redaction marks before other conversions"}
  choose("Convert / export",listOf("Extract all selectable text","Extract current page text","All pages as PNG ZIP","All pages as JPEG ZIP","Compress as image-only PDF")){i->when(i){
   0->queueAdvanced(PdfAdvanced.Job("text"),"JC-Extracted.txt","text/plain")
   1->queueAdvanced(PdfAdvanced.Job("pageText",page=page),"JC-Page-${page+1}.txt","text/plain")
   2->queueAdvanced(PdfAdvanced.Job("pngzip"),"JC-Pages-PNG.zip","application/zip")
   3->queueAdvanced(PdfAdvanced.Job("jpgzip"),"JC-Pages-JPEG.zip","application/zip")
   4->AlertDialog.Builder(this).setTitle("Image-only compression").setMessage("Creates a separate raster PDF without selectable text, forms or links. Smaller size is not guaranteed.").setPositiveButton("Continue"){_,_->safe{choose("Image quality",listOf("Small (55%)","Balanced (75%)","High (90%)")){q->queueAdvanced(PdfAdvanced.Job("compress",quality=listOf(55,75,90)[q]),"JC-Compressed.pdf","application/pdf")}}}.setNegativeButton("Cancel",null).show()
  }}
 }
 private fun queueAdvanced(job:PdfAdvanced.Job,name:String,mime:String){
  val d=requireDoc();require(d.currentAccessPermission.canExtractContent()){"PDF permissions restrict export"}
  val raster=job.kind in setOf("redact","compress")
  if(!raster)require(!sourceProtected&&newPassword==null){"Plain text or image export is unavailable for protected PDFs"}
  if(raster)require(d.numberOfPages<=150){"Raster export supports up to 150 pages"}
  fun launch(pass:String?){advancedJob=job.copy(password=pass);output(7,mime,name)}
  if(raster&&sourceProtected&&newPassword==null)ask("Password for exported copy","",true){require(it.length>=8){"Use at least eight characters"};launch(it)}
  else launch(if(raster)newPassword else null)
 }
 private fun runAdvanced(uri:Uri){
  val job=advancedJob?:return;advancedJob=null
  val d=requireDoc();require(!exporting){"Export already running"};exporting=true
  val progress=ProgressDialog(this).apply{setMessage("Exporting PDF locally…");setCancelable(false);show()};exportDialog=progress
  Thread{
   var failure:String?=null;var file:File?=null
   try{file=File.createTempFile("jc-pdf-stage5-",".tmp",cacheDir);PdfAdvanced.write(d,job,file);require(file.length() in 1..100_000_000){"Export size limit exceeded"};contentResolver.openOutputStream(uri,"wt")!!.use{out->file.inputStream().use{it.copyTo(out)}}}
   catch(e:Exception){failure=e.message?:"Export failed"}catch(_:OutOfMemoryError){failure="Not enough memory to export this document"}
   finally{file?.delete();runOnUiThread{exporting=false;if(destroyed){runCatching{d.close()}}else{exportDialog=null;progress.dismiss();if(failure!=null)notice("Export failed: $failure")else notice(if(job.kind=="redact")"Redacted copy saved. Open the exported file and verify every region before sharing. Pending marks remain in this working session."else "Export saved.")}}}
  }.start()
 }
 private fun recognizePage(){
  val d=requireDoc();require(redactions.isEmpty()){"Clear or export redaction marks before OCR"};require(!sourceProtected&&newPassword==null&&d.currentAccessPermission.canExtractContent()){"OCR export unavailable for protected PDFs"}
  val source=requireNotNull(bmp).copy(Bitmap.Config.ARGB_8888,false)?:error("Cannot prepare page")
  val client=try{com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)}catch(e:Exception){source.recycle();throw e}
  val progress=ProgressDialog(this).apply{setMessage("Recognizing page locally…");setCancelable(false);show()}
  try{client.process(com.google.mlkit.vision.common.InputImage.fromBitmap(source,0))
   .addOnSuccessListener{result->if(!isFinishing&&!isDestroyed){val editor=EditText(this).apply{setText(result.text);minLines=5;maxLines=12;setSingleLine(false);gravity=Gravity.TOP};val dlg=AlertDialog.Builder(this).setTitle("Recognized page text").setView(editor).setNegativeButton("Close",null).setNeutralButton("Copy"){_,_->(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Recognized PDF page",editor.text.toString()));Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show()}.setPositiveButton("Save TXT"){_,_->safe{queueAdvanced(PdfAdvanced.Job("ocrText",text=editor.text.toString()),"JC-OCR-Page.txt","text/plain")}}.create();dlg.show()}}
   .addOnFailureListener{if(!isFinishing&&!isDestroyed)notice("OCR failed: ${it.message?:"Try a clearer page"}")}
   .addOnCompleteListener{client.close();source.recycle();if(!isDestroyed)progress.dismiss()}
  }catch(e:Exception){client.close();source.recycle();progress.dismiss();throw e}
 }
 private fun pageMenu(){
  require(redactions.isEmpty()){"Export or clear redaction marks before changing pages"}
  choose("Organize pages",listOf("Rotate current page","Move current page","Delete current page","Merge another PDF","Extract / split page range","Images to PDF","Export current page as PNG","Split every page to ZIP","Insert blank page after current","Crop visible page")){i->
   val d=requireDoc()
   when(i){
    0->{requireEdit();rememberEdit();val p=d.getPage(page);p.rotation=(p.rotation+90)%360;dirty=true;render()}
    1->{requireEdit();ask("Move page to position (1–${d.numberOfPages})",(page+1).toString()){val dest=it.toInt()-1;require(dest in 0 until d.numberOfPages);if(dest!=page){rememberEdit();val current=d.getPage(page);d.pages.remove(current);if(dest==d.numberOfPages)d.pages.add(current)else d.pages.insertBefore(current,d.getPage(dest));page=dest;dirty=true;render()}}}
    2->{requireEdit();require(d.numberOfPages>1){"Keep at least one page"};AlertDialog.Builder(this).setMessage("Delete page ${page+1} from the working copy?").setPositiveButton("Delete"){_,_->safe{rememberEdit();d.removePage(page);dirty=true;go(page)}}.setNegativeButton("Cancel",null).show()}
    3->{requireEdit();pick(2,"application/pdf")}
    4->{require(d.currentAccessPermission.canExtractContent()){"The PDF permissions restrict extraction"};ask("Extract page range (e.g. 2-5)","${page+1}-${page+1}"){val values=it.split("-");require(values.size==2);val from=values[0].trim().toInt(); val to=values[1].trim().toInt();require(from in 1..d.numberOfPages&&to in from..d.numberOfPages);exportRange=(from-1) to (to-1);requestExport("JC-Pages.pdf")}}
    5->confirmDiscard{pick(3,"image/*",true)}
    6->{require(!sourceProtected&&newPassword==null&&d.currentAccessPermission.canExtractContent()){"Plain image export unavailable for protected PDFs"};exportImage=true;output(5,"image/png","Page-${page+1}.png")}
    7->{require(d.currentAccessPermission.canExtractContent()){"The PDF permissions restrict extraction"};if(sourceProtected&&newPassword==null){ask("Password for every exported PDF","",true){require(it.length>=8){"Use at least eight characters"};newPassword=it;output(6,"application/zip","JC-Split-Pages.zip")}}else output(6,"application/zip","JC-Split-Pages.zip")}
    8->{requireEdit();require(d.numberOfPages<500){"Maximum 500 pages"};rememberEdit();val b=d.getPage(page).cropBox;val blank=PDPage(PDRectangle(b.width,b.height));if(page==d.numberOfPages-1)d.addPage(blank)else d.pages.insertAfter(blank,d.getPage(page));dirty=true;go(page+1)}
    9->{requireEdit();checkEditablePage();begin("crop","Drag the area to keep. Cropping hides content; it does not remove hidden data. Use redaction for sensitive information.")}
   }
  }
 }
 private fun editMenu(){
  if(currentMode.isNotBlank()){currentMode="";points.clear();render();if(redactions.isNotEmpty())redactionMenu();return}
  if(redactions.isNotEmpty()){redactionMenu();return}
  choose("Edit PDF",listOf("Add text","Highlight area","Draw / sign","Fill form field","Password protection","Underline","Rectangle","Line","Ink / text options","Redact sensitive areas","Watermark","Add page numbers","Add text note","Manage page notes")){i->
   when(i){
    0->{requireEdit();checkEditablePage();ask("Text to add"){require(it.isNotBlank()&&it.length<=500);pendingText=it;begin("text","Tap where the text should appear.")}}
    1->{requireEdit();checkEditablePage();begin("highlight","Drag across the area to highlight.")}
    2->{requireEdit();checkEditablePage();begin("ink","Draw directly on the document. Each stroke is added to the working copy.")}
    3->{require(requireDoc().currentAccessPermission.canFillInForm()){"The PDF permissions restrict form filling"};val fields=requireDoc().documentCatalog.acroForm?.fieldTree?.toList().orEmpty().filter{!it.isReadOnly};if(fields.isEmpty())notice("No editable AcroForm fields.")else choose("Form fields",fields.map{it.fullyQualifiedName}){val f=fields[it];ask(f.fullyQualifiedName,f.valueAsString){value->rememberEdit();f.setValue(value);dirty=true;render()}}}
    4->{requireEdit();ask("Password for exported PDF","",true){require(it.length>=8){"Use at least eight characters"};newPassword=it;clearHistory();notice("Password protection will be applied to the next saved copy.")}}
    5,6,7->{requireEdit();checkEditablePage();val mode=listOf("underline","rectangle","line")[i-5];begin(mode,"Drag on the document. Tap Edit when finished.")}
    8->{choose("Ink and text",listOf("Blue","Black","Red","Green","Thin (1 pt)","Medium (2 pt)","Thick (4 pt)","Text size 10","Text size 14","Text size 18")){j->when(j){0->inkColor=Color.rgb(15,41,100);1->inkColor=Color.BLACK;2->inkColor=Color.RED;3->inkColor=Color.rgb(0,120,50);4->inkWidth=1f;5->inkWidth=2f;6->inkWidth=4f;7->textSize=10f;8->textSize=14f;9->textSize=18f}}}
    9->{requireEdit();require(requireDoc().currentAccessPermission.canExtractContent()){"PDF permissions restrict redaction export"};redactionMenu()}
    10->{requireEdit();ask("Watermark text"){value->require(value.isNotBlank()&&value.length<=120);choose("Apply watermark",listOf("Current page","All pages")){choice->rememberEdit();val d=requireDoc();PdfAdvanced.stamp(d,if(choice==0)listOf(page)else (0 until d.numberOfPages).toList(),{value},true);dirty=true;render()}}}
    11->{requireEdit();rememberEdit();val d=requireDoc();PdfAdvanced.stamp(d,(0 until d.numberOfPages).toList(),{i->"${i+1} / ${d.numberOfPages}"},false);dirty=true;render()}
    12->{requireEdit();checkEditablePage();ask("Text note"){value->require(value.isNotBlank()&&value.length<=1000);pendingText=value;begin("note","Tap where the PDF text note should appear.")}}
    13->{val p=requireDoc().getPage(page);val notes=p.annotations.filterIsInstance<com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText>();if(notes.isEmpty())notice("No text notes on this page.")else choose("Page notes",notes.map{it.contents?.take(90)?:"Text note"}){j->val note=notes[j];choose(note.contents?.take(120)?:"Text note",listOf("Edit text","Delete note")){choice->requireEdit();if(choice==0)ask("Edit note",note.contents?:""){v->require(v.isNotBlank()&&v.length<=1000);rememberEdit();note.contents=v;dirty=true;render()}else AlertDialog.Builder(this).setMessage("Delete this note from the working copy?").setPositiveButton("Delete"){_,_->safe{rememberEdit();p.annotations=p.annotations.filter{it.cosObject!==note.cosObject};dirty=true;render()}}.setNegativeButton("Cancel",null).show()}}}

   }
  }
 }
 private fun checkEditablePage(){val p=requireDoc().getPage(page);require(p.rotation%360==0){"Rotate this page upright before adding marks"}}
 private fun begin(mode:String,hint:String){currentMode=mode;info.text="$title · $mode mode (tap Edit to finish)";notice(hint)}
 private fun mark(path:List<Pair<Float,Float>>){
  val mode=currentMode;if(mode.isBlank()||path.isEmpty())return
  requireEdit();val d=requireDoc();val p=d.getPage(page);val box=p.cropBox
  if(mode=="redact"){val region=PdfMask.from(path.first(),path.last())?:return;require(redactions.values.sumOf{it.size}<500){"Maximum 500 redaction regions"};redactions.getOrPut(page){mutableListOf()}.add(region);render();return}
  if(mode=="crop"){val region=PdfMask.from(path.first(),path.last())?:return;rememberEdit();PdfAdvanced.crop(p,region);dirty=true;currentMode="";render();return}
  if(mode=="note"){rememberEdit();val note=com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText();val point=path.first();note.contents=pendingText;note.rectangle=PDRectangle(box.lowerLeftX+point.first*box.width,box.lowerLeftY+(1-point.second)*box.height,20f,20f);note.isPrinted=true;p.annotations.add(note);dirty=true;currentMode="";render();return}
  rememberEdit()
  fun x(v:Float)=box.lowerLeftX+v*box.width
  fun y(v:Float)=box.lowerLeftY+(1-v)*box.height
  PDPageContentStream(d,p,PDPageContentStream.AppendMode.APPEND,true,true).use{cs->
   when(mode){
    "text"->{cs.beginText();cs.setFont(PDType1Font.HELVETICA,textSize);cs.setNonStrokingColor(Color.red(inkColor),Color.green(inkColor),Color.blue(inkColor));cs.newLineAtOffset(x(path.first().first),y(path.first().second));cs.showText(pendingText);cs.endText()}
    "highlight"->{val first=path.first();val last=path.last();val state=com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState();state.nonStrokingAlphaConstant=0.3f;cs.setGraphicsStateParameters(state);cs.setNonStrokingColor(255,230,0);cs.addRect(minOf(x(first.first),x(last.first)),minOf(y(first.second),y(last.second)),kotlin.math.abs(x(first.first)-x(last.first)),kotlin.math.abs(y(first.second)-y(last.second)));cs.fill()}
    "ink"->{cs.setStrokingColor(Color.red(inkColor),Color.green(inkColor),Color.blue(inkColor));cs.setLineWidth(inkWidth);cs.moveTo(x(path.first().first),y(path.first().second));path.drop(1).forEach{cs.lineTo(x(it.first),y(it.second))};cs.stroke()}
    "underline","line","rectangle"->{val a=path.first();val b=path.last();cs.setStrokingColor(Color.red(inkColor),Color.green(inkColor),Color.blue(inkColor));cs.setLineWidth(inkWidth);if(mode=="rectangle"){cs.addRect(minOf(x(a.first),x(b.first)),minOf(y(a.second),y(b.second)),kotlin.math.abs(x(a.first)-x(b.first)),kotlin.math.abs(y(a.second)-y(b.second)))}else{cs.moveTo(x(a.first),y(a.second));cs.lineTo(x(b.first),if(mode=="underline")y(a.second)else y(b.second))};cs.stroke()}
   }
  }
  dirty=true;if(mode!="ink")currentMode="";render()
 }
 private inner class PageImage:View(this@PdfActivity){
  var bitmap:Bitmap?=null;private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){val b=bitmap;if(b!=null)setMeasuredDimension(b.width,b.height)else super.onMeasure(widthMeasureSpec,heightMeasureSpec)}
  override fun onDraw(c:Canvas){bitmap?.let{c.drawBitmap(it,0f,0f,null)};paint.style=Paint.Style.FILL;paint.color=Color.BLACK;redactions[page].orEmpty().forEach{m->c.drawRect(m.left*width,m.top*height,m.right*width,m.bottom*height,paint)};if(points.size>1){paint.color=if(currentMode=="highlight")Color.argb(100,255,230,0)else if(currentMode=="redact")Color.BLACK else inkColor;paint.strokeWidth=dp(inkWidth.toInt().coerceAtLeast(1)).toFloat();if(currentMode in setOf("highlight","redact","crop","rectangle")){val a=points.first();val b=points.last();c.drawRect(minOf(a.first,b.first)*width,minOf(a.second,b.second)*height,maxOf(a.first,b.first)*width,maxOf(a.second,b.second)*height,paint)}else points.zipWithNext().forEach{(a,b)->c.drawLine(a.first*width,a.second*height,b.first*width,b.second*height,paint)}}}
  override fun onTouchEvent(e:android.view.MotionEvent):Boolean{
   if(currentMode.isBlank())return false
   val point=(e.x/width).coerceIn(0f,1f) to (e.y/height).coerceIn(0f,1f)
   when(e.actionMasked){MotionEvent.ACTION_DOWN->{parent.requestDisallowInterceptTouchEvent(true);points.clear();points.add(point)};MotionEvent.ACTION_MOVE->{if(points.size<2000)points.add(point);invalidate()};MotionEvent.ACTION_UP->{points.add(point);val copy=points.toList();points.clear();parent.requestDisallowInterceptTouchEvent(false);safe{mark(copy)};invalidate()};MotionEvent.ACTION_CANCEL->{points.clear();parent.requestDisallowInterceptTouchEvent(false);invalidate()}}
   return true
  }
 }
 private fun saveCopy(){if(redactions.isNotEmpty()){redactionExport();return};exportRange=null;requestExport("JC-Edited.pdf")}
 private fun requestExport(name:String){
  if(sourceProtected&&newPassword==null){ask("Protect exported PDF — enter password","",true){require(it.length>=8){"Use at least eight characters"};newPassword=it;output(4,"application/pdf",name)}}else output(4,"application/pdf",name)
 }
 private fun writePdf(uri:Uri){
  val d=requireDoc();val range=exportRange
  val outDoc=if(range==null)d else PDDocument().also{copy->for(i in range.first..range.second)copy.importPage(d.getPage(i))}
  try{
   newPassword?.let{pass->val policy=StandardProtectionPolicy(java.util.UUID.randomUUID().toString(),pass,AccessPermission());policy.encryptionKeyLength=256;policy.isPreferAES=true;outDoc.protect(policy);clearHistory()}
   val file=File.createTempFile("pdf-export-",".pdf",cacheDir)
   try{outDoc.save(file);contentResolver.openOutputStream(uri,"wt")!!.use{out->file.inputStream().use{it.copyTo(out)}};Toast.makeText(this,"PDF copy saved",Toast.LENGTH_SHORT).show()}finally{file.delete()}
   if(range==null){dirty=false;info.text=title+" · Copy saved"}
  }finally{if(outDoc!==d)outDoc.close();exportRange=null}
 }
 private fun splitPages(uri:Uri){
  val d=requireDoc();val temp=File.createTempFile("pdf-split-",".zip",cacheDir)
  try{
   java.util.zip.ZipOutputStream(temp.outputStream()).use{zip->
    for(i in 0 until d.numberOfPages)PDDocument().use{one->
     one.importPage(d.getPage(i))
     newPassword?.let{pass->val policy=StandardProtectionPolicy(java.util.UUID.randomUUID().toString(),pass,AccessPermission());policy.encryptionKeyLength=256;policy.isPreferAES=true;one.protect(policy)}
     val bytes=ByteArrayOutputStream().also{one.save(it)}.toByteArray()
     zip.putNextEntry(java.util.zip.ZipEntry("Page-${i+1}.pdf"));zip.write(bytes);zip.closeEntry()
    }
   }
   contentResolver.openOutputStream(uri,"wt")!!.use{out->temp.inputStream().use{it.copyTo(out)}}
   Toast.makeText(this,"Split pages saved",Toast.LENGTH_SHORT).show()
  }finally{temp.delete()}
 }
 private fun images(uris:List<Uri>){
  require(uris.isNotEmpty()&&uris.size<=100){"Select 1–100 images"}
  val result=PDDocument()
  try{uris.forEach{u->val image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,u)){decoder,info,_->decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE;val max=maxOf(info.size.width,info.size.height);if(max>2500)decoder.setTargetSampleSize((max+2499)/2500)}
   try{val w=595f;val h=(w*image.height/image.width).coerceIn(1f,1400f);val p=PDPage(PDRectangle(w,h));result.addPage(p);val pdfImage=LosslessFactory.createFromImage(result,image);PDPageContentStream(result,p).use{cs->val scale=minOf(w/image.width,h/image.height);cs.drawImage(pdfImage,(w-image.width*scale)/2,(h-image.height*scale)/2,image.width*scale,image.height*scale)}}finally{image.recycle()}
  };doc?.close();doc=result;clearHistory();redactions.clear();currentMode="";page=0;zoom=1f;dirty=true;sourceProtected=false;newPassword=null;title="Images.pdf";home()}catch(e:Exception){result.close();throw e}
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK){if(requestCode==7)advancedJob=null;return};safe{
  val uri=data?.data
  when(requestCode){
   1->open(requireNotNull(uri))
   2->{val d=requireDoc();val merged=load(requireNotNull(uri));merged.use{require(!it.isEncrypted&&it.currentAccessPermission.canExtractContent()){"Open and authorize the protected source PDF separately first"};require(d.numberOfPages+it.numberOfPages<=500){"Maximum 500 pages"};rememberEdit();PDFMergerUtility().appendDocument(d,it)};dirty=true;render()}
   3->{val clips=data?.clipData;val uris=if(clips!=null)(0 until clips.itemCount).map{clips.getItemAt(it).uri}else listOf(requireNotNull(uri));images(uris)}
   4->writePdf(requireNotNull(uri))
   5->{if(exportImage)contentResolver.openOutputStream(requireNotNull(uri),"wt")!!.use{out->require(requireNotNull(bmp).compress(Bitmap.CompressFormat.PNG,100,out))};exportImage=false}
   6->splitPages(requireNotNull(uri))
   7->runAdvanced(requireNotNull(uri))
  }
 }}
 override fun onBackPressed(){if(!exporting)confirmDiscard{super.onBackPressed()}}
 override fun onDestroy(){destroyed=true;activeDialog?.dismiss();exportDialog?.dismiss();bmp?.recycle();if(!exporting)doc?.close();super.onDestroy()}
}

class PdfWorkspaceActivity:PdfActivity(){override val internalEntry=true}
