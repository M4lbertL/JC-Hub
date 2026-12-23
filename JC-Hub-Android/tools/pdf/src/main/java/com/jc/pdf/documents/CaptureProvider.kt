package com.jc.pdf.documents
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
/** Narrow, grant-only camera destination. No arbitrary path or document access. */
class CaptureProvider:ContentProvider(){
 override fun onCreate()=true
 private fun file(uri:Uri):File {
  require(uri.pathSegments.size==1&&uri.lastPathSegment?.matches(Regex("capture-[a-f0-9-]{36}\\.jpg"))==true){"Invalid capture URI"}
  return File(requireNotNull(context).cacheDir,requireNotNull(uri.lastPathSegment))
 }
 override fun getType(uri:Uri)="image/jpeg"
 override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor=ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.parseMode(mode))
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor?{
  val f=file(uri);val cols=projection?:arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
  return MatrixCursor(cols).apply{addRow(cols.map{when(it){OpenableColumns.DISPLAY_NAME->f.name;OpenableColumns.SIZE->f.length();else->null}})}
 }
 override fun insert(uri:Uri,values:ContentValues?):Uri?=null
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
}
