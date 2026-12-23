package com.jc.hub

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.jc.hub.ui.JcModalSheet
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class SheetMotionTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 private var visible by mutableStateOf(true)
 private var dismissed=0
 private fun show(enabled:Boolean=true){
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Home tab").fetchSemanticsNodes().isNotEmpty()}
  compose.activityRule.scenario.onActivity{a->a.setContent{MaterialTheme{
   if(visible)JcModalSheet(onDismissRequest={dismissed++;visible=false},enabled=enabled){close->
    Column(Modifier.fillMaxWidth().height(500.dp)){Text("Sheet content");TextButton(onClick=close){Text("Close sheet")}}
   }
  }}}
  compose.waitForIdle()
 }
 private fun handle()=compose.onNodeWithContentDescription("Sheet drag handle")
 @Test fun sheetFollowsTheFingerThenSnapsBackOrDismissesAfterRelease(){
  show();val origin=handle().fetchSemanticsNode().boundsInRoot.top
  compose.mainClock.autoAdvance=false
  handle().performTouchInput{down(center);moveBy(Offset(0f,100f),delayMillis=300)}
  compose.mainClock.advanceTimeByFrame()
  assertTrue("Drag moves the sheet before release",handle().fetchSemanticsNode().boundsInRoot.top>origin+40)
  assertEquals(0,dismissed)
  handle().performTouchInput{up()}
  compose.mainClock.advanceTimeBy(1200);compose.waitForIdle()
  assertEquals(origin,handle().fetchSemanticsNode().boundsInRoot.top,3f);assertEquals(0,dismissed)
  handle().performTouchInput{swipe(center,center+Offset(0f,850f),durationMillis=600)}
  compose.mainClock.advanceTimeBy(1600);compose.mainClock.autoAdvance=true;compose.waitForIdle()
  assertEquals(1,dismissed);handle().assertDoesNotExist()
 }
 @Test fun closeWaitsForAnimationAndBusySheetCannotBeDismissed(){
  show(false)
  handle().performTouchInput{swipe(center,center+Offset(0f,850f),durationMillis=600)}
  compose.waitForIdle();assertEquals(0,dismissed);handle().assertExists()
 }
 @Test fun closeButtonKeepsTheSheetUntilTheExitAnimationFinishes(){
  show();compose.mainClock.autoAdvance=false
  compose.onNodeWithText("Close sheet").performClick()
  assertEquals(0,dismissed)
  compose.mainClock.advanceTimeBy(1600);compose.mainClock.autoAdvance=true;compose.waitForIdle()
  assertEquals(1,dismissed);handle().assertDoesNotExist()
 }

}
