package com.khatabox.app.model

data class QuickAdd(
    val label: String,
    val amount: Double,
    val mode: PaymentMode,
    val category: String,
    val isIncome: Boolean = false
)