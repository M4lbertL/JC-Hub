package com.jc.pdf

import java.io.OutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

/** A region in displayed, rotated crop-box coordinates: origin at top left. */
internal data class PdfMask(val left:Float,val top:Float,val right:Float,val bottom:Float){
 init {require(listOf(left,top,right,bottom).all{it.isFinite()&&it in 0f..1f} && right>left && bottom>top)}
 fun pixels(w:Int,h:Int,margin:Int=2):IntArray {
  require(w>0&&h>0&&margin>=0)
  return intArrayOf((floor(left*w).toInt()-margin).coerceAtLeast(0),(floor(top*h).toInt()-margin).coerceAtLeast(0),(ceil(right*w).toInt()+margin).coerceAtMost(w),(ceil(bottom*h).toInt()+margin).coerceAtMost(h))
 }
 companion object {
  fun from(a:Pair<Float,Float>,b:Pair<Float,Float>):PdfMask? {
   if(!listOf(a.first,a.second,b.first,b.second).all{it.isFinite()&&it in 0f..1f})return null
   val l=minOf(a.first,b.first);val r=maxOf(a.first,b.first);val t=minOf(a.second,b.second);val d=maxOf(a.second,b.second)
   return if(r-l<.003f||d-t<.003f)null else PdfMask(l,t,r,d)
  }
 }
}

/** Fresh image-only PDF. Only supplied JPEG pixels are embedded, never source PDF objects.
 * No metadata, text, annotations, attachments, actions, hidden layers or original streams.
 * A bounded stream avoids holding a whole document in memory. */
internal object FreshRasterPdf {
 data class Page(val widthPt:Float,val heightPt:Float,val widthPx:Int,val heightPx:Int,val jpeg:ByteArray)
 fun write(output:OutputStream,count:Int,page:(Int)->Page,maxBytes:Long=100_000_000L){
  require(count in 1..150){"Use a PDF with 1–150 pages for raster export"}
  var pos=0L
  val offsets=LongArray(3+count*3)
  fun bytes(b:ByteArray){require(pos+b.size<=maxBytes){"Export exceeds 100 MB"};output.write(b);pos+=b.size}
  fun ascii(s:String)=bytes(s.toByteArray(Charsets.US_ASCII))
  fun start(id:Int){offsets[id]=pos;ascii("$id 0 obj\n")}
  fun end(){ascii("endobj\n")}
  fun n(v:Float):String {require(v.isFinite()&&v>0f&&v<=20_000f);return String.format(Locale.US,"%.3f",v)}
  ascii("%PDF-1.4\n");bytes(byteArrayOf(37,0xe2.toByte(),0xe3.toByte(),0xcf.toByte(),0xd3.toByte(),10))
  start(1);ascii("<< /Type /Catalog /Pages 2 0 R >>\n");end()
  start(2);ascii("<< /Type /Pages /Count $count /Kids [");repeat(count){ascii("${3+it*3} 0 R ")};ascii("] >>\n");end()
  repeat(count){i->
   val p=page(i);val id=3+i*3;val w=n(p.widthPt);val h=n(p.heightPt)
   require(p.widthPx in 1..5000&&p.heightPx in 1..5000&&p.jpeg.size>=4&&p.jpeg[0]==0xff.toByte()&&p.jpeg[1]==0xd8.toByte()&&p.jpeg[p.jpeg.lastIndex-1]==0xff.toByte()&&p.jpeg.last()==0xd9.toByte()){"Invalid raster page"}
   start(id);ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $w $h] /Resources << /XObject << /Im0 ${id+1} 0 R >> >> /Contents ${id+2} 0 R >>\n");end()
   start(id+1);ascii("<< /Type /XObject /Subtype /Image /Width ${p.widthPx} /Height ${p.heightPx} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${p.jpeg.size} >>\nstream\n");bytes(p.jpeg);ascii("\nendstream\n");end()
   val commands="q\n$w 0 0 $h 0 0 cm\n/Im0 Do\nQ\n";start(id+2);ascii("<< /Length ${commands.length} >>\nstream\n$commands"+"endstream\n");end()
  }
  val xref=pos;ascii("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
  offsets.drop(1).forEach{ascii(String.format(Locale.US,"%010d 00000 n \n",it))}
  ascii("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
 }
}
