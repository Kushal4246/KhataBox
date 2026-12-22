package com.khatabox.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.QuickAdd
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PendingExpense(
    val amount: Double,
    val note: String,
    val mode: PaymentMode,
    val category: String,
    val warnings: List<String>
)

@Composable
fun HomeScreen(
    manager: WalletManager,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Bento.colors
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var showAddMoney by remember { mutableStateOf(false) }
    var showExchange by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingExpense?>(null) }

    fun submit(amount: Double, note: String, mode: PaymentMode, category: String) {
        if (!manager.canAfford(amount, mode)) {
            Toast.makeText(context, "Not enough balance in ${mode.label}", Toast.LENGTH_SHORT).show()
            return
        }
        val warnings = manager.guardrailWarnings(amount, mode)
        if (warnings.isEmpty()) {
            manager.addExpense(amount, note, mode, category)
        } else {
            pending = PendingExpense(amount, note, mode, category, warnings)
        }
    }

    fun runQuickAdd(q: QuickAdd) {
        if (q.isIncome) {
            manager.addIncome(q.amount, q.label, q.mode)
            Toast.makeText(
                context,
                "Added ${formatRupees(q.amount)} to ${q.mode.label}",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            submit(q.amount, q.label, q.mode, q.category)
        }
    }

    val wallet = manager.wallet
    val recent = manager.transactions.take(6)
    val excessRed = Color(0xFFFF6B6B)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with the days-left counter on the top right
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("KhataBox", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(Date()),
                        color = c.subText,
                        fontSize = 13.sp
                    )
                }
                val days = manager.daysLeft
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.card)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (days == 1) "1 day left" else "$days days left",
                        color = c.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Today's safe spend (minimal)
        item {
            val excess = (manager.spentToday - manager.allowanceToday).coerceAtLeast(0.0)
            val over = excess > 0.005
            BentoCard(Modifier.fillMaxWidth(), color = c.hero) {
                Text(
                    "TODAY'S SAFE SPEND",
                    color = c.lime,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
                if (over) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            formatRupees(excess),
                            color = excessRed,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            " (excess)",
                            color = excessRed,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }
                } else {
                    Text(
                        formatRupees(manager.safeSpendLeft),
                        color = c.onHero,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BentoCard(Modifier.weight(1f)) {
                    Text("ONLINE / UPI", color = c.subText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(formatRupees(wallet.upi), color = c.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
                BentoCard(Modifier.weight(1f), color = c.lime) {
                    Text("OFFLINE / CASH", color = c.onLime.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(formatRupees(wallet.cash), color = c.onLime, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        item {
            BentoCard(Modifier.fillMaxWidth(), color = c.emerald) {
                Text("SAVINGS VAULT", color = c.onEmerald.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Text(formatRupees(wallet.savings), color = c.onEmerald, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Monthly goal ${formatRupees(wallet.monthlySavingsGoal)} \u2022 Cash floor ${formatRupees(wallet.emergencyCashFloor)}",
                    color = c.onEmerald.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Quick add")
                if (manager.quickAdds.isEmpty()) {
                    Text("No shortcuts yet. Add some in Settings.", color = c.subText, fontSize = 13.sp)
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        manager.quickAdds.forEach { q ->
                            BentoCard(
                                modifier = Modifier.width(112.dp),
                                padding = 14.dp,
                                onClick = { runQuickAdd(q) }
                            ) {
                                Text(q.label, color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    (if (q.isIncome) "+" else "") + formatRupees(q.amount) + " \u2022 " + q.mode.label,
                                    color = if (q.isIncome) c.emerald else c.subText,
                                    fontSize = 12.sp,
                                    fontWeight = if (q.isIncome) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BentoCard(Modifier.weight(1f), color = c.lime, onClick = { showAdd = true }) {
                    Text(
                        "+ Expense",
                        color = c.onLime,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BentoCard(Modifier.weight(1f), color = c.emerald, onClick = { showAddMoney = true }) {
                    Text(
                        "+ Add money",
                        color = c.onEmerald,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            BentoCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = { showExchange = true }) {
                Text(
                    "\u21C4 Exchange Cash / UPI",
                    color = c.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item { SectionTitle("Recent activity") }
        if (recent.isEmpty()) {
            item { EmptyHint("No transactions yet. Log your first expense!") }
        } else {
            items(recent, key = { it.id }) { tx -> TransactionRow(tx) }
            if (manager.transactions.size > recent.size) {
                item {
                    BentoCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = onOpenHistory) {
                        Text(
                            "View full history \u2192",
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddExpenseDialog(
            wallet = wallet,
            categories = manager.categories,
            onDismiss = { showAdd = false }
        ) { amount, note, mode, category ->
            showAdd = false
            submit(amount, note, mode, category)
        }
    }

    if (showAddMoney) {
        AddMoneyDialog(onDismiss = { showAddMoney = false }) { amount, note, mode ->
            manager.addIncome(amount, note, mode)
            showAddMoney = false
            Toast.makeText(
                context,
                "Added ${formatRupees(amount)} to ${mode.label}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (showExchange) {
        ExchangeDialog(
            wallet = wallet,
            onDismiss = { showExchange = false },
            onConfirm = { amount, cashToUpi ->
                manager.exchange(amount, cashToUpi)
                showExchange = false
            }
        )
    }

    pending?.let { p ->
        GuardrailDialog(
            warnings = p.warnings,
            onSpendAnyway = {
                manager.addExpense(p.amount, p.note, p.mode, p.category)
                pending = null
            },
            onCancel = { pending = null }
        )
    }
}