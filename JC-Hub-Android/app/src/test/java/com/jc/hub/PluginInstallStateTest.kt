package com.jc.hub
import android.content.pm.*
import androidx.activity.ComponentActivity
import com.jc.hub.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
class PluginStateActivity:ComponentActivity()
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class PluginInstallStateTest {
 private fun sign()=SigningInfo().also{Shadows.shadowOf(it).setSignatures(arrayOf(Signature("3030")))}
 private fun install(a:ComponentActivity,spec:PluginSpec,version:Int,protected:Boolean){
  val pm=Shadows.shadowOf(a.packageManager)
  @Suppress("DEPRECATION") val host=a.packageManager.getPackageInfo(a.packageName,PackageManager.GET_ACTIVITIES)
  host.signingInfo=sign();pm.installPackage(host)
  pm.installPackage(PackageInfo().apply{packageName=spec.packageName;versionCode=version;versionName="fixture";signingInfo=sign();applicationInfo=ApplicationInfo(a.applicationInfo).also{it.packageName=spec.packageName}
   activities=arrayOf(ActivityInfo().apply{name=spec.activityName;packageName=spec.packageName;exported=true;permission=if(protected)Plugins.OPEN_PERMISSION else null})})
 }
 @Test fun allCurrentPluginsRemainPluginsAcrossHubUpdates(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();val gate=GameInstaller(a){};c.setup()
  val bundled=org.json.JSONObject(a.assets.open("optional/index.json").bufferedReader().use{it.readText()})
  for(game in optionalCatalog+gameCatalog){val spec=Plugins.byId(game.id)!!;val current=maxOf(spec.minimumVersion.toInt(),bundled.optInt(spec.packageName,0));install(a,spec,current,true);val state=gate.state(game);assertTrue(game.id,state.installed);assertFalse(game.id,state.requiresConversion);assertFalse(game.id,state.update);assertEquals("Plugin added",state.text)}
 }
 @Test fun outdatedPluginNeedsUpdateWithoutConversionLabel(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();val gate=GameInstaller(a){};c.setup();val g=optionalCatalog.first{it.id=="budget"};install(a,Plugins.byId(g.id)!!,13,true)
  val s=gate.state(g);assertTrue(s.update);assertFalse(s.requiresConversion);assertTrue(s.text.contains("plugin update available"))
 }
 @Test fun newerInstalledPluginDoesNotDowngradeOrReconvert(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();val gate=GameInstaller(a){};c.setup();val g=optionalCatalog.first{it.id=="notes"};install(a,Plugins.byId(g.id)!!,99,true)
  val s=gate.state(g);assertFalse(s.update);assertFalse(s.requiresConversion);assertEquals("Plugin added",s.text)
 }
 @Test fun actualStandaloneStillOffersConversionRegardlessOfVersion(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();val gate=GameInstaller(a){};c.setup();val g=optionalCatalog.first{it.id=="budget"};install(a,Plugins.byId(g.id)!!,14,false)
  val s=gate.state(g);assertTrue(s.requiresConversion);assertTrue(s.update);assertTrue(s.text.contains("convert to Hub plugin"))
 }
 @Test fun everyBundledPluginFitsTheActualInstallerSizeLimit(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();c.setup()
  val index=org.json.JSONObject(a.assets.open("optional/index.json").bufferedReader().use{it.readText()})
  for(pkg in index.keys())a.assets.open("optional/$pkg.apk").use{stream->
   val bytes=stream.available().toLong();assertTrue(pkg,bytes>0);assertTrue("$pkg is too large to install through Hub",bytes<=PLUGIN_APK_MAX_BYTES)
  }
 }
 @Test fun currentSignedStandaloneBudgetOpensWithoutConversion(){
  val c=Robolectric.buildActivity(PluginStateActivity::class.java);val a=c.get();val gate=GameInstaller(a){};c.setup()
  val spec=Plugins.byId("budget")!!;install(a,spec,26,false)
  val info=a.packageManager.getPackageInfo(spec.packageName,PackageManager.GET_META_DATA)
  info.applicationInfo!!.metaData=android.os.Bundle().apply{putBoolean("com.jc.budget.STANDALONE",true)}
  Shadows.shadowOf(a.packageManager).installPackage(info)
  val game=optionalCatalog.first{it.id=="budget"};val state=gate.state(game)
  assertTrue(state.installed);assertFalse(state.requiresConversion);assertFalse(state.update)
  gate.openTool(game)
  assertEquals("com.jc.budget.BudgetActivity",Shadows.shadowOf(a).nextStartedActivity.component!!.className)
 }
}
