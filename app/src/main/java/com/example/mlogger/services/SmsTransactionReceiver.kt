package com.example.mlogger.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.mlogger.data.AppDataRepository

class SmsTransactionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        // Combine multipart SMS PDU segments per originating sender before leaving onReceive
        val groupedMessages = messages
            .groupBy { it.displayOriginatingAddress ?: "Bank" }
            .mapNotNull { (sender, segments) ->
                val fullBody = segments.mapNotNull { it.displayMessageBody }.joinToString("")
                if (fullBody.isBlank()) null
                else {
                    val timestampMillis = segments.firstOrNull()?.timestampMillis?.takeIf { it > 0L }
                    Triple(sender, fullBody, timestampMillis)
                }
            }

        if (groupedMessages.isEmpty()) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        // Offload DB initialization, parsing, deduplication, and notification posting off main thread
        // onto the serialized auto-detection executor so BroadcastReceiver never stalls or races
        // with NotificationListenerService.
        AppDataRepository.runOnAutoDetectionExecutor {
            try {
                AppDataRepository.initialize(appContext)
                for ((sender, fullBody, timestampMillis) in groupedMessages) {
                    val transaction = FinancialTextParser.parseSms(sender, fullBody, timestampMillis)
                        ?: continue
                    if (AppDataRepository.isAlreadyRecordedAutoTransaction(transaction)) continue

                    val added = AppDataRepository.addPendingExtractedTransaction(transaction)
                    if (added) {
                        TransactionNotificationHelper.notifyTransactionDetected(appContext, transaction)
                    }
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }
}
