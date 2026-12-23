package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class ArcticNightUiTest {
    @get:Rule val compose=createAndroidComposeRule<BudgetActivity>()
    @Test fun orbitOpensLiveCardAndLayoutSwitchPersistsWithoutChangingLedger(){
        val today=LocalDate.now()
        val a=BAccount(id="cash",name="TD Debit",bank="TD",opening=412680)
        val b=BAccount(id="visa",name="TD Credit",bank="TD",type="credit",opening=384217,limit=800000)
        val d=BAccount(id="ws",name="Wealthsimple",bank="Wealthsimple",opening=852710)
        val transactions=listOf(
            BTx(id="groceries",account=a.id,description="Lakeshore Groceries",amount=7634,category="Food",date=today.toString()),
            BTx(id="coffee",account=b.id,description="Brew & Blossom Café",amount=4250,category="Dining",date=today.toString()),
            BTx(id="salary",account=a.id,description="Salary",amount=824000,kind="income",date=today.toString()),
            BTx(id="fuel",account=a.id,description="Fuel",amount=6820,category="Transport",date=today.toString()),
            BTx(id="payment",account=a.id,to=b.id,description="Credit card payment",amount=120000,kind="payment",date=today.toString())
        )
        val st=BStatement(account=b.id,opened=today.minusDays(28).toString(),closed=today.minusDays(1).toString(),due=today.plusDays(20).toString(),previous=356248,balance=384217,minimum=11500)
        val state=BState(accounts=listOf(b,a,d),transactions=transactions,settings=BSettings(motion=false)).saveStatement(st)
        BudgetStore(compose.activity).use{it.change{state}}
        compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(124)}}
        compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Budget content").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Budget content").performScrollToNode(hasContentDescription("Bank accounts"));compose.onNodeWithContentDescription("Bank accounts").performClick();compose.onNodeWithContentDescription("Account display",substring=false).performClick()
        compose.onNodeWithText("Net money").assertExists()
        capture("arctic-night-overview.png")
        compose.onNodeWithContentDescription("Open TD Credit").performClick()
        compose.onNodeWithText("Credit utilization").assertExists()
        compose.onNodeWithContentDescription("Change card icon").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Card icon: Platinum").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Save icon").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().account(b.id).iconStyle=="platinum"}}
        compose.onNodeWithContentDescription("Credit card statements").performScrollTo().performClick()
        compose.onNodeWithText("Billing cycle").assertExists()
        compose.onNodeWithText(st.due,substring=false).assertIsDisplayed()
        compose.onNodeWithText("Payment progress").assertExists()
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onNodeWithContentDescription("Budget Transactions tab").performClick()
        compose.onNodeWithContentDescription("Spending by week").performClick()
        compose.onNodeWithText("Weekly spending").assertExists()
        capture("arctic-night-transactions.png")
        compose.onNodeWithContentDescription("Budget Overview tab").performClick()
        compose.onNodeWithContentDescription("Budget settings").performClick()
        compose.onNodeWithContentDescription("Interface layout").performScrollTo().performClick()
        compose.onNodeWithText("Slate Control",substring=false).performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().settings.layout=="slate"}}
        compose.onNodeWithText("Close",substring=false).performClick()
        compose.onAllNodesWithText("Income & expenses",substring=false).assertCountEquals(1)
        capture("slate-control-overview.png")
        BudgetStore(compose.activity).use{assertEquals(state.transactions,it.state().transactions);assertEquals(state.statements,it.state().statements);assertEquals("platinum",it.state().account(b.id).iconStyle);assertEquals("auto",it.state().account(a.id).iconStyle)}
        val preview=state.copy(accounts=state.accounts.map{if(it.id==b.id)it.copy(iconStyle="platinum")else it})
        compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(preview.settings){
            Column(Modifier.fillMaxSize().background(LocalBudget.current.bg).verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                BText("Credit card statements",large=true)
                StatementHistoryPanel(preview,preview.account(b.id),edit={},pay={})
            }
        }}}
        compose.onNodeWithText("Billing cycle").assertExists()
        capture("arctic-night-statement.png")
        compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(preview.settings){
            Column(Modifier.fillMaxSize().background(LocalBudget.current.bg).verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                BText("Choose card icon",large=true)
                CardIconPicker("platinum","credit",true){}
            }
        }}}
        compose.onNodeWithContentDescription("Card icon: Platinum").assertExists()
        capture("arctic-night-card-icons.png")
    }
    @Test fun createCustomSubscriptionCategoryFromTransactionAndKeepEntry(){
        val account=BAccount(id="cash",name="TD Debit",bank="TD",opening=50000)
        BudgetStore(compose.activity).use{it.change{BState(accounts=listOf(account),settings=BSettings(motion=false))}}
        compose.activityRule.scenario.onActivity{it.setContent{BudgetScreen(125)}}
        compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Add",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Add",substring=false).performClick()
        compose.onNodeWithContentDescription("Expense",substring=false).performClick()
        compose.onNodeWithContentDescription("Amount (CAD)").performTextInput("19.99")
        compose.onNodeWithContentDescription("Description",substring=false).performTextInput("Streaming membership")
        compose.onNodeWithText("+ Add custom category",substring=false).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Category name").performScrollTo().performTextInput("Subscriptions")
        compose.onNodeWithContentDescription("Choose category icon").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Category icon: Subscriptions").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Save category").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().categories.any{cat->cat.name=="Subscriptions"&&cat.iconStyle=="subscriptions"}}}
        compose.onNodeWithContentDescription("Save transaction").performScrollTo().performClick()
        compose.waitUntil(10000){BudgetStore(compose.activity).use{it.state().transactions.any{tx->tx.description=="Streaming membership"&&tx.category=="Subscriptions"&&tx.amount==1999L}}}
        val saved=BudgetStore(compose.activity).use{it.state()}
        assertEquals(1,saved.transactions.size)
        assertEquals(1999L,saved.categorySpent("Subscriptions",java.time.YearMonth.now().toString(),"CAD"))
        compose.activityRule.scenario.onActivity{it.setContent{BudgetTheme(saved.settings){
            Column(Modifier.fillMaxSize().background(LocalBudget.current.bg).verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                BText("Custom category icons",large=true)
                CategoryIconPicker("subscriptions","Subscriptions"){}
            }
        }}}
        compose.onNodeWithContentDescription("Choose category icon").performClick()
        compose.onNodeWithContentDescription("Category icon: Subscriptions").assertExists()
        capture("arctic-night-category-icons.png")
    }
    private fun capture(name:String){
        compose.runOnIdle {
            val v=compose.activity.window.decorView
            val bitmap=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bitmap))
            val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
            java.io.File(dir,name).outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        }
    }
}
