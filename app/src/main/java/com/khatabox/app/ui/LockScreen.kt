package com.khatabox.app.ui

import android.app.Activity
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.WalletManager

@RequiresApi(Build.VERSION_CODES.P)
private fun promptBiometric(activity: Activity, onSuccess: () -> Unit) {
    val executor = activity.mainExecutor
    val prompt = BiometricPrompt.Builder(activity)
        .setTitle("Unlock KhataBox")
        .setNegativeButton("Use PIN", executor) { _, _ -> }
        .build()
    prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onSuccess()
            }
        }
    )
}

@Composable
fun LockScreen(manager: WalletManager) {
    val c = Bento.colors
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }
    val canFingerprint = manager.fingerprintEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun tryFingerprint() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val activity = context as? Activity ?: return
        try {
            promptBiometric(activity) { manager.unlockWithBiometric() }
        } catch (e: Exception) {
            // Fall back to the PIN field.
        }
    }

    LaunchedEffect(Unit) {
        if (canFingerprint) tryFingerprint()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("KhataBox", color = c.text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Enter your PIN to continue", color = c.subText, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        PinField("PIN", pin) {
            pin = it
            wrong = false
        }
        if (wrong) {
            Spacer(Modifier.height(6.dp))
            Text("Wrong PIN, try again", color = c.danger, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        LimeButton("Unlock", enabled = pin.length >= 4) {
            if (!manager.unlock(pin)) {
                wrong = true
                pin = ""
            }
        }
        if (canFingerprint) {
            TextButton(onClick = { tryFingerprint() }) { Text("Use fingerprint") }
        }
        TextButton(onClick = { showForgot = true }) { Text("Forgot PIN?", color = c.subText) }
    }

    if (showForgot) {
        ConfirmDialog(
            title = "Forgot your PIN?",
            message = "The only way back in is to erase all data on this phone. You can restore a backup file afterwards.",
            confirmLabel = "Erase everything",
            onConfirm = {
                showForgot = false
                manager.resetAll()
            },
            onDismiss = { showForgot = false }
        )
    }
}