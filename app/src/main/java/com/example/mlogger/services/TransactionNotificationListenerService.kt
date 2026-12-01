package com.example.mlogger.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.mlogger.data.AppDataRepository

/**
 * Modern Android standard service for detecting incoming transaction alerts.
 * Operates on official Notification Access (Settings -> Notification Access),
 * completely bypassing Google's strict SMS permission restrictions.
 *
 * Processes notifications across all messaging, UPI, and banking apps (including Xiaomi
 * MIUI/HyperOS bundled InboxStyle/MessagingStyle notifications and Dual Apps) without
 * package allowlist or postTime age restrictions, while deduplicating identical updates
 * and delegating financial/promo validation to [FinancialTextParser].
 */
class TransactionNotificationListenerService : NotificationListenerService() {

    companion object {
        private const val TAG = "TxnNotificationListener"
        private const val DEDUP_WINDOW_MS = 5 * 60 * 1000L // 5 minutes
        private const val MAX_CACHE_SIZE = 100

        // Track recently processed notification keys & content hashes to prevent re-extraction on updates
        private val processedKeys = object : LinkedHashMap<String, Int>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?): Boolean {
                return size > MAX_CACHE_SIZE
            }
        }
        private val processedContentHashes = object : LinkedHashMap<Int, Long>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Long>?): Boolean {
                return size > MAX_CACHE_SIZE
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        AppDataRepository.initialize(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return

        // Always ignore notifications posted by MLogger itself to prevent infinite loops
        if (packageName == applicationContext.packageName) return

        val notification = sbn.notification ?: return

        // Ignore ongoing/persistent notifications (media controls, downloads, foreground services)
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return

        val title = extras.getString(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: ""

        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val textLines = extractTextLines(extras)
        val messagingLines = extractMessagingStyleLines(extras)

        // Collect all candidate lines: MessagingStyle, InboxStyle (common on HyperOS/MIUI), and bigText/text
        val candidates = linkedSetOf<Pair<String, String>>()
        for ((msgSender, msgText) in messagingLines) {
            val effSender = msgSender.ifBlank { title }
            val combined = if (effSender.isNotBlank()) "$effSender: $msgText" else msgText
            candidates.add(effSender to combined)
        }
        for (line in textLines) {
            val combined = if (title.isNotBlank() && !line.startsWith(title, ignoreCase = true)) {
                "$title: $line"
            } else line
            candidates.add(title to combined)
        }
        val mainBody = if (bigText.length > text.length) bigText else text
        if (mainBody.isNotBlank() || title.isNotBlank()) {
            val combinedMessage = if (title.isNotBlank() && mainBody.isNotBlank()) {
                "$title: $mainBody"
            } else {
                mainBody.ifBlank { title }
            }
            candidates.add(title to combinedMessage)
        }

        if (candidates.isEmpty()) return

        val now = System.currentTimeMillis()
        val baseKey = sbn.key ?: "$packageName:${sbn.id}"

        for ((index, candidatePair) in candidates.withIndex()) {
            val (candidateSender, combinedMessage) = candidatePair
            val lower = combinedMessage.lowercase()

            // Quick filter for financial movement before triggering full parsing
            val isFinancialAlert = lower.contains("debited") || lower.contains("credited") ||
                lower.contains("spent") || lower.contains("paid") || lower.contains("withdrawn") ||
                lower.contains("received") || lower.contains("transferred") || lower.contains("txn") ||
                lower.contains("transaction") || lower.contains("₹") || lower.contains("inr") ||
                lower.contains("rs.") || lower.contains("rs ") || lower.contains("a/c") ||
                lower.contains("upi") || lower.contains("payment")

            if (!isFinancialAlert) continue

            val contentHash = "$packageName|$combinedMessage".hashCode()
            val key = if (candidates.size == 1) baseKey else "$baseKey#$index"

            synchronized(processedKeys) {
                if (processedKeys[key] == contentHash) continue
                val lastSeenTime = processedContentHashes[contentHash]
                if (lastSeenTime != null && (now - lastSeenTime) < DEDUP_WINDOW_MS) continue
            }

            val senderLabel = candidateSender.ifBlank {
                when {
                    packageName.contains("paisa") || packageName.contains("gpay") -> "Google Pay"
                    packageName.contains("phonepe") -> "PhonePe"
                    packageName.contains("paytm") -> "Paytm"
                    packageName.contains("messaging") || packageName.contains("mms") -> "Bank SMS"
                    else -> "Bank Alert"
                }
            }

            val transaction = FinancialTextParser.parseSms(
                sender = senderLabel,
                body = combinedMessage,
                timestampMillis = sbn.postTime.takeIf { it > 0L }
            ) ?: continue

            synchronized(processedKeys) {
                processedKeys[key] = contentHash
                processedContentHashes[contentHash] = now
            }

            Log.d(TAG, "Extracted transaction from $packageName: ${transaction.amount} (${transaction.subcategory})")

            AppDataRepository.initialize(applicationContext)
            AppDataRepository.addPendingExtractedTransaction(transaction)
            TransactionNotificationHelper.notifyTransactionDetected(applicationContext, transaction)
        }
    }

    private fun extractTextLines(extras: android.os.Bundle): List<String> {
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) ?: return emptyList()
        return lines.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    @Suppress("DEPRECATION")
    private fun extractMessagingStyleLines(extras: android.os.Bundle): List<Pair<String, String>> {
        val parcelables = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
        } else {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        } ?: return emptyList()

        val result = mutableListOf<Pair<String, String>>()
        for (p in parcelables) {
            val bundle = p as? android.os.Bundle ?: continue
            val msgText = bundle.getCharSequence("text")?.toString()?.trim()
            if (msgText.isNullOrBlank()) continue
            val senderText = bundle.getCharSequence("sender")?.toString()?.trim()
                ?: if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    bundle.getParcelable<android.app.Person>("sender_person")?.name?.toString()?.trim()
                } else {
                    null
                }
                ?: ""
            result.add(senderText to msgText)
        }
        return result
    }
}
