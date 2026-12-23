package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
class ArchiveCodecTest{
 @Test fun roundtrip(){val bytes=byteArrayOf(1,2,3);val zip=ArchiveCodec.write(linkedMapOf("dir/a.txt" to bytes));assertArrayEquals(bytes,ArchiveCodec.read(zip)["dir/a.txt"])}
 @Test fun traversal(){val o=ByteArrayOutputStream();ZipOutputStream(o).use{it.putNextEntry(ZipEntry("../outside"));it.write(1);it.closeEntry()};assertThrows(IllegalArgumentException::class.java){ArchiveCodec.read(o.toByteArray())}}
 @Test fun unsafeNames(){for(n in listOf("/root","a/../b","C:/file","a\\b","a//b"))assertFalse(ArchiveCodec.validName(n));assertTrue(ArchiveCodec.validName("folder/file.txt"))}
}
