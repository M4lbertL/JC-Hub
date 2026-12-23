package com.jc.hub.data
import android.content.*
import android.database.*
import android.net.Uri
import android.os.SystemClock
import java.time.LocalDate

/** Foreground-only sessions. Monotonic elapsed time, flushed each second and on pause. */
class PlayClock(private val c:Context){
 private var last:Long?=null
 fun start(){last=SystemClock.elapsedRealtime()}
 fun tick(){val now=SystemClock.elapsedRealtime();val before=last?:return;last=now;val elapsed=(now-before).coerceAtLeast(0);val p=c.getSharedPreferences("game-playtime",0);val day=LocalDate.now().toString();val today=if(p.getString("day","")==day)p.getLong("today",0) else 0
  p.edit().putLong("total",p.getLong("total",0)+elapsed).putLong("today",today+elapsed).putString("day",day).putLong("last_played",System.currentTimeMillis()).apply()
 }
 fun stop(){tick();last=null}
}
class PlaytimeProvider:ContentProvider(){
 override fun onCreate()=true
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
  require(uri.path=="/playtime");val c=requireNotNull(context);val uid=android.os.Binder.getCallingUid()
  if(uid!=android.os.Process.myUid()){
   check(c.packageManager.checkSignatures(uid,android.os.Process.myUid())==android.content.pm.PackageManager.SIGNATURE_MATCH)
   check(c.packageManager.getPackagesForUid(uid)?.contains("com.jc.hub.preview")==true)
  }
  val p=c.getSharedPreferences("game-playtime",0)
  return MatrixCursor(arrayOf("total","today","last_played")).apply{addRow(arrayOf(p.getLong("total",0),if(p.getString("day","")==LocalDate.now().toString())p.getLong("today",0) else 0,p.getLong("last_played",0)))}
 }
 override fun insert(uri:Uri,values:ContentValues?):Uri=throw UnsupportedOperationException()
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
 override fun getType(uri:Uri)="vnd.android.cursor.item/vnd.jc.playtime"
}
