package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
class ReaderCodecTest{
 private fun epub(ref:String="chap.xhtml",chapter:String="<html><head><title>One</title></head><body><h1>Chapter</h1><script>bad()</script><p>Read ORBIT</p></body></html>")=ArchiveCodec.write(linkedMapOf(
 "mimetype" to "application/epub+zip".toByteArray(),
 "META-INF/container.xml" to "<container><rootfiles><rootfile full-path='OEBPS/book.opf'/></rootfiles></container>".toByteArray(),
 "OEBPS/book.opf" to "<package><metadata><title>Test</title></metadata><manifest><item id='a' href='$ref' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='a'/></spine></package>".toByteArray(),
 "OEBPS/chap.xhtml" to chapter.toByteArray()))
 @Test fun bookUsesSpineAndStripsActiveContent(){val b=ReaderCodec.epub(epub());assertEquals("Test",b.title);assertEquals("One",b.chapters.single().title);assertTrue(b.chapters[0].text.contains("Read ORBIT"));assertFalse(b.chapters[0].text.contains("bad()"))}
 @Test fun rejectsExternalReferences(){assertThrows(IllegalArgumentException::class.java){ReaderCodec.epub(epub("https://example.com/a.xhtml"))};assertThrows(IllegalArgumentException::class.java){ReaderCodec.resolve("OEBPS/book.opf","../../outside")};assertEquals("Text/chapter one.xhtml",ReaderCodec.resolve("OEBPS/book.opf","../Text/chapter%20one.xhtml"))}
 @Test fun rejectsEntities(){assertThrows(IllegalArgumentException::class.java){ReaderCodec.xml("<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///private'>]><x>&a;</x>".toByteArray())}}
 @Test fun comicNaturalOrder(){val bytes=ArchiveCodec.write(linkedMapOf("10.png" to byteArrayOf(3),"2.png" to byteArrayOf(2),"1.png" to byteArrayOf(1),"notes.txt" to byteArrayOf(0)));assertEquals(listOf("1.png","2.png","10.png"),ReaderCodec.comic(bytes).map{it.first})}
 @Test fun formatRouting(){assertEquals(DocKind.COMIC,DocumentEngine.kind("Sample.cbz",null));assertEquals(DocKind.DATA,DocumentEngine.kind("sample.svg","image/svg+xml"));assertEquals(DocKind.CODE,DocumentEngine.kind("Dockerfile",null));assertEquals(DocKind.DATA,DocumentEngine.kind(".gitignore",null));assertTrue(DocumentEngine.hex(byteArrayOf(65),16,1024).startsWith("00000400"))}
}
