package com.jc.hub.data

import java.time.LocalDate

data class BStatement(
    val id: String = bid(),
    val account: String,
    val opened: String,
    val closed: String,
    val due: String,
    val previous: Long,
    val balance: Long,
    val minimum: Long
)

fun BState.saveStatement(statement: BStatement): BState {
    val card = account(statement.account)
    require(card.type == "credit") { "Choose a credit card" }
    val saved = statements.filterNot { it.id == statement.id } + statement
    val latest = saved.filter { it.account == card.id }.maxBy { it.closed }
    val previousLatest = statements.filter { it.account == card.id }.maxByOrNull { it.closed }
    return copy(
        statements = saved,
        accounts = accounts.map {
            if (it.id == card.id) {
                val updated = if (latest == previousLatest) it else it.copy(statement = latest.balance, minimum = latest.minimum, due = latest.due,
                    balanceThrough = latest.closed, reconciledBalance = latest.balance)
                if (updated.snapshotDate.take(10) <= latest.closed) updated.copy(snapshot = null, snapshotKind = "Amount owed", snapshotDate = "") else updated
            } else it
        }
    ).validate()
}

fun BState.statementPayments(statement: BStatement): List<BTx> {
    val nextClose = statements.filter { it.account == statement.account && it.closed > statement.closed }
        .minOfOrNull { it.closed }
    return transactions.filter {
        it.kind == "payment" && it.status == "posted" &&
            (it.to == statement.account || it.account == statement.account && it.to.isBlank()) &&
            it.date > statement.closed && (nextClose == null || it.date <= nextClose)
    }.sortedBy { it.date }
}

fun BState.updateDebitBalance(id: String, amount: Long, through: String = LocalDate.now().toString()): BState {
    val a = account(id)
    require(a.type != "credit") { "Choose a debit account" }
    LocalDate.parse(through)
    require(through <= LocalDate.now().toString()) { "Balance date cannot be in the future" }
    return copy(accounts = accounts.map {
        if (it.id == id) it.copy(balanceThrough = through, reconciledBalance = amount, snapshot = null, snapshotKind = "Account balance", snapshotDate = "") else it
    })
}

fun BState.transactionIds(accountIds: Set<String>, from: String?, through: String?): Set<String> {
    from?.let { LocalDate.parse(it) }
    through?.let { LocalDate.parse(it) }
    require(from == null || through == null || from <= through) { "Start date must be before end date" }
    return transactions.filter {
        (it.account in accountIds || it.to in accountIds) &&
            (from == null || it.date >= from) && (through == null || it.date <= through)
    }.map { it.id }.toSet()
}

fun BState.removeTransactions(ids: Set<String>): BState {
    return copy(
        transactions = transactions.filterNot { it.id in ids },
        batches = batches.filterNot { batch -> batch.added.any { it in ids } || batch.replaced.any { it.id in ids } },
        bills = bills.map { if (it.matchedTx in ids) it.copy(matchedTx = "") else it }
    )
}

/** Detect exact entries and alternate representations of the same card payment. */
fun sameBudgetTransaction(a: BTx, b: BTx): Boolean {
    if (txKey(a) == txKey(b)) return true
    if (a.date != b.date || a.amount != b.amount) return false
    if (a.kind == "payment" && b.kind == "payment") {
        return a.to.ifBlank { a.account } == b.to.ifBlank { b.account }
    }
    fun side(t: BTx, id: String): String? = when {
        t.kind !in listOf("payment", "transfer") -> null
        t.to == id -> "in"
        t.account == id -> if (t.to.isNotBlank()) "out" else if (t.kind == "payment") "in" else t.direction
        else -> null
    }
    return a.to.isBlank() != b.to.isBlank() && listOf(a.account, a.to).filter { it.isNotBlank() }
        .any { side(a, it) != null && side(a, it) == side(b, it) }
}

fun BTx.isConfirmedRepeatOf(other: BTx): Boolean =
    kind in listOf("expense", "income", "refund", "interest") &&
        status == other.status && txKey(this) == txKey(other)

fun BState.saveUniqueTransaction(tx: BTx, allowMatchingPurchase: Boolean = false): BState {
    val others = transactions.filterNot { it.id == tx.id }
    require(others.none { (sameBudgetTransaction(it, tx) && !(allowMatchingPurchase && tx.isConfirmedRepeatOf(it))) || pendingMatch(tx, listOf(it)) != null }) {
        "A matching transaction already exists. Edit the existing entry or replace the pending import."
    }
    return copy(transactions = if (transactions.any { it.id == tx.id }) transactions.map { if (it.id == tx.id) tx else it } else transactions + tx)
}
