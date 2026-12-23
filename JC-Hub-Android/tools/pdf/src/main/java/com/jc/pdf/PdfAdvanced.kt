package com.jc.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal object PdfAdvanced {
 data class Job(val kind:String,val page:Int=0,val masks:Map<Int,List<PdfMask>> = emptyMap(),val quality:Int=85,val password:String?=null,val text:String?=null)
 fun dimensions(p:PDPage):Pair<Float,Float>{
  val box=p.cropBox
  val pair=if(p.rotation%180==0)box.width to box.height else box.height to box.width
  require(pair.first.isFinite()&&pair.second.isFinite()&&pair.first in 1f..20_000f&&pair.second in 1f..20_000f){"Unsupported page size"};return pair
 }
 fun bitmap(renderer:PDFRenderer,d:PDDocument,i:Int):Bitmap {
  val (w,h)=dimensions(d.getPage(i))
  return renderer.renderImage(i,minOf(2.5f,2400f/maxOf(w,h)))
 }
 fun redact(bitmap:Bitmap,masks:List<PdfMask>){
  require(bitmap.isMutable){"Cannot mask immutable image"}
  val canvas=Canvas(bitmap);val paint=Paint().apply{color=Color.BLACK;isAntiAlias=false;style=Paint.Style.FILL}
  masks.forEach{val r=it.pixels(bitmap.width,bitmap.height);canvas.drawRect(r[0].toFloat(),r[1].toFloat(),r[2].toFloat(),r[3].toFloat(),paint)}
 }
 fun write(d:PDDocument,job:Job,file:File){
  require(d.currentAccessPermission.canExtractContent()){"PDF permissions restrict export"}
  when(job.kind){
   "redact","compress"->{
    require(d.numberOfPages in 1..150){"Raster PDF export supports up to 150 pages"}
    if(job.kind=="redact"){require(d.currentAccessPermission.canModify()&&job.masks.isNotEmpty()&&job.masks.keys.all{it in 0 until d.numberOfPages}){"No valid redaction marks"}}
    val renderer=PDFRenderer(d)
    val temp=if(job.password!=null)File.createTempFile("jc-raster-", ".pdf",file.parentFile)else file
    try{
     temp.outputStream().buffered().use{out->FreshRasterPdf.write(out,d.numberOfPages,{i->
      val raw=bitmap(renderer,d,i)
      var image=raw
      try{
       if(!raw.isMutable){image=raw.copy(Bitmap.Config.ARGB_8888,true)?:error("Could not prepare page")}
       if(job.kind=="redact")redact(image,job.masks[i].orEmpty())
       val jpeg=ByteArrayOutputStream().also{require(image.compress(Bitmap.CompressFormat.JPEG,job.quality,it)){"Could not encode page"}}.toByteArray()
       val (w,h)=dimensions(d.getPage(i))
       FreshRasterPdf.Page(w,h,image.width,image.height,jpeg)
      }finally{if(image!==raw)image.recycle();raw.recycle()}
     })}
     job.password?.let{pass->PDDocument.load(temp).use{fresh->
      val policy=StandardProtectionPolicy(UUID.randomUUID().toString(),pass,AccessPermission());policy.encryptionKeyLength=256;policy.isPreferAES=true;fresh.protect(policy);fresh.save(file)
     }}
    }finally{if(temp!==file)temp.delete()}
   }
   "ocrText"->{require(!d.isEncrypted&&job.password==null);val bytes=requireNotNull(job.text).toByteArray(Charsets.UTF_8);require(bytes.size in 1..20_000_000){"OCR text is empty or too large"};file.writeBytes(bytes)}
   "text","pageText"->{
    require(!d.isEncrypted&&job.password==null){"Plain text export is unavailable for password-protected PDFs"}
    val indices=if(job.kind=="pageText")listOf(job.page)else (0 until d.numberOfPages).toList()
    var total=0L
    file.outputStream().buffered().use{out->
     for(i in indices){val s=PDFTextStripper().apply{startPage=i+1;endPage=i+1}.getText(d);val text=(if(indices.size>1)"--- Page ${i+1} ---\n" else "")+s+"\n";val bytes=text.toByteArray(Charsets.UTF_8);total+=bytes.size;require(total<=20_000_000){"Extracted text exceeds 20 MB"};out.write(bytes)}
    }
   }
   "pngzip","jpgzip"->{
    require(!d.isEncrypted&&job.password==null){"Image export is unavailable for password-protected PDFs"}
    require(d.numberOfPages<=150){"Image export supports up to 150 pages"}
    val png=job.kind=="pngzip";val renderer=PDFRenderer(d)
    ZipOutputStream(file.outputStream().buffered()).use{zip->
     var total=0L
     for(i in 0 until d.numberOfPages){
      val b=bitmap(renderer,d,i)
      try{val bytes=ByteArrayOutputStream().also{require(b.compress(if(png)Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,85,it))}.toByteArray();total+=bytes.size;require(total<=100_000_000){"Image export exceeds 100 MB"};zip.putNextEntry(ZipEntry("Page-%03d.%s".format(java.util.Locale.US,i+1,if(png)"png" else "jpg")));zip.write(bytes);zip.closeEntry()}finally{b.recycle()}
     }
    }
   }
   else->error("Unknown export")
  }
 }
 fun stamp(d:PDDocument,indices:List<Int>,message:(Int)->String,watermark:Boolean){
  require(indices.isNotEmpty()&&indices.all{d.getPage(it).rotation%360==0}){"Rotate selected pages upright first"}
  val font=PDType1Font.HELVETICA_BOLD
  val texts=indices.map{message(it)}
  texts.forEach{require(it.isNotBlank()&&it.length<=120);font.getStringWidth(it)}
  indices.forEachIndexed{j,i->val p=d.getPage(i);val box=p.cropBox;val text=texts[j];val base=if(watermark)32f else 10f
   val size=minOf(base,(box.width-12f).coerceAtLeast(1f)*1000f/font.getStringWidth(text))
   val x=box.lowerLeftX+(box.width-font.getStringWidth(text)*size/1000f)/2f
   val y=box.lowerLeftY+if(watermark)box.height/2f else minOf(18f,box.height/4f)
   PDPageContentStream(d,p,PDPageContentStream.AppendMode.APPEND,true,true).use{cs->
    if(watermark){val gs=com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState();gs.nonStrokingAlphaConstant=.24f;cs.setGraphicsStateParameters(gs)}
    cs.setNonStrokingColor(70,80,90);cs.beginText();cs.setFont(font,size);cs.newLineAtOffset(x,y);cs.showText(text);cs.endText()
   }
  }
 }
 fun crop(p:PDPage,mask:PdfMask){require(p.rotation%360==0){"Rotate page upright before cropping"};val b=p.cropBox;val l=b.lowerLeftX+mask.left*b.width;val bottom=b.lowerLeftY+(1-mask.bottom)*b.height;val w=(mask.right-mask.left)*b.width;val h=(mask.bottom-mask.top)*b.height;require(w>=12f&&h>=12f){"Crop selection is too small"};p.cropBox=PDRectangle(l,bottom,w,h)}
}
