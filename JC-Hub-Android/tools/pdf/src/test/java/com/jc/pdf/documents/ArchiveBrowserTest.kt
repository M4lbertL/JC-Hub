package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
import java.io.*
import java.util.zip.*
class ArchiveBrowserTest{
 @Test fun largeArchiveIndexAndSelect() {
  val f=File.createTempFile("jc-archive",".zip")
  try{
   ZipOutputStream(f.outputStream()).use{z->repeat(2501){i->z.putNextEntry(ZipEntry("project/src/f$i.txt"));z.write("sample $i".toByteArray());z.closeEntry()};z.putNextEntry(ZipEntry("empty/"));z.closeEntry()}
   val archive=ZipArchiveSource(f);val index=archive.index
   assertEquals(listOf("empty","project"),index.list("").map{it.name})
   assertEquals(2501,index.list("project/src").size);assertEquals(2502,index.scope(index.list("")).size)
   val b=ByteArrayOutputStream();archive.stream(setOf("project/src/f2500.txt"),{}){_,copy->copy(b)}
   assertEquals("sample 2500",b.toString("UTF-8"))
  }finally{f.delete()}
 }
 @Test fun filtersUnsafePathsAndDuplicatePaths(){
  val x=ArchiveIndex(listOf(ArchiveMember("../secret",1,false,0),ArchiveMember("a/../b",1,false,1),ArchiveMember("/absolute",1,false,2),ArchiveMember("x\\y",1,false,3),ArchiveMember("a",1,false,4),ArchiveMember("a",1,false,5),ArchiveMember("ok",1,false,6)))
  assertEquals(6,x.skipped);assertEquals(listOf("ok"),x.members.map{it.path})
  assertEquals("folder/file",ArchiveIndex.safePath("./folder/file"))
 }
 @Test fun collisionAndFolderSelection(){
  val x=ArchiveIndex(listOf(ArchiveMember("a",1,false,0),ArchiveMember("a/b/c.txt",5,false,1),ArchiveMember("a/d.txt",6,false,2),ArchiveMember("empty",0,true,3)))
  assertEquals(1,x.skipped);assertEquals(2,x.list("a").size);assertEquals(setOf("a/b/c.txt","a/d.txt"),x.scope(x.list("").filter{it.name=="a"}));assertEquals(11L,x.total(setOf("a/b/c.txt","a/d.txt")))
 }
 @Test fun formats(){for(n in listOf("a.rar","a.7z","a.zip","a.tar.gz","a.tar.zst","a.tgz","a.xz","a.cab"))assertEquals(n,DocKind.ZIP,DocumentEngine.kind(n,null));assertEquals(DocKind.WORD,DocumentEngine.kind("a.docx","application/zip"))}
 @Test fun cancelStreaming(){val b=ByteArrayOutputStream();assertThrows(InterruptedIOException::class.java){copyBounded(ByteArrayInputStream(ByteArray(50000)),b){throw InterruptedIOException()}};assertEquals(0,b.size())}
}
