package com.khatabox.app.logic

import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

object Insights {

    fun dateOf(timestamp: Long): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun expensesIn(list: List<Transaction>, month: YearMonth): List<Transaction> =
        list.filter { it.type == TxType.EXPENSE && YearMonth.from(dateOf(it.timestamp)) == month }

    fun monthSpent(list: List<Transaction>, month: YearMonth): Double =
        expensesIn(list, month).sumOf { it.amount }

    fun categoryTotals(list: List<Transaction>, month: YearMonth): List<Pair<String, Double>> =
        expensesIn(list, month)
            .groupBy { it.category }
            .map { entry -> entry.key to entry.value.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }

    /** Oldest day first, ending with today. */
    fun lastDays(list: List<Transaction>, days: Int, today: LocalDate): List<Pair<LocalDate, Double>> {
        val perDay = list
            .filter { it.type == TxType.EXPENSE }
            .groupBy { dateOf(it.timestamp) }
            .mapValues { entry -> entry.value.sumOf { t -> t.amount } }
        return (days - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            d to (perDay[d] ?: 0.0)
        }
    }
}