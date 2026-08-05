package com.budgettracker.app.capture

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.budgettracker.app.data.CashbackEntry
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.ScamAlert
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import com.budgettracker.app.scam.RiskLevel
import com.budgettracker.app.scam.ScamDetector
import com.budgettracker.app.util.NotificationHelper
import com.budgettracker.app.util.SourceAppMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reads notifications from installed apps to detect transaction/cashback alerts, and (if
 * enabled) scans for scam messages. Requires the user to manually grant "Notification access"
 * in system settings — this cannot be requested via a normal runtime permission dialog.
 *
 * Finance apps get full handling (transaction parsing + scam detection). Non-finance apps only
 * get scam detection, and only if "Scan all notifications" is explicitly enabled in Settings —
 * that's a meaningfully bigger privacy footprint (visibility into every app's notifications)
 * than the rest of this app, so it stays opt-in and separate from the base scam detector toggle.
 */
class NotifListenerService : NotificationListenerService() {

    private val relevantPackages = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping",
        "com.csam.icici.bank.imobile",
        "com.sbi.upi",
        "com.snapwork.hdfc"
        // Add your own bank's package name here if it's missing.
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val fullText = "$title $text".trim()
        if (fullText.isBlank()) return

        val sourceApp = SourceAppMapper.fromPackageName(pkg)

        if (pkg in relevantPackages) {
            handleParsedText(applicationContext, fullText, sourceApp, origin = "NOTIFICATION")
        } else if (FeatureFlags.scamDetectorAllApps.value) {
            handleScamOnly(applicationContext, fullText, sourceApp, origin = "NOTIFICATION")
        }
    }

    companion object {
        /**
         * Shared by both NotifListenerService and SmsReceiver so parsing + storing + alerting
         * logic lives in one place.
         */
        fun handleParsedText(context: Context, text: String, sourceApp: String, origin: String) {
            val repo = Repository(context)
            val scope = CoroutineScope(Dispatchers.IO)
            scope.launch {
                when (val result = TransactionParser.parse(text)) {
                    is ParsedResult.TxnResult -> {
                        val category = TransactionParser.categoryFor(result.merchant)
                        repo.addTransaction(
                            Transaction(
                                amount = result.amount,
                                type = result.type,
                                merchant = result.merchant,
                                category = category,
                                sourceApp = sourceApp,
                                rawText = text,
                                timestamp = System.currentTimeMillis(),
                                origin = origin
                            )
                        )
                        // Check budgets immediately after a new debit so the alert is near-instant.
                        if (result.type == TxnType.DEBIT) {
                            val alerts = repo.checkBudgetAlerts()
                            alerts.forEach { NotificationHelper.showBudgetAlert(context, it) }
                            com.budgettracker.app.widget.BudgetWidgetProvider.requestUpdate(context)
                        }
                    }
                    is ParsedResult.CashbackResult -> {
                        repo.addCashback(
                            CashbackEntry(
                                amount = result.amount,
                                sourceApp = sourceApp,
                                rawText = text,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                    ParsedResult.NoMatch -> {
                        // Not a transaction/cashback message. Still worth checking for scams below.
                    }
                }

                runScamDetection(context, repo, text, sourceApp, origin)
            }
        }

        /** Used for non-finance-app notifications when "Scan all notifications" is on:
         * scam detection only, no transaction parsing (there's nothing to parse there). */
        fun handleScamOnly(context: Context, text: String, sourceApp: String, origin: String) {
            val repo = Repository(context)
            CoroutineScope(Dispatchers.IO).launch {
                runScamDetection(context, repo, text, sourceApp, origin)
            }
        }

        private suspend fun runScamDetection(context: Context, repo: Repository, text: String, sourceApp: String, origin: String) {
            if (!FeatureFlags.scamDetector.value) return
            if (text.isBlank()) return

            val analysis = ScamDetector.analyze(context, text)
            // LOW risk isn't stored at all, to keep the alerts list meaningful rather than noisy.
            if (analysis.riskLevel == RiskLevel.LOW) return

            val alert = ScamAlert(
                messageText = text,
                riskScore = analysis.riskScore,
                riskLevel = analysis.riskLevel.name,
                matchedSignals = analysis.matchedSignals.joinToString("|"),
                sourceApp = sourceApp,
                timestamp = System.currentTimeMillis(),
                origin = origin
            )
            val id = repo.addScamAlert(alert)

            // Only HIGH risk interrupts with a notification; MEDIUM just shows up in the
            // Scam Alerts screen for review, to avoid alert fatigue on borderline cases.
            if (analysis.riskLevel == RiskLevel.HIGH) {
                NotificationHelper.showScamAlert(context, id, analysis.riskLevel.name, text)
            }
        }
    }
}
