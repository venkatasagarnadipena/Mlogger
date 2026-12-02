package com.example.mlogger.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter

class TransactionNotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ADD_TRANSACTION = "com.example.mlogger.ACTION_NOTIFICATION_ADD_TRANSACTION"
        const val ACTION_DELETE_TRANSACTION = "com.example.mlogger.ACTION_NOTIFICATION_DELETE_TRANSACTION"
        const val EXTRA_TRANSACTION_ID = "EXTRA_TRANSACTION_ID"
        const val EXTRA_NOTIFICATION_ID = "EXTRA_NOTIFICATION_ID"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_ADD_TRANSACTION && action != ACTION_DELETE_TRANSACTION) return

        val transactionId = intent.getStringExtra(EXTRA_TRANSACTION_ID)?.takeIf { it.isNotBlank() } ?: return
        val appContext = context.applicationContext
        val notificationId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            TransactionNotificationHelper.notificationIdFor(transactionId)
        )

        // Dismiss the notification right away for instant user feedback
        TransactionNotificationHelper.cancelNotificationById(appContext, notificationId)

        val pendingResult = goAsync()
        AppDataRepository.runOnAutoDetectionExecutor {
            try {
                AppDataRepository.initialize(appContext)
                when (action) {
                    ACTION_ADD_TRANSACTION -> {
                        val approved = AppDataRepository.approvePendingTransactionById(transactionId)
                        if (approved != null) {
                            val amountText = CurrencyFormatter.formatAmount(
                                amount = approved.amount,
                                currencySymbol = AppDataRepository.currencySymbol,
                                currencyCode = AppDataRepository.currencyCode
                            )
                            val label = approved.subcategory.ifBlank { "General" }
                            showFeedbackToast(appContext, "Added $amountText • $label")
                        }
                    }
                    ACTION_DELETE_TRANSACTION -> {
                        val removed = AppDataRepository.removePendingExtractedTransaction(transactionId)
                        if (removed) {
                            showFeedbackToast(appContext, "Transaction deleted")
                        }
                    }
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private fun showFeedbackToast(context: Context, message: String) {
        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
            }
        }
    }
}
