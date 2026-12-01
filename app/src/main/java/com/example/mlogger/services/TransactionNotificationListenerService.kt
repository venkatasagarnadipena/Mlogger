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
        private val compactRupeeRegex = Regex("""\brs\.?\s*:?\s*\d""")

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

        internal fun normalizeCandidateKey(text: String): String {
            var cleaned = text.trim().lowercase()
                .replace(Regex("""\s+"""), " ")
                .replace(Regex("""^\d+\s+new\s+messages?\s*:\s*"""), "")
            val colonIdx = cleaned.indexOf(':')
            if (colonIdx in 1..38) {
                val prefix = cleaned.substring(0, colonIdx)
                val isSemanticOrTimePrefix = Regex("""(?i)\b(?:rs|inr|amt|amount|bal|utr|ref|txn|order|paid|debited|credited)\b|\d$""")
                    .containsMatchIn(prefix)
                if (!isSemanticOrTimePrefix) {
                    cleaned = cleaned.substring(colonIdx + 1).trim()
                }
            }
            return cleaned
                .replace(Regex("""\b(?:rs|re)\.?\s*:?\s*([0-9])"""), "₹$1")
                .replace(Regex("""\binr\s*:?\s*([0-9])"""), "₹$1")
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val appCtx = applicationContext
        AppDataRepository.runOnAutoDetectionExecutor {
            AppDataRepository.initialize(appCtx)
        }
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

        val title = (extras.getString(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: "").trim()

        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "").trim()
        val bigText = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: "").trim()
        val mainBody = if (bigText.length >= text.length) bigText else text
        val textLines = extractTextLines(extras)
        val messagingLines = extractMessagingStyleLines(extras)

        // Build non-redundant candidates in priority order so a single message represented across
        // EXTRA_MESSAGES + EXTRA_TEXT_LINES + EXTRA_BIG_TEXT/EXTRA_TEXT is not parsed 2-3 times.
        val rawCandidates = mutableListOf<Pair<String, String>>()
        when {
            messagingLines.isNotEmpty() -> {
                if (messagingLines.size == 1 && mainBody.length > messagingLines[0].second.length) {
                    val normMain = normalizeCandidateKey(mainBody)
                    val normMsg = normalizeCandidateKey(messagingLines[0].second)
                    if (normMsg.length >= 12 && normMain.contains(normMsg.take(24))) {
                        val effSender = messagingLines[0].first.ifBlank { title }
                        val combined = formatCandidate(effSender, mainBody)
                        rawCandidates.add(effSender to combined)
                    } else {
                        val effSender = messagingLines[0].first.ifBlank { title }
                        rawCandidates.add(effSender to formatCandidate(effSender, messagingLines[0].second))
                    }
                } else {
                    for ((msgSender, msgText) in messagingLines) {
                        val effSender = msgSender.ifBlank { title }
                        rawCandidates.add(effSender to formatCandidate(effSender, msgText))
                    }
                }
            }
            textLines.isNotEmpty() -> {
                if (textLines.size == 1 && mainBody.length > textLines[0].length) {
                    val normMain = normalizeCandidateKey(mainBody)
                    val normLine = normalizeCandidateKey(textLines[0])
                    if (normLine.length >= 12 && normMain.contains(normLine.take(24))) {
                        rawCandidates.add(title to formatCandidate(title, mainBody))
                    } else {
                        rawCandidates.add(title to formatCandidate(title, textLines[0]))
                    }
                } else {
                    for (line in textLines) {
                        rawCandidates.add(title to formatCandidate(title, line))
                    }
                }
            }
            mainBody.isNotBlank() || title.isNotBlank() -> {
                val combined = if (mainBody.isNotBlank()) formatCandidate(title, mainBody) else title
                rawCandidates.add(title to combined)
            }
        }

        if (rawCandidates.isEmpty()) return

        // Deduplicate candidates within the same notification by normalized content
        val uniqueByNorm = linkedMapOf<String, Pair<String, String>>()
        for (pair in rawCandidates) {
            val norm = normalizeCandidateKey(pair.second)
            if (norm.isBlank()) continue
            val existing = uniqueByNorm[norm]
            if (existing == null || pair.second.length > existing.second.length) {
                uniqueByNorm[norm] = pair
            }
        }

        // Quick filter for financial movement before dispatching to background executor
        val filteredCandidates = uniqueByNorm.values.filter { (_, combinedMessage) ->
            val lower = combinedMessage.lowercase()
            lower.contains("debited") || lower.contains("credited") ||
                lower.contains("spent") || lower.contains("paid") || lower.contains("withdrawn") ||
                lower.contains("received") || lower.contains("transferred") || lower.contains("deducted") ||
                lower.contains("charged") || lower.contains("deposited") || lower.contains("sent") ||
                lower.contains("refund") || lower.contains("used at") || lower.contains("used for") ||
                lower.contains("txn") || lower.contains("transaction") || lower.contains("₹") ||
                lower.contains("inr") || compactRupeeRegex.containsMatchIn(lower) ||
                lower.contains("a/c") || lower.contains("upi") || lower.contains("payment")
        }

        if (filteredCandidates.isEmpty()) return

        val now = System.currentTimeMillis()
        val postTime = sbn.postTime.takeIf { it > 0L }
        val baseKey = sbn.key ?: "$packageName:${sbn.id}"
        val appCtx = applicationContext

        // Offload parsing, DB initialization/dedup, and notification posting onto the serialized
        // background executor so Main/Binder threads are never blocked and SMS + Listener cannot race.
        AppDataRepository.runOnAutoDetectionExecutor {
            AppDataRepository.initialize(appCtx)

            for ((candidateSender, combinedMessage) in filteredCandidates) {
                val normKey = normalizeCandidateKey(combinedMessage)
                val bodyHash = normKey.hashCode()
                val contentHash = "$packageName|$normKey".hashCode()
                val key = "$baseKey|$bodyHash"

                val alreadyHandled = synchronized(processedKeys) {
                    val seenByKey = processedKeys[key] == contentHash
                    val lastSeenTime = processedContentHashes[bodyHash]
                    val seenByHash = lastSeenTime != null && (now - lastSeenTime) < DEDUP_WINDOW_MS
                    seenByKey || seenByHash
                }
                if (alreadyHandled) continue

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
                    timestampMillis = postTime
                ) ?: continue

                synchronized(processedKeys) {
                    processedKeys[key] = contentHash
                    processedContentHashes[bodyHash] = now
                }

                if (AppDataRepository.isAlreadyRecordedAutoTransaction(transaction)) {
                    Log.d(TAG, "Skipping already-recorded transaction from $packageName: ${transaction.amount}")
                    continue
                }

                val added = AppDataRepository.addPendingExtractedTransaction(transaction)
                if (added) {
                    Log.d(TAG, "Extracted transaction from $packageName: ${transaction.amount} (${transaction.subcategory})")
                    TransactionNotificationHelper.notifyTransactionDetected(appCtx, transaction)
                } else {
                    Log.d(TAG, "Skipped duplicate pending transaction from $packageName: ${transaction.amount}")
                }
            }
        }
    }

    private fun formatCandidate(sender: String, body: String): String {
        val cleanSender = sender.trim()
        val cleanBody = body.trim()
        return if (cleanSender.isNotBlank() && !cleanBody.startsWith(cleanSender, ignoreCase = true)) {
            "$cleanSender: $cleanBody"
        } else {
            cleanBody.ifBlank { cleanSender }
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
