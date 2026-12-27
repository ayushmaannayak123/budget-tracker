package com.budgettracker.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.budgettracker.app.data.BudgetAlert
import com.budgettracker.app.data.BudgetAlertGate

object NotificationHelper {

    private const val CHANNEL_ID = "budget_alerts"
    private const val CHANNEL_NAME = "Budget Alerts"
    private const val SUMMARY_CHANNEL_ID = "daily_summary"
    private const val SUMMARY_CHANNEL_NAME = "Daily Summary"
    private const val SUMMARY_NOTIFICATION_ID = 9001
    private const val SCAM_CHANNEL_ID = "scam_alerts"
    private const val SCAM_CHANNEL_NAME = "Scam Alerts"

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when you're close to or over a budget limit"
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(SUMMARY_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                SUMMARY_CHANNEL_ID, SUMMARY_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Once-a-day summary of what you spent"
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(SCAM_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                SCAM_CHANNEL_ID, SCAM_CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Warnings when a message looks like a scam"
            }
            manager.createNotificationChannel(channel)
        }
    }

    /** Shows only the alerts that have not been shown yet this period. Pass every active one. */
    fun showNewBudgetAlerts(context: Context, active: List<BudgetAlert>) {
        // Leave the alerts unsent while notifications are off, so they appear once they are allowed.
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        BudgetAlertGate.newAlerts(context, active).forEach { showBudgetAlert(context, it) }
    }

    private fun showBudgetAlert(context: Context, alert: BudgetAlert) {
        ensureChannel(context)

        val title = if (alert.percentUsed >= 100) {
            "You've exceeded your ${alert.category} budget"
        } else {
            "Approaching your ${alert.category} budget"
        }
        val period = if (alert.isDaily) "today" else "this month"
        val body = "Spent ₹%.2f of ₹%.2f (%d%%) %s".format(alert.spent, alert.limit, alert.percentUsed, period)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        // Use category name's hashcode so repeated alerts for the same category update
        // rather than stacking duplicate notifications.
        manager.notify(alert.category.hashCode(), notification)
    }

    /** Feature 14 (Daily summary notification, opt-in). */
    fun showDailySummary(context: Context, spentToday: Double, transactionCount: Int) {
        ensureChannel(context)

        val body = if (transactionCount == 0) {
            "No spending detected today."
        } else {
            "You've spent ₹%.2f today across %d transaction%s.".format(
                spentToday, transactionCount, if (transactionCount == 1) "" else "s"
            )
        }

        val notification = NotificationCompat.Builder(context, SUMMARY_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Today's spending summary")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(SUMMARY_NOTIFICATION_ID, notification)
    }

    /** High-priority warning when a message is flagged as a likely scam. */
    fun showScamAlert(context: Context, alertId: Long, riskLevel: String, snippet: String) {
        ensureChannel(context)

        val title = if (riskLevel == "HIGH") "⚠️ Likely scam message detected" else "Possible scam message"
        val trimmedSnippet = if (snippet.length > 80) snippet.take(80) + "…" else snippet

        val notification = NotificationCompat.Builder(context, SCAM_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(trimmedSnippet)
            .setStyle(NotificationCompat.BigTextStyle().bigText(trimmedSnippet))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(("scam_" + alertId).hashCode(), notification)
    }
}
