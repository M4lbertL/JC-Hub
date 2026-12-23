package com.jc.budget

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.jc.hub.data.*
import org.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetDraftTest {
    private val c=ApplicationProvider.getApplicationContext<Context>()
    private val a=BAccount(id="a",bank="TD",name="Chequing",opening=100000)
    @Test fun draftsAndScreenshotsSurviveStoreRecreationUntilExplicitDiscard(){
        val s=BudgetDraftStore(c)
        s.save("scan-test","scan",a.id,"Screenshot review",JSONObject().put("stage","crop").put("images",JSONArray(listOf("original-0.image"))).put("bounds",JSONArray(listOf(.1,.2,.9,.8))))
        s.image("scan-test","original-0.image").writeBytes(byteArrayOf(1,2,3,4))
        s.save("row-scan-test-row","row",a.id,"Edit",JSONObject().put("amount","20.5"),"scan-test")
        val restarted=BudgetDraftStore(c)
        assertEquals("crop",restarted.read("scan-test")!!.data.getString("stage"))
        assertEquals("20.5",restarted.read("row-scan-test-row")!!.data.getString("amount"))
        assertArrayEquals(byteArrayOf(1,2,3,4),restarted.image("scan-test","original-0.image").readBytes())
        assertEquals(1,restarted.list().count{it.id=="scan-test"})
        restarted.save("unrelated","entry",a.id,"Keep",JSONObject().put("amount","90.00"))
        restarted.delete("scan-test")
        assertNull(restarted.read("scan-test"));assertNull(restarted.read("row-scan-test-row"))
        assertNotNull(restarted.read("unrelated"))
    }
    @Test fun rawInvalidEntryAndSplitTextRoundTripWithoutTouchingLedger(){
        val s=BudgetDraftStore(c);val data=JSONObject().put("amount","20.").put("description","Unfinished").put("splits",JSONArray().put(JSONArray(listOf("Food",""))))
        BudgetStore(c).use{it.change{BState(accounts=listOf(a))}}
        s.save("entry-test","entry",a.id,"Unfinished",data)
        assertEquals(data.toString(),BudgetDraftStore(c).read("entry-test")!!.data.toString())
        BudgetStore(c).use{assertTrue(it.state().transactions.isEmpty());assertEquals(100000L,it.state().balance(a))}
    }
    @Test fun resumedReviewsRecheckNewDuplicatesAndChangedPendingMatches(){
        val t=BTx(id="scan-row",account=a.id,description="Market",amount=2050,date=LocalDate.now().toString())
        val row=ReviewRow(t,selected=true,observedAccount=a.id)
        val restored=draftRows(JSONArray(draftRows(listOf(row)).toString()))
        assertEquals(row,restored.single())
        val now=BState(accounts=listOf(a),transactions=listOf(t.copy(id="already-saved")))
        val refreshed=refreshedDraftRows(restored,now).single()
        assertFalse(refreshed.selected);assertEquals("Possible duplicate",refreshed.duplicate)
        assertEquals(t,refreshed.tx)
    }
    @Test fun partialImportsKeepUnselectedRowsAndSourceImagesAsADraft(){
        val s=BudgetDraftStore(c)
        val rows=listOf(ReviewRow(BTx(id="one",account=a.id,description="One",amount=100),selected=true),ReviewRow(BTx(id="two",account=a.id,description="Two",amount=200)))
        s.save("partial","scan",a.id,"Review",JSONObject().put("rows",draftRows(rows)).put("snapshot",true))
        s.image("partial","scan-0.png").writeBytes(byteArrayOf(1,2,3))
        assertEquals(1,s.completeScanImport("partial",setOf("one")))
        val kept=s.read("partial")!!
        assertEquals("two",draftRows(kept.data.getJSONArray("rows")).single().tx.id)
        assertFalse(kept.data.getBoolean("snapshot"))
        assertTrue(s.image("partial","scan-0.png").exists())
        assertEquals(0,s.completeScanImport("partial",setOf("two")))
        assertNull(s.read("partial"));assertFalse(s.image("partial","scan-0.png").exists())
    }
    @Test fun draftImagePathsCannotEscapePrivateDirectory(){
        val s=BudgetDraftStore(c)
        assertThrows(IllegalArgumentException::class.java){s.image("x","../../ledger.db")}
        assertThrows(IllegalArgumentException::class.java){s.image("x","scan-0.png/../draft.json")}
    }
}
