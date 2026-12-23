package com.jc.passwords

import android.content.*
import android.content.pm.PackageManager
import android.database.*
import android.net.Uri
import android.os.Binder
import org.json.JSONArray
import org.json.JSONObject

/** Only IDs and display titles leave the encrypted vault; credentials never enter this cache. */
internal object VaultShortcuts {
 const val URI="content://com.jc.tools.passwords.shortcuts/frequent"
 private fun prefs(c:Context)=c.getSharedPreferences("hub-shortcuts",0)
 fun enabled(c:Context)=prefs(c).getBoolean("enabled",true)
 fun setEnabled(c:Context,value:Boolean){prefs(c).edit().putBoolean("enabled",value).apply();if(!value)prefs(c).edit().remove("rows").apply();c.contentResolver.notifyChange(Uri.parse(URI),null)}
 fun used(c:Context,id:String){val p=prefs(c);val usage=runCatching{JSONObject(p.getString("usage","{}")!!)}.getOrDefault(JSONObject());usage.put(id,(usage.optLong(id)+1).coerceAtMost(1_000_000));p.edit().putString("usage",usage.toString()).apply()}
 fun publish(c:Context,contents:VaultContents){
  if(!enabled(c))return
  val p=prefs(c);val usage=runCatching{JSONObject(p.getString("usage","{}")!!)}.getOrDefault(JSONObject())
  val rows=JSONArray();contents.logins.sortedWith(compareByDescending<Login>{usage.optLong(it.id)}.thenByDescending{it.favourite}.thenBy{it.title.lowercase()}).take(4).forEach{rows.put(JSONObject().put("id",it.id).put("title",it.title))}
  val text=rows.toString();if(text!=p.getString("rows",null)){p.edit().putString("rows",text).apply();c.contentResolver.notifyChange(Uri.parse(URI),null)}
  val current=contents.logins.map{it.id}.toSet();val cleaned=JSONObject();usage.keys().forEach{if(it in current)cleaned.put(it,usage.optLong(it))};p.edit().putString("usage",cleaned.toString()).apply()
 }
 fun rows(c:Context):List<Pair<String,String>>{
  if(!enabled(c))return emptyList()
  return runCatching{val a=JSONArray(prefs(c).getString("rows","[]"));List(minOf(4,a.length())){a.getJSONObject(it).let{it.getString("id") to it.getString("title")}}}.getOrDefault(emptyList())
 }
}
class VaultShortcutProvider:ContentProvider(){
 override fun onCreate()=true
 override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
  trusted();val c=requireNotNull(context)
  require(uri.toString()==VaultShortcuts.URI)
  return MatrixCursor(arrayOf("id","title")).apply{VaultShortcuts.rows(c).forEach{addRow(arrayOf(it.first,it.second))};setNotificationUri(c.contentResolver,uri)}
 }
 private fun trusted(){
  val c=requireNotNull(context);val uid=Binder.getCallingUid()
  if(uid!=android.os.Process.myUid()){
   check(c.packageManager.checkSignatures(uid,android.os.Process.myUid())==PackageManager.SIGNATURE_MATCH)
   check(c.packageManager.getPackagesForUid(uid)?.contains("com.jc.hub.preview")==true)
  }
 }
 override fun call(method:String,arg:String?,extras:android.os.Bundle?):android.os.Bundle{trusted();val writer=VaultHubWrites(requireNotNull(context));return when(method){"hub_inline"->writer.status();"hub_add_login"->writer.add(requireNotNull(extras));else->throw UnsupportedOperationException()}}
 override fun getType(uri:Uri)="vnd.android.cursor.dir/vnd.jc.vault-shortcut"
 override fun insert(uri:Uri,values:ContentValues?):Uri?=throw UnsupportedOperationException()
 override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=throw UnsupportedOperationException()
 override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=throw UnsupportedOperationException()
}
