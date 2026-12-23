package com.jc.pdf.documents
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.io.ByteArrayOutputStream
object ArchiveCodec{
 const val MAX_ENTRY=20_000_000
 const val MAX_TOTAL=60_000_000
 fun validName(n:String):Boolean=n.isNotBlank()&&n.length<=512&&!n.startsWith("/")&&!n.contains('\\')&&!n.contains(':')&&!n.contains('\u0000')&&n.trimEnd('/').split('/').none{it.isEmpty()||it=="."||it==".."}
 fun read(bytes:ByteArray):LinkedHashMap<String,ByteArray>{
  val files=linkedMapOf<String,ByteArray>();var total=0;var count=0
  ZipInputStream(bytes.inputStream()).use{z->while(true){val e=z.nextEntry?:break;require(++count<=1000){"Archive has too many entries"};require(validName(e.name)){"Unsafe archive path"};if(!e.isDirectory){require(!files.containsKey(e.name)){"Duplicate archive entry"};val out=ByteArrayOutputStream();val b=ByteArray(32768);while(true){val n=z.read(b);if(n<0)break;require(n<=MAX_ENTRY-out.size()&&n<=MAX_TOTAL-total){"Archive expansion exceeds limit"};out.write(b,0,n);total+=n};files[e.name]=out.toByteArray()};z.closeEntry()}}
  require(files.isNotEmpty()){"No supported entries in archive"};return files
 }
 fun write(files:Map<String,ByteArray>):ByteArray{
  require(files.isNotEmpty()&&files.size<=1000&&files.values.sumOf{it.size.toLong()}<=MAX_TOTAL)
  val out=ByteArrayOutputStream();ZipOutputStream(out).use{z->files.forEach{(n,b)->require(validName(n)&&!n.endsWith("/")&&b.size<=MAX_ENTRY);z.putNextEntry(ZipEntry(n));z.write(b);z.closeEntry()}}
  return out.toByteArray()
 }
}
