package com.jc.hub

import android.content.*
import android.content.pm.*
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import com.jc.budget.BudgetProvider
import com.jc.passwords.VaultShortcutProvider
import com.jc.hub.ui.JCTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.*
import java.io.File

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w360dp-h915dp-xhdpi")
class InlineWidgetsUiTest{
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 private lateinit var budget:Context
 private lateinit var vault:Context
 private val master="Synthetic master password 123!"
 private fun isolated(base:Context,pkg:String)=object:ContextWrapper(base){
  override fun getPackageName()=pkg
  override fun getApplicationContext():Context=this
  override fun getNoBackupFilesDir()=File(base.noBackupFilesDir,pkg).apply{mkdirs()}
  override fun getFilesDir()=File(base.filesDir,pkg).apply{mkdirs()}
  override fun getCacheDir()=File(base.cacheDir,pkg).apply{mkdirs()}
  override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences(pkg+"-"+name,mode)
  override fun getDatabasePath(name:String)=base.getDatabasePath(pkg+"-"+name)
  override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?)=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
  override fun openOrCreateDatabase(name:String,mode:Int,factory:android.database.sqlite.SQLiteDatabase.CursorFactory?,handler:android.database.DatabaseErrorHandler?)=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name),factory)
 }
 @Before fun setup(){
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Home tab").fetchSemanticsNodes().isNotEmpty()}
  val base=compose.activity.applicationContext;val pm=base.packageManager;val shadow=Shadows.shadowOf(pm)
  @Suppress("DEPRECATION") val own=pm.getPackageInfo(base.packageName,PackageManager.GET_SIGNATURES).apply{signatures=arrayOf(Signature("3030"))};shadow.installPackage(own)
  fun install(pkg:String,authority:String,provider:ContentProvider):Context{
   val c=isolated(base,pkg);val info=ProviderInfo().apply{this.authority=authority;name=provider.javaClass.name;packageName=pkg;applicationInfo=ApplicationInfo(base.applicationInfo).also{it.packageName=pkg}}
   shadow.installPackage(PackageInfo().apply{packageName=pkg;applicationInfo=info.applicationInfo;providers=arrayOf(info);signatures=own.signatures;versionCode=100})
   provider.attachInfo(c,info);ShadowContentResolver.registerProviderInternal(authority,provider);return c
  }
  budget=install("com.jc.tools.budget","com.jc.tools.budget.panels",BudgetProvider());vault=install("com.jc.tools.passwords","com.jc.tools.passwords.shortcuts",VaultShortcutProvider())
  budget.getSharedPreferences("optional-migration",0).edit().putBoolean("complete",true).commit()
  BudgetStore(budget).use{it.change{BState(accounts=listOf(BAccount(id="first",bank="Example Bank",name="Everyday",opening=125000),BAccount(id="chosen",bank="Example Bank",name="Travel card",type="credit",last4="2222")))}}
  val store=Class.forName("com.jc.passwords.VaultStore").getConstructor(Context::class.java).newInstance(vault);store.javaClass.getMethod("create",CharArray::class.java).invoke(store,master.toCharArray());store.javaClass.getMethod("lock").invoke(store)
  val layouts=HomeLayouts(base);val selected=layouts.save(HomeLayout(name="Inline test",shortcuts=emptyList(),widgets=listOf(Panel(type="budget_quick",account="chosen"),Panel(type="vault_actions"),Panel(type="budget_balance",size="half")),style=HomeStyle(palette="charcoal")));layouts.apply(selected.id)
  assertTrue("Installed snapshot: ${loadDashboard(base).installed}","budget" in loadDashboard(base).installed)
  assertEquals("Inline test",HomeLayouts(base).active().name)
  compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{DashboardHome(101,a.games){}}}}}
  try{compose.waitUntil(15000){compose.onAllNodesWithText("Account quick actions").fetchSemanticsNodes().isNotEmpty()}}catch(t:Throwable){println(compose.onRoot(useUnmergedTree=true).printToString());throw t}
  while(Shadows.shadowOf(compose.activity).nextStartedActivity!=null){}
 }
 @After fun dispose(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 private fun field(label:String,value:String){compose.onNodeWithContentDescription(label,substring=false).performScrollTo().performTextReplacement(value)}
 private fun textField(label:String,value:String){compose.onNodeWithText(label,substring=false).performScrollTo().performTextReplacement(value)}
 @Test fun addsInHubToChosenCardWithoutLaunchingTool(){
  capture("hub-0109-home.png");compose.onNodeWithContentDescription("Account widget expense").performClick()
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Description").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Account",substring=false).assertTextContains("2222",substring=true)
  compose.onNodeWithText("Adding to: Travel card · ••2222 · Example Bank").assertExists()
  field("Amount (CAD)","12.34");field("Description","Synthetic Hub purchase");capture("hub-0109-inline-transaction.png",true)
  compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
  compose.waitUntil(15000){BudgetStore(budget).use{it.state().transactions.size==1}}
  val saved=BudgetStore(budget).use{it.state().transactions.single()};assertEquals("chosen",saved.account);assertEquals(1234L,saved.amount);assertEquals("JC Hub",saved.source);assertNull(Shadows.shadowOf(compose.activity).nextStartedActivity)
 }
 @Test fun screenshotChooserStaysInsideHubAndUsesChosenCard(){compose.onNodeWithContentDescription("Account widget scan").performClick();compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Choose bank screenshots").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithContentDescription("Target account").assertTextContains("2222",substring=true);capture("hub-0109-inline-import.png",true);assertNull(Shadows.shadowOf(compose.activity).nextStartedActivity)}
 @Test fun passwordFormSavesEncryptedInVaultWithoutOpeningIt(){
  compose.onNodeWithContentDescription("Vault widget add").performClick();compose.waitUntil(15000){compose.onAllNodesWithText("Login title").fetchSemanticsNodes().isNotEmpty()}
  textField("Login title","Synthetic Hub login");textField("Username","example@example.invalid");textField("Password","Synthetic-password!78");capture("hub-0109-inline-password.png",true)
  assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
  textField("Vault master password",master);compose.onNode(hasText("Add password",substring=false) and hasClickAction()).performScrollTo().performClick()
  compose.waitUntil(20000){compose.onAllNodesWithText("Password added to Vault").fetchSemanticsNodes().isNotEmpty()}
  val file=File(vault.noBackupFilesDir,"password-vault/vault.jcv");assertFalse(String(file.readBytes(),Charsets.ISO_8859_1).contains("Synthetic-password!78"));assertNull(Shadows.shadowOf(compose.activity).nextStartedActivity)
  val store=Class.forName("com.jc.passwords.VaultStore").getConstructor(Context::class.java).newInstance(vault);store.javaClass.getMethod("unlock",CharArray::class.java).invoke(store,master.toCharArray());val contents=store.javaClass.getMethod("read").invoke(store);val logins=contents.javaClass.getMethod("getLogins").invoke(contents) as List<*>;assertEquals(1,logins.size);assertEquals("Synthetic Hub login",logins.single()!!.javaClass.getMethod("getTitle").invoke(logins.single()));store.javaClass.getMethod("lock").invoke(store)
 }
 @Test fun unboundActionAsksAccountAndCustomizationKeepsChoice(){
  compose.onNodeWithText("Scan",substring=false).performClick();compose.onNodeWithText("Choose account",substring=false).assertExists();compose.onNodeWithText(widgetAccountLabel(BudgetStore(budget).use{it.state().accounts.last()})).performClick();compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Choose bank screenshots").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithContentDescription("Target account").assertTextContains("2222",substring=true)
 }
 @Test fun accountDropdownSavesTheChosenAccountWithoutChangingToolData(){
  val before=BudgetStore(budget).use{it.state()}
  compose.onNodeWithContentDescription("Customize Home").performClick()
  compose.onNodeWithContentDescription("Widget arrangement").performScrollToNode(hasContentDescription("Options Account quick actions"))
  compose.onNodeWithContentDescription("Options Account quick actions").performClick()
  compose.onNodeWithContentDescription("Widget arrangement").performScrollToNode(hasContentDescription("Choose widget account"))
  compose.onNodeWithContentDescription("Choose widget account").performClick()
  compose.onNodeWithText(widgetAccountLabel(before.accounts.first()),substring=false).performClick()
  compose.onNodeWithText("Save",substring=false).performClick()
  compose.runOnIdle{assertEquals("first",HomeLayouts(compose.activity).active().widgets.first().account);assertEquals(before,BudgetStore(budget).use{it.state()})}
 }
 private fun capture(name:String,dialog:Boolean=false){compose.runOnIdle{val v=if(dialog)ShadowDialog.getLatestDialog()?.window?.decorView?:compose.activity.window.decorView else compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
