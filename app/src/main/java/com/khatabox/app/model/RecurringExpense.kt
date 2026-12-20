package com.khatabox.app.model

data class RecurringExpense(
    val id: Long,
    val label: String,
    val amount: Double,
    val mode: PaymentMode,
    val category: String,
    val dayOfMonth: Int,
    val lastAppliedMonth: String
)