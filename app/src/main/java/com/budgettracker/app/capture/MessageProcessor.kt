package com.budgettracker.app.capture

import android.content.Context
import com.budgettracker.app.data.CashbackEntry
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.ScamAlert
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import com.budgettracker.app.scam.RiskLevel
import com.budgettracker.app.scam.ScamDetector
import com.budgettracker.app.util.NotificationHelper
import com.budgettracker.app.widget.BudgetWidgetProvider

/** Shared by SMS and notifications, so parsing, storing and alerting live in one place. */
object MessageProcessor {

    /** With [canBeTransaction] false (a personal number, a non-payment app) only the scam check runs. */
    suspend fun process(
        context: Context,
        text: String,
        sourceApp: String,
        origin: String,
        canBeTransaction: Boolean
    ) {
        if (text.isBlank()) return
        val repo = Repository(context)
        if (canBeTransaction) storeTransaction(context, repo, text, sourceApp, origin)
        checkForScam(context, repo, text, sourceApp, origin)
    }

    private suspend fun storeTransaction(context: Context, repo: Repository, text: String, sourceApp: String, origin: String) {
        val now = System.currentTimeMillis()
        when (val result = TransactionParser.parse(text)) {
            is ParsedResult.TxnResult -> {
                val isNew = repo.addCapturedTransaction(
                    Transaction(
                        amount = result.amount,
                        type = result.type,
                        merchant = result.merchant,
                        category = TransactionParser.categoryFor(result.merchant),
                        sourceApp = sourceApp,
                        rawText = text,
                        timestamp = now,
                        origin = origin
                    )
                )
                result.cashback?.let { repo.addCapturedCashback(CashbackEntry(0, it, sourceApp, text, now)) }

                // Check budgets immediately after a new debit so the alert is near-instant.
                if (isNew && result.type == TxnType.DEBIT) {
                    NotificationHelper.showNewBudgetAlerts(context, repo.checkBudgetAlerts())
                    BudgetWidgetProvider.requestUpdate(context)
                }
            }
            is ParsedResult.CashbackResult ->
                repo.addCapturedCashback(CashbackEntry(0, result.amount, sourceApp, text, now))
            ParsedResult.NoMatch -> Unit
        }
    }

    private suspend fun checkForScam(context: Context, repo: Repository, text: String, sourceApp: String, origin: String) {
        if (!FeatureFlags.scamDetector.value) return

        val analysis = ScamDetector.analyze(context, text)
        // LOW risk isn't stored at all, to keep the alerts list meaningful rather than noisy.
        if (analysis.riskLevel == RiskLevel.LOW) return

        val id = repo.addCapturedScamAlert(
            ScamAlert(
                messageText = text,
                riskScore = analysis.riskScore,
                riskLevel = analysis.riskLevel.name,
                matchedSignals = analysis.matchedSignals.joinToString("|"),
                sourceApp = sourceApp,
                timestamp = System.currentTimeMillis(),
                origin = origin
            )
        ) ?: return

        // Only HIGH risk interrupts with a notification; MEDIUM just shows up in the
        // Scam Alerts screen for review, to avoid alert fatigue on borderline cases.
        if (analysis.riskLevel == RiskLevel.HIGH) {
            NotificationHelper.showScamAlert(context, id, analysis.riskLevel.name, text)
        }
    }
}
