package com.jc.pdf.documents
import android.app.AlertDialog
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.view.*
import android.widget.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.*
/** File-backed private page session. Capture and import never overwrite source images. */
class ScanWorkspace(private val a:DocumentActivity, val session:String=java.util.UUID.randomUUID().toString()){
 private val dir=File(a.cacheDir,"scan-"+session).apply{require(session.matches(Regex("[a-f0-9-]{36}")));mkdirs()}
 private val pages=mutableListOf<File>();var current=0;private var preview:Bitmap?=null
 init{val index=File(dir,"order.txt");if(index.isFile)index.readLines().take(20).forEach{n->if(n.matches(Regex("[a-f0-9-]{36}\\.jpg")))File(dir,n).takeIf{it.isFile}?.let(pages::add)}}
 private fun index(){val file=android.util.AtomicFile(File(dir,"order.txt"));val out=file.startWrite();try{out.write(pages.joinToString("\n"){it.name}.toByteArray());file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e}}
 fun add(bytes:ByteArray){require(pages.size<20){"Maximum 20 scan pages"};val b=decode(bytes,2400);try{val f=File(dir,java.util.UUID.randomUUID().toString()+".jpg");write(f,b);pages.add(f);index();current=pages.lastIndex;a.markDirty()}finally{b.recycle()}}
 private fun decode(bytes:ByteArray,max:Int):Bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))){decoder,info,_->val s=info.size;val factor=minOf(1f,max.toFloat()/maxOf(s.width,s.height));decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE;decoder.setTargetSize((s.width*factor).toInt().coerceAtLeast(1),(s.height*factor).toInt().coerceAtLeast(1))}
 private fun get():Bitmap=BitmapFactory.decodeFile(pages[current].absolutePath)?:error("Cannot load scan page")
 private fun write(f:File,b:Bitmap){val atomic=android.util.AtomicFile(f);val out=atomic.startWrite();try{require(b.compress(Bitmap.CompressFormat.JPEG,92,out));atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}}
 private fun update(transform:(Bitmap)->Bitmap){val old=get();try{val n=transform(old);try{write(pages[current],n);a.markDirty()}finally{if(n!==old)n.recycle()}}finally{old.recycle()};render()}
 fun render(){
  preview?.recycle();preview=null
  a.showOtherPage("Document scanner");val r=a.content()
  a.row(r,"Camera" to {a.captureScan()},"Import pages" to {a.pickScanImages()})
  if(pages.isEmpty()){r.addView(a.label("Capture or import up to 20 pages.",16));return}
  a.row(r,"‹ Page" to {current=(current-1).coerceAtLeast(0);render()},"${current+1} / ${pages.size}" to {AlertDialog.Builder(a).setItems(pages.indices.map{"Page ${it+1}"}.toTypedArray()){_,i->current=i;render()}.show()},"Page ›" to {current=(current+1).coerceAtMost(pages.lastIndex);render()})
  preview=get();r.addView(ImageView(a).apply{setImageBitmap(preview);scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(Color.BLACK)},LinearLayout.LayoutParams(-1,0,1f))
  a.row(r,"Rotate" to {update{b->Bitmap.createBitmap(b,0,0,b.width,b.height,Matrix().apply{postRotate(90f)},true)}},"Corners" to {crop()},"Filter" to {filter()})
  a.row(r,"Move left" to {if(current>0){java.util.Collections.swap(pages,current,current-1);current--;index();a.markDirty();render()}},"Remove" to {AlertDialog.Builder(a).setMessage("Remove this scan page?").setPositiveButton("Remove"){_,_->a.safe{pages.removeAt(current).delete();index();current=current.coerceAtMost((pages.size-1).coerceAtLeast(0));a.markDirty();render()}}.setNegativeButton("Cancel",null).show()},"Move right" to {if(current<pages.lastIndex){java.util.Collections.swap(pages,current,current+1);current++;index();a.markDirty();render()}})
  a.row(r,"Read text" to {OcrWorkspace.recognize(a,requireNotNull(preview)){OcrWorkspace.review(a,it,"Scan-page-${current+1}.txt")}},"Save PDF" to {exportPdf()})
 }
 private fun filter(){AlertDialog.Builder(a).setTitle("Page filter").setItems(arrayOf("Grayscale","High contrast B&W")){_,i->a.safe{update{b->val out=Bitmap.createBitmap(b.width,b.height,Bitmap.Config.ARGB_8888);val m=ColorMatrix().apply{setSaturation(0f)};if(i==1)m.postConcat(ColorMatrix(floatArrayOf(2.2f,0f,0f,0f,-145f,0f,2.2f,0f,0f,-145f,0f,0f,2.2f,0f,-145f,0f,0f,0f,1f,0f)));Canvas(out).drawBitmap(b,0f,0f,Paint().apply{colorFilter=ColorMatrixColorFilter(m)});out}}}.show()}
 private fun crop(){
  val photo=get();val crop=CornerView(a,photo)
  val d=AlertDialog.Builder(a).setTitle("Drag four corners").setView(crop).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create()
  d.setOnDismissListener{photo.recycle()};d.show();d.getButton(-1).setOnClickListener{a.safe{
   val p=crop.points.toList();require(ScanGeometry.valid(p)){"Corners must form a non-crossing rectangle"}
   update{b->val (w,h)=ScanGeometry.outputSize(p,b.width,b.height);val src=p.flatMap{listOf(it.x*b.width,it.y*b.height)}.toFloatArray();val dst=floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat());val m=Matrix();require(m.setPolyToPoly(src,0,dst,0,4));Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also{Canvas(it).apply{drawColor(Color.WHITE);drawBitmap(b,m,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))}}};d.dismiss()
  }}
 }
 private fun exportPdf(){
  val doc=PdfDocument();val out=ByteArrayOutputStream()
  try{pages.forEachIndexed{i,f->val b=BitmapFactory.decodeFile(f.absolutePath)?:error("Scan page missing");try{val portrait=b.height>=b.width;val w=if(portrait)595 else 842;val h=if(portrait)842 else 595;val p=doc.startPage(PdfDocument.PageInfo.Builder(w,h,i+1).create());val factor=minOf((w-32f)/b.width,(h-32f)/b.height);val bw=b.width*factor;val bh=b.height*factor;p.canvas.drawColor(Color.WHITE);p.canvas.drawBitmap(b,null,RectF((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),Paint(Paint.FILTER_BITMAP_FLAG));doc.finishPage(p)}finally{b.recycle()}};doc.writeTo(out);a.saveBytes(out.toByteArray(),"JC-Scan.pdf","application/pdf")}finally{doc.close()}
 }
 fun dispose(remove:Boolean=true){preview?.recycle();preview=null;if(remove)dir.deleteRecursively()}
 private class CornerView(context:android.content.Context,private val bmp:Bitmap):View(context){
  val points=mutableListOf(ScanGeometry.Point(.04f,.04f),ScanGeometry.Point(.96f,.04f),ScanGeometry.Point(.96f,.96f),ScanGeometry.Point(.04f,.96f));private val bounds=RectF();private var picked=-1;private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onMeasure(w:Int,h:Int){setMeasuredDimension(MeasureSpec.getSize(w),(context.resources.displayMetrics.heightPixels*.45).toInt())}
  override fun onDraw(c:Canvas){val scale=minOf(width.toFloat()/bmp.width,height.toFloat()/bmp.height);val w=bmp.width*scale;val h=bmp.height*scale;bounds.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2);c.drawBitmap(bmp,null,bounds,paint);paint.color=Color.CYAN;paint.strokeWidth=3f;paint.style=Paint.Style.STROKE;val path=Path();points.forEachIndexed{i,p->val x=bounds.left+p.x*bounds.width();val y=bounds.top+p.y*bounds.height();if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};path.close();c.drawPath(path,paint);paint.style=Paint.Style.FILL;points.forEach{c.drawCircle(bounds.left+it.x*bounds.width(),bounds.top+it.y*bounds.height(),13f,paint)}}
  override fun onTouchEvent(e:MotionEvent):Boolean{if(bounds.width()<=0)return false;val x=((e.x-bounds.left)/bounds.width()).coerceIn(0f,1f);val y=((e.y-bounds.top)/bounds.height()).coerceIn(0f,1f)
   when(e.actionMasked){MotionEvent.ACTION_DOWN->{picked=points.indices.minByOrNull{hypot(points[it].x-x,points[it].y-y)}?:-1;parent.requestDisallowInterceptTouchEvent(true)};MotionEvent.ACTION_MOVE->{if(picked>=0){points[picked]=ScanGeometry.Point(x,y);invalidate()}};MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{picked=-1;parent.requestDisallowInterceptTouchEvent(false)}};return true}
 }
}
