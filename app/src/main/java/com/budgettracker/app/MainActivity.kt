package com.budgettracker.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.budgettracker.app.data.Repository
import com.budgettracker.app.ui.BudgetTrackerNavHost
import com.budgettracker.app.ui.theme.BudgetTrackerTheme

class MainActivity : FragmentActivity() {

    private val repo by lazy { Repository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevents screenshots/screen recording of this app, and hides its content in the
        // system "recent apps" switcher (shows a blank thumbnail instead). This is the main
        // defense against someone glancing at your spending data over your shoulder or via a
        // screenshot shared by accident.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)

        setContent {
            BudgetTrackerTheme {
                Surface {
                    var unlocked by remember { mutableStateOf(false) }
                    var permissionsGranted by remember { mutableStateOf(hasSmsPermission()) }

                    val smsPermissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions()
                    ) { result ->
                        permissionsGranted = result.values.all { it }
                    }

                    if (!unlocked) {
                        LockScreen(
                            onUnlock = { unlocked = true },
                            onLaunchBiometric = { showBiometricPrompt { unlocked = true } }
                        )
                    } else if (!permissionsGranted) {
                        PermissionOnboarding(
                            onRequestSms = {
                                smsPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                                )
                            },
                            onOpenNotificationSettings = {
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            },
                            onContinueWithoutSms = { permissionsGranted = true }
                        )
                    } else {
                        RequestNotificationPermission()
                        BudgetTrackerNavHost(repo)
                    }
                }
            }
        }
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /**
     * Uses whatever screen lock the user already has set up (fingerprint, face, PIN, pattern) —
     * no separate password to create or remember. If the phone has no lock screen set up at all,
     * BiometricManager reports that and we fall back to letting the user in (there's nothing
     * stronger to check against on that device).
     */
    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            // No PIN/biometric configured on this device at all — nothing to gate against.
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Budget Tracker")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, onLaunchBiometric: () -> Unit) {
    LaunchedEffect(Unit) { onLaunchBiometric() }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
    ) {
        Text("Budget Tracker is locked", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onLaunchBiometric) { Text("Unlock") }
    }
}

/**
 * Android 13+ drops every notification until this is granted, so without asking, budget and scam
 * alerts would never appear. Android itself stops showing the popup after two refusals.
 */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val granted = ContextCompat.checkSelfPermission(context, permission) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(permission)
    }
}

@Composable
private fun PermissionOnboarding(
    onRequestSms: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onContinueWithoutSms: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Set up auto-tracking", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "For automatic expense detection, Budget Tracker needs two permissions. Both are used only to read transaction/cashback alerts — nothing else, and everything stays on your phone (there's no internet permission at all, so nothing can be sent out even by accident).",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(24.dp))

        Text("1. SMS access", style = MaterialTheme.typography.titleMedium)
        Text("Reads bank/UPI transaction SMS.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onRequestSms) { Text("Grant SMS permission") }

        Spacer(Modifier.height(20.dp))

        Text("2. Notification access", style = MaterialTheme.typography.titleMedium)
        Text(
            "Reads transaction alerts from Google Pay, PhonePe, Paytm, BHIM, etc. Android requires this to be turned on manually in Settings.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onOpenNotificationSettings) { Text("Open notification access settings") }

        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onContinueWithoutSms) {
            Text("Skip for now, I'll add transactions manually")
        }
    }
}
