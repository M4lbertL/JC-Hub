package com.jc.pdf.documents
import com.jc.pdf.PdfMask
import com.jc.pdf.FreshRasterPdf
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
class PdfRasterExportTest{
 @Test fun normalizeAndClamp(){val m=PdfMask.from(.8f to .9f,.1f to .2f)!!;assertArrayEquals(intArrayOf(8,18,82,92),m.pixels(100,100))}
 @Test fun marginAtEdges(){assertArrayEquals(intArrayOf(0,0,100,100),PdfMask(0f,0f,1f,1f).pixels(100,100))}
 @Test fun rejectDegenerateOrInvalid(){assertNull(PdfMask.from(.2f to .2f,.2f to .3f));assertNull(PdfMask.from(Float.NaN to .2f,.5f to .5f));assertNull(PdfMask.from(-.1f to .2f,.5f to .5f))}
 private fun jpeg():ByteArray=ByteArrayOutputStream().also{ImageIO.write(BufferedImage(32,32,BufferedImage.TYPE_INT_RGB),"jpeg",it)}.toByteArray()
 @Test fun freshObjectsAndXref(){val out=ByteArrayOutputStream();FreshRasterPdf.write(out,2,{FreshRasterPdf.Page(200f,300f,32,32,jpeg())});val s=out.toString("ISO-8859-1");assertTrue(s.contains("/Count 2"));assertTrue(s.contains("/Subtype /Image"));for(k in listOf("/Metadata","/Annots","/AcroForm","/EmbeddedFiles","/JavaScript"))assertFalse(s.contains(k));val x=s.substringAfterLast("startxref\n").substringBefore('\n').toInt();assertEquals("xref",s.substring(x,x+4));assertTrue(s.endsWith("%%EOF\n"))}
 @Test fun byteLimit(){try{FreshRasterPdf.write(ByteArrayOutputStream(),1,{FreshRasterPdf.Page(200f,300f,32,32,jpeg())},300);fail("Expected bounded export")}catch(_:IllegalArgumentException){}}
 @Test fun rejectInvalidPage(){try{FreshRasterPdf.write(ByteArrayOutputStream(),1,{FreshRasterPdf.Page(200f,300f,32,32,byteArrayOf(1,2,3,4))});fail("Expected invalid JPEG error")}catch(_:IllegalArgumentException){}}
}
