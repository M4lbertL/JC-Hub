package com.jc.hub.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Stable package IDs preserve the data owned by each installed plugin. */
data class PluginSpec(val id:String,val packageName:String,val activityName:String,val minimumVersion:Long)
object Plugins {
 const val HUB="com.jc.hub.preview"
 const val OPEN_PERMISSION="$HUB.permission.OPEN_PLUGIN"
 val all=listOf(
  PluginSpec("authenticator","com.jc.tools.authenticator","com.jc.authenticator.AuthenticatorActivity",1),
  PluginSpec("pdf","com.jc.tools.pdf","com.jc.pdf.PdfActivity",1),
  PluginSpec("passwords","com.jc.tools.passwords","com.jc.passwords.PasswordsActivity",3),
  PluginSpec("notes","com.jc.tools.notes","com.jc.hub.MainActivity",5),
  PluginSpec("tasks","com.jc.tools.tasks","com.jc.hub.MainActivity",5),
  PluginSpec("budget","com.jc.tools.budget","com.jc.budget.BudgetActivity",14),
  PluginSpec("autoscroll","com.jc.tools.autoscroll","com.jc.hub.MainActivity",5),
  PluginSpec("pocketpipes","com.jc.games.pocketpipes","com.jc.games.pocketpipes.MainActivity",7),
  PluginSpec("rooftoprush","com.jc.games.rooftoprush","com.jc.games.rooftoprush.MainActivity",4),
  PluginSpec("shadowvault","com.jc.games.shadowvault","com.jc.games.shadowvault.MainActivity",4),
  PluginSpec("flipdistrict","com.jc.games.flipdistrict","com.jc.games.flipdistrict.MainActivity",12),
  PluginSpec("swipegarage","com.jc.games.swipegarage","com.jc.games.swipegarage.MainActivity",8),
  PluginSpec("echosteps","com.jc.games.echosteps","com.jc.games.echosteps.MainActivity",4)
 )
 fun byId(id:String)=all.firstOrNull{it.id==id}
 fun byPackage(packageName:String)=all.firstOrNull{it.packageName==packageName}
}

/** No MAIN/LAUNCHER lookup and no new task: plugin screens join Hub's task. */
fun pluginScreenIntent(spec:PluginSpec)=Intent().setComponent(ComponentName(spec.packageName,spec.activityName))

/** Notifications and helper shortcuts enter Hub first. Copy only supported routing fields. */
fun pluginHubIntent(pluginId:String="",source:Intent?=null):Intent=Intent()
 .setComponent(ComponentName(Plugins.HUB,"com.jc.hub.MainActivity"))
 .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
 .apply{
  if(Plugins.byId(pluginId)!=null)putExtra("plugin_id",pluginId)
  source?.getStringExtra("budget_action")?.takeIf{it in setOf("bills","account","scan","financing","subscriptions","calendar","income","expense")}?.let{putExtra("plugin_action",it)}
  source?.getStringExtra("budget_account")?.takeIf{it.length<=100}?.let{putExtra("plugin_account",it)}
  if(source?.getBooleanExtra("quick_add",false)==true)putExtra("plugin_quick_add",true)
 }

fun trustedHubInstalled(c:Context):Boolean=try{
 @Suppress("DEPRECATION") c.packageManager.getPackageInfo(Plugins.HUB,0)
 c.packageManager.checkSignatures(c.packageName,Plugins.HUB)==PackageManager.SIGNATURE_MATCH
}catch(e:PackageManager.NameNotFoundException){false}

/** Also handles an old notification/task retained from the standalone build. */
fun ensureHubEntry(activity:Activity):Boolean{
 val spec=Plugins.byPackage(activity.packageName)?:return true
 if(!trustedHubInstalled(activity)){activity.finish();return false}
 if(activity.isTaskRoot){
  runCatching{activity.startActivity(pluginHubIntent(spec.id,activity.intent))}
  activity.finish();return false
 }
 @Suppress("DEPRECATION")
 activity.setTaskDescription(android.app.ActivityManager.TaskDescription("JC Hub"))
 return true
}
