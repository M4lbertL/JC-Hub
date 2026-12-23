package com.jc.hub

import android.app.Activity
import android.content.Intent
import android.content.pm.*
import com.jc.hub.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

class PluginGateActivity:Activity(){
 var rootTask=true
 override fun getPackageName()="com.jc.tools.budget"
 override fun isTaskRoot()=rootTask
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PluginAccessTest{
 @Test fun pluginsUseExplicitScreensInTheHubTask(){
  assertEquals(13,Plugins.all.map{it.packageName}.distinct().size)
  Plugins.all.forEach{p->val intent=pluginScreenIntent(p);assertEquals(p.packageName,intent.component!!.packageName);assertEquals(p.activityName,intent.component!!.className);assertNull(intent.action);assertTrue(intent.categories.isNullOrEmpty());assertEquals(0,intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)}
 }
 @Test fun remindersAndHelperRoutesOpenHubBeforePlugins(){
  val intent=pluginHubIntent("budget",Intent().putExtra("budget_action","bills").putExtra("budget_account","credit-1").putExtra("untrusted_extra","ignored"))
  assertEquals(Plugins.HUB,intent.component!!.packageName);assertEquals("com.jc.hub.MainActivity",intent.component!!.className)
  assertEquals("budget",intent.getStringExtra("plugin_id"));assertEquals("bills",intent.getStringExtra("plugin_action"));assertFalse(intent.hasExtra("untrusted_extra"))
  assertNotEquals(0,intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP)
  val home=pluginHubIntent();assertFalse(home.hasExtra("plugin_id"))
  assertFalse(pluginHubIntent("other",Intent().putExtra("budget_action","invalid")).hasExtra("plugin_action"))
 }
 @Test fun aPluginCannotOpenWithoutTheSignedHub(){
  val activity=Robolectric.buildActivity(PluginGateActivity::class.java).setup().get()
  val pm=Shadows.shadowOf(activity.packageManager);pm.removePackage(Plugins.HUB)
  assertFalse(ensureHubEntry(activity));assertTrue(activity.isFinishing)
 }
 @Test fun aDifferentSignerCannotActAsHub(){
  val activity=Robolectric.buildActivity(PluginGateActivity::class.java).setup().get();installMatchingPackages(activity)
  Shadows.shadowOf(activity.packageManager).installPackage(PackageInfo().apply{packageName=Plugins.HUB;applicationInfo=ApplicationInfo(activity.applicationInfo).also{it.packageName=Plugins.HUB};signatures=arrayOf(Signature("4040"))})
  assertFalse(ensureHubEntry(activity));assertTrue(activity.isFinishing);assertNull(Shadows.shadowOf(activity).nextStartedActivity)
 }
 @Test fun oldStandaloneTasksReturnThroughHubButHubChildrenStayOpen(){
  val activity=Robolectric.buildActivity(PluginGateActivity::class.java).setup().get();installMatchingPackages(activity)
  assertFalse(ensureHubEntry(activity));val intent=Shadows.shadowOf(activity).nextStartedActivity
  assertEquals(Plugins.HUB,intent.component!!.packageName);assertEquals("budget",intent.getStringExtra("plugin_id"));assertTrue(activity.isFinishing)
  val child=Robolectric.buildActivity(PluginGateActivity::class.java).setup().get();child.rootTask=false
  assertTrue(ensureHubEntry(child));assertFalse(child.isFinishing)
 }
 private fun installMatchingPackages(a:Activity){
  val pm=Shadows.shadowOf(a.packageManager)
  listOf(Plugins.HUB,a.packageName).forEach{pkg->pm.installPackage(PackageInfo().apply{packageName=pkg;applicationInfo=ApplicationInfo(a.applicationInfo).also{it.packageName=pkg};@Suppress("DEPRECATION") signatures=arrayOf(Signature("3030"))})}
 }
}
