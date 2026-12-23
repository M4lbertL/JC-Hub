package com.jc.pdf.documents

import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

/** Bounded, offline text-only EPUB parser; never loads external resources or runs markup. */
object ReaderCodec {
 data class Chapter(val title:String,val text:String)
 data class Book(val title:String,val chapters:List<Chapter>)
 fun xml(bytes:ByteArray):Document{
  require(bytes.size<=2_000_000){"XML section exceeds limit"}
  val text=DocumentEngine.decode(bytes).text
  require(!text.contains("<!DOCTYPE",true)&&!text.contains("<!ENTITY",true)){"DTD and XML entities are not supported"}
  val factory=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true;isExpandEntityReferences=false}
  val builder=factory.newDocumentBuilder()
  builder.setEntityResolver{_,_->throw IllegalArgumentException("External XML is disabled")}
  return builder.parse(InputSource(java.io.StringReader(text)))
 }
 private fun elements(doc:Document,tag:String):List<Element>{
  val nodes=doc.getElementsByTagNameNS("*",tag)
  require(nodes.length<=10_000){"Too many XML elements"}
  return (0 until nodes.length).map{nodes.item(it) as Element}
 }
 fun resolve(parent:String,ref:String):String {
  val uri=URI(ref)
  require(!uri.isAbsolute&&uri.rawAuthority==null&&uri.rawQuery==null){"External book reference"}
  val path=uri.path
  require(!path.isNullOrBlank()&&!path.startsWith("/")&&!path.contains('\\')&&!path.contains(':')){"Invalid book path"}
  val parts=parent.substringBeforeLast('/',"").split('/').filter{it.isNotEmpty()}.toMutableList()
  for(p in path.split('/'))when(p){"","."->{};".."->{require(parts.isNotEmpty()){"Book path escapes archive"};parts.removeAt(parts.lastIndex)};else->parts.add(p)}
  val result=parts.joinToString("/")
  require(ArchiveCodec.validName(result)){"Unsafe book path"}
  return result
 }
 private fun plain(node:Node):String{
  val out=StringBuilder()
  val block=setOf("p","div","section","article","h1","h2","h3","h4","h5","h6","li","blockquote","pre","br","tr","hr")
  fun walk(n:Node,depth:Int){
   require(depth<=100&&out.length<=500_000){"Chapter exceeds reading limit"}
   if(n.nodeType==Node.TEXT_NODE){out.append(n.nodeValue.replace(Regex("\\s+")," "));return}
   if(n.nodeType!=Node.ELEMENT_NODE)return
   val tag=(n.localName?:n.nodeName).lowercase(java.util.Locale.ROOT)
   if(tag in setOf("script","style","head","iframe","object","svg","audio","video"))return
   if(tag in block)out.append('\n')
   var child=n.firstChild;while(child!=null){walk(child,depth+1);child=child.nextSibling}
   if(tag in block)out.append('\n')
  }
  walk(node,0)
  return out.toString().lines().map{it.trim()}.filter{it.isNotBlank()}.joinToString("\n\n")
 }
 fun epub(bytes:ByteArray):Book{
  val files=ArchiveCodec.read(bytes)
  require(files["mimetype"]?.toString(Charsets.UTF_8)?.trim()=="application/epub+zip"){"Not a valid EPUB"}
  require(!files.containsKey("META-INF/encryption.xml")){"Encrypted or DRM EPUBs are unsupported"}
  val container=xml(files["META-INF/container.xml"]?:error("Missing EPUB container"))
  val opf=elements(container,"rootfile").firstOrNull()?.getAttribute("full-path")?:error("Missing EPUB root")
  require(ArchiveCodec.validName(opf)){"Unsafe EPUB root"}
  val packageDoc=xml(files[opf]?:error("Missing EPUB package"))
  val title=elements(packageDoc,"title").firstOrNull()?.textContent?.trim()?.take(180)?.ifBlank{"E-book"}?:"E-book"
  val manifest=elements(packageDoc,"item").associateBy{it.getAttribute("id")}
  val spine=elements(packageDoc,"itemref").filter{it.getAttribute("linear")!="no"}
  require(spine.size in 1..200){"Supported books contain 1–200 chapters"}
  var sum=0
  val chapters=spine.mapIndexed{index,item->
   val entry=manifest[item.getAttribute("idref")]?:error("Missing EPUB chapter")
   require(entry.getAttribute("media-type") in setOf("application/xhtml+xml","text/html")){"Unsupported EPUB chapter format"}
   val path=resolve(opf,entry.getAttribute("href"))
   val doc=xml(files[path]?:error("Missing chapter content"))
   val body=elements(doc,"body").firstOrNull()?:error("Missing chapter body")
   val text=plain(body)
   sum+=text.length;require(sum<=2_000_000){"Book text exceeds reading limit"}
   Chapter(elements(doc,"title").firstOrNull()?.textContent?.trim()?.take(120)?.ifBlank{"Chapter ${index+1}"}?:"Chapter ${index+1}",text)
  }
  return Book(title,chapters)
 }
 fun comic(bytes:ByteArray):List<Pair<String,ByteArray>>{
  val entries=ArchiveCodec.read(bytes).filterKeys{it.substringAfterLast('.').lowercase(java.util.Locale.ROOT) in setOf("jpg","jpeg","png","webp","bmp")&&!it.startsWith("__MACOSX/")&&!it.substringAfterLast('/').startsWith(".")}
  require(entries.size in 1..300){"Comic must contain 1–300 supported image pages"}
  fun key(n:String)=Regex("[0-9]+").replace(n.lowercase(java.util.Locale.ROOT)){it.value.padStart(20,'0')}
  return entries.entries.sortedWith(compareBy({key(it.key)},{it.key})).map{it.key to it.value}
 }
}
