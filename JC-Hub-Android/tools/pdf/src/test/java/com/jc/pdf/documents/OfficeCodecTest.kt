package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
class OfficeCodecTest{
 @Test fun csvRoundtrip(){val s="name,amount,note\r\n\"A,B\",12,\"hello\nworld\"\r\nX,2,\"say \"\"hi\"\"\"";val rows=TableCodec.parse(s);assertEquals("A,B",rows[1][0]);assertEquals("hello\nworld",rows[1][2]);assertEquals(rows,TableCodec.parse(TableCodec.encode(rows)))}
 @Test fun malformed(){assertThrows(IllegalArgumentException::class.java){TableCodec.parse("\"unclosed")};assertThrows(IllegalArgumentException::class.java){TableCodec.parse("\"a\"b")}}
 private fun zip(part:String,xml:String)=ArchiveCodec.write(linkedMapOf("[Content_Types].xml" to "<Types/>".toByteArray(),part to xml.toByteArray(),"preserve.bin" to byteArrayOf(42)))
 @Test fun word(){val p="word/document.xml";val d=OfficeDocument(zip(p,"<w:document xmlns:w='urn:w'><w:t>Original</w:t></w:document>"),DocKind.WORD);d.edit(d.fields(p)[0],"New & safe");val out=d.save();assertArrayEquals(byteArrayOf(42),ArchiveCodec.read(out)["preserve.bin"]);assertEquals("New & safe",OfficeDocument(out,DocKind.WORD).fields(p)[0].value)}
 @Test fun sheet(){val p="xl/worksheets/sheet1.xml";val d=OfficeDocument(zip(p,"<worksheet xmlns='urn:x'><c r='A1'><v>42</v></c><c r='B1'><f>A1*2</f><v>84</v></c></worksheet>"),DocKind.SHEET);val fields=d.fields(p);assertFalse(fields[1].editable);assertThrows(IllegalArgumentException::class.java){d.edit(fields[1],"bad")};d.edit(fields[0],"50");assertEquals("50",OfficeDocument(d.save(),DocKind.SHEET).fields(p)[0].value)}
 @Test fun slide(){val p="ppt/slides/slide1.xml";val d=OfficeDocument(zip(p,"<p:sld xmlns:p='urn:p' xmlns:a='urn:a'><a:t>Slide</a:t></p:sld>"),DocKind.SLIDES);d.edit(d.fields(p)[0],"Updated");assertEquals("Updated",OfficeDocument(d.save(),DocKind.SLIDES).fields(p)[0].value)}
 @Test fun rejectDtd(){val p="word/document.xml";val d=OfficeDocument(zip(p,"<!DOCTYPE a [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><a>&x;</a>"),DocKind.WORD);assertThrows(IllegalArgumentException::class.java){d.fields(p)}}
}
