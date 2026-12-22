package com.khatabox.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private enum class TypeFilter(val label: String) {
    ALL("All"), EXPENSE("Expenses"), INCOME("Income"), TRANSFER("Exchange")
}

private enum class MethodFilter(val label: String, val mode: PaymentMode?) {
    ANY("Any method", null),
    UPI("UPI", PaymentMode.UPI),
    CASH("Cash", PaymentMode.CASH),
    SAVINGS("From Savings", PaymentMode.SAVINGS)
}

private enum class RangeFilter(val label: String) {
    ALL("All time"), TODAY("Today"), WEEK("Last 7 days"), MONTH("This month")
}

private enum class SortOrder(val label: String) {
    NEWEST("Newest first"), OLDEST("Oldest first")
}

private enum class PieGroup(val label: String) {
    CATEGORY("Category"), TYPE("Type"), METHOD("Method"), DAY("Date")
}

private data class Slice(val label: String, val value: Double, val color: Color)

private val slicePalette = listOf(
    Color(0xFF3B82F6),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFF14B8A6),
    Color(0xFFEF4444),
    Color(0xFF22C55E),
    Color(0xFFF97316)
)

private fun typeLabel(type: TxType): String = when (type) {
    TxType.EXPENSE -> "Expenses"
    TxType.INCOME -> "Income"
    TxType.TRANSFER -> "Exchange"
}

private fun buildSlices(list: List<Transaction>, group: PieGroup): List<Slice> {
    val raw: List<Pair<String, Double>> = when (group) {
        PieGroup.CATEGORY -> list
            .filter { it.type == TxType.EXPENSE }
            .groupBy { it.category }
            .map { entry -> entry.key to entry.value.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }
        PieGroup.TYPE -> list
            .groupBy { it.type }
            .map { entry -> typeLabel(entry.key) to entry.value.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }
        PieGroup.METHOD -> list
            .groupBy { it.mode }
            .map { entry -> entry.key.label to entry.value.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }
        PieGroup.DAY -> list
            .groupBy { Insights.dateOf(it.timestamp) }
            .map { entry ->
                entry.key.format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())) to
                        entry.value.sumOf { t -> t.amount }
            }
            .sortedByDescending { it.second }
            .take(8)
    }
    return raw.mapIndexed { index, pair ->
        Slice(pair.first, pair.second, slicePalette[index % slicePalette.size])
    }
}

@Composable
private fun MenuOption(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Bento.colors
    DropdownMenuItem(
        text = {
            Text(
                text,
                color = c.text,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        },
        trailingIcon = {
            if (selected) Text("\u2713", color = c.emerald, fontWeight = FontWeight.Bold)
        },
        onClick = onClick
    )
}

@Composable
private fun DateHeader(date: LocalDate, txs: List<Transaction>, today: LocalDate) {
    val c = Bento.colors
    val pattern = if (date.year == today.year) "EEE, dd MMM" else "EEE, dd MMM yyyy"
    val formatted = date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    val label = when (date) {
        today -> "Today \u2022 $formatted"
        today.minusDays(1) -> "Yesterday \u2022 $formatted"
        else -> formatted
    }
    val spent = txs.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(c.outline)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(label, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.weight(1f))
        if (spent > 0) {
            Text(
                "Spent ${formatRupees(spent)}",
                color = c.subText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PieSection(list: List<Transaction>) {
    val c = Bento.colors
    var group by remember { mutableStateOf(PieGroup.CATEGORY) }
    val slices = buildSlices(list, group)
    val total = slices.sumOf { it.value }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChipRow {
            PieGroup.values().forEach { g ->
                ChoiceChip(g.label, group == g) { group = g }
            }
        }
        if (slices.isEmpty() || total <= 0.0) {
            Text(
                if (group == PieGroup.CATEGORY) "No expenses in this view yet."
                else "Nothing to chart in this view.",
                color = c.subText,
                fontSize = 14.sp
            )
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 38.dp.toPx()
                        val diameter = size.minDimension - stroke
                        var start = -90f
                        slices.forEach { s ->
                            val sweep = (s.value / total * 360.0).toFloat()
                            drawArc(
                                color = s.color,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(stroke / 2f, stroke / 2f),
                                size = Size(diameter, diameter),
                                style = Stroke(width = stroke)
                            )
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total", color = c.subText, fontSize = 11.sp)
                        Text(
                            formatRupees(total),
                            color = c.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
            slices.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(s.color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.label,
                        color = c.text,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${formatRupees(s.value)} (${(s.value / total * 100).toInt()}%)",
                        color = c.subText,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var methodFilter by remember { mutableStateOf(MethodFilter.ANY) }
    var rangeFilter by remember { mutableStateOf(RangeFilter.ALL) }
    var sortOrder by remember { mutableStateOf(SortOrder.NEWEST) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuTab by remember { mutableStateOf(0) }
    var showChart by remember { mutableStateOf(false) }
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
        val rangeOk = when (rangeFilter) {
            RangeFilter.ALL -> true
            RangeFilter.TODAY -> d == today
            RangeFilter.WEEK -> !d.isBefore(today.minusDays(6))
            RangeFilter.MONTH -> YearMonth.from(d) == YearMonth.from(today)
        }
        val wanted = methodFilter.mode
        val methodOk = wanted == null || tx.mode == wanted || tx.target == wanted
        val queryOk = query.isBlank() ||
                tx.note.contains(query, ignoreCase = true) ||
                tx.category.contains(query, ignoreCase = true)
        typeOk && rangeOk && methodOk && queryOk
    }
    // manager.transactions is already newest first
    val ordered = if (sortOrder == SortOrder.NEWEST) filtered else filtered.reversed()
    val groups = ordered.groupBy { Insights.dateOf(it.timestamp) }

    val spent = filtered.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }
    val received = filtered.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    val filtersActive = typeFilter != TypeFilter.ALL ||
            methodFilter != MethodFilter.ANY ||
            rangeFilter != RangeFilter.ALL ||
            sortOrder != SortOrder.NEWEST
    val filterDescription = listOf(
        typeFilter.label,
        methodFilter.label,
        rangeFilter.label,
        sortOrder.label
    ).joinToString(" \u2022 ")

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title on the left, filter button on the right
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("History", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (filtersActive) c.lime else c.card)
                                .clickable { menuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Filter \u25BE",
                                color = if (filtersActive) c.onLime else c.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            modifier = Modifier.background(c.card)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChoiceChip("Type", menuTab == 0) { menuTab = 0 }
                                ChoiceChip("Method", menuTab == 1) { menuTab = 1 }
                                ChoiceChip("Date", menuTab == 2) { menuTab = 2 }
                            }
                            when (menuTab) {
                                0 -> TypeFilter.values().forEach { f ->
                                    MenuOption(f.label, typeFilter == f) { typeFilter = f }
                                }
                                1 -> MethodFilter.values().forEach { f ->
                                    MenuOption(f.label, methodFilter == f) { methodFilter = f }
                                }
                                else -> {
                                    Text(
                                        "Order",
                                        color = c.subText,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    )
                                    SortOrder.values().forEach { f ->
                                        MenuOption(f.label, sortOrder == f) { sortOrder = f }
                                    }
                                    Text(
                                        "Show history for",
                                        color = c.subText,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    )
                                    RangeFilter.values().forEach { f ->
                                        MenuOption(f.label, rangeFilter == f) { rangeFilter = f }
                                    }
                                }
                            }
                            DropdownMenuItem(
                                text = { Text("Reset filters", color = c.danger, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    typeFilter = TypeFilter.ALL
                                    methodFilter = MethodFilter.ANY
                                    rangeFilter = RangeFilter.ALL
                                    sortOrder = SortOrder.NEWEST
                                }
                            )
                        }
                    }
                }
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
                Column {
                    Text(
                        "${filtered.size} transactions \u2022 Spent ${formatRupees(spent)} \u2022 Received ${formatRupees(received)}",
                        color = c.subText,
                        fontSize = 12.sp
                    )
                    Text(filterDescription, color = c.subText, fontSize = 11.sp)
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyHint("Nothing matches your search or filters.") }
            } else {
                groups.forEach { (date, dayTxs) ->
                    item(key = "header-$date") { DateHeader(date, dayTxs, today) }
                    items(dayTxs, key = { it.id }) { tx ->
                        TransactionRow(tx) { selected = tx }
                    }
                    item(key = "divider-$date") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .height(1.dp)
                                .background(c.outline)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 160.dp)
        )

        // Chart button (bottom right)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 100.dp)
                .size(52.dp)
                .clip(CircleShape)
                .background(c.lime)
                .clickable { showChart = true },
            contentAlignment = Alignment.Center
        ) {
            Text("\uD83D\uDCCA", fontSize = 22.sp)
        }
    }

    if (showChart) {
        KDialog(
            title = "Spending chart",
            onDismiss = { showChart = false },
            confirmButton = {
                TextButton(onClick = { showChart = false }) { Text("Close") }
            }
        ) {
            Text(
                "Follows your filters (type, method and date). Pick how to group it.",
                color = c.subText,
                fontSize = 12.sp
            )
            PieSection(filtered)
        }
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
                            TxType.TRANSFER -> "Exchange ${tx.mode.label} \u2192 ${tx.target?.label ?: "?"}"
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