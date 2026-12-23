package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsProperties
import com.jc.hub.data.*
import java.time.LocalDate
import java.time.YearMonth
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class OrbitTabsUiTest {
    @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
    private val month=YearMonth.now().toString()
    private fun sample():BState {
        val today=LocalDate.now()
        val cash=BAccount(id="cash",name="Everyday chequing",bank="TD",opening=645280,iconStyle="wallet",openingDate=today.withDayOfMonth(1).toString())
        val card=BAccount(id="card",name="Rewards Visa",bank="TD",type="credit",opening=128460,limit=500000,iconStyle="platinum",last4="4821")
        val savings=BAccount(id="savings",name="Rainy day",bank="Wealthsimple",type="savings",opening=852710,iconStyle="savings")
        val txs=listOf(BTx(id="salary",account="cash",description="Salary",kind="income",amount=320000,date=today.toString()),
            BTx(id="grocery",account="cash",description="Lakeshore Groceries",category="Food",amount=14756,date=today.toString()),
            BTx(id="dinner",account="card",description="Harbour dinner",category="Food",amount=6850,date=today.toString()),
            BTx(id="fuel",account="cash",description="Fuel",category="Transport",amount=6270,date=today.toString()),
            BTx(id="subscription",account="card",description="Streaming subscription",category="Subscriptions",amount=2050,date=today.toString()))
        val categories=listOf(BCategory(id="food",name="Food",limit=45000),BCategory(id="transport",name="Transport",limit=18000),
            BCategory(id="housing",name="Housing",limit=150000),BCategory(id="subscriptions",name="Subscriptions",limit=6000,iconStyle="subscriptions"))
        return BState(accounts=listOf(card,cash,savings),transactions=txs,categories=categories,
            limits=mapOf("CAD|$month" to 220000L),settings=BSettings(motion=false))
            .saveStatement(BStatement(id="st",account="card",opened=today.minusDays(30).toString(),closed=today.minusDays(2).toString(),due=today.plusDays(18).toString(),previous=100000,balance=128460,minimum=4000))
    }
    private fun start(state:BState){
        compose.activity.getSharedPreferences("budget-bank-groups",0).edit().clear().commit()
        BudgetStore(compose.activity).use{it.change{state}}
        compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(216)}}
        compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun allTabsAndRedesignedRoutesKeepLedgerAndCustomIcons(){
        val initial=sample()
        start(initial)
        compose.onNodeWithText("Net money").assertExists()
        capture("orbit-016-overview.png")
        compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Insights & categories"));compose.onNodeWithContentDescription("Insights & categories").performClick()
        compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Open budget pulse"))
        capture("orbit-016-overview-insights.png")
        compose.onNodeWithContentDescription("Open budget pulse").performClick()
        compose.onNodeWithText("Categories",substring=false).assertExists()
        capture("orbit-016-budgets.png")
        compose.onNodeWithText("Food",substring=false).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Monthly limit (CAD)").performScrollTo().performTextReplacement("500")
        compose.onNodeWithContentDescription("Category name").performClick()
        compose.onNodeWithContentDescription("Monthly limit (CAD)").assertTextContains("500.00")
        compose.onNodeWithContentDescription("Save category").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().categories.first{cat->cat.id=="food"}.limit==50000L}}
        compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
        compose.onNodeWithText("Net balance · CAD").assertExists()
        capture("orbit-016-accounts.png")
        compose.onNodeWithContentDescription("Collapse TD accounts").performScrollTo().performClick()
        compose.onNodeWithText("Everyday chequing").assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand TD accounts").performClick()
        compose.onNodeWithText("Everyday chequing").assertExists()
        compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
        compose.onNodeWithContentDescription("Spending by week").performClick()
        compose.onNodeWithText("Weekly spending").assertExists()
        capture("orbit-016-transactions.png")
        compose.onNodeWithContentDescription("Add",substring=false).performClick()
        compose.onNodeWithText("Add expense",substring=false).assertExists()
        // Use the real dialog decor rather than the obscured activity window.
        compose.onNodeWithText("Add expense",substring=false).performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").performTextInput("20")
        compose.onNodeWithContentDescription("Description",substring=false).performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").assertTextContains("20.00")
        capture("orbit-016-entry.png",dialog=true)
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithContentDescription("Budget More tab").performClick()
        compose.onNodeWithText("Plan & track").assertExists()
        capture("orbit-016-more.png")
        compose.onNodeWithContentDescription("Reports",substring=false).performScrollTo().performClick()
        compose.onNodeWithText("Category breakdown").assertExists()
        capture("orbit-016-reports.png",dialog=true)
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Appearance and privacy",substring=false))
        compose.onNodeWithContentDescription("Appearance and privacy",substring=false).performClick()
        compose.onNodeWithText("Your workspace").assertExists()
        capture("orbit-016-settings.png",dialog=true)
        compose.onNodeWithContentDescription("Interface layout").performScrollTo().performClick()
        compose.onNodeWithText("Slate Control",substring=false).performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().settings.layout=="slate"}}
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithContentDescription("Budget Overview tab").performClick()
        compose.onAllNodesWithText("Income & expenses",substring=false).assertCountEquals(1)
        val saved=BudgetStore(compose.activity).use{it.state()}
        assertEquals(initial.accounts,saved.accounts)
        assertEquals(initial.transactions,saved.transactions)
        assertEquals(initial.statements,saved.statements)
        assertEquals("subscriptions",saved.categories.first{it.id=="subscriptions"}.iconStyle)
    }

    @Test fun decimalsFormatOnBlurAndDoneWithoutInterruptingEntryOrChangingIntegers(){
        compose.activityRule.scenario.onActivity{it.setContent{
            BudgetTheme(BSettings(motion=false)){
                var money by remember{mutableStateOf("")}
                var term by remember{mutableStateOf("12")}
                var note by remember{mutableStateOf("")}
                Column(Modifier.fillMaxSize().padding(20.dp)){
                    BField("Test amount",money,{money=it},number=true)
                    BField("Months",term,{term=it},number=true,money=false)
                    BField("Note",note,{note=it})
                }
            }
        }}
        val amount=compose.onNodeWithContentDescription("Test amount")
        amount.performTextInput("20")
        amount.assertTextContains("20")
        compose.onNodeWithContentDescription("Months").performClick()
        amount.assertTextContains("20.00")
        amount.performTextReplacement("20.50")
        compose.onNodeWithContentDescription("Months").performClick()
        amount.assertTextContains("20.50")
        amount.performTextReplacement("20.5")
        amount.performImeAction()
        amount.assertTextContains("20.50")
        compose.onNodeWithContentDescription("Months").performTextReplacement("20")
        compose.onNodeWithContentDescription("Note").performClick()
        compose.onNodeWithContentDescription("Months").assertTextContains("20")
        assertEquals("20",compose.onNodeWithContentDescription("Months").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test @Config(qualifiers="w320dp-h800dp-xhdpi") fun emptyScreensStayUsefulAtNarrowWidth(){
        start(BState(accounts=(1..5).map{BAccount(id="a$it",bank="TD",name="Account $it")},settings=BSettings(motion=false)))
        compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Bank accounts"));compose.onNodeWithContentDescription("Bank accounts").performClick();compose.onNodeWithContentDescription("Account display",substring=false).performClick()
        compose.onNodeWithContentDescription("Expand account orbit").performClick()
        compose.onNodeWithContentDescription("Next account group").performClick()
        compose.onNodeWithContentDescription("Open Account 4").assertExists()
        compose.onNodeWithText("Net money").assertExists()
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
        compose.onNodeWithContentDescription("Spending by week").performClick()
        compose.onNodeWithText("No posted spending in this selection").assertExists()
        compose.onNodeWithText("No transactions yet",substring=false).assertExists()
        capture("orbit-016-empty-narrow.png")
        compose.onNodeWithContentDescription("Budget Budgets tab").performClick()
        compose.onNodeWithText("No limit",substring=false).assertExists()
        compose.onNodeWithContentDescription("Set monthly limit").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Monthly limit (CAD)").performTextReplacement("20.50")
        compose.onNodeWithContentDescription("Save monthly limit").performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().limits["CAD|$month"]==2050L}}
        assertEquals(0,BudgetStore(compose.activity).use{it.state().transactions.size})
    }

    private fun capture(name:String,dialog:Boolean=false){
        compose.runOnIdle{
            val v=if(dialog)requireNotNull(ShadowDialog.getLatestDialog()?.window?.decorView)else compose.activity.window.decorView
            require(v.width>0&&v.height>0)
            val bitmap=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bitmap))
            val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
            java.io.File(dir,name).outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        }
    }
}
