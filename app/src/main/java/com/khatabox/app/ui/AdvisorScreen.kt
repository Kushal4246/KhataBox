package com.khatabox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.Insights
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.model.TxType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

private val chartColors = listOf(
    Color(0xFF3B82F6),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF8B5CF6),
    Color(0xFF14B8A6),
    Color(0xFFEF4444),
    Color(0xFF22C55E),
    Color(0xFFF97316)
)

@Composable
fun AdvisorScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val txs = manager.transactions
    val wallet = manager.wallet
    val daysLeft = manager.daysLeft

    // ---------- This month's expenses ----------
    val monthExpenses = txs.filter {
        it.type == TxType.EXPENSE && YearMonth.from(Insights.dateOf(it.timestamp)) == month
    }
    val monthSpent = monthExpenses.sumOf { it.amount }
    val spendingDays = monthExpenses.map { Insights.dateOf(it.timestamp) }.distinct().size
    val avgPerSpendDay = if (spendingDays > 0) monthSpent / spendingDays else 0.0
    val noSpendDays = (today.dayOfMonth - spendingDays).coerceAtLeast(0)

    val categories = Insights.categoryTotals(txs, month)
    val last14 = Insights.lastDays(txs, 14, today)
    val week = last14.drop(7)
    val weekTotal = week.sumOf { it.second }
    val prevWeekTotal = last14.take(7).sumOf { it.second }
    val weekMax = week.maxOfOrNull { it.second } ?: 0.0

    // ---------- Savings goal ----------
    val goal = wallet.monthlySavingsGoal
    val room = (wallet.spendable - goal).coerceAtLeast(0.0)
    val protectedAmount = minOf(wallet.spendable.coerceAtLeast(0.0), goal)
    val goalFraction = if (goal > 0) (protectedAmount / goal).toFloat().coerceIn(0f, 1f) else 1f

    // ---------- Udhaar ----------
    val owed = manager.loans.filter { !it.lent && !it.settled }
    val debt = owed.sumOf { it.amount }
    val toReceive = manager.loans.filter { it.lent && !it.settled }.sumOf { it.amount }

    // ---------- Money pace ----------
    val paceText: String = when {
        avgPerSpendDay <= 0.0 ->
            "No spending logged yet this month. Log your expenses to see how long your money lasts."
        room / avgPerSpendDay >= daysLeft ->
            "If you spend ${formatRupees(avgPerSpendDay)} every day, your spendable money lasts the whole month with about ${formatRupees(room - avgPerSpendDay * daysLeft)} to spare."
        else ->
            "If you spend ${formatRupees(avgPerSpendDay)} every day, your spendable money above your savings goal runs out in about ${(room / avgPerSpendDay).toInt()} days, but ${daysLeft} days are left. Aim for ${formatRupees(room / daysLeft)} a day."
    }

    // ---------- Repay plan ----------
    val repayLines = mutableListOf<String>()
    if (debt > 0) {
        val gap = (debt - room).coerceAtLeast(0.0)
        if (gap <= 0.0) {
            repayLines.add("You can clear all of it today and still protect your savings goal. Paying early keeps the list from piling up.")
        } else {
            repayLines.add("You can safely repay ${formatRupees(room)} today without touching your savings goal. ${formatRupees(gap)} is still left to arrange.")
            val perDay = ceil(gap / daysLeft)
            var plan = "To clear the rest by month end, set aside about ${formatRupees(perDay)} every day."
            if (avgPerSpendDay > 0 && perDay < avgPerSpendDay) {
                plan += " That means keeping your spending near ${formatRupees(avgPerSpendDay - perDay)} a day instead of ${formatRupees(avgPerSpendDay)}."
            } else if (avgPerSpendDay > 0) {
                plan += " That is more than you spend on a normal day, so split the repayment over two months or collect what others owe you."
            }
            repayLines.add(plan)
        }
        if (toReceive > 0) {
            repayLines.add("People owe you ${formatRupees(toReceive)}. Collect it first and use it for these repayments.")
        }
        if (owed.size > 1) {
            repayLines.add("Repay the smallest amounts first so the list shrinks quickly.")
        }
    }

    // ---------- Suggestions ----------
    val suggestions = mutableListOf<String>()
    if (goal > 0 && wallet.spendable < goal) {
        suggestions.add("You are ${formatRupees(goal - wallet.spendable)} below your monthly savings goal. Pause non-essential spending until you add money.")
    }
    if (avgPerSpendDay > 0 && manager.allowanceToday > 0) {
        val limit = manager.allowanceToday
        if (avgPerSpendDay > limit) {
            suggestions.add("On days you spend, you average ${formatRupees(avgPerSpendDay)}, above today's safe limit of ${formatRupees(limit)}. Try to keep each day under the limit.")
        } else {
            suggestions.add("You average ${formatRupees(avgPerSpendDay)} on spending days, under your safe limit of ${formatRupees(limit)}. Send the spare ${formatRupees(limit - avgPerSpendDay)} a day to savings or to repay what you owe.")
        }
    }
    if (categories.isNotEmpty() && monthSpent > 0) {
        val top = categories[0]
        val share = top.second / monthSpent
        if (share >= 0.3) {
            val monthly = top.second / today.dayOfMonth * today.lengthOfMonth()
            suggestions.add("${top.first} is ${(share * 100).toInt()}% of your spending. Cutting it by 20% could save about ${formatRupees(monthly * 0.2)} this month.")
        }
    }
    val small = monthExpenses.filter { it.amount <= 100 }
    val smallSum = small.sumOf { it.amount }
    if (small.size >= 5 && monthSpent > 0 && smallSum / monthSpent >= 0.15) {
        suggestions.add("${small.size} small spends of ${formatRupees(100.0)} or less add up to ${formatRupees(smallSum)}, which is ${(smallSum / monthSpent * 100).toInt()}% of your month. Skip or bundle a few.")
    }
    if (prevWeekTotal > 0 && weekTotal > prevWeekTotal * 1.2) {
        suggestions.add("Your spending is up ${((weekTotal / prevWeekTotal - 1) * 100).toInt()}% compared with the previous 7 days. Check what changed and trim it.")
    } else if (prevWeekTotal > 0 && weekTotal < prevWeekTotal * 0.85) {
        suggestions.add("Your spending is down ${((1 - weekTotal / prevWeekTotal) * 100).toInt()}% from the previous 7 days. Keep that pace and move the difference to savings.")
    }
    if (avgPerSpendDay > 0 && today.dayOfMonth >= 7) {
        suggestions.add("Try one no-spend day a week. At your usual spending it saves roughly ${formatRupees(avgPerSpendDay * 4)} a month.")
    }
    if (wallet.emergencyCashFloor > 0 && wallet.cash < wallet.emergencyCashFloor * 1.25) {
        suggestions.add("Your cash is close to your emergency floor. Withdraw some with the Exchange button on Home.")
    }
    if (suggestions.isEmpty()) {
        if (monthSpent <= 0.0) {
            suggestions.add("Log your expenses for a few days to see personalised suggestions.")
        } else {
            suggestions.add("You are on track. Keep logging to stay ahead.")
        }
    }
    val shownSuggestions = suggestions.take(5)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Advisor", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        // ---------- Average spend ----------
        BentoCard(Modifier.fillMaxWidth(), color = c.hero) {
            Text(
                "AVERAGE SPEND",
                color = c.lime,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                formatRupees(avgPerSpendDay),
                color = c.onHero,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "This is the average spend per day in the month",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }

        // ---------- Money pace ----------
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Money pace")
            Spacer(Modifier.height(6.dp))
            Text(paceText, color = c.subText, fontSize = 14.sp)
        }

        // ---------- Repay plan ----------
        if (debt > 0) {
            BentoCard(Modifier.fillMaxWidth()) {
                SectionTitle("Repay what you owe")
                Spacer(Modifier.height(4.dp))
                Text(
                    "You owe ${formatRupees(debt)} to ${owed.map { it.person }.distinct().size} ${if (owed.map { it.person }.distinct().size == 1) "person" else "people"}.",
                    color = c.text,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                repayLines.forEach { line ->
                    Text(
                        "\u2022 $line",
                        color = c.subText,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                owed.sortedBy { it.amount }.forEach { loan ->
                    Row(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(loan.person, color = c.text, modifier = Modifier.weight(1f))
                        Text(formatRupees(loan.amount), color = c.text, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ---------- Savings progress ----------
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Savings goal progress")
            Spacer(Modifier.height(8.dp))
            if (goal > 0) {
                Text(
                    "${formatRupees(protectedAmount)} of ${formatRupees(goal)} protected",
                    color = c.text,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(c.outline)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(goalFraction)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(c.emerald)
                    )
                }
            } else {
                Text("Set a monthly savings goal in Settings to track it here.", color = c.subText, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text("Savings Vault: ${formatRupees(wallet.savings)}", color = c.subText, fontSize = 13.sp)
        }

        // ---------- Category breakdown ----------
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Spending by category")
            Spacer(Modifier.height(10.dp))
            if (categories.isEmpty()) {
                Text("Nothing to show yet this month.", color = c.subText, fontSize = 14.sp)
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    categories.forEachIndexed { index, entry ->
                        Box(
                            Modifier
                                .weight(maxOf(entry.second.toFloat(), 0.01f))
                                .fillMaxHeight()
                                .background(chartColors[index % chartColors.size])
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                val top = categories.first().second
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    categories.forEachIndexed { index, entry ->
                        val color = chartColors[index % chartColors.size]
                        val share = if (monthSpent > 0) (entry.second / monthSpent * 100).toInt() else 0
                        val frac = if (top > 0) (entry.second / top).toFloat().coerceIn(0f, 1f) else 0f
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    entry.first,
                                    color = c.text,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${formatRupees(entry.second)} ($share%)",
                                    color = c.subText,
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(c.outline)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(frac)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------- Last 7 days ----------
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Last 7 days")
            Text("Total ${formatRupees(weekTotal)}", color = c.subText, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                week.forEachIndexed { index, entry ->
                    val barHeight = if (weekMax > 0) maxOf(4f, 70f * (entry.second / weekMax).toFloat()) else 4f
                    val isToday = entry.first == today
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        if (entry.second > 0) {
                            Text(
                                entry.second.toLong().toString(),
                                color = c.subText,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(barHeight.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(chartColors[index % chartColors.size])
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            entry.first.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            color = if (isToday) c.text else c.subText,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ---------- Suggestions ----------
        BentoCard(Modifier.fillMaxWidth(), color = c.emerald) {
            Text(
                "HOW TO SPEND AND SAVE SMARTER",
                color = c.onEmerald.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(8.dp))
            shownSuggestions.forEach { tip ->
                Text(
                    "\u2022 $tip",
                    color = c.onEmerald,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
    }
}