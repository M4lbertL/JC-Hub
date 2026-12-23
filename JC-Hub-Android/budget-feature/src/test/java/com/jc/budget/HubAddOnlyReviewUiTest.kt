package com.jc.budget
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w320dp-h915dp-xhdpi")
class HubAddOnlyReviewUiTest{
 @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
 private val a=BAccount(id="card",name="Synthetic card",type="credit",openingDate="2026-01-01")
 private val pending=BTx(id="pending",account=a.id,date="2026-12-01",description="Matched purchase",amount=500,status="pending")
 private val s=BState(accounts=listOf(a),transactions=listOf(pending),settings=BSettings(motion=false))
 @After fun dispose(){compose.activityRule.scenario.onActivity{it.setContent{}};compose.waitForIdle()}
 @Test fun matchedPendingIsDisabledAndReplacementControlIsAbsent(){var rows by mutableStateOf(listOf(ReviewRow(pending.copy(id="new",status="posted"),pending=pending.id)))
  compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(s.settings){Column(Modifier.verticalScroll(rememberScrollState())){ReviewRows(rows,s,addOnly=true){rows=it}}}}}
  compose.onNodeWithContentDescription("Import Matched purchase").performScrollTo().assertIsNotEnabled();compose.onNodeWithContentDescription("Replace matched pending transaction").assertDoesNotExist();compose.runOnIdle{assertFalse(rows.single().selected);assertFalse(rows.single().replace)}
 }
 @Test fun restoredSnapshotAndPendingReplacementCannotBeCommitted(){
  val key="hub-scan-card-test";val new=BTx(id="fresh",account=a.id,date="2026-12-03",description="New purchase",amount=800,source="Screenshot")
  val rows=listOf(ReviewRow(pending.copy(id="new",status="posted"),selected=true,pending=pending.id,replace=true),ReviewRow(new,selected=true))
  BudgetDraftStore(compose.activity).save(key,"scan",a.id,"Synthetic review",JSONObject().put("account",a.id).put("stage","review").put("rows",draftRows(rows)).put("fields",JSONObject().put("Amount owed",9000)).put("snapshot",true))
  var request:HubScanRequest?=null
  compose.activityRule.scenario.onActivity{it.setContent{Column(Modifier.verticalScroll(rememberScrollState())){HubScreenshotForm(s,a.id,key,false,{},{} ){request=it}}}}
  compose.onNodeWithContentDescription("Save Amount owed separately").assertDoesNotExist()
  compose.onNodeWithContentDescription("I confirm this screenshot belongs to the selected account").performScrollTo().performClick()
  compose.onNodeWithContentDescription("Import reviewed entries").performScrollTo().assertIsEnabled().performClick()
  compose.runOnIdle{val j=requireNotNull(request).document;assertFalse(j.getBoolean("saveBalance"));val kept=draftRows(j.getJSONArray("rows"));assertEquals(listOf("fresh"),kept.map{it.tx.id});assertTrue(kept.none{it.replace||it.pending.isNotBlank()});assertEquals(listOf(pending),s.transactions)}
 }
}
