package com.jc.pdf
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.*
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.encryption.*
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PdfEngineTest{
 @Before fun setup(){PDFBoxResourceLoader.init(RuntimeEnvironment.getApplication())}
 private fun document(text:String)=PDDocument().apply{
  val p=PDPage();addPage(p);PDPageContentStream(this,p).use{it.beginText();it.setFont(PDType1Font.HELVETICA,16f);it.newLineAtOffset(72f,700f);it.showText(text);it.endText()}
 }
 @Test fun syntheticMergeRenderSplitAndProtect(){
  document("Synthetic document one").use{d->
   document("Synthetic document two").use{PDFMergerUtility().appendDocument(d,it)}
   assertEquals(2,d.numberOfPages)
   assertTrue(PDFTextStripper().getText(d).contains("Synthetic document two"))
   val image=PDFRenderer(d).renderImage(0,0.5f);assertTrue(image.width>0);image.recycle()
   PDDocument().use{split->
    split.importPage(d.getPage(1));assertEquals(1,split.numberOfPages)
    val policy=StandardProtectionPolicy("synthetic owner password","synthetic user password",AccessPermission());policy.encryptionKeyLength=256;policy.isPreferAES=true;split.protect(policy)
    val bytes=ByteArrayOutputStream().also{split.save(it)}.toByteArray()
    assertThrows(InvalidPasswordException::class.java){PDDocument.load(bytes).close()}
    PDDocument.load(bytes,"synthetic user password").use{opened->assertTrue(opened.isEncrypted);assertTrue(PDFTextStripper().getText(opened).contains("Synthetic document two"))}
   }
  }
 }
}
