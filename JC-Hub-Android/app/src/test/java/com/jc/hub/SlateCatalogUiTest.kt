package com.jc.hub

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class SlateCatalogUiTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Test fun toolAndGameEntriesUseAppArtworkAndKeepNavigationWorking(){
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Tools tab").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithContentDescription("Tools tab").performClick()
  compose.onNodeWithContentDescription("Notes app icon").assertExists()
  capture("slate-tools-app-icons.png")
  compose.onNodeWithContentDescription("Games tab").performClick()
  compose.onNodeWithContentDescription("Pocket Pipes app icon").assertExists()
  capture("slate-games-app-icons.png")
  compose.onNodeWithContentDescription("Home tab").performClick()
  compose.onNodeWithContentDescription("Customize Home").assertExists()
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
}
