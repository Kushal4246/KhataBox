package com.khatabox.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.Insights
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date
import java.util.Locale

private enum class TypeFilter(val label: String) {
    ALL("All"), EXPENSE("Expenses"), INCOME("Income"), TRANSFER("Transfers")
}

private enum class DateFilter(val label: String) {
    ALL("All time"), TODAY("Today"), WEEK("7 days"), MONTH("This month")
}

private enum class WalletFilter(val label: String, val mode: PaymentMode?) {
    ANY("Any wallet", null),
    UPI("UPI", PaymentMode.UPI),
    CASH("Cash", PaymentMode.CASH),
    SAVINGS("Savings", PaymentMode.SAVINGS)
}

@Composable
fun HistoryScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var dateFilter by remember { mutableStateOf(DateFilter.ALL) }
    var walletFilter by remember { mutableStateOf(WalletFilter.ANY) }
    var selected by remember { mutableStateOf<Transaction?>(null) }
    var editing by remember { mutableStateOf<Transaction?>(null) }

    val today = LocalDate.now()
    val filtered = manager.transactions.filter { tx ->
        val typeOk = when (typeFilter) {
            TypeFilter.ALL -> true
            TypeFilter.EXPENSE -> tx.type == TxType.EXPENSE
            TypeFilter.INCOME -> tx.type == TxType.INCOME
            TypeFilter.TRANSFER -> tx.type == TxType.TRANSFER
        }
        val d = Insights.dateOf(tx.timestamp)
        val dateOk = when (dateFilter) {
            DateFilter.ALL -> true
            DateFilter.TODAY -> d == today
            DateFilter.WEEK -> !d.isBefore(today.minusDays(6))
            DateFilter.MONTH -> YearMonth.from(d) == YearMonth.from(today)
        }
        val wm = walletFilter.mode
        val walletOk = wm == null || tx.mode == wm || tx.target == wm
        val queryOk = query.isBlank() ||
                tx.note.contains(query, ignoreCase = true) ||
                tx.category.contains(query, ignoreCase = true)
        typeOk && dateOk && walletOk && queryOk
    }
    val spent = filtered.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }
    val received = filtered.filter { it.type == TxType.INCOME }.sumOf { it.amount }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("History", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search note or category") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                ChipRow {
                    TypeFilter.values().forEach { f ->
                        ChoiceChip(f.label, typeFilter == f) { typeFilter = f }
                    }
                }
            }
            item {
                ChipRow {
                    DateFilter.values().forEach { f ->
                        ChoiceChip(f.label, dateFilter == f) { dateFilter = f }
                    }
                }
            }
            item {
                ChipRow {
                    WalletFilter.values().forEach { f ->
                        ChoiceChip(f.label, walletFilter == f) { walletFilter = f }
                    }
                }
            }
            item {
                BentoCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Text("${filtered.size} transactions", color = c.text, fontWeight = FontWeight.Bold)
                    Text(
                        "Spent ${formatRupees(spent)} \u2022 Received ${formatRupees(received)}",
                        color = c.subText,
                        fontSize = 12.sp
                    )
                }
            }
            if (filtered.isEmpty()) {
                item { EmptyHint("Nothing matches your search or filters.") }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRow(tx) { selected = tx }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 100.dp)
        )
    }

    selected?.let { tx ->
        val dateText = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(tx.timestamp))
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = c.card,
            titleContentColor = c.text,
            textContentColor = c.text,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(tx.note, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Amount: ${formatRupees(tx.amount)}")
                    Text(
                        when (tx.type) {
                            TxType.EXPENSE -> "Expense paid from ${tx.mode.fullLabel}"
                            TxType.INCOME -> "Income added to ${tx.mode.fullLabel}"
                            TxType.TRANSFER -> "Transfer ${tx.mode.label} \u2192 ${tx.target?.label ?: "?"}"
                        }
                    )
                    if (tx.type == TxType.EXPENSE) Text("Category: ${tx.category}")
                    Text(dateText, color = c.subText, fontSize = 13.sp)
                    Text(
                        "Deleting restores the money to your wallets.",
                        color = c.subText,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { selected = null }) { Text("Close") }
                    if (tx.type == TxType.EXPENSE) {
                        TextButton(onClick = {
                            selected = null
                            editing = tx
                        }) { Text("Edit") }
                    }
                    TextButton(onClick = {
                        manager.deleteTransaction(tx)
                        selected = null
                        scope.launch {
                            val result = snackbar.showSnackbar(
                                message = "Deleted \"${tx.note}\"",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                manager.restoreTransaction(tx)
                            }
                        }
                    }) { Text("Delete", color = c.danger, fontWeight = FontWeight.Bold) }
                }
            }
        )
    }

    editing?.let { tx ->
        AddExpenseDialog(
            wallet = manager.wallet,
            categories = manager.categories,
            onDismiss = { editing = null },
            title = "Edit Expense",
            confirmLabel = "Update",
            editing = tx
        ) { amount, note, mode, category ->
            manager.updateExpense(tx, amount, note, mode, category)
            editing = null
        }
    }
}