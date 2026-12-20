package com.khatabox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.model.PaymentMode
import com.khatabox.app.model.Transaction
import com.khatabox.app.model.TxType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = Bento.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.lime else c.outline)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) c.onLime else c.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
fun WalletChips(selected: PaymentMode, onSelect: (PaymentMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaymentMode.values().forEach { m ->
            ChoiceChip(m.label, selected == m, Modifier.weight(1f)) { onSelect(m) }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Bento.colors.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

@Composable
fun EmptyHint(text: String) {
    BentoCard(Modifier.fillMaxWidth()) {
        Text(text, color = Bento.colors.subText, fontSize = 14.sp)
    }
}

@Composable
fun LimeButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val c = Bento.colors
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.lime,
            contentColor = c.onLime,
            disabledContainerColor = c.outline,
            disabledContentColor = c.subText
        )
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
fun ActionButton(text: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = Bento.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.outline)
            .clickable(onClick = onClick)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (danger) c.danger else c.text,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TransactionRow(tx: Transaction, onClick: (() -> Unit)? = null) {
    val c = Bento.colors
    val badgeBg = when {
        tx.type == TxType.TRANSFER -> c.outline
        tx.type == TxType.INCOME -> c.emerald
        tx.mode == PaymentMode.CASH -> c.lime
        else -> c.emerald
    }
    val badgeFg = when {
        tx.type == TxType.TRANSFER -> c.text
        tx.type == TxType.INCOME -> c.onEmerald
        tx.mode == PaymentMode.CASH -> c.onLime
        else -> c.onEmerald
    }
    val badgeText = when {
        tx.type == TxType.TRANSFER -> "\u21C4"
        tx.type == TxType.INCOME -> "+"
        tx.mode == PaymentMode.CASH -> "\u20B9"
        else -> "U"
    }
    val time = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date(tx.timestamp))
    val sub = when (tx.type) {
        TxType.EXPENSE -> tx.category + " \u2022 " + tx.mode.label + " \u2022 " + time
        TxType.INCOME -> "Income \u2022 " + tx.mode.label + " \u2022 " + time
        TxType.TRANSFER -> "Transfer \u2022 " + time
    }
    val amountText = when (tx.type) {
        TxType.EXPENSE -> "-" + formatRupees(tx.amount)
        TxType.INCOME -> "+" + formatRupees(tx.amount)
        TxType.TRANSFER -> formatRupees(tx.amount)
    }

    BentoCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(badgeText, color = badgeFg, fontWeight = FontWeight.Bold)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    tx.note,
                    color = c.text,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(sub, color = c.subText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = amountText,
                color = if (tx.type == TxType.INCOME) c.emerald else c.text,
                fontWeight = FontWeight.Bold
            )
        }
    }
}