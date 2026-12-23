package com.jc.budget

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.jc.hub.data.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.LocalDate

@Composable internal fun ResetTransactionsPanel(
    state: BState,
    preferred: String,
    busy: Boolean,
    remove: (Set<String>, BState) -> Unit
) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(if (preferred.isBlank()) "all" else "account") }
    var bank by remember { mutableStateOf(bankGroups(state.accounts).firstOrNull()?.key.orEmpty()) }
    var account by remember { mutableStateOf(preferred.ifBlank { state.accounts.firstOrNull()?.id.orEmpty() }) }
    var from by remember { mutableStateOf("") }
    var through by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf(false) }
    var backup by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var reviewed by remember { mutableStateOf<Pair<Set<String>, BState>?>(null) }
    val writer = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val review = reviewed
        if (uri == null || review == null) {
            exporting = false
            reviewed = null
            error = "Backup cancelled. No transactions deleted."
        } else scope.launch {
            val secret = password.toCharArray()
            try {
                withContext(Dispatchers.IO) {
                    val saved = review.second.copy(transactions = review.second.transactions.map { it.copy(attachment = "") })
                    val text = JSONObject().put("format", "JC-Budget-1")
                        .put("data", JSONObject(BudgetJson.encode(saved))).put("attachments", JSONObject()).toString()
                    val encrypted = BudgetBackup.encrypt(text, secret)
                    c.contentResolver.openOutputStream(uri, "wt").use { requireNotNull(it).write(encrypted) }
                }
                remove(review.first, review.second)
            } catch (e: Exception) {
                error = e.message ?: "Backup failed. No transactions deleted."
            } finally {
                secret.fill('\u0000')
                password = ""
                confirmPassword = ""
                exporting = false
                reviewed = null
            }
        }
    }
    BChoice("Delete scope", mode, listOf("all" to "All transactions", "bank" to "Bank", "account" to "Account / specific card")) {
        mode = it; confirmation = false
    }
    if (mode == "bank") BChoice("Bank", bank, bankGroups(state.accounts).map { it.key to it.name }) {
        bank = it; confirmation = false
    }
    if (mode == "account") BChoice("Account or card", account, state.accounts.map { it.id to accountPickerLabel(it, state.accounts) }) {
        account = it; confirmation = false
    }
    BDateField("From date (optional, YYYY-MM-DD)", from, { from = it; confirmation = false })
    BDateField("Through date (optional, YYYY-MM-DD)", through, { through = it; confirmation = false })
    val accounts = state.accounts.filter {
        when (mode) { "bank" -> bankGroupKey(it.bank) == bank; "account" -> it.id == account; else -> true }
    }.map { it.id }.toSet()
    val ids = runCatching { state.transactionIds(accounts, from.ifBlank { null }, through.ifBlank { null }) }
    BText(ids.fold({ "${it.size} transactions match" }, { "Check the date range" }), large = true)
    BText("Accounts, settings and statement history are kept. Linked transfers and payments are removed from both accounts. Ledger totals are recalculated from the remaining records and saved balance adjustments.", muted = true)
    BCheck("Create encrypted backup before deleting", backup, { backup = it; confirmation = false }, enabled = !exporting)
    if (backup) {
        BField("Backup password (8+ characters)", password, { password = it }, password = true)
        BField("Confirm backup password", confirmPassword, { confirmPassword = it }, password = true)
        BText("The backup includes all ledger records and settings, without screenshot files.", muted = true)
    }
    BCheck("I confirm permanent deletion of the matching transactions", confirmation, { confirmation = it }, enabled = !exporting)
    error?.let { Text(it, color = LocalBudget.current.red) }
    BAction("Delete matching transactions", enabled = !busy && !exporting && confirmation && ids.getOrNull()?.isNotEmpty() == true) {
        val matched = ids.getOrThrow()
        if (backup) {
            if (password.length < 8 || password != confirmPassword) { error = "Passwords must match and contain at least 8 characters"; return@BAction }
            reviewed = matched to state
            exporting = true
            writer.launch("JC-Budget-Before-Reset-${LocalDate.now()}.jcb")
        } else remove(matched, state)
    }
}

@Composable internal fun DebitBalancePanel(state: BState, account: BAccount, save: (Long, String) -> Unit) {
    var amount by remember(account.id) { mutableStateOf(plain(state.recorded(account))) }
    BText(accountPickerLabel(account, state.accounts), large = true)
    var through by remember(account.id) { mutableStateOf(LocalDate.now().toString()) }
    BText("Enter the actual balance as of the end of the selected date. Transactions through that date are included in the amount you enter, and later transactions adjust it. Spending and income history is kept.", muted = true)
    BField("Current balance (${account.currency})", amount, { amount = it }, true)
    BDateField("Balance as of (YYYY-MM-DD)", through, { through = it })
    FormSave("Update balance") {
        val signed = amount.trim().startsWith("-")
        save(inputAmount(amount.trim().removePrefix("-"), true) * if (signed) -1 else 1, LocalDate.parse(through).toString())
    }
}

@Composable internal fun StatementHistoryPanel(state: BState, account: BAccount, edit: (BStatement?) -> Unit, pay: () -> Unit) {
    val history = state.statements.filter { it.account == account.id }.sortedByDescending { it.closed }
    if(LocalBudget.current.orbit){
        VisualCard(account,state,Modifier.fillMaxWidth())
        history.firstOrNull()?.let{ArcticStatement(state,account,it)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            BAction("Add statement",Modifier.weight(1f),icon=16,primary=true){edit(null)}
            BAction("Record credit payment",Modifier.weight(1f),icon=10,onClick=pay)
        }
        BText("Statement history",large=true)
        if(history.isEmpty())BText("No saved statements. Enter the dates and balances from your card statement.",muted=true)
        history.forEach{ArcticHistoryRow(state,account,it){edit(it)}}
        return
    }
    BText(accountPickerLabel(account, state.accounts), large = true)
    BAction("Add statement", icon = 16) { edit(null) }
    BAction("Record credit payment", icon = 10, onClick = pay)
    if (history.isEmpty()) BText("No saved statements. Enter the dates and balances from your card statement.", muted = true)
    history.forEach { st ->
        val payments = state.statementPayments(st)
        val paid = payments.sumOf { it.amount }
        val byDue = payments.filter { it.date <= st.due }.sumOf { it.amount }
        BCard {
            BText("${st.opened} – ${st.closed}", large = true)
            BText("Previous balance: ${bmoney(st.previous, account.currency)}")
            BText("Statement balance: ${bmoney(st.balance, account.currency)}")
            BText("Minimum payment: ${bmoney(st.minimum, account.currency)} · Due ${st.due}")
            BText("Payments recorded: ${bmoney(paid, account.currency)}")
            BText("Remaining: ${bmoney((st.balance - paid).coerceAtLeast(0), account.currency)}")
            BText(if (paid >= st.balance) "Paid" else if (paid >= st.minimum) "Minimum met" else if (st.due < LocalDate.now().toString()) "Past due" else "Payment due")
            if (st.due < LocalDate.now().toString()) BText(if (byDue >= st.minimum) "Minimum paid by due date" else "Minimum was not met by due date", muted = true)
            payments.forEach { BText("${it.date} · ${bmoney(it.amount, account.currency)}", muted = true) }
            BAction("Edit statement") { edit(st) }
        }
    }
}

@Composable internal fun StatementForm(state: BState, account: BAccount, old: BStatement?, save: (BStatement) -> Unit) {
    val latest = state.statements.filter { it.account == account.id }.maxByOrNull { it.closed }
    var opened by remember { mutableStateOf(old?.opened ?: latest?.closed?.let { LocalDate.parse(it).plusDays(1).toString() } ?: LocalDate.now().withDayOfMonth(1).toString()) }
    var closed by remember { mutableStateOf(old?.closed ?: LocalDate.now().toString()) }
    var due by remember { mutableStateOf(old?.due ?: account.due.ifBlank { LocalDate.now().plusDays(21).toString() }) }
    var previous by remember { mutableStateOf(plain(old?.previous ?: latest?.balance ?: 0)) }
    var balance by remember { mutableStateOf(plain(old?.balance ?: account.statement)) }
    var minimum by remember { mutableStateOf(plain(old?.minimum ?: account.minimum)) }
    BText("The latest statement sets card debt as of its closing date. Later transactions adjust the balance. Statement amounts are excluded from spending reports.", muted = true)
    BDateField("Opening date (YYYY-MM-DD)", opened, { opened = it })
    BDateField("Closing date (YYYY-MM-DD)", closed, { closed = it })
    BDateField("Due date (YYYY-MM-DD)", due, { due = it })
    BField("Previous balance", previous, { previous = it }, true)
    BField("Statement balance", balance, { balance = it }, true)
    BField("Minimum payment", minimum, { minimum = it }, true)
    FormSave("Save statement") {
        val prior = inputAmount(previous.trim().removePrefix("-"), true) * if (previous.trim().startsWith("-")) -1 else 1
        val statement = BStatement(old?.id ?: bid(), account.id, opened, closed, due, prior, inputAmount(balance, true), inputAmount(minimum, true))
        state.saveStatement(statement)
        save(statement)
    }
}
