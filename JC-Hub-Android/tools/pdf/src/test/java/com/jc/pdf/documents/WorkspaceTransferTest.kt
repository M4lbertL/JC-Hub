package com.jc.pdf.documents
import org.junit.Test
import org.junit.Assert.*
class WorkspaceTransferTest {
 @Test fun distinguishesNativeLinks(){assertTrue(WorkspaceTransfer.nativeLink("sample.GDOC","application/octet-stream"));assertTrue(WorkspaceTransfer.nativeLink("Untitled","application/vnd.google-apps.spreadsheet"));assertFalse(WorkspaceTransfer.nativeLink("sample.docx",WorkspaceTransfer.DOCX))}
 @Test fun copyKeepsOfficeType(){assertEquals(WorkspaceTransfer.XLSX,WorkspaceTransfer.exportMime("sheet.XLSX","application/octet-stream"));assertEquals("application/octet-stream",WorkspaceTransfer.exportMime("data.bin","*/*"))}
 @Test fun fileNameSafe(){assertEquals("a_b_c.pdf",WorkspaceTransfer.copyName("a/b\\c.pdf"));assertEquals("Document",WorkspaceTransfer.copyName(".."))}
}
