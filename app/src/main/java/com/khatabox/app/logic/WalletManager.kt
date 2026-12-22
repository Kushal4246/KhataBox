package com.khatabox.app.logic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.khatabox.app.data.TransactionDbHelper
import com.khatabox.app.data.WalletStorage
import com.khatabox.app.model.Loan
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.QuickAdd
import com.khatabox.app.model.RecurringExpense
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import com.khatabox.app.model.Wallet
import com.khatabox.app.model.adjust
import com.khatabox.app.model.balanceOf
import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

data class MonthEndInfo(
    val monthLabel: String,
    val spent: Double,
    val goal: Double,
    val goalMet: Boolean,
    val bankAmount: Double
)

/** Result of typing a PIN on the lock screen. */
sealed class UnlockResult {
    object Success : UnlockResult()
    data class Wrong(val attemptsLeft: Int) : UnlockResult()
    data class LockedOut(val until: Long) : UnlockResult()
    object Erased : UnlockResult()
}

class WalletManager(
    private val storage: WalletStorage,
    private val db: TransactionDbHelper
) {
    var wallet by mutableStateOf(storage.loadWallet())
        private set
    var transactions by mutableStateOf(db.all())
        private set
    var spentToday by mutableStateOf(db.totalSpentToday())
        private set
    var recurring by mutableStateOf(db.allRecurring())
        private set
    var loans by mutableStateOf(db.allLoans())
        private set
    var categories by mutableStateOf(storage.loadCategories())
        private set
    var quickAdds by mutableStateOf(storage.loadQuickAdds())
        private set
    var isSetupDone by mutableStateOf(storage.isSetupDone)
        private set
    var darkMode by mutableStateOf(storage.darkMode)
        private set
    var hasPin by mutableStateOf(storage.pinHash != null)
        private set
    var fingerprintEnabled by mutableStateOf(storage.fingerprint)
        private set
    var monthPromptEnabled by mutableStateOf(storage.monthPrompt)
        private set
    var isLocked by mutableStateOf(storage.pinHash != null)
        private set
    var monthEnd by mutableStateOf<MonthEndInfo?>(null)
        private set
    var failedAttempts by mutableStateOf(storage.failedAttempts)
        private set
    var lockedUntil by mutableStateOf(storage.lockedUntil)
        private set
    var wrongPinAction by mutableStateOf(storage.wrongPinAction)
        private set

    /** Set to true right before opening a system file picker so the app does not lock itself. */
    var skipNextLock: Boolean = false

    val allowanceToday: Double get() = BudgetAdvisor.todayAllowance(wallet, spentToday)
    val safeSpendLeft: Double get() = BudgetAdvisor.safeSpendLeft(wallet, spentToday)
    val daysLeft: Int get() = BudgetAdvisor.remainingDaysInMonth()
    val attemptsLeft: Int get() = MAX_ATTEMPTS - failedAttempts

    // ------------------------------------------------------------------
    // Refresh / internal helpers
    // ------------------------------------------------------------------

    /** Called when the app opens or resumes: recurring expenses, new day, new month. */
    fun refresh() {
        if (isSetupDone) processRecurring()
        reload()
        checkMonthEnd()
    }

    private fun reload() {
        transactions = db.all()
        spentToday = db.totalSpentToday()
        recurring = db.allRecurring()
        loans = db.allLoans()
    }

    private fun reloadAll() {
        wallet = storage.loadWallet()
        darkMode = storage.darkMode
        categories = storage.loadCategories()
        quickAdds = storage.loadQuickAdds()
        isSetupDone = storage.isSetupDone
        hasPin = storage.pinHash != null
        fingerprintEnabled = storage.fingerprint
        monthPromptEnabled = storage.monthPrompt
        failedAttempts = storage.failedAttempts
        lockedUntil = storage.lockedUntil
        wrongPinAction = storage.wrongPinAction
        isLocked = false
        monthEnd = null
        reload()
    }

    private fun applyEffect(w: Wallet, t: Transaction, sign: Double): Wallet = when (t.type) {
        TxType.EXPENSE -> w.adjust(t.mode, -t.amount * sign)
        TxType.INCOME -> w.adjust(t.mode, t.amount * sign)
        TxType.TRANSFER -> {
            val moved = w.adjust(t.mode, -t.amount * sign)
            val to = t.target
            if (to != null) moved.adjust(to, t.amount * sign) else moved
        }
    }

    /** Applies the wallet effect and stores the transaction (no reload). */
    private fun record(tx: Transaction) {
        wallet = applyEffect(wallet, tx, 1.0)
        storage.saveWallet(wallet)
        db.insert(tx)
    }

    private fun processRecurring() {
        val today = LocalDate.now()
        val key = YearMonth.from(today).toString()
        for (r in db.allRecurring()) {
            val due = minOf(r.dayOfMonth, today.lengthOfMonth())
            val canPay = wallet.balanceOf(r.mode) >= r.amount
            if (r.lastAppliedMonth != key && today.dayOfMonth >= due && canPay) {
                record(
                    Transaction(
                        id = 0,
                        type = TxType.EXPENSE,
                        amount = r.amount,
                        note = r.label + " (recurring)",
                        mode = r.mode,
                        target = null,
                        category = r.category,
                        timestamp = System.currentTimeMillis()
                    )
                )
                db.markRecurringApplied(r.id, key)
            }
        }
    }

    private fun checkMonthEnd() {
        if (!isSetupDone || monthEnd != null) return
        val now = YearMonth.now()
        val key = now.toString()
        val last = storage.lastMonthKey
        if (last.isEmpty()) {
            storage.lastMonthKey = key
            return
        }
        if (last == key) return

        val goal = wallet.monthlySavingsGoal
        val bank = minOf(goal, wallet.spendable).coerceAtLeast(0.0)
        if (!monthPromptEnabled || goal <= 0 || bank <= 0) {
            storage.lastMonthKey = key
            return
        }
        val prev = now.minusMonths(1)
        monthEnd = MonthEndInfo(
            monthLabel = prev.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            spent = Insights.monthSpent(transactions, prev),
            goal = goal,
            goalMet = wallet.spendable >= goal,
            bankAmount = bank
        )
    }

    private fun hashPin(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("khatabox:" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------------
    // Setup / wallets / settings
    // ------------------------------------------------------------------

    fun completeSetup(initial: Wallet) {
        saveWallet(initial)
        storage.isSetupDone = true
        storage.lastMonthKey = YearMonth.now().toString()
        isSetupDone = true
    }

    fun saveWallet(updated: Wallet) {
        wallet = updated
        storage.saveWallet(updated)
        reload()
    }

    fun updateDarkMode(enabled: Boolean) {
        darkMode = enabled
        storage.darkMode = enabled
    }

    fun updateMonthPrompt(enabled: Boolean) {
        monthPromptEnabled = enabled
        storage.monthPrompt = enabled
    }

    fun addCategory(name: String): Boolean {
        val n = name.trim().take(20)
        if (n.isEmpty() || categories.any { it.equals(n, ignoreCase = true) }) return false
        categories = categories + n
        storage.saveCategories(categories)
        return true
    }

    fun removeCategory(name: String) {
        if (categories.size <= 1) return
        categories = categories.filter { it != name }
        storage.saveCategories(categories)
    }

    fun addQuickAdd(q: QuickAdd) {
        quickAdds = quickAdds + q
        storage.saveQuickAdds(quickAdds)
    }

    fun removeQuickAdd(index: Int) {
        quickAdds = quickAdds.filterIndexed { i, _ -> i != index }
        storage.saveQuickAdds(quickAdds)
    }

    // ------------------------------------------------------------------
    // Spending rules
    // ------------------------------------------------------------------

    fun canAfford(amount: Double, mode: PaymentMode): Boolean = amount <= wallet.balanceOf(mode)

    /** Human-readable warnings for the two guardrails (empty list = all clear). */
    fun guardrailWarnings(amount: Double, mode: PaymentMode): List<String> {
        val warnings = mutableListOf<String>()
        if (mode == PaymentMode.CASH && wallet.cash - amount < wallet.emergencyCashFloor) {
            warnings.add("This will drop your Offline / Cash below your Emergency Cash Floor.")
        }
        if (wallet.spendable - amount < wallet.monthlySavingsGoal) {
            warnings.add("This will dip into your Monthly Savings Goal.")
        }
        return warnings
    }

    // ------------------------------------------------------------------
    // Transactions
    // ------------------------------------------------------------------

    fun addExpense(amount: Double, note: String, mode: PaymentMode, category: String) {
        record(
            Transaction(
                id = 0,
                type = TxType.EXPENSE,
                amount = amount,
                note = note.trim().ifBlank { "Expense" },
                mode = mode,
                target = null,
                category = category,
                timestamp = System.currentTimeMillis()
            )
        )
        reload()
    }

    fun addIncome(amount: Double, note: String, mode: PaymentMode) {
        record(
            Transaction(
                id = 0,
                type = TxType.INCOME,
                amount = amount,
                note = note.trim().ifBlank { "Money added" },
                mode = mode,
                target = null,
                category = "Income",
                timestamp = System.currentTimeMillis()
            )
        )
        reload()
    }

    /** Moves money between wallets. Not counted as an expense. */
    fun transfer(amount: Double, from: PaymentMode, to: PaymentMode, note: String? = null): Boolean {
        if (amount <= 0 || from == to || wallet.balanceOf(from) < amount) return false
        record(
            Transaction(
                id = 0,
                type = TxType.TRANSFER,
                amount = amount,
                note = note ?: (from.label + " \u2192 " + to.label),
                mode = from,
                target = to,
                category = "Transfer",
                timestamp = System.currentTimeMillis()
            )
        )
        reload()
        return true
    }

    fun exchange(amount: Double, cashToUpi: Boolean): Boolean =
        if (cashToUpi) transfer(amount, PaymentMode.CASH, PaymentMode.UPI)
        else transfer(amount, PaymentMode.UPI, PaymentMode.CASH)

    fun updateExpense(old: Transaction, amount: Double, note: String, mode: PaymentMode, category: String) {
        val updated = old.copy(
            amount = amount,
            note = note.trim().ifBlank { "Expense" },
            mode = mode,
            category = category
        )
        wallet = applyEffect(applyEffect(wallet, old, -1.0), updated, 1.0)
        storage.saveWallet(wallet)
        db.update(updated)
        reload()
    }

    fun deleteTransaction(tx: Transaction) {
        wallet = applyEffect(wallet, tx, -1.0)
        storage.saveWallet(wallet)
        db.delete(tx.id)
        reload()
    }

    fun restoreTransaction(tx: Transaction) {
        wallet = applyEffect(wallet, tx, 1.0)
        storage.saveWallet(wallet)
        db.insert(tx)
        reload()
    }

    // ------------------------------------------------------------------
    // Recurring
    // ------------------------------------------------------------------

    fun addRecurring(label: String, amount: Double, mode: PaymentMode, category: String, day: Int) {
        db.insertRecurring(
            RecurringExpense(
                id = 0,
                label = label.trim().ifBlank { "Recurring" },
                amount = amount,
                mode = mode,
                category = category,
                dayOfMonth = day.coerceIn(1, 31),
                lastAppliedMonth = ""
            )
        )
        refresh()
    }

    fun deleteRecurring(id: Long) {
        db.deleteRecurring(id)
        recurring = db.allRecurring()
    }

    // ------------------------------------------------------------------
    // Lending tracker
    // ------------------------------------------------------------------

    fun addLoan(person: String, amount: Double, lent: Boolean, note: String) {
        db.insertLoan(
            Loan(
                id = 0,
                person = person.trim().ifBlank { "Someone" },
                amount = amount,
                lent = lent,
                note = note.trim(),
                createdAt = System.currentTimeMillis(),
                settled = false
            )
        )
        loans = db.allLoans()
    }

    fun toggleLoanSettled(loan: Loan) {
        db.setLoanSettled(loan.id, !loan.settled)
        loans = db.allLoans()
    }

    fun deleteLoan(id: Long) {
        db.deleteLoan(id)
        loans = db.allLoans()
    }

    // ------------------------------------------------------------------
    // Month-end rollover
    // ------------------------------------------------------------------

    /** Moves the savings goal amount (UPI first, then Cash) into the Savings Vault. */
    fun applyMonthEnd() {
        val info = monthEnd ?: return
        var remaining = info.bankAmount
        val fromUpi = minOf(wallet.upi.coerceAtLeast(0.0), remaining)
        if (fromUpi > 0) {
            transfer(fromUpi, PaymentMode.UPI, PaymentMode.SAVINGS, "Month-end savings")
            remaining -= fromUpi
        }
        val fromCash = minOf(wallet.cash.coerceAtLeast(0.0), remaining)
        if (fromCash > 0) {
            transfer(fromCash, PaymentMode.CASH, PaymentMode.SAVINGS, "Month-end savings")
        }
        dismissMonthEnd()
    }

    fun dismissMonthEnd() {
        storage.lastMonthKey = YearMonth.now().toString()
        monthEnd = null
    }

    // ------------------------------------------------------------------
    // App lock
    // ------------------------------------------------------------------

    private fun clearPinCounters() {
        failedAttempts = 0
        lockedUntil = 0L
        storage.failedAttempts = 0
        storage.lockedUntil = 0L
    }

    fun savePin(pin: String) {
        storage.pinHash = hashPin(pin)
        hasPin = true
        clearPinCounters()
    }

    fun removePin() {
        storage.pinHash = null
        storage.fingerprint = false
        hasPin = false
        fingerprintEnabled = false
        isLocked = false
        clearPinCounters()
    }

    /** Checks a PIN typed on the lock screen and tracks wrong attempts. */
    fun attemptUnlock(pin: String): UnlockResult {
        val now = System.currentTimeMillis()
        if (lockedUntil != 0L && lockedUntil <= now) {
            lockedUntil = 0L
            storage.lockedUntil = 0L
        }
        if (lockedUntil > now) return UnlockResult.LockedOut(lockedUntil)

        if (hashPin(pin) == storage.pinHash) {
            clearPinCounters()
            isLocked = false
            return UnlockResult.Success
        }

        failedAttempts += 1
        storage.failedAttempts = failedAttempts
        if (failedAttempts >= MAX_ATTEMPTS) {
            if (wrongPinAction == ACTION_ERASE) {
                resetAll()
                return UnlockResult.Erased
            }
            val until = now + LOCKOUT_MS
            failedAttempts = 0
            storage.failedAttempts = 0
            lockedUntil = until
            storage.lockedUntil = until
            return UnlockResult.LockedOut(until)
        }
        return UnlockResult.Wrong(MAX_ATTEMPTS - failedAttempts)
    }

    /** Fingerprint proves it is the owner, so it also clears the wrong-PIN counters. */
    fun unlockWithBiometric() {
        clearPinCounters()
        isLocked = false
    }

    fun lockIfNeeded() {
        if (hasPin && !skipNextLock) isLocked = true
    }

    fun updateFingerprint(enabled: Boolean) {
        fingerprintEnabled = enabled
        storage.fingerprint = enabled
    }

    fun updateWrongPinAction(action: Int) {
        wrongPinAction = action
        storage.wrongPinAction = action
    }

    // ------------------------------------------------------------------
    // Backup / export / reset
    // ------------------------------------------------------------------

    fun exportJson(): String = BackupManager.toJson(storage, db)

    fun exportCsv(): String = BackupManager.toCsv(transactions)

    fun importJson(text: String): Boolean {
        val ok = BackupManager.fromJson(text, storage, db)
        if (ok) reloadAll()
        return ok
    }

    fun resetAll() {
        db.clearAll()
        storage.clearAll()
        reloadAll()
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 3L * 60L * 60L * 1000L
        const val ACTION_LOCK = 0
        const val ACTION_ERASE = 1
    }
}