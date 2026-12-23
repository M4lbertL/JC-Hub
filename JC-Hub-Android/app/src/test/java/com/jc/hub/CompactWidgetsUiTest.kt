package com.jc.hub
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import com.jc.hub.ui.JCTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w360dp-h915dp-xhdpi")
class CompactWidgetsUiTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @After fun dispose(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 @Test fun compactWidgetsUseShortRowsAndKeepAllUnderlyingForecastAmounts(){
  val today=LocalDate.now();val state=BState(accounts=listOf(BAccount(id="cash",name="Cash")),transactions=listOf(BTx(account="cash",date=today.toString(),description="Groceries",amount=2500)),subscriptions=listOf("A","B","C","D").map{BSubscription(name=it,amount=10000,nextDate=today.toString())})
  val data=DashboardData(budget=state,vaultShortcuts=listOf(VaultShortcut("login","Email")));var route=""
  compose.activityRule.scenario.onActivity{it.setContent{JCTheme{Surface{Column(Modifier.verticalScroll(rememberScrollState())){
   Row{listOf("budget_week","budget_month").forEach{type->WidgetPanel(Panel(type=type,size="half"),data,Modifier.weight(1f).testTag(type),{route=it},{},{_,_->},true)}}
   WidgetPanel(Panel(type="budget_upcoming"),data,Modifier.fillMaxWidth().testTag("upcoming"),{route=it},{},{_,_->},true)
   Box(Modifier.testTag("dock")){OrbitQuickDock(setOf("budget","passwords"),{route=it}){route="more"}}
   WidgetPanel(Panel(type="vault_frequent"),data,Modifier.fillMaxWidth(),{route=it},{},{_,_->},true)
  }}}}}
  val density=compose.activity.resources.displayMetrics.density
  assertTrue(compose.onNodeWithTag("budget_week").fetchSemanticsNode().boundsInRoot.height/density<=140)
  assertTrue(compose.onNodeWithTag("upcoming").fetchSemanticsNode().boundsInRoot.height/density<=275)
  assertTrue(compose.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot.height/density<=100)
  compose.onNodeWithText("C",substring=false).assertExists();compose.onNodeWithText("D",substring=false).assertDoesNotExist()
  compose.onNodeWithText("Scheduled CAD 400.00 · forecasts").assertExists()
  compose.onNodeWithText("Scan",substring=false).performScrollTo().performClick();compose.runOnIdle{assertEquals("budget:action:scan",route)}
  compose.onNodeWithText("Email",substring=false).performScrollTo().performClick();compose.runOnIdle{assertEquals("passwords:entry:login",route)}
  capture()
 }
 private fun capture(){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val d=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(d,"compact-hub-widgets-360.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
