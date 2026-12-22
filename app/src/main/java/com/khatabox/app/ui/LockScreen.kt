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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khatabox.app.logic.UnlockResult
import com.khatabox.app.logic.WalletManager
import kotlinx.coroutines.delay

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

private fun formatRemaining(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "${h}h ${m}m ${s}s" else "${m}m ${s}s"
}

@Composable
fun LockScreen(manager: WalletManager) {
    val c = Bento.colors
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var wrongShown by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val focusRequester = remember { FocusRequester() }

    val lockedUntil = manager.lockedUntil
    val isBlocked = lockedUntil > now
    val failed = manager.failedAttempts
    val left = manager.attemptsLeft
    val eraseMode = manager.wrongPinAction == WalletManager.ACTION_ERASE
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

    fun submit(entered: String) {
        when (manager.attemptUnlock(entered)) {
            is UnlockResult.Success -> Unit
            is UnlockResult.Wrong -> wrongShown = true
            is UnlockResult.LockedOut -> wrongShown = false
            is UnlockResult.Erased -> wrongShown = false
        }
        pin = ""
    }

    // Countdown while the app is blocked
    LaunchedEffect(lockedUntil) {
        now = System.currentTimeMillis()
        while (lockedUntil > now) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }

    // Open the number pad automatically
    LaunchedEffect(isBlocked) {
        if (!isBlocked) {
            delay(250)
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Field not ready yet, the user can tap it.
            }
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
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("KhataBox", color = c.text, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Enter your PIN to continue", color = c.subText, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))

        if (isBlocked) {
            Text(
                "Too many wrong attempts",
                color = c.danger,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Try again in " + formatRemaining(lockedUntil - now),
                color = c.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (canFingerprint) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "You can still unlock with your fingerprint.",
                    color = c.subText,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            OutlinedTextField(
                value = pin,
                onValueChange = { raw ->
                    val digits = raw.filter { ch -> ch.isDigit() }.take(4)
                    wrongShown = false
                    pin = digits
                    if (digits.length == 4) submit(digits)
                },
                label = { Text("4-digit PIN") },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 28.sp,
                    textAlign = TextAlign.Center,
                    letterSpacing = 10.sp
                ),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )

            if (wrongShown) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Wrong PIN",
                    color = c.danger,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (failed > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (left == 1) "LAST ATTEMPT" else "$left attempts left",
                    color = c.danger,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                val consequence = if (eraseMode) {
                    "ALL YOUR DATA WILL BE ERASED"
                } else {
                    "the app will lock for 3 hours"
                }
                Text(
                    if (left == 1) {
                        "If this PIN is wrong, $consequence."
                    } else {
                        "If all $left remaining attempts are wrong, $consequence."
                    },
                    color = c.subText,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(16.dp))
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