package com.jc.pdf.documents

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class DocKind(val label:String){
 PDF("PDF"), MARKDOWN("Markdown"), CODE("Code"), TEXT("Text"), DATA("Data"),
 IMAGE("Image"), ZIP("Archive"), CSV("Spreadsheet"), WORD("Word"), SHEET("Spreadsheet"),
 SLIDES("Presentation"), BOOK("E-book"), COMIC("Comic"), UNKNOWN("Binary")
}
object DocumentEngine {
 private val code=setOf("py","pyw","pyi","js","ts","jsx","tsx","kt","kts","java","cs","c","cpp","h","hpp","rs","go","gd","lua","php","html","htm","css","scss","sql","sh","bat","cmd","ps1","gradle","glsl","hlsl","rb","swift","dart","r","vb","asm","svelte","vue","rsx","mjs","cjs","jsonc","dockerfile","makefile","cmake","graphql","gql","proto","diff","patch","fish","zsh")
 private val data=setOf("json","xml","yaml","yml","ini","toml","properties","cfg","conf","env","svg","gradle","editorconfig","gitignore","gitattributes","npmrc","lock")
 fun kind(name:String,mime:String?):DocKind{
  val ext=name.substringAfterLast('.', "").lowercase(Locale.ROOT)
  return when{
   name.lowercase(Locale.ROOT) in setOf("dockerfile","makefile","cmakelists.txt") -> DocKind.CODE
   ext=="cbz" -> DocKind.COMIC
   ext=="pdf" -> DocKind.PDF
   ext in setOf("md","markdown","mdown") -> DocKind.MARKDOWN
   ext in code -> DocKind.CODE
   ext in data -> DocKind.DATA
   ext in setOf("txt","log","text","nfo") -> DocKind.TEXT
   ext in setOf("jpg","jpeg","png","webp","gif","bmp","heic","heif","ico") -> DocKind.IMAGE
   ext in setOf("zip","rar","7z","tar","tgz","tbz","tbz2","txz","gz","bz2","xz","zst","tzst","lzma","lz4","z","cpio","ar","cab","iso","lha","lzh") -> DocKind.ZIP
   ext in setOf("csv","tsv") -> DocKind.CSV
   ext=="docx" -> DocKind.WORD
   ext=="xlsx" -> DocKind.SHEET
   ext=="pptx" -> DocKind.SLIDES
   ext=="epub" -> DocKind.BOOK
   else -> when(mime?.substringBefore(';')?.lowercase(Locale.ROOT)){
    "application/pdf" -> DocKind.PDF
    "text/markdown","text/x-markdown" -> DocKind.MARKDOWN
    "application/json","application/xml","text/xml","application/yaml" -> DocKind.DATA
    "text/csv","text/tab-separated-values" -> DocKind.CSV
    "application/zip","application/x-zip-compressed","application/x-rar-compressed","application/vnd.rar","application/x-7z-compressed","application/x-tar","application/gzip","application/x-gzip","application/x-bzip2","application/x-xz","application/zstd","application/x-cpio","application/vnd.ms-cab-compressed","application/x-iso9660-image" -> DocKind.ZIP
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DocKind.WORD
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> DocKind.SHEET
    "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> DocKind.SLIDES
    "application/vnd.comicbook+zip","application/x-cbz" -> DocKind.COMIC
    "image/svg+xml" -> DocKind.DATA
    "application/epub+zip" -> DocKind.BOOK
    "image/jpeg","image/png","image/webp","image/gif","image/bmp","image/heic","image/heif" -> DocKind.IMAGE
    "text/html","text/css","text/javascript","application/javascript","text/x-python" -> DocKind.CODE
    "text/plain" -> DocKind.TEXT
    else -> if(mime?.startsWith("text/")==true)DocKind.TEXT else DocKind.UNKNOWN
   }
  }
 }
 fun readBounded(input:InputStream,max:Int):ByteArray{
  require(max>0);val out=java.io.ByteArrayOutputStream();val b=ByteArray(32768);var count=0
  input.use{while(true){val n=it.read(b);if(n<0)break;if(n==0)continue;require(n<=max-count){"File is larger than the supported limit"};out.write(b,0,n);count+=n}}
  return out.toByteArray()
 }
 data class Decoded(val text:String,val encoding:String,val bom:ByteArray){
  fun encode(value:String):ByteArray=bom+value.toByteArray(java.nio.charset.Charset.forName(encoding))
 }
 fun decode(bytes:ByteArray):Decoded{
  val (offset,charset)=when{
   bytes.size>=3&&bytes[0]==0xEF.toByte()&&bytes[1]==0xBB.toByte()&&bytes[2]==0xBF.toByte()->3 to "UTF-8"
   bytes.size>=2&&bytes[0]==0xFF.toByte()&&bytes[1]==0xFE.toByte()->2 to "UTF-16LE"
   bytes.size>=2&&bytes[0]==0xFE.toByte()&&bytes[1]==0xFF.toByte()->2 to "UTF-16BE"
   else->0 to "UTF-8"
  }
  val text=try{java.nio.charset.Charset.forName(charset).newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes,offset,bytes.size-offset)).toString()}catch(_:Exception){throw IllegalArgumentException("Unsupported or damaged text encoding; original not changed")}
  require(!text.contains('\u0000')){"Binary data cannot be edited as text"}
  return Decoded(text,charset,bytes.copyOfRange(0,offset))
 }
 fun escaped(s:String)=s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;")
 /** Render only a safe local markup subset. Raw HTML, remote links and scripts remain text. */
 fun markdownHtml(source:String):String{
  val out=StringBuilder();var fenced=false
  for(line in source.lines()){
   if(line.trimStart().startsWith("```")){out.append(if(fenced)"</pre>" else "<pre>");fenced=!fenced;continue}
   val safe=escaped(line)
   if(fenced){out.append(safe).append("<br>");continue}
   val heading=Regex("^(#{1,6})\\s+(.*)$").matchEntire(safe)
   val inline=safe.replace(Regex("\\*\\*([^*]+)\\*\\*"),"<b>$1</b>").replace(Regex("`([^`]+)`"),"<tt>$1</tt>")
   if(heading!=null){val n=heading.groupValues[1].length;out.append("<h$n>").append(heading.groupValues[2]).append("</h$n>")}
   else if(safe.startsWith("- [x] ",true))out.append("☑ ").append(inline.substring(6)).append("<br>")
   else if(safe.startsWith("- [ ] "))out.append("☐ ").append(inline.substring(6)).append("<br>")
   else if(safe.startsWith("- ")||safe.startsWith("* "))out.append("• ").append(inline.substring(2)).append("<br>")
   else if(safe.startsWith("&gt; "))out.append("<blockquote>").append(inline.substring(5)).append("</blockquote>")
   else out.append(inline).append("<br>")
  }
  if(fenced)out.append("</pre>")
  return out.toString()
 }
 fun hex(bytes:ByteArray,max:Int=4096,offset:Int=0):String=bytes.take(max).chunked(16).mapIndexed{idx,chunk->
  "%08X  ".format(offset+idx*16)+chunk.joinToString(" "){"%02X".format(it.toInt() and 255)}.padEnd(47)+"  "+chunk.map{val n=it.toInt() and 255;if(n in 32..126)n.toChar() else '.'}.joinToString("")
 }.joinToString("\n")
}
class TextHistory(initial:String,private val max:Int=30,private val maxChars:Int=2_000_000){
 private val previous=ArrayDeque<String>();private val future=ArrayDeque<String>()
 var current=initial;private set
 fun push(value:String){if(value==current)return;previous.addLast(current);current=value;future.clear();while(previous.size>max||previous.sumOf{it.length}>maxChars)previous.removeFirst()}
 fun undo():String?{if(previous.isEmpty())return null;future.addLast(current);current=previous.removeLast();return current}
 fun redo():String?{if(future.isEmpty())return null;previous.addLast(current);current=future.removeLast();return current}
}
