package com.jc.hub

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import com.jc.hub.ui.*
import com.jc.hub.model.Pipes
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class HubUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Before fun awaitStartup() {
        compose.waitUntil(15000) { compose.onAllNodesWithText("Home",substring=false).fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun scrollInputsUpdateImmediatelyAndPersist() {
        compose.activityRule.scenario.onActivity {a->a.setContent {JCTheme {Surface {AutoScrollScreen()}}}}
        fun enterNumber(control:String,value:String){
            compose.onNodeWithContentDescription(control).performClick()
            compose.onNodeWithContentDescription("Speed number input").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetText){it(androidx.compose.ui.text.AnnotatedString(value))}
            compose.onNodeWithText("Save",substring=false).performClick()
        }
        enterNumber("Edit maximum speed","1000")
        enterNumber("Enter scroll speed","730")
        compose.runOnIdle {Assert.assertEquals(730,ScrollOptions(compose.activity).rate);Assert.assertEquals(1000,ScrollOptions(compose.activity).maxRate)}
        enterNumber("Edit maximum speed","500")
        compose.runOnIdle {Assert.assertEquals(500,ScrollOptions(compose.activity).rate)}
        compose.onNodeWithText("Step-by-step",substring=false).performClick()
        compose.runOnIdle {Assert.assertEquals(60,ScrollOptions(compose.activity).rate)}
        compose.onNodeWithText("Smooth",substring=false).performClick()
        compose.runOnIdle {Assert.assertEquals(500,ScrollOptions(compose.activity).rate)}
        capture("pocket-console-scroll.png")
        compose.onNodeWithContentDescription("Customize helper").performClick()
        compose.onNodeWithContentDescription("Helper customization list").performScrollToNode(hasContentDescription("Helper size",substring=false))
        compose.onNodeWithContentDescription("Helper size",substring=false).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress){it(24f)}
        compose.onNodeWithContentDescription("Helper opacity").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress){it(.5f)}
        compose.onNodeWithText("Opacity · 50%").assertExists()
        compose.runOnIdle {Assert.assertEquals(.5f,ScrollOptions(compose.activity).opacity,.01f);Assert.assertEquals(24,ScrollOptions(compose.activity).helperDp)}
        compose.onNodeWithContentDescription("Helper customization list").performScrollToNode(hasContentDescription("Show up",substring=false))
        compose.onNodeWithContentDescription("Show up").assertIsOn().performClick().assertIsOff()
        compose.runOnIdle {Assert.assertFalse("up" in ScrollOptions(compose.activity).activeButtons())}
        compose.onNodeWithContentDescription("Show up").performClick().assertIsOn()
        compose.onNodeWithContentDescription("Helper customization list").performScrollToNode(hasContentDescription("Drag play",substring=false))
        val density=compose.activity.resources.displayMetrics.density
        compose.waitForIdle()
        compose.mainClock.autoAdvance=false
        compose.onNodeWithContentDescription("Drag up").performTouchInput {down(center)}
        compose.mainClock.advanceTimeBy(750)
        compose.onNodeWithContentDescription("Helper card up").assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Moving"))
        compose.onNodeWithContentDescription("Drag up").performTouchInput {moveBy(androidx.compose.ui.geometry.Offset(0f,-78*density),delayMillis=180);up()}
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.autoAdvance=true
        compose.waitForIdle()
        compose.runOnIdle {Assert.assertEquals("up",ScrollOptions(compose.activity).buttonOrder.first())}
        capture("pocket-console-reorder.png")
        compose.onNodeWithContentDescription("Scroll tab").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Enter scroll speed").assertExists()
    }
    @Test fun sizeSliderShowsActualPausedHelperAndResizesIt() {
        val controller=org.robolectric.Robolectric.buildService(AutoScrollService::class.java).create()
        val service=controller.get()
        AutoScrollService::class.java.getDeclaredMethod("onServiceConnected").apply{isAccessible=true}.invoke(service)
        try {
            compose.activityRule.scenario.onActivity{a->a.setContent {JCTheme {Surface {AutoScrollScreen()}}}}
            compose.onNodeWithContentDescription("Customize helper").performClick()
            compose.onNodeWithContentDescription("Helper customization list").performScrollToNode(hasContentDescription("Helper size",substring=false))
            val field=AutoScrollService::class.java.getDeclaredField("panel").apply{isAccessible=true}
            Assert.assertNull(field.get(service))
            compose.onNodeWithContentDescription("Helper size",substring=false).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress){it(24f)}
            compose.runOnIdle {
                val panel=field.get(service) as android.view.ViewGroup
                Assert.assertEquals((24*service.resources.displayMetrics.density).toInt(),panel.getChildAt(0).layoutParams.width)
                val running=AutoScrollService::class.java.getDeclaredField("running").apply{isAccessible=true}
                Assert.assertFalse(running.getBoolean(service))
            }
            compose.onNodeWithContentDescription("Helper size",substring=false).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress){it(60f)}
            compose.runOnIdle {
                val panel=field.get(service) as android.view.ViewGroup
                Assert.assertEquals((60*service.resources.displayMetrics.density).toInt(),panel.getChildAt(0).layoutParams.width)
                Assert.assertEquals(60,ScrollOptions(service).helperDp)
            }
        }finally{service.hideControls();controller.destroy()}
    }
    @Test
    @Config(sdk=[35],qualifiers="w320dp-h470dp-mdpi")
    fun emptyDashboardKeepsBottomNavigationAccessible() {
        val bounds=compose.onNodeWithContentDescription("Games tab").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("Make JC Hub yours").assertIsDisplayed()
        compose.onNodeWithContentDescription("Home cards").performTouchInput{swipeUp()}
        Assert.assertEquals(bounds,compose.onNodeWithContentDescription("Games tab").fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription("Tools tab").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Open Tasks").assertCountEquals(0)
        capture("home-empty-small.png")
    }
    @Test fun customLayoutCanBeSavedAndOldLayoutRestored() {
        compose.onNodeWithContentDescription("Customize Home").performClick()
        compose.onNodeWithContentDescription("Widget arrangement").performScrollToNode(hasContentDescription("Compact Task checklist"))
        compose.onNodeWithContentDescription("Compact Task checklist").performClick()
        compose.onNodeWithText("Save as new layout",substring=false).performClick()
        compose.onNodeWithText("Layout name").performTextInput("My focus")
        compose.onNodeWithContentDescription("Save layout").performClick()
        compose.waitUntil(10000){HomeLayouts(compose.activity).active().name=="My focus"}
        compose.runOnIdle{Assert.assertEquals("compact",HomeLayouts(compose.activity).active().widgets.first().size)}
        compose.onNodeWithContentDescription("Switch layout").performClick()
        compose.onNodeWithContentDescription("Preview Everyday").performClick()
        compose.onNodeWithContentDescription("Apply Everyday").performClick()
        compose.waitUntil(10000){HomeLayouts(compose.activity).active().name=="Everyday"}
        compose.runOnIdle{Assert.assertEquals("wide",HomeLayouts(compose.activity).active().widgets.first().size);Assert.assertEquals(2,HomeLayouts(compose.activity).all().size)}
    }
    @Test fun startupSkipAppearsAfterReveal() {
        compose.mainClock.autoAdvance=false
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent { JCTheme { StartupGate { androidx.compose.material3.Text("Startup complete") } } }
        }
        compose.waitUntil(10000) { compose.mainClock.advanceTimeByFrame(); compose.onAllNodesWithContentDescription("Controller artwork loaded",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Tap anywhere to skip").assertCountEquals(0)
        compose.mainClock.advanceTimeBy(2200)
        compose.onNodeWithText("Tap anywhere to skip").assertExists()
        capture("startup-controller-reveal.png")
        compose.onNodeWithText("Tap anywhere to skip").performClick()
        compose.mainClock.autoAdvance=true
        compose.waitUntil(10000) { compose.onAllNodesWithText("Startup complete").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test
    @Config(sdk=[35],qualifiers="w320dp-h470dp-mdpi")
    fun notesCanBeCreatedAndFound() {
        compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{EntriesScreen("notes")}}}}
        compose.onNodeWithText("Add note").performClick()
        compose.onNodeWithText("Title").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetText) {it(androidx.compose.ui.text.AnnotatedString("Dummy test note"))}
        compose.onNodeWithText("Note",substring=false).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetText) {it(androidx.compose.ui.text.AnnotatedString("Offline test body"))}
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(10000) {compose.onAllNodesWithText("Search notes",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Search notes").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetText) {it(androidx.compose.ui.text.AnnotatedString("Dummy test note"))}
        compose.onNodeWithText("Offline test body").assertIsDisplayed()
        capture("notes-robolectric.png")
    }
    @Test fun toolsAreOptionalRatherThanBundledNavigation() {
        compose.onNodeWithContentDescription("Tools tab").performClick()
        compose.onNodeWithText("Tool plugins").assertIsDisplayed()
        compose.onNodeWithText("Notes",substring=false).assertIsDisplayed()
        compose.onAllNodesWithText("Search notes").assertCountEquals(0)
        compose.onAllNodesWithText("Unlock").assertCountEquals(0)
        listOf("Authenticator","PDF").forEach{title->
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(title,substring=false))
            compose.onNodeWithText(title,substring=false).assertIsDisplayed()
            compose.onAllNodesWithContentDescription("Locked tool $title").assertCountEquals(0)
        }
        listOf("Dual Apps").forEach{title->
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasContentDescription("Locked tool $title"))
            compose.onNodeWithContentDescription("Locked tool $title").assertIsDisplayed().assertIsNotEnabled().assertHasNoClickAction()
            compose.onAllNodesWithContentDescription("Install $title").assertCountEquals(0)
        }
        capture("tools-0110-optional.png")
    }
    @Test fun prototypeGamesAreListedAndPlayable() {
        compose.onNodeWithContentDescription("Games tab").performClick()
        compose.onNodeWithText("Pocket Pipes").assertIsDisplayed()
        org.junit.Assert.assertTrue(gameCatalog.first{it.id=="rooftoprush"}.playable)
        org.junit.Assert.assertTrue(gameCatalog.first{it.id=="shadowvault"}.playable)
        capture("games-optional.png")
    }
    @Test fun autoScrollStartsDisconnectedAndHasSetupFallback() {
        compose.activityRule.scenario.onActivity{a->a.setContent{JCTheme{Surface{AutoScrollScreen()}}}}
        compose.waitUntil(10000) {compose.onAllNodesWithText("Accessibility service is not connected").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accessibility service is not connected").assertIsDisplayed()
        capture("autoscroll-quick-control.png")
        compose.onNodeWithText("Open accessibility settings").assertIsDisplayed()
        assert(AutoScrollService.connected==null)
        compose.onNodeWithContentDescription("Customize helper").performClick()
        compose.onNodeWithText("Your helper").assertIsDisplayed()
        capture("auto-scroll-settings-robolectric.png")
    }
    @Test fun renderHomeForVisualInspection() {
        compose.waitForIdle()
        capture("hub-home-robolectric.png")
    }
    private fun capture(name: String) {
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val dir=java.io.File(requireNotNull(System.getProperty("jc.screenshot.dir")))
            dir.mkdirs()
            java.io.File(dir,name).outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        }
    }
}
