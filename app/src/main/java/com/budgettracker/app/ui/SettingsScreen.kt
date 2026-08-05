package com.budgettracker.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.util.BackupManager
import com.budgettracker.app.util.BackupData
import com.budgettracker.app.util.CsvExporter
import kotlinx.coroutines.launch

private data class ToggleItem(
    val title: String,
    val description: String,
    val state: MutableState<Boolean>,
    val prefKey: String
)

@Composable
fun SettingsScreen(repo: Repository, navController: NavHostController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current

    val toggles = remember {
        listOf(
            ToggleItem("Scam detector", "Scans incoming SMS and payment-app notifications for likely scams (OTP/KYC phishing, fake refunds, lottery scams...) in any language, even if obfuscated. On by default since this is safety-relevant.", FeatureFlags.scamDetector, "scamDetector"),
            ToggleItem("Subscription detector", "Flags merchants you pay a similar amount to repeatedly (Netflix, gym, rent) as likely recurring payments.", FeatureFlags.subscriptionDetector, "subscriptionDetector"),
            ToggleItem("Spending projection", "Shows a 'projected to spend by month end' estimate on the Summary tab based on your current pace.", FeatureFlags.spendingProjection, "spendingProjection"),
            ToggleItem("Month-over-month comparison", "Compares this month's category spend against last month on the Summary tab.", FeatureFlags.monthComparison, "monthComparison"),
            ToggleItem("CSV export", "Adds an 'Export transactions as CSV' option below, to back up or analyze your data elsewhere.", FeatureFlags.csvExport, "csvExport"),
            ToggleItem("Search & filter transactions", "Adds a search bar to the Transactions tab to filter by merchant.", FeatureFlags.searchFilter, "searchFilter"),
            ToggleItem("Split / shared expenses", "Adds fields to manual entries for marking a spend as shared, and tracking what's owed to you.", FeatureFlags.splitExpense, "splitExpense"),
            ToggleItem("Notes on transactions", "Adds an optional note field when adding a transaction manually.", FeatureFlags.transactionNotes, "transactionNotes"),
            ToggleItem("Daily spending limit", "Adds a separate daily limit (in addition to monthly budgets) with its own alert.", FeatureFlags.dailyLimit, "dailyLimit"),
            ToggleItem("Encrypted backup & restore", "Adds options below to export/import an encrypted backup of all your data, protected by a passphrase you choose.", FeatureFlags.encryptedBackup, "encryptedBackup"),
            ToggleItem("Editable categorization", "Lets you teach the app merchant → category rules from your phone instead of relying only on the built-in list.", FeatureFlags.customCategorization, "customCategorization"),
            ToggleItem("Savings goals", "Track progress toward something you're saving for, separate from budgets.", FeatureFlags.savingsGoals, "savingsGoals"),
            ToggleItem("Spending heatmap", "Shows a daily spend calendar heatmap on the Summary tab (Month view).", FeatureFlags.spendingHeatmap, "spendingHeatmap"),
            ToggleItem("Daily summary notification", "Sends a once-a-day notification with what you spent that day.", FeatureFlags.dailySummaryNotification, "dailySummaryNotification"),
            ToggleItem("Recurring payments", "Set up a fixed monthly payment (rent, milkman, driver salary...) and it'll log itself automatically on the day you choose, no need to re-enter it every month.", FeatureFlags.recurringPayments, "recurringPayments"),
            ToggleItem("Amount threshold filter", "Only counts transactions below a set amount toward your totals, budgets, and charts — useful for excluding large one-off transfers (rent lump sums, big transfers) from your regular spending picture. Applies to both money out and money in.", FeatureFlags.amountThresholdFilter, "amountThresholdFilter"),
            ToggleItem("Net expenses view", "Adds a Net section to the Summary tab showing money in vs money out, and the difference, for whichever period you're viewing.", FeatureFlags.netExpensesView, "netExpensesView"),
        )
    }

    var dailyLimitText by remember { mutableStateOf(if (FeatureFlags.dailyLimitAmount.value > 0) FeatureFlags.dailyLimitAmount.value.toInt().toString() else "") }
    var thresholdText by remember { mutableStateOf(if (FeatureFlags.amountThresholdValue.value > 0) FeatureFlags.amountThresholdValue.value.toInt().toString() else "5000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Core tracking, budgets, alerts, and the Dashboard/Summary/App-wise/Cashback screens always work regardless of what's below. Everything here is optional and off by default (a few that most people want are on by default: spending projection, month comparison, search, notes, scam detector, and more — see each toggle below).",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(16.dp))
        }

        items(toggles) { item ->
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        Text(item.description, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = item.state.value,
                        onCheckedChange = { FeatureFlags.setBool(item.prefKey, item.state, it) }
                    )
                }

                if (item.prefKey == "scamDetector" && item.state.value) {
                    Button(onClick = { navController.navigate(Screen.ScamAlerts.route) }) {
                        Text("View scam alerts")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        scope.launch {
                            val reviewed = repo.reviewedScamAlertsSnapshot()
                            if (reviewed.isEmpty()) {
                                snackbarHostState.showSnackbar("No reviewed alerts yet — mark some as scam/not scam first.")
                            } else {
                                val uri = CsvExporter.exportScamFeedback(context, reviewed)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export scam feedback"))
                            }
                        }
                    }) {
                        Text("Export labeled feedback for retraining")
                    }
                    Text(
                        "Exports messages you've marked \"confirmed scam\" or \"not a scam\" as real training data — see scam_detector_training/ingest_feedback.py to fold them into the model.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Scan all app notifications", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Extends scanning beyond SMS and payment apps to every app's notifications, so scams arriving via other apps get caught too. This gives the app visibility into every notification on your phone, not just payment-related ones — a bigger privacy footprint than the rest of this app, which is why it's separate and off by default.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = FeatureFlags.scamDetectorAllApps.value,
                            onCheckedChange = { FeatureFlags.setBool("scamDetectorAllApps", FeatureFlags.scamDetectorAllApps, it) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "dailyLimit" && item.state.value) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = dailyLimitText,
                            onValueChange = { dailyLimitText = it },
                            label = { Text("Daily limit (₹)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            dailyLimitText.toDoubleOrNull()?.let { FeatureFlags.setDailyLimitAmount(it) }
                        }) { Text("Save") }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "amountThresholdFilter" && item.state.value) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { thresholdText = it },
                            label = { Text("Only count amounts below (₹)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            thresholdText.toDoubleOrNull()?.let { FeatureFlags.setAmountThresholdValue(it) }
                        }) { Text("Save") }
                    }
                    Text(
                        "e.g. ₹5,000 excludes any single transaction of ₹5,000 or more from totals, budgets, and charts.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            thresholdText = ""
                            FeatureFlags.setAmountThresholdValue(0.0)
                            FeatureFlags.setBool("amountThresholdFilter", FeatureFlags.amountThresholdFilter, false)
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Clear threshold") }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "csvExport" && item.state.value) {
                    Button(onClick = {
                        scope.launch {
                            val txns = repo.allTransactionsSnapshot()
                            val uri = CsvExporter.exportTransactions(context, txns)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export transactions"))
                        }
                    }) { Text("Export transactions as CSV") }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "encryptedBackup" && item.state.value) {
                    EncryptedBackupControls(repo)
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "customCategorization" && item.state.value) {
                    Button(onClick = { navController.navigate(Screen.CategoryRules.route) }) {
                        Text("Manage categorization rules")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "savingsGoals" && item.state.value) {
                    Button(onClick = { navController.navigate(Screen.SavingsGoals.route) }) {
                        Text("Manage savings goals")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (item.prefKey == "recurringPayments" && item.state.value) {
                    Button(onClick = { navController.navigate(Screen.RecurringPayments.route) }) {
                        Text("Manage recurring payments")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Divider()
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("Vendor Names", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Renaming a transaction's sender (from the Transactions tab) applies automatically to every past and future transaction from that same sender.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Button(onClick = { navController.navigate(Screen.VendorAliases.route) }) {
                    Text("Manage renamed vendors")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    scope.launch {
                        val count = repo.reidentifyUnknownVendors()
                        snackbarHostState.showSnackbar(
                            if (count > 0) "Found real identifiers for $count transaction(s) that were showing as \"Unknown\"."
                            else "No improvements found — remaining \"Unknown\" transactions genuinely have no identifiable sender in their message text."
                        )
                    }
                }) {
                    Text("Re-scan \"Unknown\"")
                }
            }
            Text(
                "If a transaction from someone real still shows as \"Unknown\" (their identifier couldn't be detected), this re-checks it against the latest parser -- useful right after an app update.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EncryptedBackupControls(repo: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportDialog = true
        }
    }

    Column {
        Row {
            Button(onClick = { showExportDialog = true }) { Text("Export encrypted backup") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }) { Text("Restore from backup") }
        }
        errorMessage?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showExportDialog) {
        PassphraseDialog(
            title = "Set a backup passphrase",
            confirmLabel = "Export",
            onDismiss = { showExportDialog = false },
            onConfirm = { passphrase ->
                showExportDialog = false
                scope.launch {
                    try {
                        val data = BackupData(
                            transactions = repo.allTransactionsSnapshot(),
                            budgets = repo.allBudgetsSnapshot(),
                            cashback = repo.allCashbackSnapshot()
                        )
                        val uri = BackupManager.export(context, passphrase, data)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/octet-stream"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Save backup"))
                        errorMessage = null
                    } catch (e: Exception) {
                        errorMessage = "Export failed: ${e.message}"
                    }
                }
            }
        )
    }

    if (showImportDialog && pendingImportUri != null) {
        PassphraseDialog(
            title = "Enter backup passphrase",
            confirmLabel = "Restore",
            onDismiss = { showImportDialog = false; pendingImportUri = null },
            onConfirm = { passphrase ->
                val uri = pendingImportUri!!
                showImportDialog = false
                scope.launch {
                    try {
                        val data = BackupManager.import(context, uri, passphrase)
                        repo.restoreBackup(data)
                        errorMessage = null
                    } catch (e: Exception) {
                        errorMessage = "Restore failed — wrong passphrase, or not a valid backup file."
                    }
                }
                pendingImportUri = null
            }
        )
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    "This passphrase encrypts/decrypts the backup file. It's never stored anywhere — if you forget it, the backup can't be recovered.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (passphrase.isNotBlank()) onConfirm(passphrase) }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
