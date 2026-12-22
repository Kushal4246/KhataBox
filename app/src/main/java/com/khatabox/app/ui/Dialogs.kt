package com.khatabox.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.MonthEndInfo
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.QuickAdd
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.Wallet
import com.khatabox.app.model.balanceOf

// ---------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------

@Composable
fun MoneyField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun LabelField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() }.take(4)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun ExpenseModeChips(mode: PaymentMode, onChange: (PaymentMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChip("Online / UPI", mode == PaymentMode.UPI, Modifier.weight(1f)) {
            onChange(PaymentMode.UPI)
        }
        ChoiceChip("Offline / Cash", mode == PaymentMode.CASH, Modifier.weight(1f)) {
            onChange(PaymentMode.CASH)
        }
    }
}

@Composable
fun CategoryChips(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    ChipRow {
        categories.forEach { cat ->
            ChoiceChip(cat, cat == selected) { onSelect(cat) }
        }
    }
}

@Composable
fun KDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = Bento.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        titleContentColor = c.text,
        textContentColor = c.text,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true
) {
    val c = Bento.colors
    KDialog(
        title = title,
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (danger) c.danger else c.text,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(message, color = c.subText, fontSize = 14.sp)
    }
}

// ---------------------------------------------------------------
// Expense dialogs
// ---------------------------------------------------------------

@Composable
fun AddExpenseDialog(
    wallet: Wallet,
    categories: List<String>,
    onDismiss: () -> Unit,
    title: String = "Add Expense",
    confirmLabel: String = "Save",
    editing: Transaction? = null,
    onConfirm: (Double, String, PaymentMode, String) -> Unit
) {
    val c = Bento.colors
    var amountText by remember { mutableStateOf(editing?.amount?.toInputString() ?: "") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var mode by remember { mutableStateOf(editing?.mode ?: PaymentMode.UPI) }
    var category by remember {
        mutableStateOf(editing?.category ?: categories.firstOrNull() ?: "Other")
    }
    val cats = (categories + listOfNotNull(editing?.category)).distinct()

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val alreadyCounted = if (editing != null && editing.mode == mode) editing.amount else 0.0
    val available = wallet.balanceOf(mode) + alreadyCounted
    val tooMuch = amount > available

    KDialog(
        title = title,
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = amount > 0 && !tooMuch,
                onClick = { onConfirm(amount, note, mode, category) }
            ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        LabelField("Note (optional)", note) { note = it }
        ExpenseModeChips(mode) { mode = it }
        Text("Category", color = c.subText, fontSize = 12.sp)
        CategoryChips(cats, category) { category = it }
        Text(
            text = if (tooMuch) "Not enough balance (available ${formatRupees(available)})"
            else "Available: ${formatRupees(available)}",
            color = if (tooMuch) c.danger else c.subText,
            fontSize = 12.sp
        )
    }
}

@Composable
fun AddMoneyDialog(
    onDismiss: () -> Unit,
    onConfirm: (Double, String, PaymentMode) -> Unit
) {
    val c = Bento.colors
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    val amount = amountText.toDoubleOrNull() ?: 0.0

    KDialog(
        title = "Add Money",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = amount > 0,
                onClick = { onConfirm(amount, note, mode) }
            ) { Text("Add", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        LabelField("Note (e.g. Pocket money)", note) { note = it }
        Text("Add to", color = c.subText, fontSize = 12.sp)
        WalletChips(mode) { mode = it }
    }
}

@Composable
fun ExchangeDialog(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onConfirm: (Double, Boolean) -> Unit
) {
    val c = Bento.colors
    var cashToUpi by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val available = if (cashToUpi) wallet.cash else wallet.upi
    val tooMuch = amount > available

    KDialog(
        title = "Cash \u21C4 UPI Exchange",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = amount > 0 && !tooMuch,
                onClick = { onConfirm(amount, cashToUpi) }
            ) { Text("Swap", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        ChoiceChip("Gave Cash \u2192 Got UPI", cashToUpi, Modifier.fillMaxWidth()) { cashToUpi = true }
        ChoiceChip("Sent UPI / ATM \u2192 Got Cash", !cashToUpi, Modifier.fillMaxWidth()) { cashToUpi = false }
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        Text(
            text = if (tooMuch) "Not enough in ${if (cashToUpi) "Cash" else "UPI"} (available ${formatRupees(available)})"
            else "This is a transfer, not an expense.",
            color = if (tooMuch) c.danger else c.subText,
            fontSize = 12.sp
        )
    }
}

@Composable
fun GuardrailDialog(
    warnings: List<String>,
    onSpendAnyway: () -> Unit,
    onCancel: () -> Unit
) {
    val c = Bento.colors
    KDialog(
        title = "\u26A0 Heads up",
        onDismiss = onCancel,
        confirmButton = {
            TextButton(onClick = onSpendAnyway) {
                Text("Spend Anyway", color = c.danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
    ) {
        warnings.forEach { Text("\u2022 $it") }
        Text("Do you still want to spend?", color = c.subText, fontSize = 13.sp)
    }
}

// ---------------------------------------------------------------
// Settings / Money dialogs
// ---------------------------------------------------------------

@Composable
fun QuickAddDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (QuickAdd) -> Unit
) {
    val c = Bento.colors
    var isIncome by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var category by remember { mutableStateOf(categories.firstOrNull() ?: "Other") }
    val amount = amountText.toDoubleOrNull() ?: 0.0

    KDialog(
        title = "New quick-add",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank() && amount > 0,
                onClick = {
                    onConfirm(
                        QuickAdd(
                            label = label.trim(),
                            amount = amount,
                            mode = mode,
                            category = if (isIncome) "Income" else category,
                            isIncome = isIncome
                        )
                    )
                }
            ) { Text("Add", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip("Expense", !isIncome, Modifier.weight(1f)) {
                isIncome = false
                if (mode == PaymentMode.SAVINGS) mode = PaymentMode.CASH
            }
            ChoiceChip("Money in", isIncome, Modifier.weight(1f)) { isIncome = true }
        }
        LabelField(
            if (isIncome) "Label (e.g. Pocket money)" else "Label (e.g. Chai)",
            label
        ) { label = it.take(14) }
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        if (isIncome) {
            Text("Add to", color = c.subText, fontSize = 12.sp)
            WalletChips(mode) { mode = it }
        } else {
            ExpenseModeChips(mode) { mode = it }
            Text("Category", color = c.subText, fontSize = 12.sp)
            CategoryChips(categories, category) { category = it }
        }
    }
}

@Composable
fun RecurringDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, PaymentMode, String, Int) -> Unit
) {
    val c = Bento.colors
    var label by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    var category by remember { mutableStateOf(categories.firstOrNull() ?: "Other") }
    var dayText by remember { mutableStateOf("1") }
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val day = dayText.toIntOrNull() ?: 0

    KDialog(
        title = "New recurring expense",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank() && amount > 0 && day in 1..31,
                onClick = { onConfirm(label.trim(), amount, mode, category, day) }
            ) { Text("Add", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        LabelField("Name (e.g. Mess fee)", label) { label = it.take(24) }
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        OutlinedTextField(
            value = dayText,
            onValueChange = { dayText = it.filter { ch -> ch.isDigit() }.take(2) },
            label = { Text("Day of month (1-31)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        ExpenseModeChips(mode) { mode = it }
        Text("Category", color = c.subText, fontSize = 12.sp)
        CategoryChips(categories, category) { category = it }
    }
}

@Composable
fun LoanDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Boolean, String) -> Unit
) {
    var person by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var lent by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    val amount = amountText.toDoubleOrNull() ?: 0.0

    KDialog(
        title = "New udhaar entry",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = person.isNotBlank() && amount > 0,
                onClick = { onConfirm(person, amount, lent, note) }
            ) { Text("Add", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip("They owe me", lent, Modifier.weight(1f)) { lent = true }
            ChoiceChip("I owe them", !lent, Modifier.weight(1f)) { lent = false }
        }
        LabelField("Person", person) { person = it.take(24) }
        MoneyField("Amount (\u20B9)", amountText) { amountText = it }
        LabelField("Note (optional)", note) { note = it }
    }
}

@Composable
fun PinSetupDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val c = Bento.colors
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val valid = pin.length == 4 && pin == again

    KDialog(
        title = "Set PIN",
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(pin) }) {
                Text("Save PIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        PinField("New PIN (4 digits)", pin) { pin = it }
        PinField("Repeat PIN", again) { again = it }
        if (again.isNotEmpty() && pin != again) {
            Text("PINs do not match", color = c.danger, fontSize = 12.sp)
        }
        Text(
            "After 5 wrong PINs the app locks for a few hours or erases all data, depending on your choice in Settings. If you forget your PIN, the only way back in is to erase all app data, so keep a backup file.",
            color = c.subText,
            fontSize = 12.sp
        )
    }
}

@Composable
fun MonthEndDialog(info: MonthEndInfo, onBank: () -> Unit, onSkip: () -> Unit) {
    val c = Bento.colors
    KDialog(
        title = info.monthLabel + " is over",
        onDismiss = onSkip,
        confirmButton = {
            TextButton(onClick = onBank) {
                Text("Move ${formatRupees(info.bankAmount)} to Savings", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text("Not now") } }
    ) {
        Text("You spent ${formatRupees(info.spent)} last month.")
        Text(
            if (info.goalMet) "You protected your savings goal of ${formatRupees(info.goal)}. Nice work!"
            else "You ended below your savings goal of ${formatRupees(info.goal)}."
        )
        Text(
            "Move this amount from UPI / Cash into your Savings Vault? Add the new month's money afterwards from the Money tab.",
            color = c.subText,
            fontSize = 13.sp
        )
    }
}