package com.jc.hub
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.ui.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class PrototypeArcadeUiTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 private val audioEvents=mutableListOf<String>()
 private val audioScenes=mutableListOf<Pair<String,Int>>()
 private fun open(id:String){
  compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface(Modifier.fillMaxSize()){PrototypeArcade(id,onSound={audioEvents.add(it)},onAudioScene={page,stage->audioScenes.add(page to stage)})}}}}
  compose.onNodeWithText("Start prototype").performClick()
 }
 private fun capture(name:String){compose.runOnIdle{val v=compose.activity.window.decorView;val b=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(b));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,name).outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}}
 @Test fun flipStartsAndPauses(){open("flipdistrict");compose.onNodeWithContentDescription("Hold to charge or flip").assertExists();compose.onNodeWithText("Pause").performClick();compose.onNodeWithText("Paused").assertExists();compose.onNodeWithText("Resume").performClick();capture("prototype-flip.png")}
 @Test fun rooftopHasWorkingJumpAndRestart(){open("rooftoprush");compose.onNodeWithText("Jump").performClick();compose.onNodeWithText("Pause").performClick();compose.onNodeWithText("Restart").performClick();compose.onNodeWithText("Jump").assertExists();capture("prototype-rooftop.png")}
 @Test fun shadowHasJumpAndSlide(){open("shadowvault");compose.onNodeWithText("Slide").performClick();compose.onNodeWithText("Jump").assertExists();capture("prototype-shadow.png")}
 @Test fun garageCanBeSolvedThroughControls(){open("swipegarage");
  compose.onNodeWithText("← Left").performClick()
  org.junit.Assert.assertTrue(audioEvents.contains("blocked"))
  val board=compose.onNodeWithContentDescription("Garage puzzle board")
  board.performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.24f,height*.75f))}
  repeat(3){compose.onNodeWithText("Right →").performClick()}
  board.performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.42f,height*.08f))}
  capture("prototype-garage-select.png")
  repeat(3){compose.onNodeWithText("Down ↓").performClick()}
  board.performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.08f,height*.42f))}
  repeat(5){compose.onNodeWithText("Right →").performClick()}
  compose.onNodeWithText("Exit cleared!").assertExists();capture("prototype-garage.png");compose.onNodeWithText("Next board").performClick();compose.onNodeWithText("Board 2 / 3").assertExists()
  org.junit.Assert.assertTrue(audioEvents.containsAll(listOf("tap","move","blocked","win")))
  compose.waitForIdle()
  org.junit.Assert.assertTrue(audioScenes.contains("play" to 2))
 }
 @Test fun echoWatchesThenAcceptsRouteAndAdvances(){open("echosteps");compose.mainClock.autoAdvance=false;compose.mainClock.advanceTimeBy(5000);compose.mainClock.autoAdvance=true
  compose.waitUntil(10000){compose.onAllNodesWithText("Your turn · 0 / 4").fetchSemanticsNodes().isNotEmpty()}
  val board=compose.onNodeWithContentDescription("Echo memory tile board")
  for(tile in listOf(12,8,9,13))board.performTouchInput{click(androidx.compose.ui.geometry.Offset((tile%4+.5f)*width/4,(tile/4+.5f)*height/4))}
  compose.onNodeWithText("Route remembered!").assertExists();capture("prototype-echo.png");compose.onNodeWithText("Next round").performClick();compose.onNodeWithText("Round 2 / 10").assertExists()
 }
}
