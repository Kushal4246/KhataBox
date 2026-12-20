package com.khatabox.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

@Immutable
data class BentoColors(
    val background: Color,
    val card: Color,
    val hero: Color,
    val onHero: Color,
    val text: Color,
    val subText: Color,
    val lime: Color,
    val onLime: Color,
    val emerald: Color,
    val onEmerald: Color,
    val outline: Color,
    val danger: Color,
    val isDark: Boolean
)

private val LightBento = BentoColors(
    background = Color(0xFFF5F7F9),
    card = Color(0xFFFFFFFF),
    hero = Color(0xFF121417),
    onHero = Color.White,
    text = Color(0xFF121417),
    subText = Color(0xFF6B7280),
    lime = Color(0xFFC8F135),
    onLime = Color(0xFF121417),
    emerald = Color(0xFF146C53),
    onEmerald = Color.White,
    outline = Color(0xFFE3E7EB),
    danger = Color(0xFFD64545),
    isDark = false
)

private val DarkBento = BentoColors(
    background = Color(0xFF0D0F12),
    card = Color(0xFF1A1D22),
    hero = Color(0xFF1F242B),
    onHero = Color.White,
    text = Color(0xFFF2F4F7),
    subText = Color(0xFF9AA3AF),
    lime = Color(0xFFC8F135),
    onLime = Color(0xFF121417),
    emerald = Color(0xFF1E8E6E),
    onEmerald = Color.White,
    outline = Color(0xFF2A2F36),
    danger = Color(0xFFFF6B6B),
    isDark = true
)

val LocalBento = staticCompositionLocalOf { LightBento }

object Bento {
    val colors: BentoColors
        @Composable get() = LocalBento.current
}

@Composable
fun KhataBoxTheme(dark: Boolean, content: @Composable () -> Unit) {
    val bento = if (dark) DarkBento else LightBento
    val scheme = if (dark) {
        darkColorScheme(
            primary = bento.lime,
            onPrimary = bento.onLime,
            background = bento.background,
            onBackground = bento.text,
            surface = bento.card,
            onSurface = bento.text,
            onSurfaceVariant = bento.subText,
            outline = bento.subText,
            outlineVariant = bento.outline
        )
    } else {
        lightColorScheme(
            primary = bento.emerald,
            onPrimary = bento.onEmerald,
            background = bento.background,
            onBackground = bento.text,
            surface = bento.card,
            onSurface = bento.text,
            onSurfaceVariant = bento.subText,
            outline = bento.subText,
            outlineVariant = bento.outline
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalBento provides bento) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Rounded bento tile used everywhere in the app. */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    color: Color = Bento.colors.card,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier
        .clip(RoundedCornerShape(24.dp))
        .background(color)
    val tappable = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(modifier = tappable.padding(padding), content = content)
}

fun formatRupees(value: Double): String {
    val sign = if (value < 0) "-" else ""
    val a = abs(value)
    val body = if (abs(a - a.roundToLong()) < 0.005) {
        String.format(Locale.US, "%,d", a.roundToLong())
    } else {
        String.format(Locale.US, "%,.2f", a)
    }
    return "$sign\u20B9$body"
}

fun Double.toInputString(): String =
    if (this == floor(this)) toLong().toString() else toString()