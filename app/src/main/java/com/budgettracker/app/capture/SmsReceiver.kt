package com.budgettracker.app.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.budgettracker.app.util.SourceAppMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        // A long SMS arrives in parts. Join them, or an amount and its verb can land in different parts.
        val bodyBySender = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            .groupBy { it.originatingAddress ?: "Unknown" }
            .mapValues { (_, parts) -> parts.joinToString("") { it.messageBody.orEmpty() } }

        val appContext = context.applicationContext
        // Android may kill the process once onReceive returns, unless goAsync says work is pending.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for ((sender, body) in bodyBySender) {
                    MessageProcessor.process(
                        appContext, body, SourceAppMapper.fromSmsSender(sender), origin = "SMS",
                        canBeTransaction = SmsSender.canSendTransactions(sender)
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
