package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
class DocumentEngineTest{
 @Test fun dispatch(){assertEquals(DocKind.PDF,DocumentEngine.kind("a.PDF",null));assertEquals(DocKind.CODE,DocumentEngine.kind("test.py","text/plain"));assertEquals(DocKind.MARKDOWN,DocumentEngine.kind("a.md",null));assertEquals(DocKind.WORD,DocumentEngine.kind("a.docx",null));assertEquals(DocKind.UNKNOWN,DocumentEngine.kind("a.exe",null))}
 @Test fun encoding(){for(b in listOf(byteArrayOf(0xef.toByte(),0xbb.toByte(),0xbf.toByte())+"Hello!".toByteArray(),byteArrayOf(0xff.toByte(),0xfe.toByte())+"Hello!".toByteArray(Charsets.UTF_16LE),byteArrayOf(0xfe.toByte(),0xff.toByte())+"Hello!".toByteArray(Charsets.UTF_16BE))){val d=DocumentEngine.decode(b);assertEquals("Hello!",d.text);assertArrayEquals(b,d.encode(d.text))}}
 @Test fun badText(){assertThrows(IllegalArgumentException::class.java){DocumentEngine.decode(byteArrayOf(0xc3.toByte(),0x28))};assertThrows(IllegalArgumentException::class.java){DocumentEngine.decode(byteArrayOf(0,3))}}
 @Test fun bounded(){assertArrayEquals(byteArrayOf(1,2),DocumentEngine.readBounded(byteArrayOf(1,2).inputStream(),2));assertThrows(IllegalArgumentException::class.java){DocumentEngine.readBounded(byteArrayOf(1,2,3).inputStream(),2)}}
 @Test fun markdown(){val h=DocumentEngine.markdownHtml("# Example\n**Bold**\n<script>a</script>\n- [x] Done");assertTrue(h.contains("<h1>Example</h1>"));assertTrue(h.contains("<b>Bold</b>"));assertFalse(h.contains("<script>"));assertTrue(h.contains("&lt;script&gt;"));assertTrue(h.contains("☑"))}
 @Test fun history(){val h=TextHistory("first");h.push("second");h.push("third");assertEquals("second",h.undo());assertEquals("first",h.undo());assertEquals("second",h.redo());h.push("new");assertNull(h.redo())}
}
