import com.jc.pdf.documents.*
import java.io.File
fun main(){
 val root=File("tooling/fixtures/files")
 val book=ReaderCodec.epub(File(root,"Sample-book.epub").readBytes())
 check(book.title=="Orbit Notes");check(book.chapters.map{it.title}==listOf("Arrival","Return"));check(book.chapters[0].text.contains("ORBIT"))
 val pages=ReaderCodec.comic(File(root,"Sample-comic.cbz").readBytes())
 check(pages.map{it.first}==listOf("Page-01.png","Page-02.png"))
 for(n in listOf("sample.xml","sample.svg"))ReaderCodec.xml(File(root,n).readBytes())
 check(ArchiveCodec.read(File(root,"Sample-archive.zip").readBytes()).size==3)
 println("PASS: actual test-pack EPUB, CBZ, XML, SVG and ZIP opened by the recompiled JC codecs.")
}
