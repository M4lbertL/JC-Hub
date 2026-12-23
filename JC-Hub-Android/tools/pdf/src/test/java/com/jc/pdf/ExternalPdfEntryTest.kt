package com.jc.pdf

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w320dp-h740dp-xhdpi")
class ExternalPdfEntryTest {
    private val uri=Uri.parse("content://test.pdf/document/example")
    private fun viewIntent(uri:Uri=this.uri,mime:String="application/pdf") =
        Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    @Test fun manifestResolvesPdfButKeepsHubPermission() {
        val context=RuntimeEnvironment.getApplication()
        val pm=context.packageManager
        val matches=pm.queryIntentActivities(viewIntent(),PackageManager.MATCH_DEFAULT_ONLY)
        val entry=matches.first { it.activityInfo.name==ExternalPdfActivity::class.java.name }.activityInfo
        assertTrue(entry.exported)
        assertNull(entry.permission)
        val hub=pm.getActivityInfo(android.content.ComponentName(context,PdfActivity::class.java),0)
        assertEquals("com.jc.hub.preview.permission.OPEN_PLUGIN",hub.permission)
        assertFalse(pm.queryIntentActivities(viewIntent(mime="image/png"),PackageManager.MATCH_DEFAULT_ONLY)
            .any { it.activityInfo.name==ExternalPdfActivity::class.java.name })
    }

    @Test fun rejectsUnsupportedAndMissingData() {
        assertEquals(uri,externalPdfUri(viewIntent()))
        assertEquals(uri,externalPdfUri(Intent(Intent.ACTION_VIEW).setData(uri)){ "application/pdf" })
        assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setData(uri)){ "image/png" })
        assertNull(externalPdfUri(viewIntent(Uri.parse("file:///data/private.pdf"))))
        assertNull(externalPdfUri(viewIntent(Uri.parse("https://example.invalid/file.pdf"))))
        assertNull(externalPdfUri(viewIntent(mime="text/plain")))
        assertNull(externalPdfUri(Intent(Intent.ACTION_SEND).setDataAndType(uri,"application/pdf")))
        assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setType("application/pdf")))
    }

    private fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)
        (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()

    @Test fun opensSelectedContentWithoutHubAndShowsPage() {
        val context=RuntimeEnvironment.getApplication()
        val f=File.createTempFile("external-test-", ".pdf",context.cacheDir)
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
        PDDocument().use { d->d.addPage(PDPage());d.addPage(PDPage());d.save(f) }
        val provider=object:ContentProvider(){
            override fun onCreate()=true
            override fun getType(uri:Uri)="application/pdf"
            override fun openFile(uri:Uri,mode:String)=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)
            override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor?=null
            override fun insert(uri:Uri,values:ContentValues?):Uri?=null
            override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
            override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
        }
        ShadowContentResolver.registerProviderInternal("test.pdf",provider)
        val controller=Robolectric.buildActivity(ExternalPdfActivity::class.java,viewIntent()).setup()
        try{
            val a=controller.get()
            assertFalse(a.isFinishing)
            assertTrue(views(a.window.decorView).filterIsInstance<TextView>().any{it.text.toString().contains("Page 1 of 2")})
            assertTrue(views(a.window.decorView).filterIsInstance<TextView>().any{it.contentDescription=="Back"})
        }finally{controller.pause().stop().destroy();f.delete()}
    }
}
