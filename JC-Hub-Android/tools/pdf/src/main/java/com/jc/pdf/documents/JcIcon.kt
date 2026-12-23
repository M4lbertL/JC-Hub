package com.jc.pdf.documents
import android.graphics.*
import android.graphics.drawable.Drawable
import android.widget.Button
import android.content.Context
/** Original JC icon set; consistent 24-unit geometry and rounded strokes. */
class JcIcon(private val symbol:String,private val color:Int,private val px:Int):Drawable(){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=1.7f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND;this.color=this@JcIcon.color}
 override fun getIntrinsicWidth()=px
 override fun getIntrinsicHeight()=px
 override fun setAlpha(alpha:Int){p.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
 @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
 override fun draw(c:Canvas){
  c.save();c.translate(bounds.left.toFloat(),bounds.top.toFloat());c.scale(bounds.width()/24f,bounds.height()/24f)
  fun line(vararg v:Float){val path=Path();path.moveTo(v[0],v[1]);for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1]);c.drawPath(path,p)}
  fun rect(l:Float,t:Float,r:Float,b:Float,rad:Float=2f){c.drawRoundRect(l,t,r,b,rad,rad,p)}
  fun dot(x:Float,y:Float,r:Float=1f){val style=p.style;p.style=Paint.Style.FILL;c.drawCircle(x,y,r,p);p.style=style}
  fun file(){line(5f,3f,14f,3f,19f,8f,19f,21f,5f,21f,5f,3f);line(14f,3f,14f,8f,19f,8f)}
  fun plus(x:Float,y:Float){line(x-3f,y,x+3f,y);line(x,y-3f,x,y+3f)}
  when(symbol){
   "back"->line(14f,5f,7f,12f,14f,19f)
   "next"->line(10f,5f,17f,12f,10f,19f)
   "menu"->{dot(12f,5f,1.5f);dot(12f,12f,1.5f);dot(12f,19f,1.5f)}
   "book"->{line(12f,6f,4f,3f,2f,4f,2f,19f,4f,18f,12f,21f,20f,18f,22f,19f,22f,4f,20f,3f,12f,6f,12f,21f);line(6f,8f,9f,9f);line(15f,9f,18f,8f)}
   "cloud"->{line(7f,17f,18f,17f);c.drawArc(2f,9f,12f,19f,85f,190f,false,p);c.drawArc(6f,4f,18f,16f,190f,160f,false,p);c.drawArc(14f,8f,23f,17f,270f,180f,false,p)}
   "folder"->{line(2f,7f,2f,20f,22f,20f,22f,9f,12f,9f,9f,5f,2f,5f,2f,7f);line(2f,9f,10f,9f)}
   "new"->{file();plus(12f,14f)}
   "pdf"->{file();line(8f,16f,10f,11f,12f,16f,15f,11f,16f,16f);line(8f,18f,16f,18f)}
   "code"->{file();line(10f,11f,7f,14f,10f,17f);line(14f,11f,17f,14f,14f,17f)}
   "text"->{file();line(8f,12f,16f,12f);line(8f,15f,16f,15f);line(8f,18f,13f,18f)}
   "image"->{rect(3f,4f,21f,20f);c.drawCircle(8f,9f,2f,p);line(4f,18f,10f,12f,14f,16f,17f,13f,20f,17f)}
   "word"->{file();line(8f,12f,10f,17f,12f,13f,14f,17f,16f,12f)}
   "sheet"->{file();rect(8f,11f,16f,18f,0f);line(12f,11f,12f,18f);line(8f,14.5f,16f,14.5f)}
   "slides"->{rect(2f,4f,22f,17f);line(12f,17f,12f,21f);line(8f,21f,16f,21f);line(6f,13f,10f,9f,13f,12f,17f,7f)}
   "select"->{rect(3f,3f,21f,21f);line(7f,12f,10f,15f,17f,8f)}
   "sort"->{line(4f,6f,20f,6f);line(4f,12f,15f,12f);line(4f,18f,10f,18f)}
   "selectAll"->{rect(3f,3f,16f,16f);line(7f,9f,9f,12f,13f,7f);line(8f,21f,21f,21f,21f,8f)}
   "clear"->{line(6f,6f,18f,18f);line(18f,6f,6f,18f)}
   "extract"->{rect(3f,4f,21f,15f);line(3f,8f,21f,8f);line(12f,10f,12f,21f);line(8f,17f,12f,21f,16f,17f)}
   "archive"->{rect(3f,4f,21f,21f);line(3f,8f,21f,8f);line(12f,5f,12f,14f);rect(10f,14f,14f,18f,1f)}
   "scan"->{line(3f,8f,3f,3f,8f,3f);line(16f,3f,21f,3f,21f,8f);line(21f,16f,21f,21f,16f,21f);line(8f,21f,3f,21f,3f,16f);line(3f,12f,21f,12f);line(9f,7f,15f,7f);line(9f,17f,15f,17f)}
   "camera"->{rect(3f,7f,21f,20f);line(7f,7f,9f,4f,15f,4f,17f,7f);c.drawCircle(12f,13f,4f,p)}
   "save"->{rect(4f,3f,20f,21f);rect(7f,3f,16f,9f,0f);rect(7f,14f,17f,21f,0f);line(13f,4f,13f,8f)}
   "edit"->{line(4f,20f,5f,15f,15f,5f,19f,9f,9f,19f,4f,20f);line(13f,7f,17f,11f)}
   "undo"->{line(8f,4f,3f,9f,8f,14f);line(3f,9f,14f,9f);c.drawArc(9f,9f,21f,21f,-90f,180f,false,p)}
   "redo"->{line(16f,4f,21f,9f,16f,14f);line(21f,9f,10f,9f);c.drawArc(3f,9f,15f,21f,90f,180f,false,p)}
   "pages"->{rect(4f,3f,16f,17f);line(8f,21f,20f,21f,20f,7f);line(7f,7f,13f,7f);line(7f,11f,13f,11f)}
   "search"->{c.drawCircle(10f,10f,6f,p);line(14f,14f,21f,21f)}
   "crop"->{line(7f,3f,7f,17f,21f,17f);line(3f,7f,17f,7f,17f,21f)}
   "rotate"->{c.drawArc(4f,4f,20f,20f,-90f,290f,false,p);line(12f,2f,12f,7f,17f,7f)}
   "adjust"->{line(5f,3f,5f,21f);line(12f,3f,12f,21f);line(19f,3f,19f,21f);dot(5f,8f,2.4f);dot(12f,16f,2.4f);dot(19f,10f,2.4f)}
   "flip"->{line(12f,3f,12f,21f);line(9f,6f,3f,17f,9f,17f,9f,6f);line(15f,6f,21f,17f,15f,17f,15f,6f)}
   "delete"->{line(4f,6f,20f,6f);line(9f,6f,9f,3f,15f,3f,15f,6f);line(6f,6f,7f,21f,17f,21f,18f,6f);line(10f,10f,10f,17f);line(14f,10f,14f,17f)}
   "ocr"->{line(3f,8f,3f,3f,8f,3f);line(16f,3f,21f,3f,21f,8f);line(3f,16f,3f,21f,8f,21f);line(16f,21f,21f,21f,21f,16f);line(7f,8f,17f,8f);line(12f,8f,12f,17f)}
   "add"->plus(12f,12f)
   "highlight"->{line(4f,16f,14f,6f,19f,11f,9f,21f,4f,16f);line(11f,9f,16f,14f);line(3f,21f,21f,21f)}
   "underline"->{line(6f,4f,6f,11f);c.drawArc(6f,5f,18f,17f,0f,180f,false,p);line(18f,4f,18f,11f);line(5f,21f,19f,21f)}
   "rectangle"->rect(3f,5f,21f,19f,0f)
   "line"->line(4f,20f,20f,4f)
   "lock"->{rect(5f,10f,19f,21f);c.drawArc(8f,3f,16f,14f,180f,180f,false,p);line(8f,8f,8f,10f);line(16f,8f,16f,10f);dot(12f,15f);line(12f,15f,12f,18f)}
   "zoomIn","zoomOut"->{c.drawCircle(10f,10f,6f,p);line(14f,14f,21f,21f);line(7f,10f,13f,10f);if(symbol=="zoomIn")line(10f,7f,10f,13f)}
   "fit"->{line(3f,5f,3f,19f);line(21f,5f,21f,19f);line(6f,12f,18f,12f);line(9f,9f,6f,12f,9f,15f);line(15f,9f,18f,12f,15f,15f)}
   "move"->{line(4f,12f,20f,12f);line(8f,8f,4f,12f,8f,16f);line(16f,8f,20f,12f,16f,16f)}
   "merge"->{line(4f,5f,10f,11f,10f,19f);line(20f,5f,14f,11f,14f,19f);line(8f,16f,12f,20f,16f,16f)}
   "split"->{line(12f,20f,12f,10f,5f,4f);line(12f,10f,19f,4f);line(5f,9f,5f,4f,10f,4f);line(14f,4f,19f,4f,19f,9f)}

   else->{file();dot(12f,14f,1.2f)}
  }
  c.restore()
 }
 companion object{
  fun forLabel(s:String):String?=when(s.lowercase()){
   "redact sensitive areas","mark sensitive areas","redaction"->"lock";"export redacted copy","convert / export"->"save";"remove marks on this page","clear all marks"->"delete";"watermark","add page numbers","add text note","manage page notes","extract all selectable text","extract current page text"->"text";"recognize current page"->"ocr";"all pages as png zip","all pages as jpeg zip"->"archive";"compress as image-only pdf"->"pdf";"insert blank page after current"->"new";"crop visible page"->"crop";
   "add text","edit text"->"text";"highlight area"->"highlight";"draw / sign"->"edit";"fill form field"->"edit";"password protection"->"lock";"underline"->"underline";"rectangle"->"rectangle";"line"->"line";"ink / text options"->"adjust";"open another pdf"->"folder";"find text"->"search";"zoom in"->"zoomIn";"zoom out"->"zoomOut";"fit width"->"fit";"rotate current page"->"rotate";"move current page","move left","move right"->"move";"delete current page"->"delete";"merge another pdf"->"merge";"extract / split page range"->"split";"export current page as png"->"image";"split every page to zip"->"archive";"‹ page","‹ part"->"back";"page ›","part ›"->"next";"zip"->"archive";"scan"->"scan";
   "‹","‹ back","back"->"back";"›"->"next";"⋮"->"menu";"browse","open","open pdf","import pages"->"folder";"create"->"new";"pdf","pdf tools","images to pdf"->"pdf";"text / code"->"code";"images"->"image";"office","word"->"word";"excel"->"sheet";"slides"->"slides";"archives","create zip"->"archive";"other"->"file";"camera scan"->"scan";"camera"->"camera";"save raw copy","save copy","save pdf","save txt","save"->"save";"edit","edit cell","format text"->"edit";"undo"->"undo";"redo"->"redo";"contents","pages"->"pages";"find","go to cell"->"search";"crop","corners"->"crop";"rotate","rotate ↻"->"rotate";"filter","adjust"->"adjust";"flip"->"flip";"remove"->"delete";"read text","recognize text"->"ocr";"add row","add column"->"add";else->null
  }
  fun color(kind:String):Int=when(kind){"pdf"->0xfff08383.toInt();"word"->0xff83acf4.toInt();"sheet"->0xff83d5a5.toInt();"slides"->0xfff5b477.toInt();"archive"->0xffe7c184.toInt();"code"->0xffc5aff6.toInt();"image"->0xff82d4bf.toInt();else->0xff65d9e9.toInt()}
  fun attach(context:Context,button:Button,symbol:String,tint:Int,vertical:Boolean=false,only:Boolean=false,size:Int=20){
   if(button is IconButton){button.setIcon(symbol,tint,vertical,only,size);return}
   val p=(size*context.resources.displayMetrics.density).toInt();val icon=JcIcon(symbol,tint,p);icon.setBounds(0,0,p,p)
   if(only){button.text="";button.setCompoundDrawables(null,icon,null,null)}else if(vertical)button.setCompoundDrawables(null,icon,null,null)else button.setCompoundDrawablesRelative(icon,null,null,null)
   button.compoundDrawablePadding=(3*context.resources.displayMetrics.density).toInt()
  }
 }
}
