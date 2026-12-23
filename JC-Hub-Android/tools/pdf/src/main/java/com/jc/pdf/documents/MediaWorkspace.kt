package com.jc.pdf.documents
import android.app.AlertDialog
import android.graphics.*
import android.widget.*
import android.view.Gravity
import java.io.ByteArrayOutputStream
class MediaWorkspace(private val a:DocumentActivity){
 fun image(bytes:ByteArray){
  val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
  require(bounds.outWidth>0&&bounds.outHeight>0){"Unsupported or damaged image"}
  var sample=1;while(maxOf(bounds.outWidth,bounds.outHeight)/sample>4096)sample*=2
  var bmp=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Cannot decode image")
  var previous:Bitmap?=null
  a.showOtherPage(a.currentName());val root=a.content();val status=a.label("",13);root.addView(status)
  val view=ImageView(a).apply{adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(Color.BLACK)}
  root.addView(view,LinearLayout.LayoutParams(-1,0,1f))
  fun refresh(){view.setImageBitmap(bmp);status.text="${bmp.width} × ${bmp.height}"+if(sample>1)" · Downsampled for safe editing" else ""}
  fun change(n:Bitmap){if(n===bmp)return;previous?.recycle();previous=bmp;bmp=n;refresh();a.markDirty()}
  fun transform(matrix:Matrix){change(Bitmap.createBitmap(bmp,0,0,bmp.width,bmp.height,matrix,true))}
  a.row(root,"Rotate" to {transform(Matrix().apply{postRotate(90f)})},"Flip" to {transform(Matrix().apply{postScale(-1f,1f)})},"Crop" to {
   val fields=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};val names=listOf("Left","Top","Right edge","Bottom edge")
   val inputs=listOf(0,0,bmp.width,bmp.height).mapIndexed{i,v->EditText(a).apply{hint=names[i];setText(v.toString());inputType=2;fields.addView(this)}}
   val d=AlertDialog.Builder(a).setTitle("Crop in pixels").setView(fields).setPositiveButton("Apply",null).setNegativeButton("Cancel",null).create();d.show();d.getButton(-1).setOnClickListener{a.safe{val (l,t,r,b)=inputs.map{it.text.toString().toInt()};require(l in 0 until r&&t in 0 until b&&r<=bmp.width&&b<=bmp.height){"Crop outside image"};change(Bitmap.createBitmap(bmp,l,t,r-l,b-t));d.dismiss()}}
  })
  a.row(root,"Adjust" to {
   val controls=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};controls.addView(a.label("Brightness"));val bright=SeekBar(a).apply{max=200;progress=100};controls.addView(bright);controls.addView(a.label("Contrast"));val contrast=SeekBar(a).apply{max=200;progress=100};controls.addView(contrast)
   AlertDialog.Builder(a).setTitle("Image adjustment").setView(controls).setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->a.safe{val c=contrast.progress/100f;val b=bright.progress-100f+128f*(1-c);val m=ColorMatrix(floatArrayOf(c,0f,0f,0f,b,0f,c,0f,0f,b,0f,0f,c,0f,b,0f,0f,0f,1f,0f));val n=Bitmap.createBitmap(bmp.width,bmp.height,Bitmap.Config.ARGB_8888);Canvas(n).drawBitmap(bmp,0f,0f,Paint().apply{colorFilter=ColorMatrixColorFilter(m)});change(n)}}.show()
  },"Undo" to {val old=previous;if(old!=null){previous=bmp;bmp=old;refresh();a.markDirty()}},"Save copy" to {
   val formats=arrayOf("PNG (lossless)","JPEG (90%)","WebP (90%)");AlertDialog.Builder(a).setTitle("Export image").setItems(formats){_,i->a.safe{val fmt=listOf(Bitmap.CompressFormat.PNG,Bitmap.CompressFormat.JPEG,Bitmap.CompressFormat.WEBP)[i];val ext=listOf("png","jpg","webp")[i];val type=listOf("image/png","image/jpeg","image/webp")[i];val out=ByteArrayOutputStream();require(bmp.compress(fmt,90,out));a.saveBytes(out.toByteArray(),a.currentName().substringBeforeLast('.')+"-edited."+ext,type)}}.show()
  });a.row(root,"Recognize text" to {OcrWorkspace.recognize(a,bmp){OcrWorkspace.review(a,it,a.currentName().substringBeforeLast('.')+".txt")}});refresh();a.setDispose{view.setImageDrawable(null);bmp.recycle();previous?.recycle()}
 }
 fun archive(bytes:ByteArray){
  val entries=ArchiveCodec.read(bytes);a.showOtherPage(a.currentName());val root=a.content();root.addView(a.label("${entries.size} files · ZIP",14))
  val list=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};root.addView(ScrollView(a).apply{addView(list)},LinearLayout.LayoutParams(-1,0,1f))
  entries.forEach{(n,b)->val line=LinearLayout(a).apply{gravity=Gravity.CENTER_VERTICAL};line.addView(a.label(n+"\n"+b.size+" bytes",13),LinearLayout.LayoutParams(0,-2,1f));line.addView(a.action("View"){a.safe{val t=runCatching{DocumentEngine.decode(b).text.take(12000)}.getOrElse{DocumentEngine.hex(b,1024)};AlertDialog.Builder(a).setTitle(n).setMessage(t).setPositiveButton("Close",null).show()}},LinearLayout.LayoutParams(a.dp(58),a.dp(48)));line.addView(a.action("Save"){a.saveBytes(b,n.substringAfterLast('/'),"application/octet-stream",false)},LinearLayout.LayoutParams(a.dp(58),a.dp(48)));list.addView(line)}
 }
}
