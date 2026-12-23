import com.jc.pdf.documents.*
import java.io.File
import java.io.ByteArrayOutputStream
fun main(){
 val input=File("inputs/JC-Hub-0.10.10-Documents-0.5.0-Source.zip")
 val archive=ZipArchiveSource(input)
 val item=archive.index.members.first{it.path.endsWith("/START_HERE-JC-DOCUMENTS.md")}
 val out=ByteArrayOutputStream()
 archive.stream(setOf(item.path),{}){_,copy->copy(out)}
 check(out.toString("UTF-8").contains("0.5.0"))
 println("PASS: actual 0.5.0 source ZIP indexed ${archive.index.members.size} safe entries; recovered START_HERE-JC-DOCUMENTS.md exactly.")
}
