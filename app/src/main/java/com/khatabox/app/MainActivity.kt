package com.khatabox.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.data.TransactionDbHelper
import com.khatabox.app.data.WalletStorage
import com.khatabox.app.logic.WalletManager
import com.khatabox.app.ui.AdvisorScreen
import com.khatabox.app.ui.Bento
import com.khatabox.app.ui.HistoryScreen
import com.khatabox.app.ui.HomeScreen
import com.khatabox.app.ui.KhataBoxTheme
import com.khatabox.app.ui.LockScreen
import com.khatabox.app.ui.MoneyScreen
import com.khatabox.app.ui.MonthEndDialog
import com.khatabox.app.ui.SettingsScreen
import com.khatabox.app.ui.SetupScreen

class MainActivity : ComponentActivity() {

    private val manager by lazy {
        WalletManager(WalletStorage(this), TransactionDbHelper(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KhataBoxTheme(dark = manager.darkMode) {
                KhataBoxApp(manager)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        manager.skipNextLock = false
        // Logs due recurring expenses and picks up a new day or month.
        manager.refresh()
    }

    override fun onStop() {
        super.onStop()
        manager.lockIfNeeded()
    }
}

@Composable
private fun KhataBoxApp(manager: WalletManager) {
    val c = Bento.colors
    var tab by rememberSaveable { mutableStateOf(0) }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        if (manager.isLocked) {
            LockScreen(manager)
        } else if (!manager.isSetupDone) {
            SetupScreen(manager)
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                when (tab) {
                    0 -> HomeScreen(manager, onOpenHistory = { tab = 2 })
                    1 -> AdvisorScreen(manager)
                    2 -> HistoryScreen(manager)
                    3 -> MoneyScreen(manager)
                    else -> SettingsScreen(manager)
                }
            }
            FloatingNav(
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            )
            val info = manager.monthEnd
            if (info != null) {
                MonthEndDialog(
                    info = info,
                    onBank = { manager.applyMonthEnd() },
                    onSkip = { manager.dismissMonthEnd() }
                )
            }
        }
    }
}

private data class NavTab(val label: String, val glyph: String)

private val navTabs = listOf(
    NavTab("Home", "\uD83C\uDFE0"),
    NavTab("Advisor", "\uD83D\uDCA1"),
    NavTab("History", "\uD83E\uDDFE"),
    NavTab("Money", "\uD83D\uDC5B"),
    NavTab("Settings", "\u2699\uFE0F")
)

@Composable
private fun FloatingNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Bento.colors
    Row(
        modifier = modifier
            .shadow(12.dp, CircleShape)
            .background(c.card, CircleShape)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navTabs.forEachIndexed { index, tab ->
            NavItem(tab.label, tab.glyph, index == selected) { onSelect(index) }
        }
    }
}

@Composable
private fun NavItem(label: String, glyph: String, selected: Boolean, onClick: () -> Unit) {
    val c = Bento.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) c.lime else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(glyph, fontSize = 18.sp)
        if (selected) {
            Text(
                label,
                color = c.onLime,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}