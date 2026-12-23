package com.jc.hub
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import com.jc.hub.ui.JCTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w360dp-h915dp-xhdpi")
class QuickToolsUiTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Before fun start(){compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Home tab").fetchSemanticsNodes().isNotEmpty()}}
 @After fun disposeOpenPanels(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 @Test fun quickToolsIsReachableWithoutInstallingOrReplacingAnyPlugin(){
  compose.onNodeWithText("Quick Tools",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Vault",substring=false).assertExists()
  compose.onNodeWithText("Budget",substring=false).assertExists()
  compose.onNodeWithContentDescription("Close panel").performClick()
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Close panel").fetchSemanticsNodes().isEmpty()}
 }
 @Test fun dashboardWidgetsShowForecastAndRouteVaultTitlesWithoutSecrets(){
  val today=java.time.LocalDate.now()
  val state=BState(accounts=listOf(BAccount(id="cash",name="Cash")),transactions=listOf(BTx(account="cash",date=today.toString(),description="Synthetic groceries",amount=2500)),subscriptions=listOf(BSubscription(name="Synthetic music",amount=500,nextDate=today.plusDays(1).toString())))
  var route=""
  compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{Column(Modifier.verticalScroll(rememberScrollState())){
   val data=DashboardData(budget=state,vaultShortcuts=listOf(VaultShortcut("login","Synthetic login")))
   Row(Modifier.fillMaxWidth()){
    listOf("budget_week","budget_month").forEach{type->WidgetPanel(Panel(type=type,size="half"),data,Modifier.weight(1f),onOpen={route=it},onAdd={},onDone={_,_->},enabled=true)}
   }
   WidgetPanel(Panel(type="budget_upcoming"),data,Modifier.fillMaxWidth(),onOpen={route=it},onAdd={},onDone={_,_->},enabled=true)
   OrbitQuickDock(setOf("budget","passwords"),{route=it}){}
   WidgetPanel(Panel(type="vault_frequent"),data,Modifier.fillMaxWidth(),onOpen={route=it},onAdd={},onDone={_,_->},enabled=true)
  }}}}}
  compose.runOnIdle{val view=compose.activity.window.decorView;val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888);view.draw(android.graphics.Canvas(bitmap));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"orbit-widgets-360.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
  compose.onNodeWithText("Weekly expenses").assertExists();compose.onNodeWithText("Monthly expenses").assertExists()
  compose.onNodeWithText("Synthetic music").assertExists();compose.onNodeWithText("Synthetic login").performScrollTo().performClick()
  compose.runOnIdle{assertEquals("passwords:entry:login",route)}
 }
 @Test fun compactWidgetsKeepTitlesAndActionsUsable(){
  val state=BState(accounts=listOf(BAccount(id="cash",name="Cash")))
  val data=DashboardData(budget=state,vaultShortcuts=listOf(VaultShortcut("login","Synthetic login")))
  var route=""
  compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{Column{
   listOf("budget_week","budget_month","budget_upcoming","vault_frequent").forEach{type->WidgetPanel(Panel(type=type,size="compact"),data,Modifier.fillMaxWidth(),onOpen={route=it},onAdd={},onDone={_,_->},enabled=true)}
   OrbitQuickDock(setOf("budget","passwords"),{route=it},"compact"){}
  }}}}}
  compose.onNodeWithText("Weekly expenses").assertIsDisplayed()
  compose.onNodeWithText("Monthly expenses").assertIsDisplayed()
  compose.onNodeWithText("Synthetic login").performClick()
  compose.runOnIdle{assertEquals("passwords:entry:login",route)}
  compose.runOnIdle{val view=compose.activity.window.decorView;val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888);view.draw(android.graphics.Canvas(bitmap));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"orbit-compact-360.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
 }
}
