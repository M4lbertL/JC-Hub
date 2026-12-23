package com.jc.hub

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import com.jc.hub.data.*

data class VaultShortcut(val id:String,val title:String)

data class DashboardData(val installed:Set<String> = emptySet(),val entries:Map<String,List<Entry>> = emptyMap(),val totalMs:Long=0,val todayMs:Long=0,val scrollMode:String="Smooth",val scrollSpeed:Int=60,val scrollConnected:Boolean=false,val scrolling:Boolean=false,val errors:Map<String,String> = emptyMap(),val budget:BState?=null,val vaultShortcuts:List<VaultShortcut> = emptyList(),val asOfDate:String=java.time.LocalDate.now().toString()){
 fun rows(kind:String)=entries[kind].orEmpty()
}
internal fun trustedInstalled(c:Context,pkg:String):Boolean=try{c.packageManager.getPackageInfo(pkg,0);c.packageManager.checkSignatures(c.packageName,pkg)==PackageManager.SIGNATURE_MATCH}catch(e:PackageManager.NameNotFoundException){false}
internal fun loadDashboard(c:Context):DashboardData{
 val installed=(optionalCatalog+gameCatalog.filter{it.playable}).filter{trustedInstalled(c,it.packageName)}.map{it.id}.toSet()
 val data=mutableMapOf<String,List<Entry>>();val errors=mutableMapOf<String,String>()
 listOf("notes","tasks","budget").filter{it in installed}.forEach{k->try{data[k]=entriesFrom(c.contentResolver.query(toolUri(k),null,null,null,null))}catch(e:Exception){errors[k]="Could not read ${optionalCatalog.first{it.id==k}.title}. Open the app to retry."}}
 var total=0L;var today=0L;var mode="Smooth";var speed=60;var connected=false;var running=false
 if("pocketpipes" in installed)try{
  c.contentResolver.query(Uri.parse("content://com.jc.games.pocketpipes.panels/playtime"),null,null,null,null)?.use{if(it.moveToFirst()){total=it.getLong(0);today=it.getLong(1)}}
 }catch(e:Exception){errors["pocketpipes"]="Open Pocket Pipes to refresh playtime."}
 if("autoscroll" in installed)try{
  c.contentResolver.query(Uri.parse("content://com.jc.tools.autoscroll.panels/scroll"),null,null,null,null)?.use{if(it.moveToFirst()){mode=it.getString(0);speed=it.getInt(1);connected=it.getInt(2)!=0;running=it.getInt(3)!=0}}
 }catch(e:Exception){errors["autoscroll"]="Open Auto Scroll to refresh its status."}
 var budget:BState?=null
 if("budget" in installed)runCatching{c.contentResolver.query(Uri.parse("content://com.jc.tools.budget.panels/budget"),null,null,null,null)?.use{if(it.moveToFirst())budget=BudgetJson.decode(it.getString(0))}}
 val shortcuts=mutableListOf<VaultShortcut>()
 if("passwords" in installed)runCatching{c.contentResolver.query(Uri.parse("content://com.jc.tools.passwords.shortcuts/frequent"),null,null,null,null)?.use{cursor->while(cursor.moveToNext()&&shortcuts.size<4)shortcuts+=VaultShortcut(cursor.getString(0),cursor.getString(1))}}
 return DashboardData(installed,data,total,today,mode,speed,connected,running,errors,budget,shortcuts)
}
internal fun durationLabel(ms:Long):String{val min=ms/60000;return if(min>=60)"${min/60}h ${min%60}m" else "${min}m"}
