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
import androidx.compose.ui.unit.dp
import com.jc.hub.data.*
import com.jc.hub.ui.JCTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w320dp-h915dp-xhdpi")
class WidgetActionSizesUiTest{
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @After fun dispose(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 @Test fun allSizesKeepActionsReadableAndChosenCardAt320dp(){
  var size by mutableStateOf("half");var route="";val data=DashboardData(budget=BState(accounts=listOf(BAccount(id="chosen",bank="Example Bank",name="Travel card",type="credit",last4="2222"))))
  compose.activityRule.scenario.onActivity{it.setContent{JCTheme{Surface{Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    WidgetPanel(Panel(type="budget_quick",size=size,account="chosen"),data,Modifier.weight(1f).testTag("account"),{route=it},{},{_,_->},true)
    if(size=="half")Spacer(Modifier.weight(1f))
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    WidgetPanel(Panel(type="vault_actions",size=size),data,Modifier.weight(1f).testTag("vault"),{route=it},{},{_,_->},true)
    if(size=="half")Spacer(Modifier.weight(1f))
   }
  }}}}}
  for(value in listOf("half","wide","compact")){
   compose.runOnIdle{size=value};compose.waitForIdle()
   compose.onNodeWithText("Import",substring=false).performScrollTo().performClick();compose.runOnIdle{assertEquals("scan" to "chosen",budgetWidgetAction(route))}
   compose.onNodeWithContentDescription("Vault widget add").performScrollTo().assertIsDisplayed().performClick();compose.runOnIdle{assertEquals("passwords:add",route)}
   val d=compose.activity.resources.displayMetrics.density
   assertTrue(compose.onNodeWithText("Import",substring=false,useUnmergedTree=true).fetchSemanticsNode().boundsInRoot.width/d>30)
   capture("hub-0109-widgets-$value-320.png")
   for(label in listOf("Import","Search")){
    val layouts=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
    compose.onNodeWithText(label,substring=false,useUnmergedTree=true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult){it(layouts)}
    val text=layouts.single()
    // Native font metrics can round a fractional glyph width down by <1 pixel.
    assertTrue("$label clips at $value",text.getLineRight(0)<=text.size.width+1f)
    assertEquals("$label loses characters at $value",label.length,text.getLineEnd(0,visibleEnd=true))
    assertFalse(text.isLineEllipsized(0))
   }
   capture("hub-0109-widgets-$value-320.png")
  }
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
