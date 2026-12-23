package com.jc.pdf
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w320dp-h740dp-xhdpi")
class PdfUiTest{
 private fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{views(v.getChildAt(it))}else emptyList()
 @Test fun narrowViewerOpensAndChangesPage(){
  val context=RuntimeEnvironment.getApplication();val pm=Shadows.shadowOf(context.packageManager)
  val signature=arrayOf(Signature("3030"))
  @Suppress("DEPRECATION") val own=context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_SIGNATURES).apply{signatures=signature}
  pm.installPackage(own);pm.installPackage(PackageInfo().apply{packageName="com.jc.hub.preview";signatures=signature})
  val controller=Robolectric.buildActivity(PdfWorkspaceActivity::class.java);val a=controller.get()
  Shadows.shadowOf(a).setIsTaskRoot(false);controller.create().start().resume().visible()
  val f=java.io.File(context.cacheDir,"synthetic.pdf");PDDocument().use{d->val page=PDPage();d.addPage(page);d.addPage(PDPage());com.tom_roush.pdfbox.pdmodel.PDPageContentStream(d,page).use{cs->cs.beginText();cs.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA_BOLD,24f);cs.newLineAtOffset(65f,700f);cs.showText("Sample project document");cs.endText();cs.beginText();cs.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA,14f);cs.newLineAtOffset(65f,650f);cs.showText("Synthetic PDF preview - page one");cs.endText()};d.save(f)}
  val result=PdfActivity::class.java.getDeclaredMethod("onActivityResult",Int::class.javaPrimitiveType,Int::class.javaPrimitiveType,Intent::class.java);result.isAccessible=true;result.invoke(a,1,android.app.Activity.RESULT_OK,Intent().setData(Uri.fromFile(f)))
  fun all()=views(a.window.decorView)
  assertTrue(all().filterIsInstance<TextView>().any{it.text.toString().contains("Page 1 of 2")})
  val view=a.window.decorView
  val w=640;val h=1480
  view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));view.layout(0,0,w,h)
  val image=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888)
  view.draw(android.graphics.Canvas(image))
  val pageView=views(view).first{it.javaClass.simpleName=="PageImage"}
  assertTrue("Rendered page has nonzero layout",pageView.width>0&&pageView.height>0)
  val location=IntArray(2);pageView.getLocationInWindow(location)
  assertTrue("Rendered PDF lies inside viewport: ${location.toList()}",location[1] in 0 until h)
  val point=image.getPixel((location[0]+20).coerceIn(0,w-1),(location[1]+20).coerceIn(0,h-1))
  assertTrue("PDF paper should be white, not a blank viewport: ${Integer.toHexString(point)}",android.graphics.Color.red(point)>220&&android.graphics.Color.green(point)>220&&android.graphics.Color.blue(point)>220)
  val folder=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
  java.io.File(folder,"pdf-viewer-320.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
  image.recycle()
  all().filterIsInstance<Button>().first{it.contentDescription=="Next page"}.performClick()
  assertTrue(all().filterIsInstance<TextView>().any{it.text.toString().contains("Page 2 of 2")})
  controller.pause().stop().destroy();f.delete()
 }
}
