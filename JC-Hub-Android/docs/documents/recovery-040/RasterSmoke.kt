package com.jc.pdf
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
fun main(){
 val destination=File("tooling/smoke/synthetic-redacted.pdf")
 destination.outputStream().use{out->FreshRasterPdf.write(out,2,{i->
  val w=if(i==0)400 else 600;val h=if(i==0)600 else 400
  val image=BufferedImage(w,h,BufferedImage.TYPE_INT_RGB)
  val g=image.createGraphics();g.color=Color.WHITE;g.fillRect(0,0,w,h);g.color=Color.BLACK;g.drawString("SYNTHETIC-SECRET-123",w/3,h/3);g.color=Color(0,160,0);g.fillRect(20,20,70,70)
  val rect=PdfMask(.15f,.20f,.85f,.55f).pixels(w,h)
  g.color=Color.BLACK;g.fillRect(rect[0],rect[1],rect[2]-rect[0],rect[3]-rect[1]);g.dispose()
  val data=ByteArrayOutputStream().also{ImageIO.write(image,"jpeg",it)}.toByteArray()
  FreshRasterPdf.Page(w.toFloat(),h.toFloat(),w,h,data)
 })}
 PDDocument.load(destination).use{d->
  check(d.numberOfPages==2);check(PDFTextStripper().getText(d).isBlank());check(d.documentCatalog.acroForm==null);check(d.documentCatalog.metadata==null);check(d.documentCatalog.names==null)
  for(i in 0..1){val b=PDFRenderer(d).renderImageWithDPI(i,72f);val mid=Color(b.getRGB(b.width/2,b.height/3));val keep=Color(b.getRGB(45,45));check(mid.red<10&&mid.green<10&&mid.blue<10);check(keep.green>100&&keep.red<30);check(d.getPage(i).annotations.isEmpty())}
 }
 check(!destination.readBytes().toString(Charsets.ISO_8859_1).contains("SYNTHETIC-SECRET-123"))
 println("PASS: independent PDFBox JVM reopened two fresh image-only pages; extraction empty; no forms, metadata, names, annotations; mask pixels black and unmasked control pixels preserved.")
}
