package com.example.mlogger.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExtractionSource

/**
 * Modern Android standard service for detecting incoming transaction alerts.
 * Operates on official Notification Access (Settings -> Notification Access),
 * completely bypassing Google's strict SMS permission restrictions.
 *
 * Automatically detects incoming payment & debit alerts from:
 * - Google Pay, PhonePe, Paytm, CRED, Amazon Pay, BHIM
 * - Bank SMS notifications (Google Messages, Samsung Messages, Truecaller)
 * - Bank applications (HDFC, SBI YONO, ICICI iMobile, Axis Mobile, Kotak, etc.)
 */
class TransactionNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return

        // Ignore notifications posted by MLogger itself to prevent infinite notification loops
        if (packageName == applicationContext.packageName) return

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = extras.getString(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""

        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""

        val mainBody = if (bigText.length > text.length) bigText else text
        if (mainBody.isBlank() && title.isBlank()) return

        val combinedMessage = if (title.isNotBlank()) "$title: $mainBody" else mainBody
        val lower = combinedMessage.lowercase()

        // Quick filter for financial movement before triggering full parsing
        val isFinancialAlert = lower.contains("debited") || lower.contains("credited") ||
                lower.contains("spent") || lower.contains("paid") || lower.contains("withdrawn") ||
                lower.contains("received") || lower.contains("transferred") || lower.contains("txn") ||
                lower.contains("transaction") || lower.contains("₹") || lower.contains("inr") ||
                lower.contains("rs.") || lower.contains("a/c") || lower.contains("upi") ||
                lower.contains("payment")

        if (!isFinancialAlert) return

        Log.d("TxnNotificationListener", "Detected potential financial alert from $packageName: $combinedMessage")

        AppDataRepository.initialize(applicationContext)

        // Parse alert using UPI / SMS financial parser
        val senderLabel = title.ifBlank {
            when {
                packageName.contains("paisa") || packageName.contains("gpay") -> "Google Pay"
                packageName.contains("phonepe") -> "PhonePe"
                packageName.contains("paytm") -> "Paytm"
                packageName.contains("messaging") -> "Bank SMS"
                else -> "Bank Alert"
            }
        }

        val transaction = FinancialTextParser.parseSms(
            sender = senderLabel,
            body = combinedMessage,
            timestampMillis = sbn.postTime
        ) ?: FinancialTextParser.parsePhonePeOrGooglePay(
            text = combinedMessage,
            source = ExtractionSource.SMS
        ) ?: return

        // Stage in repository for user review
        AppDataRepository.addPendingExtractedTransaction(transaction)

        // Prompt user immediately with actionable notification
        TransactionNotificationHelper.notifyTransactionDetected(applicationContext, transaction)
        Log.d("TxnNotificationListener", "Successfully extracted and staged transaction: ${transaction.amount} to ${transaction.merchant}")
    }
}
