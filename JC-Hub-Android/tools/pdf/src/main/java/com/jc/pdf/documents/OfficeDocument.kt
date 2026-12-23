package com.jc.pdf.documents
import org.w3c.dom.Element
import org.w3c.dom.Document
import org.xml.sax.InputSource
import java.io.StringReader
import java.io.ByteArrayOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
class OfficeDocument(bytes:ByteArray,val kind:DocKind){
 private val files=ArchiveCodec.read(bytes)
 private val docs=linkedMapOf<String,Document>()
 private val modified=mutableSetOf<String>()
 data class Field(val part:String,val label:String,val value:String,val editable:Boolean,val index:Int)
 private fun xml(key:String):Document=docs.getOrPut(key){
  val raw=files[key]?:error("Missing document part");val text=DocumentEngine.decode(raw).text
  require(!text.contains("<!DOCTYPE",true)&&!text.contains("<!ENTITY",true)){"External XML definitions are not allowed"}
  val factory=DocumentBuilderFactory.newInstance();factory.isNamespaceAware=true;factory.isExpandEntityReferences=false
  val builder=factory.newDocumentBuilder();builder.setEntityResolver{_,_->throw IllegalArgumentException("External XML is disabled")}
  builder.parse(InputSource(StringReader(text)))
 }
 private fun nodes(d:Document,local:String):List<Element>{val n=d.getElementsByTagNameNS("*",local);require(n.length<=20000){"Too many XML elements"};return (0 until n.length).map{n.item(it) as Element}}
 private fun children(e:Element,local:String):List<Element>{val n=e.childNodes;return (0 until n.length).mapNotNull{n.item(it) as? Element}.filter{it.localName==local}}
 val parts:List<String> = when(kind){
  DocKind.WORD->listOf("word/document.xml").filter{files.containsKey(it)}
  DocKind.SHEET->files.keys.filter{Regex("xl/worksheets/sheet[0-9]+\\.xml").matches(it)}.sortedBy{it.filter(Char::isDigit).toIntOrNull()?:0}
  DocKind.SLIDES->files.keys.filter{Regex("ppt/slides/slide[0-9]+\\.xml").matches(it)}.sortedBy{it.filter(Char::isDigit).toIntOrNull()?:0}
  else->emptyList()
 }.also{require(it.isNotEmpty()&&it.size<=300){"No supported Office parts"};require(files.containsKey("[Content_Types].xml")){"Invalid Office package"}}
 private fun strings():List<String>{if(!files.containsKey("xl/sharedStrings.xml"))return emptyList();return nodes(xml("xl/sharedStrings.xml"),"si").map{si->val n=si.getElementsByTagNameNS("*","t");(0 until n.length).joinToString(""){n.item(it).textContent}}}
 fun fields(part:String):List<Field>{
  require(part in parts);val d=xml(part)
  if(kind!=DocKind.SHEET)return nodes(d,"t").mapIndexed{i,e->Field(part,"Text ${i+1}",e.textContent,true,i)}
  val shared=strings()
  return nodes(d,"c").mapIndexed{i,e->val type=e.getAttribute("t");val v=children(e,"v").firstOrNull()?.textContent.orEmpty();val formula=children(e,"f").isNotEmpty()
   val value=when(type){"s"->shared.getOrNull(v.toIntOrNull()?:-1).orEmpty();"inlineStr"->children(e,"is").firstOrNull()?.textContent.orEmpty();else->v}
   Field(part,e.getAttribute("r").ifBlank{"Cell ${i+1}"},if(formula)"=${children(e,"f").first().textContent}  [cached: $value]" else value,!formula&&type !in setOf("e","b","d"),i)
  }
 }
 fun edit(field:Field,value:String){
  require(value.length<=100000);val actual=fields(field.part).getOrNull(field.index)?:error("Field missing");require(actual.editable){"This field is read-only"}
  val d=xml(field.part)
  if(kind!=DocKind.SHEET){val e=nodes(d,"t")[field.index];e.textContent=value;e.setAttributeNS("http://www.w3.org/XML/1998/namespace","xml:space","preserve")}
  else{val e=nodes(d,"c")[field.index];val ns=e.namespaceURI;val prefix=e.prefix?.let{"$it:"}.orEmpty();fun new(tag:String)=d.createElementNS(ns,prefix+tag)
   children(e,"v").forEach{e.removeChild(it)};children(e,"is").forEach{e.removeChild(it)}
   if(value.matches(Regex("[-+]?[0-9]+(\\.[0-9]+)?"))&&e.getAttribute("t") !in setOf("s","inlineStr","str")){e.removeAttribute("t");e.appendChild(new("v").apply{textContent=value})}
   else{e.setAttribute("t","inlineStr");val str=new("is");str.appendChild(new("t").apply{textContent=value;setAttributeNS("http://www.w3.org/XML/1998/namespace","xml:space","preserve")});e.appendChild(str)}
  };modified.add(field.part)
 }
 private fun attr(e:Element?,name:String):String?{if(e==null)return null;val a=e.attributes;return (0 until a.length).map{a.item(it)}.firstOrNull{it.localName==name||it.nodeName==name}?.nodeValue}
 private fun desc(e:Element,name:String):List<Element>{val n=e.getElementsByTagNameNS("*",name);require(n.length<=20000);return (0 until n.length).map{n.item(it) as Element}}
 private fun prop(e:Element?,name:String):Element?=e?.let{children(it,name).firstOrNull()}
 private fun color(s:String?)=s?.takeIf{it.matches(Regex("[0-9A-Fa-f]{6}"))}
 private fun style(t:Element):OfficeLayout.Style{
  val run=t.parentNode as? Element;val pr=prop(run,"rPr")
  fun on(name:String)=prop(pr,name)?.let{attr(it,"val") !in setOf("0","false","none")}==true||attr(pr,name) in setOf("1","true")
  return if(kind==DocKind.WORD)OfficeLayout.Style(on("b"),on("i"),on("u"),((attr(prop(pr,"sz"),"val")?.toIntOrNull()?:22)/2).coerceIn(6,96),color(attr(prop(pr,"color"),"val")))
   else OfficeLayout.Style(on("b"),on("i"),attr(pr,"u")?.let{it!="none"}==true,((attr(pr,"sz")?.toIntOrNull()?:1800)/100).coerceIn(6,96),color(attr(prop(prop(pr,"solidFill"),"srgbClr"),"val")))
 }
 fun paragraphs(part:String):List<OfficeLayout.Paragraph>{
  require(kind==DocKind.WORD);val d=xml(part);val all=nodes(d,"t");val refs=fields(part);val map=all.withIndex().associate{it.value to it.index}
  return nodes(d,"p").map{p->val ts=desc(p,"t");val idx=ts.mapNotNull{map[it]};val align=attr(prop(prop(p,"pPr"),"jc"),"val")?:"left";var n=p.parentNode;var table=false;while(n is Element){if(n.localName=="tc"){table=true;break};n=n.parentNode}
   OfficeLayout.Paragraph(idx.map{refs[it]},ts.map(::style),align,table)}
 }
 fun slides(part:String):List<OfficeLayout.SlideBox>{
  require(kind==DocKind.SLIDES);val d=xml(part);val all=nodes(d,"t");val fields=fields(part);val map=all.withIndex().associate{it.value to it.index}
  val dims=files["ppt/presentation.xml"]?.let{runCatching{nodes(xml("ppt/presentation.xml"),"sldSz").firstOrNull()}.getOrNull()}
  val w=(attr(dims,"cx")?.toFloatOrNull()?:9144000f).coerceAtLeast(1f);val h=(attr(dims,"cy")?.toFloatOrNull()?:5143500f).coerceAtLeast(1f)
  return nodes(d,"sp").mapIndexedNotNull{i,e->val ts=desc(e,"t");if(ts.isEmpty())return@mapIndexedNotNull null;val xfrm=prop(prop(e,"spPr"),"xfrm");val off=prop(xfrm,"off");val ext=prop(xfrm,"ext")
   val left=((attr(off,"x")?.toFloatOrNull()?.div(w))?:.08f).coerceIn(0f,.95f)
   val top=((attr(off,"y")?.toFloatOrNull()?.div(h))?:(.09f+i*.15f)).coerceIn(0f,.95f)
   val width=((attr(ext,"cx")?.toFloatOrNull()?.div(w))?:.84f).coerceIn(.04f,1f-left)
   val height=((attr(ext,"cy")?.toFloatOrNull()?.div(h))?:.14f).coerceIn(.04f,1f-top)
   val fill=color(attr(prop(prop(prop(e,"spPr"),"solidFill"),"srgbClr"),"val"))
   OfficeLayout.SlideBox(ts.mapNotNull{map[it]?.let(fields::get)},ts.map(::style),left,top,width,height,fill)}
 }
 fun format(field:Field,style:OfficeLayout.Style){
  require(kind in setOf(DocKind.WORD,DocKind.SLIDES));val d=xml(field.part);val t=nodes(d,"t").getOrNull(field.index)?:error("Text not found");val run=t.parentNode as? Element?:error("Unsupported text run");require(run.localName=="r"){"Only normal text runs can be formatted"};val ns=run.namespaceURI;val prefix=run.prefix?.let{"$it:"}.orEmpty();fun element(tag:String)=d.createElementNS(ns,prefix+tag)
  val pr=prop(run,"rPr")?:element("rPr").also{run.insertBefore(it,run.firstChild)}
  fun setWord(tag:String,v:String){val child=prop(pr,tag)?:element(tag).also{pr.appendChild(it)};child.setAttributeNS(ns,prefix+"val",v)}
  if(kind==DocKind.WORD){setWord("b",if(style.bold)"1"else"0");setWord("i",if(style.italic)"1"else"0");setWord("u",if(style.underline)"single"else"none");setWord("sz",(style.points.coerceIn(6,96)*2).toString());style.rgb?.let{require(color(it)!=null);setWord("color",it)}}
  else{pr.setAttribute("b",if(style.bold)"1"else"0");pr.setAttribute("i",if(style.italic)"1"else"0");pr.setAttribute("u",if(style.underline)"sng"else"none");pr.setAttribute("sz",(style.points.coerceIn(6,96)*100).toString());style.rgb?.let{require(color(it)!=null);children(pr,"solidFill").forEach{pr.removeChild(it)};val fill=element("solidFill");fill.appendChild(element("srgbClr").apply{setAttribute("val",it)});pr.appendChild(fill)}}
  modified.add(field.part)
 }
 fun setCell(part:String,address:String,value:String){
  require(kind==DocKind.SHEET&&part in parts);val target=OfficeLayout.address(address)?:error("Invalid cell");require(value.length<=100000)
  val existing=fields(part).firstOrNull{it.label.equals(address,true)}
  if(existing!=null){edit(existing,value);return}
  val d=xml(part);val sd=nodes(d,"sheetData").firstOrNull()?:error("Sheet data missing");val ns=sd.namespaceURI;val pre=sd.prefix?.let{"$it:"}.orEmpty();fun node(n:String)=d.createElementNS(ns,pre+n)
  val rows=children(sd,"row");val row=rows.firstOrNull{it.getAttribute("r").toIntOrNull()==target.row}?:node("row").also{r->r.setAttribute("r",target.row.toString());sd.insertBefore(r,rows.firstOrNull{(it.getAttribute("r").toIntOrNull()?:Int.MAX_VALUE)>target.row})}
  val cell=node("c");cell.setAttribute("r",OfficeLayout.address(target.row,target.column));cell.setAttribute("t","inlineStr");val inline=node("is");inline.appendChild(node("t").apply{textContent=value;setAttributeNS("http://www.w3.org/XML/1998/namespace","xml:space","preserve")});cell.appendChild(inline)
  if(value.matches(Regex("[-+]?[0-9]+(\\.[0-9]+)?"))){cell.removeAttribute("t");cell.removeChild(inline);cell.appendChild(node("v").apply{textContent=value})}
  row.insertBefore(cell,children(row,"c").firstOrNull{(OfficeLayout.address(it.getAttribute("r"))?.column?:Int.MAX_VALUE)>target.column})
  val dim=nodes(d,"dimension").firstOrNull();if(dim!=null){val cells=nodes(d,"c").mapNotNull{OfficeLayout.address(it.getAttribute("r"))};dim.setAttribute("ref",OfficeLayout.address(cells.minOf{it.row},cells.minOf{it.column})+":"+OfficeLayout.address(cells.maxOf{it.row},cells.maxOf{it.column}))}
  modified.add(part)
 }
 fun displayValue(field:Field):String=if(field.value.contains("  [cached: ")&&!field.editable)field.value.substringAfter("  [cached: ").removeSuffix("]")else field.value
 fun save():ByteArray{
  val copy=LinkedHashMap(files)
  for(p in modified){val out=ByteArrayOutputStream();val t=TransformerFactory.newInstance().newTransformer();t.setOutputProperty("encoding","UTF-8");t.transform(DOMSource(xml(p)),StreamResult(out));copy[p]=out.toByteArray()}
  return ArchiveCodec.write(copy)
 }
}
