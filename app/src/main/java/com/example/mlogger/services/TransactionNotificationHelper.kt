package com.example.mlogger.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.mlogger.MainActivity
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.ExtractedTransaction

object TransactionNotificationHelper {

    private const val CHANNEL_ID = "mlogger_transactions"

    fun notificationIdFor(transactionId: String): Int {
        return (transactionId.hashCode() and 0x7FFFFFFF).let { if (it == 0) 1001 else it }
    }

    fun cancelNotification(context: Context, transactionId: String) {
        cancelNotificationById(context, notificationIdFor(transactionId))
    }

    fun cancelNotificationById(context: Context, notificationId: Int) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.cancel(notificationId)
        } catch (_: Throwable) {
        }
    }

    fun notifyTransactionDetected(
        context: Context,
        transaction: ExtractedTransaction
    ) {
        // Do not display notification banners if the app is already actively open in foreground
        if (AppDataRepository.isAppInForeground) {
            return
        }

        // Respect Android 13+ (TIRAMISU) runtime notification permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val notificationManagerCompat = NotificationManagerCompat.from(context)
        if (!notificationManagerCompat.areNotificationsEnabled()) {
            return
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Transaction Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for newly detected financial transactions prompting user review"
                enableLights(true)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notificationId = notificationIdFor(transaction.id)
        val immutableFlag = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.example.mlogger.ACTION_VIEW_EXTRACTED_TRANSACTIONS"
            putExtra("EXTRA_TRANSACTION_ID", transaction.id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            immutableFlag
        )

        val addIntent = Intent(context, TransactionNotificationActionReceiver::class.java).apply {
            action = TransactionNotificationActionReceiver.ACTION_ADD_TRANSACTION
            putExtra(TransactionNotificationActionReceiver.EXTRA_TRANSACTION_ID, transaction.id)
            putExtra(TransactionNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val addPendingIntent = PendingIntent.getBroadcast(
            context,
            (transaction.id + ":add").hashCode(),
            addIntent,
            immutableFlag
        )

        val deleteIntent = Intent(context, TransactionNotificationActionReceiver::class.java).apply {
            action = TransactionNotificationActionReceiver.ACTION_DELETE_TRANSACTION
            putExtra(TransactionNotificationActionReceiver.EXTRA_TRANSACTION_ID, transaction.id)
            putExtra(TransactionNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context,
            (transaction.id + ":delete").hashCode(),
            deleteIntent,
            immutableFlag
        )

        val currency = AppDataRepository.currencySymbol
        val transactionName = transaction.subcategory.ifBlank { "General" }
        val dateTimeDisplay = listOf(transaction.date.trim(), transaction.timestamp.trim())
            .filter { it.isNotEmpty() }
            .joinToString(", ")
        val amountDisplay = CurrencyFormatter.formatAmount(
            amount = transaction.amount,
            currencySymbol = currency,
            currencyCode = AppDataRepository.currencyCode
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(com.example.mlogger.R.drawable.ic_stat_mlogger)
            .setContentTitle("New Transaction Detected")
            .setContentText("$amountDisplay • $transactionName on $dateTimeDisplay. Tap to review.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$amountDisplay • $transactionName on $dateTimeDisplay.\nDetected from ${transaction.source.displayName}. Tap to review and confirm logging into your budget.")
            )
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(0, "Add", addPendingIntent)
            .addAction(0, "Delete", deletePendingIntent)
            .build()

        try {
            notificationManager.notify(notificationId, notification)
            val updated = transaction.copy(
                isNotificationSent = true,
                notificationTimestamp = System.currentTimeMillis()
            )
            AppDataRepository.updatePendingExtractedTransaction(updated)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
