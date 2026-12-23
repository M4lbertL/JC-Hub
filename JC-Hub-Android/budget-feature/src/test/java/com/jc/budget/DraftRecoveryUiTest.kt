package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import android.view.MotionEvent
import android.graphics.*
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class DraftRecoveryUiTest {
    @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
    private val account=BAccount(id="a",bank="TD",name="Everyday",opening=100000,openingDate="2026-01-01")
    private fun start(){
        BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(account),settings=BSettings(motion=false))}}
        compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(317)}}
        compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
    }
    private fun resume(){
        compose.waitUntil(10000){compose.onAllNodesWithText("Resume draft",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Resume draft",substring=false).performClick()
        compose.onNodeWithContentDescription("Resume draft",substring=false).assertExists()
        capture("draft-017-resume.png")
        compose.onNodeWithContentDescription("Resume draft",substring=false).performScrollTo().performClick()
    }
    private fun outsideTapIsIgnored(){
        compose.runOnIdle{
            val dialog=requireNotNull(ShadowDialog.getLatestDialog())
            val event=MotionEvent.obtain(0,1,MotionEvent.ACTION_OUTSIDE,-10f,-10f,0)
            dialog.onTouchEvent(event);event.recycle();assertTrue(dialog.isShowing)
        }
    }
    @Test fun manualDraftSurvivesOutsideTapCloseAndActivityRecreationAndSavesOnce(){
        start()
        compose.onNodeWithContentDescription("Add",substring=false).performClick()
        compose.onNodeWithContentDescription("Expense",substring=false).performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").performScrollTo().performTextInput("20.5")
        compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().performTextInput("Draft recovery purchase")
        outsideTapIsIgnored()
        compose.onNodeWithText("Manual transaction",substring=false).assertExists()
        compose.waitUntil(10000){BudgetDraftStore(compose.activity).list().any{it.kind=="entry"}}
        val id=BudgetDraftStore(compose.activity).list().first{it.kind=="entry"}.data.getString("txId")
        capture("draft-017-manual.png")
        compose.runOnIdle{(requireNotNull(ShadowDialog.getLatestDialog()) as androidx.activity.ComponentDialog).onBackPressedDispatcher.onBackPressed()}
        BudgetStore(compose.activity).use{assertTrue(it.state().transactions.isEmpty())}
        compose.activityRule.scenario.recreate()
        resume()
        compose.onNodeWithContentDescription("Amount (CAD)").assertTextContains("20.50")
        compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().assertTextContains("Draft recovery purchase")
        compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().transactions.size==1}}
        BudgetStore(compose.activity).use{assertEquals(id,it.state().transactions.single().id);assertEquals(2050L,it.state().transactions.single().amount)}
        assertTrue(BudgetDraftStore(compose.activity).list().isEmpty())
    }
    @Test fun screenshotReviewAndUnappliedEditSurviveReopenThenImportClearsOnlyCompletedDraft(){
        start()
        val drafts=BudgetDraftStore(compose.activity);val key="scan-recovery"
        val row=ReviewRow(BTx(id="scanned-purchase",account=account.id,description="Market",amount=2050,date=LocalDate.now().toString(),source="Screenshot"),selected=true,sourceIndex=0,observedAccount=account.id)
        val image=Bitmap.createBitmap(600,900,Bitmap.Config.ARGB_8888);val canvas=Canvas(image);canvas.drawColor(Color.WHITE);val paint=Paint().apply{color=Color.BLACK;textSize=28f}
        canvas.drawText("Illustrative test screenshot",25f,60f,paint);canvas.drawText("Market                         20.50",25f,180f,paint)
        drafts.image(key,"original-0.image").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
        drafts.image(key,"scan-0.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
        drafts.save(key,"scan",account.id,"Screenshot review",JSONObject().put("account",account.id).put("stage","review").put("images",JSONArray(listOf("original-0.image"))).put("rows",draftRows(listOf(row))).put("recognized",JSONArray().put(JSONObject().put("height",900).put("file","scan-0.png").put("lines",JSONArray()))))
        compose.activityRule.scenario.recreate()
        resume()
        compose.onNodeWithText("Review screenshots",substring=false).assertExists()
        capture("draft-017-review-start.png")
        outsideTapIsIgnored()
        compose.onNodeWithContentDescription("View screenshot 1").performScrollTo().performClick()
        compose.onNodeWithText("Zoom in",substring=false).performClick()
        compose.onNodeWithText("Reset zoom",substring=false).performClick()
        compose.onNodeWithText("Close source",substring=false).performClick()
        compose.onNodeWithText("Review / edit",substring=false).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").performScrollTo().performTextReplacement("125")
        compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().performTextReplacement("Reviewed Market")
        outsideTapIsIgnored()
        compose.onAllNodesWithText("Close",substring=false).onLast().performClick()
        compose.onNodeWithContentDescription("Import reviewed entries").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.activityRule.scenario.recreate()
        resume()
        compose.onNodeWithText("Review / edit",substring=false).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").assertTextContains("125.00")
        compose.onNodeWithContentDescription("Description",substring=false).performScrollTo().assertTextContains("Reviewed Market")
        compose.onNodeWithContentDescription("Apply to review").performScrollTo().performClick()
        compose.onNodeWithContentDescription("I confirm this screenshot belongs to the selected account").performScrollTo().performClick()
        capture("draft-017-review.png")
        compose.onNodeWithContentDescription("Import reviewed entries").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().transactions.size==1}}
        BudgetStore(compose.activity).use{assertEquals(12500L,it.state().transactions.single().amount);assertEquals("Reviewed Market",it.state().transactions.single().description)}
        assertNull(drafts.read(key))
        assertFalse(drafts.image(key,"scan-0.png").exists())
    }
    @Test fun discardRequiresConfirmationAndDoesNotDeleteSavedTransactions(){
        start()
        val drafts=BudgetDraftStore(compose.activity)
        drafts.save("discard-entry","entry",account.id,"Unfinished",JSONObject().put("amount","20").put("account",account.id))
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10000){compose.onAllNodesWithText("Resume draft",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Resume draft",substring=false).performClick()
        compose.onNodeWithText("Discard",substring=false).performClick()
        compose.onNodeWithText("Keep draft",substring=false).performClick()
        assertNotNull(drafts.read("discard-entry"))
        compose.onNodeWithText("Discard",substring=false).performClick()
        compose.onNodeWithText("Discard draft",substring=false).performClick()
        compose.waitUntil(10000){drafts.read("discard-entry")==null}
        BudgetStore(compose.activity).use{assertEquals(100000L,it.state().balance(account));assertTrue(it.state().transactions.isEmpty())}
    }
    private fun capture(name:String){
        compose.runOnIdle{
            val v=requireNotNull(ShadowDialog.getShownDialogs().lastOrNull{it.isShowing}?.window?.decorView)
            val b=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888);v.draw(Canvas(b))
            val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
            java.io.File(dir,name).outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
        }
    }
}
