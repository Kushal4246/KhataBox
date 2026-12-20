package com.khatabox.app.model

enum class PaymentMode(val label: String, val fullLabel: String) {
    UPI("UPI", "Online / UPI"),
    CASH("Cash", "Offline / Cash"),
    SAVINGS("Savings", "Savings Vault")
}

enum class TxType { EXPENSE, INCOME, TRANSFER }

/**
 * EXPENSE : money leaves [mode].
 * INCOME  : money arrives in [mode].
 * TRANSFER: money moves from [mode] to [target].
 */
data class Transaction(
    val id: Long,
    val type: TxType,
    val amount: Double,
    val note: String,
    val mode: PaymentMode,
    val target: PaymentMode?,
    val category: String,
    val timestamp: Long
)