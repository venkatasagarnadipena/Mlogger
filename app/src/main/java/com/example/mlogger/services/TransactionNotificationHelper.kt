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
import com.example.mlogger.data.ExtractedTransaction
import java.util.Locale

object TransactionNotificationHelper {

    private const val CHANNEL_ID = "mlogger_transactions"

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

        val notificationId = (transaction.id.hashCode() and 0x7FFFFFFF).let { if (it == 0) 1001 else it }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.example.mlogger.ACTION_VIEW_EXTRACTED_TRANSACTIONS"
            putExtra("EXTRA_TRANSACTION_ID", transaction.id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val currency = AppDataRepository.currencySymbol
        val transactionName = transaction.subcategory.ifBlank { "General" }
        val dateTimeDisplay = listOf(transaction.date.trim(), transaction.timestamp.trim())
            .filter { it.isNotEmpty() }
            .joinToString(", ")
        val amountDisplay = "$currency${String.format(Locale.US, "%.2f", transaction.amount)}"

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
