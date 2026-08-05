package com.budgettracker.app.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.budgettracker.app.util.SourceAppMapper

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        for (sms in messages) {
            val body = sms.messageBody ?: continue
            val sender = sms.originatingAddress ?: "Unknown"
            val sourceApp = SourceAppMapper.fromSmsSender(sender)
            NotifListenerService.handleParsedText(context.applicationContext, body, sourceApp, origin = "SMS")
        }
    }
}
