package com.khatabox.app.logic

import com.khatabox.app.model.Wallet
import java.time.LocalDate

object BudgetAdvisor {

    /** Days left in the month, counting today. */
    fun remainingDaysInMonth(today: LocalDate = LocalDate.now()): Int =
        today.lengthOfMonth() - today.dayOfMonth + 1

    /**
     * Today's total allowance. Money still spendable (UPI + Cash minus the savings goal)
     * plus what was already spent today, divided by days left. Unspent money automatically
     * rolls over, because tomorrow the same pool is divided by one fewer day.
     */
    fun todayAllowance(wallet: Wallet, spentToday: Double, today: LocalDate = LocalDate.now()): Double {
        val pool = wallet.spendable - wallet.monthlySavingsGoal + spentToday
        return (pool / remainingDaysInMonth(today)).coerceAtLeast(0.0)
    }

    /** What is still safe to spend today. */
    fun safeSpendLeft(wallet: Wallet, spentToday: Double, today: LocalDate = LocalDate.now()): Double =
        (todayAllowance(wallet, spentToday, today) - spentToday).coerceAtLeast(0.0)
}