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

        // Make sure AppDataRepository has context
        AppDataRepository.initialize(context.applicationContext)

        // Combine multipart SMS PDU segments per originating sender before parsing
        val groupedBySender = messages.groupBy { it.displayOriginatingAddress ?: "Bank" }
        for ((sender, segments) in groupedBySender) {
            val fullBody = segments.mapNotNull { it.displayMessageBody }.joinToString("")
            if (fullBody.isBlank()) continue
            val timestampMillis = segments.firstOrNull()?.timestampMillis?.takeIf { it > 0L }

            val transaction = FinancialTextParser.parseSms(sender, fullBody, timestampMillis) ?: continue

            // Stage in repository for user review
            AppDataRepository.addPendingExtractedTransaction(transaction)

            // Notify user with details and tap action to review screen
            TransactionNotificationHelper.notifyTransactionDetected(context, transaction)
        }
    }
}
