package com.budgettracker.app.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.budgettracker.app.data.FeatureFlags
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
        val fullText = listOf(title, text).filter { it.isNotBlank() }.joinToString(TransactionParser.PART_SEPARATOR)
        if (fullText.isBlank()) return

        val sourceApp = SourceAppMapper.fromPackageName(pkg)

        if (pkg in relevantPackages) {
            process(fullText, sourceApp, canBeTransaction = true)
        } else if (FeatureFlags.scamDetectorAllApps.value) {
            process(fullText, sourceApp, canBeTransaction = false)
        }
    }

    private fun process(text: String, sourceApp: String, canBeTransaction: Boolean) {
        CoroutineScope(Dispatchers.IO).launch {
            MessageProcessor.process(applicationContext, text, sourceApp, origin = "NOTIFICATION", canBeTransaction)
        }
    }
}
