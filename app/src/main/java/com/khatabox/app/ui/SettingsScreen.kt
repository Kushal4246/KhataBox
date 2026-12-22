package com.khatabox.app.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.model.Wallet
import java.time.LocalDate

@Composable
fun WalletForm(initial: Wallet, buttonLabel: String, onSubmit: (Wallet) -> Unit) {
    val c = Bento.colors
    var upi by remember(initial) { mutableStateOf(initial.upi.toInputString()) }
    var cash by remember(initial) { mutableStateOf(initial.cash.toInputString()) }
    var savings by remember(initial) { mutableStateOf(initial.savings.toInputString()) }
    var floor by remember(initial) { mutableStateOf(initial.emergencyCashFloor.toInputString()) }
    var goal by remember(initial) { mutableStateOf(initial.monthlySavingsGoal.toInputString()) }

    BentoCard(Modifier.fillMaxWidth()) {
        Text("Wallets & goals", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MoneyField("Online / UPI balance (\u20B9)", upi) { upi = it }
            MoneyField("Offline / Cash balance (\u20B9)", cash) { cash = it }
            MoneyField("Savings Vault (\u20B9)", savings) { savings = it }
            MoneyField("Emergency Cash Floor (\u20B9)", floor) { floor = it }
            MoneyField("Monthly Savings Goal (\u20B9)", goal) { goal = it }
        }
        Spacer(Modifier.height(16.dp))
        LimeButton(buttonLabel) {
            onSubmit(
                Wallet(
                    upi = upi.toDoubleOrNull() ?: 0.0,
                    cash = cash.toDoubleOrNull() ?: 0.0,
                    savings = savings.toDoubleOrNull() ?: 0.0,
                    emergencyCashFloor = floor.toDoubleOrNull() ?: 0.0,
                    monthlySavingsGoal = goal.toDoubleOrNull() ?: 0.0
                )
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Bento.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.subText, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onLime,
                checkedTrackColor = c.lime
            )
        )
    }
}

private fun writeToUri(context: Context, uri: Uri, text: String) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        Toast.makeText(context, "File saved", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Could not save the file", Toast.LENGTH_SHORT).show()
    }
}

private fun readFromUri(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    } catch (e: Exception) {
        null
    }
}

@Composable
fun SettingsScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    val context = LocalContext.current
    val stamp = LocalDate.now().toString().replace("-", "")

    var showQuickDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmEraseMode by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf("") }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) writeToUri(context, uri, manager.exportJson())
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) writeToUri(context, uri, manager.exportCsv())
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = readFromUri(context, uri)
            val ok = text != null && manager.importJson(text)
            Toast.makeText(
                context,
                if (ok) "Backup restored" else "That file is not a valid KhataBox backup",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        // Appearance
        BentoCard(Modifier.fillMaxWidth()) {
            SwitchRow("Dark Mode", "Easy on the eyes at night", manager.darkMode) {
                manager.updateDarkMode(it)
            }
        }

        // Wallets & goals
        WalletForm(initial = manager.wallet, buttonLabel = "Save changes") { updated ->
            manager.saveWallet(updated)
            Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
        }

        // Quick add shortcuts
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Quick-add shortcuts")
            Text(
                "One-tap buttons on the Home tab, for expenses or money coming in.",
                color = c.subText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            if (manager.quickAdds.isEmpty()) {
                Text("No shortcuts yet.", color = c.subText, fontSize = 14.sp)
            }
            manager.quickAdds.forEachIndexed { index, q ->
                val detail = if (q.isIncome) {
                    "+${formatRupees(q.amount)} \u2022 ${q.mode.label} \u2022 Money in"
                } else {
                    "${formatRupees(q.amount)} \u2022 ${q.mode.label} \u2022 ${q.category}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(q.label, color = c.text, fontWeight = FontWeight.SemiBold)
                        Text(detail, color = c.subText, fontSize = 12.sp)
                    }
                    TextButton(onClick = { manager.removeQuickAdd(index) }) {
                        Text("Remove", color = c.danger)
                    }
                }
            }
            TextButton(onClick = { showQuickDialog = true }) { Text("+ Add shortcut") }
        }

        // Categories
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Categories")
            Text("Used when you log an expense.", color = c.subText, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            manager.categories.forEach { cat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cat, color = c.text, modifier = Modifier.weight(1f))
                    if (manager.categories.size > 1) {
                        TextButton(onClick = { manager.removeCategory(cat) }) {
                            Text("Remove", color = c.danger)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newCategory,
                    onValueChange = { newCategory = it.take(20) },
                    label = { Text("New category") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    if (manager.addCategory(newCategory)) newCategory = ""
                }) { Text("Add") }
            }
        }

        // Month-end
        BentoCard(Modifier.fillMaxWidth()) {
            SwitchRow(
                "Month-end savings prompt",
                "At the start of a new month, offer to move your savings goal into the Savings Vault.",
                manager.monthPromptEnabled
            ) { manager.updateMonthPrompt(it) }
        }

        // Security
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("App lock")
            Spacer(Modifier.height(8.dp))
            if (!manager.hasPin) {
                Text(
                    "Protect your data with a 4-digit PIN. The app locks when you leave it.",
                    color = c.subText,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                LimeButton("Set PIN lock") { showPinDialog = true }
            } else {
                Text("PIN lock is on.", color = c.text, fontWeight = FontWeight.SemiBold)
                Row {
                    TextButton(onClick = { showPinDialog = true }) { Text("Change PIN") }
                    TextButton(onClick = { manager.removePin() }) {
                        Text("Remove PIN", color = c.danger)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("After 5 wrong PINs in a row:", color = c.text, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        "Lock for 3 hours",
                        manager.wrongPinAction == WalletManager.ACTION_LOCK,
                        Modifier.weight(1f)
                    ) { manager.updateWrongPinAction(WalletManager.ACTION_LOCK) }
                    ChoiceChip(
                        "Erase all data",
                        manager.wrongPinAction == WalletManager.ACTION_ERASE,
                        Modifier.weight(1f)
                    ) {
                        if (manager.wrongPinAction != WalletManager.ACTION_ERASE) confirmEraseMode = true
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "The lock screen shows how many attempts are left and warns you before the last one.",
                    color = c.subText,
                    fontSize = 12.sp
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Spacer(Modifier.height(10.dp))
                    SwitchRow(
                        "Unlock with fingerprint",
                        "Uses your phone's enrolled fingerprint. PIN always works as a fallback.",
                        manager.fingerprintEnabled
                    ) { manager.updateFingerprint(it) }
                }
            }
        }

        // Data
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Your data")
            Text("Everything stays on this phone.", color = c.subText, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("Back up to a file (JSON)") {
                    manager.skipNextLock = true
                    backupLauncher.launch("khatabox-backup-$stamp.json")
                }
                ActionButton("Restore from a backup") { confirmRestore = true }
                ActionButton("Export transactions (CSV)") {
                    manager.skipNextLock = true
                    csvLauncher.launch("khatabox-transactions-$stamp.csv")
                }
                ActionButton("Reset all data", danger = true) { confirmReset = true }
            }
        }
    }

    if (showQuickDialog) {
        QuickAddDialog(
            categories = manager.categories,
            onDismiss = { showQuickDialog = false },
            onConfirm = { q ->
                manager.addQuickAdd(q)
                showQuickDialog = false
            }
        )
    }

    if (showPinDialog) {
        PinSetupDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = { pin ->
                manager.savePin(pin)
                showPinDialog = false
                Toast.makeText(context, "PIN saved", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (confirmEraseMode) {
        ConfirmDialog(
            title = "Erase data after 5 wrong PINs?",
            message = "If a wrong PIN is entered 5 times in a row, ALL your KhataBox data will be permanently deleted from this phone. Keep a backup file.",
            confirmLabel = "Turn on erase",
            onConfirm = {
                manager.updateWrongPinAction(WalletManager.ACTION_ERASE)
                confirmEraseMode = false
            },
            onDismiss = { confirmEraseMode = false }
        )
    }

    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore backup?",
            message = "This replaces everything currently in the app with the contents of the backup file.",
            confirmLabel = "Choose file",
            onConfirm = {
                confirmRestore = false
                manager.skipNextLock = true
                restoreLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { confirmRestore = false }
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset all data?",
            message = "This permanently deletes your wallets, history, settings and PIN from this phone. Make a backup first if you may need it.",
            confirmLabel = "Erase everything",
            onConfirm = {
                confirmReset = false
                manager.resetAll()
            },
            onDismiss = { confirmReset = false }
        )
    }
}

@Composable
fun SetupScreen(manager: WalletManager) {
    val c = Bento.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text("Welcome to KhataBox", color = c.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Set your starting balances and goals. Everything stays on this phone, no login needed. " +
                    "You can change all of this later in Settings.",
            color = c.subText,
            fontSize = 14.sp
        )
        WalletForm(initial = Wallet(), buttonLabel = "Get Started") { manager.completeSetup(it) }
    }
}