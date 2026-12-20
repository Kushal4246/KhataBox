package com.khatabox.app.model

/** [lent] = true means you lent money (they owe you); false means you borrowed. */
data class Loan(
    val id: Long,
    val person: String,
    val amount: Double,
    val lent: Boolean,
    val note: String,
    val createdAt: Long,
    val settled: Boolean
)