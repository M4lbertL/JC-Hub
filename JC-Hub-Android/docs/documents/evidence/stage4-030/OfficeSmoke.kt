import com.jc.pdf.documents.*
import java.io.File
fun main(args:Array<String>){
 val src=File(args[0]);val out=File(args[1]).apply{mkdirs()}
 for((ext,kind)in listOf("docx" to DocKind.WORD,"xlsx" to DocKind.SHEET,"pptx" to DocKind.SLIDES)){
  val d=OfficeDocument(File(src,"new.$ext").readBytes(),kind);val p=d.parts.first()
  if(kind==DocKind.SHEET){d.setCell(p,"B3","123.45");d.setCell(p,"A2","Synthetic test")}
  else{val f=d.fields(p).first();d.edit(f,"Synthetic test");d.format(f,OfficeLayout.Style(bold=true,points=22,rgb="123456"))}
  File(out,"edited.$ext").writeBytes(d.save())
 }
}
