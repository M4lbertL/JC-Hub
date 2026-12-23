package com.jc.hub.data

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetMaintenanceTest {
    private val debit = BAccount(id="debit", bank="TD", name="Chequing", openingDate="2026-01-01")
    private val card = BAccount(id="card", bank="TD", name="Visa", type="credit", openingDate="2026-01-01")
    private val other = BAccount(id="other", bank="WS", name="Spending", openingDate="2026-01-01")
    private val expense = BTx(id="expense", account=card.id, date="2026-02-04", description="Purchase", amount=4000)
    private val payment = BTx(id="payment", account=debit.id, to=card.id, date="2026-03-03", description="Visa payment", amount=2000, kind="payment")
    private val state = BState(accounts=listOf(debit,card,other), transactions=listOf(expense,payment))

    @Test fun scopedResetRemovesLinkedPaymentsOnce() {
        assertEquals(setOf("payment"), state.transactionIds(setOf(card.id), "2026-03-01", "2026-03-05"))
        val next = state.removeTransactions(setOf("payment"))
        assertEquals(0L, next.balance(debit))
        assertEquals(4000L, next.balance(card))
        assertEquals(3, next.accounts.size)
    }

    @Test fun debitUpdateDoesNotCreateSpendingOrIncome() {
        val next = state.updateDebitBalance(debit.id, 12345, "2026-03-03")
        assertEquals(12345L, next.balance(next.account(debit.id)))
        assertEquals(state.transactions, next.transactions)
        val past = BTx(account=debit.id,date="2026-03-02",description="Historical deposit",amount=1000,kind="income")
        assertEquals(12345L,next.saveUniqueTransaction(past).balance(next.account(debit.id)))
        assertEquals(4000L, next.spending("2026-02", "CAD"))
    }

    @Test fun statementHistoryAndPaymentTrackingAreSeparateFromLedger() {
        val first = BStatement(account=card.id, opened="2026-02-01", closed="2026-02-28", due="2026-03-21", previous=0,balance=4000,minimum=1000)
        val second = BStatement(account=card.id, opened="2026-03-01", closed="2026-03-31", due="2026-04-21", previous=4000,balance=2000,minimum=1000)
        val next = state.saveStatement(first).saveStatement(second)
        assertEquals(listOf(payment), next.statementPayments(first))
        assertTrue(next.statementPayments(second).isEmpty())
        assertEquals(state.transactions, next.transactions)
        assertEquals(4000L, next.spending("2026-02", "CAD"))
        assertEquals(2000L, next.account(card.id).statement)
        assertEquals(next, BudgetJson.decode(BudgetJson.encode(next)))
    }

    @Test fun duplicatePaymentAndPurchaseAreRejected() {
        val creditSide = payment.copy(id="copy", account=card.id, to="", description="Payment received")
        assertTrue(sameBudgetTransaction(payment, creditSide))
        assertTrue(runCatching { state.saveUniqueTransaction(creditSide) }.isFailure)
        assertTrue(runCatching { state.saveUniqueTransaction(expense.copy(id="copy")) }.isFailure)
        assertEquals(3,state.saveUniqueTransaction(expense.copy(id="copy"),true).transactions.size)
        assertTrue(runCatching { state.saveUniqueTransaction(creditSide,true) }.isFailure)
        assertEquals(state.transactions.size, state.saveUniqueTransaction(expense.copy(notes="Edited")).transactions.size)
    }

    @Test fun legacyJsonWithoutStatementsLoads() {
        val json = org.json.JSONObject(BudgetJson.encode(state))
        json.remove("statements")
        assertEquals(state, BudgetJson.decode(json.toString()))
    }
    @Test fun appearanceAndAccountIconsRoundTripWithoutLedgerChanges(){
        val customized=state.copy(accounts=state.accounts.map{if(it.id==card.id)it.copy(iconStyle="platinum")else it},settings=state.settings.copy(layout="slate",motion=false),categories=state.categories+BCategory(name="Subscriptions",iconStyle="subscriptions"))
        assertEquals(customized,BudgetJson.decode(BudgetJson.encode(customized)))
        val legacy=org.json.JSONObject(BudgetJson.encode(customized))
        val accounts=legacy.getJSONArray("accounts")
        for(i in 0 until accounts.length())accounts.getJSONObject(i).remove("iconStyle")
        val categories=legacy.getJSONArray("categories")
        for(i in 0 until categories.length())categories.getJSONObject(i).remove("iconStyle")
        legacy.getJSONObject("settings").remove("layout")
        legacy.getJSONObject("settings").remove("motion")
        val decoded=BudgetJson.decode(legacy.toString())
        assertEquals("orbit",decoded.settings.layout)
        assertTrue(decoded.settings.motion)
        assertTrue(decoded.accounts.all{it.iconStyle=="auto"})
        assertTrue(decoded.categories.all{it.iconStyle=="auto"})
        assertEquals(customized.transactions,decoded.transactions)
    }
}
