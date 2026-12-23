package com.jc.hub

import android.content.pm.*
import androidx.activity.ComponentActivity
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

class BudgetUpdateTestActivity:ComponentActivity()
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetUpdateGateTest {
 private fun signing(bytes:String)=SigningInfo().also{Shadows.shadowOf(it).setSignatures(arrayOf(Signature(bytes)))}
 private fun installed(a:ComponentActivity,version:Int,certificate:String="3030"){
  val pm=Shadows.shadowOf(a.packageManager)
  @Suppress("DEPRECATION") val host=a.packageManager.getPackageInfo(a.packageName,0)
  host.signingInfo=signing("3030");pm.installPackage(host)
  pm.installPackage(PackageInfo().apply{packageName="com.jc.tools.budget";versionCode=version;versionName="test-$version";signingInfo=signing(certificate);applicationInfo=ApplicationInfo(a.applicationInfo).also{it.packageName=packageName}})
 }
 @Test fun oldStandaloneAndOldPluginBudgetRequestUpdateInsteadOfOpening(){
  for(version in (2..13)){
   val controller=Robolectric.buildActivity(BudgetUpdateTestActivity::class.java)
   val a=controller.get();val gate=GameInstaller(a){}
   controller.setup();installed(a,version)
   var requests=0;gate.budgetUpdateRequest={requests++}
   gate.openPlugin(optionalCatalog.first{it.id=="budget"},budgetAction="scan",budgetAccount="credit")
   assertEquals("Budget version $version must update",1,requests)
   assertNull("Old scanner must not launch",Shadows.shadowOf(a).nextStartedActivity)
   controller.pause().stop().destroy()
  }
 }
 @Test fun currentBudgetOpensWithTheRequestedWidgetOrScannerRoute(){
  val controller=Robolectric.buildActivity(BudgetUpdateTestActivity::class.java)
  val a=controller.get();val gate=GameInstaller(a){};controller.setup();installed(a,26)
  var requests=0;gate.budgetUpdateRequest={requests++}
  gate.openPlugin(optionalCatalog.first{it.id=="budget"},quickAdd=true,budgetAction="scan",budgetAccount="credit")
  assertEquals(0,requests)
  val intent=Shadows.shadowOf(a).nextStartedActivity
  assertEquals("com.jc.budget.BudgetActivity",intent.component!!.className)
  assertEquals("scan",intent.getStringExtra("budget_action"));assertEquals("credit",intent.getStringExtra("budget_account"));assertTrue(intent.getBooleanExtra("quick_add",false))
 }
 @Test fun untrustedBudgetIsNeitherOpenedNorUpdatedAsATrustedPlugin(){
  val controller=Robolectric.buildActivity(BudgetUpdateTestActivity::class.java)
  val a=controller.get();val gate=GameInstaller(a){};controller.setup();installed(a,26,"4040")
  var requests=0;gate.budgetUpdateRequest={requests++}
  gate.openTool(optionalCatalog.first{it.id=="budget"})
  assertEquals(0,requests);assertNull(Shadows.shadowOf(a).nextStartedActivity)
 }
}
