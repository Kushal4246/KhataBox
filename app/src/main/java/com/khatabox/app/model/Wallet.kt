package com.khatabox.app.model

data class Wallet(
    val upi: Double = 0.0,
    val cash: Double = 0.0,
    val savings: Double = 0.0,
    val emergencyCashFloor: Double = 0.0,
    val monthlySavingsGoal: Double = 0.0
) {
    /** Money that can actually be spent day to day (UPI + Cash). */
    val spendable: Double get() = upi + cash
}

fun Wallet.balanceOf(kind: PaymentMode): Double = when (kind) {
    PaymentMode.UPI -> upi
    PaymentMode.CASH -> cash
    PaymentMode.SAVINGS -> savings
}

fun Wallet.adjust(kind: PaymentMode, delta: Double): Wallet = when (kind) {
    PaymentMode.UPI -> copy(upi = upi + delta)
    PaymentMode.CASH -> copy(cash = cash + delta)
    PaymentMode.SAVINGS -> copy(savings = savings + delta)
}