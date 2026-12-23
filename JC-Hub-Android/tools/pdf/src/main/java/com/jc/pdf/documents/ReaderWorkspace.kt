package com.jc.pdf.documents
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.widget.*

/** Dedicated reader surfaces; no modifications to source EPUB/CBZ. */
class ReaderWorkspace(private val a:DocumentActivity){
 fun book(bytes:ByteArray){
  val book=ReaderCodec.epub(bytes)
  var index=a.readPosition("epub").coerceIn(book.chapters.indices)
  var font=18
  a.showOtherPage(book.title);val root=a.content()
  val status=a.label("",13);root.addView(status)
  val heading=a.label("",20).apply{setTypeface(null,android.graphics.Typeface.BOLD)}
  val body=a.label("",font).apply{setTextIsSelectable(true);setLineSpacing(a.dp(3).toFloat(),1.12f);setPadding(a.dp(10),a.dp(10),a.dp(10),a.dp(20))}
  val pane=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;addView(heading);addView(body)}
  val scroll=ScrollView(a).apply{addView(pane)};root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  fun refresh(){val c=book.chapters[index];status.text="Chapter ${index+1} of ${book.chapters.size} · Text reader";heading.text=c.title;body.text=c.text.ifBlank{"No readable text in this chapter."};body.textSize=font.toFloat();scroll.scrollTo(0,0);a.storeReadPosition("epub",index)}
  a.row(root,"‹" to {if(index>0){index--;refresh()}},"Contents" to {AlertDialog.Builder(a).setTitle("Chapters").setItems(book.chapters.map{it.title}.toTypedArray()){_,i->index=i;refresh()}.show()},"›" to {if(index<book.chapters.lastIndex){index++;refresh()}})
  a.row(root,"A−" to {font=(font-2).coerceAtLeast(12);body.textSize=font.toFloat()},"A+" to {font=(font+2).coerceAtMost(32);body.textSize=font.toFloat()},"Save TXT" to {a.saveBytes(book.chapters[index].text.toByteArray(),a.currentName().substringBeforeLast('.')+"-chapter-${index+1}.txt","text/plain",false)})
  refresh()
 }
 fun comic(bytes:ByteArray){
  val pages=ReaderCodec.comic(bytes)
  var index=a.readPosition("comic").coerceIn(pages.indices);var bitmap:Bitmap?=null
  a.showOtherPage(a.currentName());val root=a.content();val status=a.label("",13);root.addView(status)
  val view=ImageView(a).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setBackgroundColor(android.graphics.Color.BLACK)}
  root.addView(view,LinearLayout.LayoutParams(-1,0,1f))
  fun show(target:Int){
   val b=pages[target].second;val options=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(b,0,b.size,options)
   require(options.outWidth>0&&options.outHeight>0){"Damaged comic page"}
   var sample=1;while(maxOf(options.outWidth,options.outHeight)/sample>3072)sample*=2
   val next=BitmapFactory.decodeByteArray(b,0,b.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Unable to decode comic page")
   view.setImageBitmap(next);bitmap?.recycle();bitmap=next;index=target;status.text="Page ${index+1} of ${pages.size} · ${pages[index].first.substringAfterLast('/')}";a.storeReadPosition("comic",index)
  }
  a.row(root,"‹" to {if(index>0)show(index-1)},"Pages" to {a.ask("Page number",(index+1).toString()){val target=it.toInt()-1;require(target in pages.indices){"Page out of range"};show(target)}},"›" to {if(index<pages.lastIndex)show(index+1)})
  a.setDispose{view.setImageDrawable(null);bitmap?.recycle();bitmap=null};show(index)
 }
}
