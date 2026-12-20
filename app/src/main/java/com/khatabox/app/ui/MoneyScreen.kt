package com.khatabox.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.balanceOf
import java.time.YearMonth

@Composable
fun MoneyScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    var section by rememberSaveable { mutableStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Money", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip("Add / Move", section == 0, Modifier.weight(1f)) { section = 0 }
            ChoiceChip("Recurring", section == 1, Modifier.weight(1f)) { section = 1 }
            ChoiceChip("Udhaar", section == 2, Modifier.weight(1f)) { section = 2 }
        }
        when (section) {
            0 -> AddMoveSection(manager)
            1 -> RecurringSection(manager)
            else -> LoanSection(manager)
        }
    }
}

@Composable
private fun AddMoveSection(manager: WalletManager) {
    val c = Bento.colors
    val context = LocalContext.current
    val wallet = manager.wallet

    var addAmount by remember { mutableStateOf("") }
    var addNote by remember { mutableStateOf("") }
    var addTo by remember { mutableStateOf(PaymentMode.UPI) }

    var moveAmount by remember { mutableStateOf("") }
    var from by remember { mutableStateOf(PaymentMode.UPI) }
    var to by remember { mutableStateOf(PaymentMode.SAVINGS) }

    val addValue = addAmount.toDoubleOrNull() ?: 0.0
    val moveValue = moveAmount.toDoubleOrNull() ?: 0.0
    val moveError: String? = when {
        from == to -> "Pick two different wallets"
        moveValue > wallet.balanceOf(from) ->
            "Not enough in ${from.label} (available ${formatRupees(wallet.balanceOf(from))})"
        else -> null
    }

    BentoCard(Modifier.fillMaxWidth()) {
        SectionTitle("Add money")
        Text("Pocket money, salary or any cash you received.", color = c.subText, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MoneyField("Amount (\u20B9)", addAmount) { addAmount = it }
            LabelField("Note (optional)", addNote) { addNote = it }
            Text("Add to", color = c.subText, fontSize = 12.sp)
            WalletChips(addTo) { addTo = it }
            LimeButton("Add money", enabled = addValue > 0) {
                manager.addIncome(addValue, addNote, addTo)
                addAmount = ""
                addNote = ""
                Toast.makeText(context, "Added ${formatRupees(addValue)} to ${addTo.label}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    BentoCard(Modifier.fillMaxWidth()) {
        SectionTitle("Move money")
        Text(
            "Shift money between UPI, Cash and your Savings Vault. This is not an expense.",
            color = c.subText,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("From", color = c.subText, fontSize = 12.sp)
            WalletChips(from) { from = it }
            Text("To", color = c.subText, fontSize = 12.sp)
            WalletChips(to) { to = it }
            MoneyField("Amount (\u20B9)", moveAmount) { moveAmount = it }
            if (moveError != null && (moveValue > 0 || from == to)) {
                Text(moveError, color = c.danger, fontSize = 12.sp)
            }
            LimeButton("Move money", enabled = moveValue > 0 && moveError == null) {
                if (manager.transfer(moveValue, from, to)) {
                    moveAmount = ""
                    Toast.makeText(context, "Moved ${formatRupees(moveValue)}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun RecurringSection(manager: WalletManager) {
    val c = Bento.colors
    var showDialog by remember { mutableStateOf(false) }
    val thisMonth = YearMonth.now().toString()

    Text(
        "Fixed monthly expenses are logged automatically on their day, the next time you open the app.",
        color = c.subText,
        fontSize = 13.sp
    )
    LimeButton("+ Add recurring expense") { showDialog = true }

    if (manager.recurring.isEmpty()) {
        EmptyHint("No recurring expenses yet. Add things like mess fee, rent share or subscriptions.")
    } else {
        manager.recurring.forEach { r ->
            val paid = r.lastAppliedMonth == thisMonth
            BentoCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.label, color = c.text, fontWeight = FontWeight.Bold)
                        Text(
                            "${formatRupees(r.amount)} \u2022 Day ${r.dayOfMonth} \u2022 ${r.mode.label} \u2022 ${r.category}",
                            color = c.subText,
                            fontSize = 12.sp
                        )
                        Text(
                            if (paid) "Logged for this month" else "Pending for this month",
                            color = if (paid) c.emerald else c.subText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = { manager.deleteRecurring(r.id) }) {
                        Text("Delete", color = c.danger)
                    }
                }
            }
        }
    }

    if (showDialog) {
        RecurringDialog(
            categories = manager.categories,
            onDismiss = { showDialog = false },
            onConfirm = { label, amount, mode, category, day ->
                manager.addRecurring(label, amount, mode, category, day)
                showDialog = false
            }
        )
    }
}

@Composable
private fun LoanSection(manager: WalletManager) {
    val c = Bento.colors
    var showDialog by remember { mutableStateOf(false) }
    val toReceive = manager.loans.filter { it.lent && !it.settled }.sumOf { it.amount }
    val toPay = manager.loans.filter { !it.lent && !it.settled }.sumOf { it.amount }

    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        BentoCard(Modifier.weight(1f), color = c.emerald) {
            Text("YOU WILL GET", color = c.onEmerald.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(formatRupees(toReceive), color = c.onEmerald, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        BentoCard(Modifier.weight(1f)) {
            Text("YOU OWE", color = c.subText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(formatRupees(toPay), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
    Text(
        "This is a notebook only. It does not change your wallet balances.",
        color = c.subText,
        fontSize = 12.sp
    )
    LimeButton("+ Add entry") { showDialog = true }

    if (manager.loans.isEmpty()) {
        EmptyHint("No udhaar entries. Track money you lent to or borrowed from friends.")
    } else {
        manager.loans.forEach { loan ->
            BentoCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            loan.person,
                            color = c.text,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (loan.settled) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            (if (loan.lent) "Owes you" else "You owe") +
                                    (if (loan.note.isNotBlank()) " \u2022 ${loan.note}" else ""),
                            color = c.subText,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        formatRupees(loan.amount),
                        color = if (loan.lent) c.emerald else c.text,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row {
                    TextButton(onClick = { manager.toggleLoanSettled(loan) }) {
                        Text(if (loan.settled) "Reopen" else "Mark settled")
                    }
                    TextButton(onClick = { manager.deleteLoan(loan.id) }) {
                        Text("Delete", color = c.danger)
                    }
                }
            }
        }
    }

    if (showDialog) {
        LoanDialog(
            onDismiss = { showDialog = false },
            onConfirm = { person, amount, lent, note ->
                manager.addLoan(person, amount, lent, note)
                showDialog = false
            }
        )
    }
}