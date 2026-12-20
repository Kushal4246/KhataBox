package com.khatabox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun AdvisorScreen(manager: WalletManager, modifier: Modifier = Modifier) {
    val c = Bento.colors
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val txs = manager.transactions
    val wallet = manager.wallet

    val monthSpent = Insights.monthSpent(txs, month)
    val avgPerDay = monthSpent / today.dayOfMonth
    val projected = avgPerDay * today.lengthOfMonth()
    val pool = (wallet.spendable - wallet.monthlySavingsGoal).coerceAtLeast(0.0)
    val daysLeft = manager.daysLeft
    val categories = Insights.categoryTotals(txs, month)
    val week = Insights.lastDays(txs, 7, today)
    val weekTotal = week.sumOf { it.second }
    val weekMax = week.maxOfOrNull { it.second } ?: 0.0

    val goal = wallet.monthlySavingsGoal
    val protectedAmount = minOf(wallet.spendable.coerceAtLeast(0.0), goal)
    val goalFraction = if (goal > 0) (protectedAmount / goal).toFloat().coerceIn(0f, 1f) else 1f

    // Pace message
    val paceText: String = when {
        avgPerDay <= 0.0 -> "No spending logged yet this month. Log your expenses to see how long your money lasts."
        pool / avgPerDay >= daysLeft ->
            "At your current pace your money lasts the whole month, with about ${formatRupees(pool - avgPerDay * daysLeft)} to spare."
        else ->
            "At your current pace your spendable money runs out in about ${(pool / avgPerDay).toInt()} days, before the month ends."
    }

    // Tips
    val tips = mutableListOf<String>()
    if (monthSpent <= 0.0) tips.add("Log expenses daily to unlock smarter insights.")
    if (manager.allowanceToday > 0 && avgPerDay > manager.allowanceToday) {
        tips.add("You average ${formatRupees(avgPerDay)} a day, above today's safe limit of ${formatRupees(manager.allowanceToday)}. Ease off for a few days.")
    }
    if (categories.isNotEmpty() && monthSpent > 0 && categories[0].second / monthSpent >= 0.4) {
        val pct = (categories[0].second / monthSpent * 100).toInt()
        tips.add("${categories[0].first} takes $pct% of your spending this month.")
    }
    if (wallet.emergencyCashFloor > 0 && wallet.cash < wallet.emergencyCashFloor * 1.25) {
        tips.add("Cash is close to your emergency floor. Withdraw some from the Exchange button on Home.")
    }
    if (goal > 0 && wallet.spendable < goal) {
        tips.add("You are below your monthly savings goal. Avoid non-essential spending.")
    }
    if (tips.isEmpty()) tips.add("You are on track. Keep it up!")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Advisor", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        // Monthly summary
        BentoCard(Modifier.fillMaxWidth(), color = c.hero) {
            Text(
                "SPENT THIS MONTH",
                color = c.lime,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(formatRupees(monthSpent), color = c.onHero, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Average ${formatRupees(avgPerDay)} per day \u2022 projected ${formatRupees(projected)} by month end",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }

        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Money pace")
            Spacer(Modifier.height(6.dp))
            Text(paceText, color = c.subText, fontSize = 14.sp)
        }

        // Savings progress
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

        // Category breakdown
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Spending by category")
            Spacer(Modifier.height(10.dp))
            if (categories.isEmpty()) {
                Text("Nothing to show yet this month.", color = c.subText, fontSize = 14.sp)
            } else {
                val top = categories.first().second
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    categories.forEach { entry ->
                        val share = if (monthSpent > 0) (entry.second / monthSpent * 100).toInt() else 0
                        val frac = if (top > 0) (entry.second / top).toFloat().coerceIn(0f, 1f) else 0f
                        Column {
                            Row {
                                Text(entry.first, color = c.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text("${formatRupees(entry.second)} ($share%)", color = c.subText, fontSize = 13.sp)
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
                                        .background(c.emerald)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Last 7 days
        BentoCard(Modifier.fillMaxWidth()) {
            SectionTitle("Last 7 days")
            Text("Total ${formatRupees(weekTotal)}", color = c.subText, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                week.forEach { entry ->
                    val barHeight = if (weekMax > 0) maxOf(4f, 70f * (entry.second / weekMax).toFloat()) else 4f
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(barHeight.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (entry.first == today) {
                                        if (c.isDark) c.lime else c.hero
                                    } else c.emerald
                                )
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            entry.first.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            color = c.subText,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Tips
        BentoCard(Modifier.fillMaxWidth(), color = c.emerald) {
            Text("ADVISOR TIPS", color = c.onEmerald.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            tips.forEach { tip ->
                Text("\u2022 $tip", color = c.onEmerald, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
    }
}