package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import com.jc.hub.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class SlateThemeUiTest {
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 @Test fun changingAccentPersistsAndKeepsExistingBudgetData(){
  val a=BAccount(id="a",name="Chequing",bank="TD",openingDate="2026-01-01")
  BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(a))}}
  compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(79)}}
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Budget settings").performClick()
  compose.onNodeWithContentDescription("Accent",substring=false).performScrollTo().performClick()
  compose.onNodeWithText("Violet",substring=false).performClick()
  compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().settings.accent=="violet"}}
  compose.onNodeWithText("Close",substring=false).performClick()
  capture("slate-budget-violet.png")
  BudgetStore(compose.activity).use{assertEquals(listOf(a),it.state().accounts)}
 }
 @Test fun allOfferedAccentsRoundTripAcrossLightAndDarkThemes(){
  for(palette in listOf("navy","charcoal","light"))for(accent in listOf("cyan","blue","mint","violet","amber")){
   val state=BState(settings=BSettings(palette=palette,accent=accent)).validate()
   assertEquals(state,BudgetJson.decode(BudgetJson.encode(state)))
   assertNotEquals(budgetColors(state.settings).text,budgetColors(state.settings).cyan)
  }
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
