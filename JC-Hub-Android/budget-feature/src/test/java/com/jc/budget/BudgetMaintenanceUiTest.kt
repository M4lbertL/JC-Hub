package com.jc.budget

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jc.hub.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class BudgetMaintenanceUiTest {
    @get:Rule val compose = createAndroidComposeRule<BudgetActivity>()

    @Test fun resetFromAccountRequiresConfirmationAndKeepsOtherAccounts() {
        val debit = BAccount(id="debit",bank="TD",name="Chequing")
        val card = BAccount(id="card",bank="TD",name="Visa",type="credit")
        val today = LocalDate.now().toString()
        val first = BTx(id="first",account=debit.id,date=today,description="Coffee",amount=500)
        val second = BTx(id="second",account=card.id,date=today,description="Gas",amount=2000)
        BudgetStore(compose.activity).use { it.change { BState(accounts=listOf(debit,card),transactions=listOf(first,second)) } }
        compose.activityRule.scenario.onActivity { it.setContent { BudgetScreen(88) } }
        compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Compact account overview").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Budget Accounts tab").performClick()
        compose.onNodeWithText("Chequing").performClick()
        compose.onNodeWithContentDescription("Delete / reset transactions").performScrollTo().performClick()
        compose.onNodeWithText("1 transactions match").assertExists()
        compose.onNodeWithContentDescription("Delete matching transactions").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("I confirm permanent deletion of the matching transactions").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Delete matching transactions").performScrollTo().performClick()
        compose.waitUntil(10000) { BudgetStore(compose.activity).use { it.state().transactions.size == 1 } }
        assertEquals(second.id, BudgetStore(compose.activity).use { it.state().transactions.single().id })
    }
}
