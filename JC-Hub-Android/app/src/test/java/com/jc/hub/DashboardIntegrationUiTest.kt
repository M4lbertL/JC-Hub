package com.jc.hub
import android.content.*
import android.content.pm.*
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import com.jc.hub.ui.JCTheme
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class DashboardIntegrationUiTest{
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 private fun isolated(base:Context,pkg:String)=object:ContextWrapper(base){
  override fun getPackageName()=pkg
  override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences(pkg+"-"+name,mode)
  override fun getDatabasePath(name:String)=base.getDatabasePath(pkg+"-"+name)
  override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?)=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
  override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?,handler:android.database.DatabaseErrorHandler?)=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
 }
 @Test fun installedAppsSupplyRealDataAndInlineActionsUpdateTheirOwnStores(){
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Home tab").fetchSemanticsNodes().isNotEmpty()}
  val activity=compose.activity
  val base=activity.applicationContext
  base.getSharedPreferences("home-layouts-v1",0).edit().clear().commit();HomeLayouts(base)
  val shadow=Shadows.shadowOf(base.packageManager)
  @Suppress("DEPRECATION") val own=base.packageManager.getPackageInfo(base.packageName,PackageManager.GET_SIGNATURES or PackageManager.GET_PROVIDERS).apply{signatures=arrayOf(Signature("3030"))}
  shadow.installPackage(own)
  HubStore(base).use{it.save("tasks","Pay internet bill","",id="original-task");it.save("notes","Weekend plans","Hiking and a movie",id="original-note");it.save("budget","Income","",210000,id="income");it.save("budget","Housing","",-86000,id="expense")}
  val toolContexts=mutableMapOf<String,Context>()
  optionalCatalog.forEach{app->
   val ctx=isolated(base,app.packageName);toolContexts[app.id]=ctx
   val providerInfo=ProviderInfo().apply{authority="${app.packageName}.panels";name=ToolPanelsProvider::class.java.name;packageName=app.packageName;applicationInfo=ApplicationInfo(base.applicationInfo).also{it.packageName=app.packageName}}
   val pkg=PackageInfo().apply{packageName=app.packageName;applicationInfo=providerInfo.applicationInfo;providers=arrayOf(providerInfo);signatures=own.signatures}
   shadow.installPackage(pkg)
   val provider=ToolPanelsProvider();provider.attachInfo(ctx,providerInfo)
   org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(providerInfo.authority,provider)
  }
  val snapshot=loadDashboard(base)
  Assert.assertEquals("Installed app detection",optionalCatalog.map{it.id}.toSet(),snapshot.installed)
  Assert.assertTrue("Provider errors: ${snapshot.errors}",snapshot.errors.isEmpty())
  Assert.assertEquals("Migrated task snapshot",listOf("original-task"),snapshot.rows("tasks").map{it.id})
  compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{DashboardHome(1,a.games){}}}}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Quick shortcuts").fetchSemanticsNodes().isNotEmpty()}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Complete Pay internet bill").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Home cards").performScrollToNode(hasContentDescription("Complete Pay internet bill"))
  compose.onNodeWithText("1240.00").assertExists()
  capture("dashboard-everyday-widgets.png")
  compose.onNodeWithText("Add task",substring=false).performClick()
  compose.onNodeWithText("Title",substring=false).performTextInput("Created in Hub")
  compose.onNodeWithText("Save",substring=false).performClick()
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Complete Created in Hub").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Complete Created in Hub").performClick()
  compose.waitUntil(10000){HubStore(toolContexts.getValue("tasks")).use{it.list("tasks").any{e->e.title=="Created in Hub"&&e.done}}}
  HubStore(base).use{Assert.assertEquals(listOf("original-task"),it.list("tasks").map{e->e.id})}
  compose.onNodeWithContentDescription("Customize Home").performClick()
  compose.onNodeWithContentDescription("Home tab").assertIsDisplayed()
  capture("dashboard-widget-studio.png")
  val budgetId=HomeLayouts(activity).active().widgets.first{it.type=="budget_balance"}.id
  val density=activity.resources.displayMetrics.density
  compose.onNodeWithContentDescription("Widget arrangement").performScrollToNode(hasContentDescription("Drag Budget balance"))
  compose.mainClock.autoAdvance=false
  compose.onNodeWithContentDescription("Drag Budget balance").performTouchInput{down(center)}
  compose.mainClock.advanceTimeBy(750)
  compose.onNodeWithContentDescription("Widget card $budgetId").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Moving"))
  compose.onNodeWithContentDescription("Drag Budget balance").performTouchInput{moveBy(androidx.compose.ui.geometry.Offset(0f,-140*density),delayMillis=180);up()}
  compose.mainClock.advanceTimeBy(500);compose.mainClock.autoAdvance=true
  compose.onNodeWithContentDescription("Add widget").performClick()
  compose.onNodeWithContentDescription("Add Tasks summary widget").performScrollTo().performClick()
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Close panel").fetchSemanticsNodes().isEmpty()}
  compose.onNodeWithContentDescription("Theme").performClick()
  compose.onNodeWithText("Light",substring=false).performClick()
  compose.onNodeWithContentDescription("Done").performClick()
  compose.onNodeWithContentDescription("Save",substring=false).performClick()
  compose.runOnIdle{Assert.assertEquals("light",HomeLayouts(activity).active().style.palette);Assert.assertEquals("budget_balance",HomeLayouts(activity).active().widgets.first().type);Assert.assertEquals(HomeLayouts(activity).active().widgets.map{it.type}.toString(),"tasks_summary",HomeLayouts(activity).active().widgets.last().type)}
  compose.onNodeWithContentDescription("Home cards").performScrollToNode(hasContentDescription("Add task"))
  compose.onNodeWithContentDescription("Add task").performClick()
  capture("dashboard-light-entry-editor.png")
  compose.onNodeWithText("Title",substring=false).performTextInput("Light theme task")
  compose.onNodeWithText("Save",substring=false).performClick()
  compose.waitUntil(10000){HubStore(toolContexts.getValue("tasks")).use{it.list("tasks").any{e->e.title=="Light theme task"}}}
  compose.waitUntil(10000){compose.onAllNodesWithContentDescription("Switch layout").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Switch layout").performClick()
  capture("dashboard-saved-layouts.png")
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val bitmap=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(bitmap));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!);dir.mkdirs();java.io.File(dir,name).outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
