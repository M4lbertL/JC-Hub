package com.jc.hub
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import android.net.Uri
import android.content.ContentValues
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ToolPanelsTest{
 @Test fun legacyBridgePreservesRowsAndIsReadOnlyUntilMigrationAcknowledged(){
  val c=RuntimeEnvironment.getApplication();com.jc.hub.data.HubStore(c).use{it.save("tasks","Original task","Details",done=true,id="original-id")}
  val provider=Robolectric.buildContentProvider(ToolPanelsProvider::class.java).create("$HUB_PACKAGE.panels").get()
  val uri=Uri.parse("content://$HUB_PACKAGE.panels/entries/tasks")
  val original=entriesFrom(provider.query(uri,null,null,null,null)).single();Assert.assertEquals("original-id",original.id);Assert.assertTrue(original.done)
  Assert.assertThrows(IllegalArgumentException::class.java){provider.update(uri,entryValues(original.copy(done=false)),null,null)}
  provider.update(Uri.parse("content://$HUB_PACKAGE.panels/migrated/tasks"),ContentValues(),null,null)
  Assert.assertTrue(entriesFrom(provider.query(uri,null,null,null,null)).isEmpty())
  Assert.assertEquals("Original task",com.jc.hub.data.HubStore(c).use{it.list("tasks").single().title})
 }
 @Test fun installCatalogContainsOnlyAvailableToolsAndPlayableGame(){
  Assert.assertEquals(setOf("notes","tasks","budget","autoscroll","passwords","authenticator","pdf"),optionalCatalog.map{it.id}.toSet())
  Assert.assertEquals(listOf("pocketpipes","rooftoprush","shadowvault","flipdistrict","swipegarage","echosteps"),gameCatalog.filter{it.playable}.map{it.id})
  Assert.assertTrue(wipTools.none{it.title=="Passwords"})
  Assert.assertNull(optionalKind(RuntimeEnvironment.getApplication()))
 }
 @Test fun migrationCopiesOnceAndRetainsOriginalBackup(){
  val hub=RuntimeEnvironment.getApplication()
  com.jc.hub.data.HubStore(hub).use{it.save("tasks","Migrate me","Keep details",done=true,id="stable-id")}
  val info=android.content.pm.ProviderInfo().apply{authority="$HUB_PACKAGE.panels";name=ToolPanelsProvider::class.java.name;packageName=HUB_PACKAGE;applicationInfo=hub.applicationInfo}
  val provider=ToolPanelsProvider();provider.attachInfo(hub,info)
  org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(info.authority,provider)
  val pm=org.robolectric.Shadows.shadowOf(hub.packageManager)
  val pkg=android.content.pm.PackageInfo().apply{packageName=HUB_PACKAGE;applicationInfo=hub.applicationInfo;providers=arrayOf(info)}
  pm.installPackage(pkg)
  val tool=object:android.content.ContextWrapper(hub){
   override fun getPackageName()="com.jc.tools.tasks"
   override fun getSharedPreferences(name:String,mode:Int)=hub.getSharedPreferences("tool-test-"+name,mode)
   override fun getDatabasePath(name:String)=hub.getDatabasePath("tool-test-"+name)
   override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?):android.database.sqlite.SQLiteDatabase=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
   override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?,handler:android.database.DatabaseErrorHandler?):android.database.sqlite.SQLiteDatabase=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
  }
  OptionalMigration.ensure(tool)
  val migrated=com.jc.hub.data.HubStore(tool).use{it.list("tasks").single()}
  Assert.assertEquals("stable-id",migrated.id);Assert.assertTrue(migrated.done)
  com.jc.hub.data.HubStore(tool).use{it.delete(migrated.id)}
  OptionalMigration.ensure(tool)
  Assert.assertTrue(com.jc.hub.data.HubStore(tool).use{it.list("tasks").isEmpty()})
  Assert.assertEquals(1,com.jc.hub.data.HubStore(hub).use{it.list("tasks").size})
 }
}
