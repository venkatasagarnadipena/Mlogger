package com.example.mlogger.services

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

data class OcrSymbolInfo(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val confidence: Float
)

data class OcrLineObservation(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val confidence: Float = 1f,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val symbols: List<OcrSymbolInfo> = emptyList()
) {
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val width: Int get() = (right - left).coerceAtLeast(1)
    val centerY: Float get() = (top + bottom) / 2f
}

object FinancialTextParser {

    // Supports Western (1,000,000.00), Indian (1,25,000.00), and plain numbers
    private const val NUMBER_BODY =
        """(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})+,[0-9]{3}|[0-9]+)(?:\.[0-9]{1,2})?"""

    // Supports ₹ (INR), Rs, INR, $, USD, EUR, €, GBP, £, CAD, AUD, SGD, AED
    // Requires word boundary or symbol prefix and suffix boundary so numbers like 767 in "Ref 767" are not matched as amounts
    private val amountRegex = Pattern.compile(
        """(?i)(?:(?:\b(?:rs\.?|inr|usd|cad|aud|sgd|aed)\s*:?(?=\s*\d|\b)|[₹$€£])\s*($NUMBER_BODY)\b|\b($NUMBER_BODY)\s*(?:\b(?:rs\.?|inr|usd|cad|aud|sgd|aed)\b|[₹$€£]|/-))"""
    )

    private val actionAmountRegex = Pattern.compile(
        """(?i)\b(?:debited|credited|spent|paid|withdrawn|charged|deducted|received|transfer|transferred|amount|amt|total)\s*(?:of|for|by|with|:)?\s*(?:rs\.?|inr|₹|usd|""" + "\\$" + """|eur|€|gbp|£)?\s*($NUMBER_BODY)\b"""
    )

    private val decimalRegex = Pattern.compile(
        """\b((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})+,[0-9]{3}|[0-9]+)\.[0-9]{2})\b"""
    )

    private val debitKeywords = listOf(
        "debited", "spent", "paid", "withdrawn", "dr", "purchase", "sent to",
        "charged", "payment of", "deducted", "transfer to", "transferred to", "txn of",
        "transaction of", "used at", "used for", "sent", "auto-debit", "mandate", "pos txn", "card txn",
        "swiped", "bill paid", "order placed"
    )

    private val creditKeywords = listOf(
        "credited", "received", "refund", "cashback", "cr", "deposited",
        "salary", "interest", "added to", "reversed", "received from", "deposit of",
        "payment received", "money added"
    )

    // Precompiled word-boundary regexes prevent substring false positives ("dr" in "android"/"order", "cr" in "screen", "sent" in "present")
    private val debitKeywordPatterns = debitKeywords.map { Regex("""(?i)\b${Regex.escape(it)}\b""") }
    private val creditKeywordPatterns = creditKeywords.map { Regex("""(?i)\b${Regex.escape(it)}\b""") }

    private val confirmedTransactionPattern = Regex(
        """(?i)\b(?:debited|credited|withdrawn|spent|deducted|transferred|deposited|refunded|reversed|auto-?debit|payment\s+successful|transaction\s+successful|paid\s+to|you\s+paid|paid\s+(?:via|using|through|for|at)|sent\s+to|you\s+sent|received\s+from|money\s+sent|money\s+received|payment\s+of|txn\s+of|transaction\s+of|purchase\s+of|used\s+(?:at|for|on)|charged\s+(?:for|at|on)|a/c\s+\S*\s*(?:debited|credited))\b|\b(?:paid|sent|received|charged)\s*(?:₹|\$|€|£|(?:rs\.?|inr|usd)\s*:?\s*\d)|(?:₹|rs\.?\s*:?|inr\s*:?)\s*[0-9,.]+\s*(?:debited|credited|spent|paid|sent|received|withdrawn|deducted)\b"""
    )

    private val promoOrNonTxnPatterns = listOf(
        Regex("""(?i)\b(?:win|earn|get|grab|claim|avail)\s+(?:cashback\s+)?up\s*to\b"""),
        Regex("""(?i)\bflat\s+(?:₹|rs\.?|inr|\d+%)\b"""),
        Regex("""(?i)\b\d+%\s*(?:off|discount|cashback)\b"""),
        Regex("""(?i)\b(?:pre-?approved|loan\s+offer|apply\s+now|limited\s+time|special\s+offer|exclusive\s+offer|credit\s+score|cibil|update\s+kyc|complete\s+(?:your\s+)?kyc|kyc\s+pending)\b"""),
        Regex("""(?i)\b(?:is\s+due|due\s+on|due\s+date|upcoming\s+bill|bill\s+reminder|pay\s+now\s+to|recharge\s+(?:now|with|for)|price\s+drop|added\s+to\s+cart|wishlist)\b"""),
        Regex("""(?i)\b(?:unread|new\s+messages?|messages?\s+from|missed\s+call|typing\.\.\.|download\s+complet(?:e|ed)|backup\s+complet(?:e|ed)|update\s+available)\b""")
    )

    private val explicitCurrencyOrUpiMarker = Regex(
        """(?i)(?:₹|\$\s*\d|€\s*\d|£\s*\d|/-|\b(?:rs\.?|inr|usd|aed|sgd|cad|aud|gbp|eur)(?=\s*:?\s*\d|\b)|\b(?:utr|upi)\b)"""
    )

    private val accountOrRefPrefixPattern = Regex(
        """(?i)(?:\b(?:ref(?:\s*no\.?)?|utr(?:\s*no\.?)?|rrn|imps|neft|chq(?:\s*no\.?)?|cheque(?:\s*no\.?)?|txn\s*(?:id|no\.?)|order\s*(?:id|no\.?)|id|a/?c|ac|acct|account|card|ending|no\.?)\s*[:=\-#.*xX•\s]*|••••|\*{1,}|[xX]{2,}|\.\.\.)\s*$"""
    )

    private val merchantRegex = Pattern.compile(
        """(?i)(?:at|to|towards|vpa|paid to|info|for|merchant)\s+([A-Za-z0-9&._\s-]{2,40}?)(?:(?:on\s+\d|\.|\s+ref|\s+avl|\s+balance|\s+thru|\s+via|\s+card|\s+a\/c|\s+upi\/)|$)"""
    )

    private val accountRegex = Pattern.compile(
        """(?i)(?:a/c|acct|card|ending|account)\s*(?:no\.?)?\s*([xX*]*[0-9]{3,4})"""
    )

    private val dateRegex = Pattern.compile(
        """(?i)\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?(?:\s*,?\s*\d{2,4})?|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?\s+\d{1,2}(?:st|nd|rd|th)?(?:\s*,?\s*\d{2,4})?|\d{4}[/-]\d{1,2}[/-]\d{1,2})\b"""
    )

    // UTR / UPI Reference ID pattern (e.g. UTR: 433412345678, UPI transaction ID: ..., Google transaction ID: ...)
    private val upiRefRegex = Pattern.compile(
        """(?i)(?:upi\s*transaction\s*id|upi\s*ref(?:\s*no\.?)?|utr(?:\s*no\.?)?|txn\s*(?:id|no\.?)|transaction\s*(?:id|no\.?)|google\s*transaction\s*id|ref\s*no\.?)\s*[:=]?\s*([A-Za-z0-9_-]{8,35})"""
    )

    private val upiPaidToRegex = Pattern.compile(
        """(?i)(?:paid\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*to|payment\s*(?:of\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*)?to|transfer\s*(?:of\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*)?to|money\s*sent\s*to|sent\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*to|you\s+paid\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*to|you\s+sent\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*to)\s+([A-Za-z0-9&._\s-]{2,40}?)(?:\s+(?:on|using|via|successful|completed|for|with|[₹$€£]|rs\.?|inr|\.|utr|txn|ref)|$)"""
    )

    private val upiReceivedFromRegex = Pattern.compile(
        """(?i)(?:received\s*(?:(?:₹|rs\.?|inr)\s*)?[0-9,.]*\s*from|payment\s*received\s*from|money\s*received\s*from)\s+([A-Za-z0-9&._\s-]{2,40}?)(?:\s+(?:on|using|via|successful|completed|\.|utr|txn|ref)|$)"""
    )

    private val upiBankingNameRegex = Pattern.compile(
        """(?i)(?:banking\s*name|merchant\s*name|payee\s*name)\s*[:=]\s*([A-Za-z0-9&._\s-]{2,40})"""
    )

    /**
     * Returns true if text looks like a marketing promo, bill reminder, chat summary, or non-transaction alert.
     */
    fun isPromotionalOrNonTransaction(text: String): Boolean {
        val hasConfirmedTxn = confirmedTransactionPattern.containsMatchIn(text)
        if (hasConfirmedTxn) {
            // Even if confirmed words appear, reject explicit reminder/promo offers,
            // while allowing HyperOS/MIUI bundled notifications that prepend "N new messages".
            val isReminderOrOffer = Regex("""(?i)\b(?:win\s+up\s*to|earn\s+up\s*to|cashback\s+up\s*to|pre-?approved|bill\s+is\s+due|pay\s+now\s+to|reminder:)\b""")
                .containsMatchIn(text)
            return isReminderOrOffer
        }
        return promoOrNonTxnPatterns.any { it.containsMatchIn(text) }
    }

    /**
     * Strictly parses a notification (from NotificationListenerService) into an ExtractedTransaction.
     * Prevents non-transaction alerts (chat unread counts, promotional pushes, reminders, system updates)
     * from creating spurious pending transactions.
     */
    fun parseNotification(
        sender: String,
        body: String,
        timestampMillis: Long? = null,
        isPaymentApp: Boolean = false
    ): ExtractedTransaction? {
        if (isPromotionalOrNonTransaction(body)) return null

        val hasCurrencyOrUpi = explicitCurrencyOrUpiMarker.containsMatchIn(body)
        val hasConfirmedAction = confirmedTransactionPattern.containsMatchIn(body)
        if (!hasCurrencyOrUpi && !hasConfirmedAction) {
            return null
        }

        val parsed = parseSms(sender, body, timestampMillis)
        if (parsed != null) return parsed

        if (isPaymentApp) {
            val upiTx = parsePhonePeOrGooglePay(body, ExtractionSource.SMS)
            if (upiTx != null && timestampMillis != null && upiTx.date == getTodayFormatted()) {
                val formatted = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMillis))
                return upiTx.copy(date = formatted)
            }
            return upiTx
        }

        return null
    }

    /**
     * Parses an individual SMS message into an ExtractedTransaction if it represents a financial event.
     */
    fun parseSms(
        sender: String,
        body: String,
        timestampMillis: Long? = null,
        skipPromoFilter: Boolean = false
    ): ExtractedTransaction? {
        val lower = body.lowercase(Locale.ROOT)
        val hasCompletedMovementVerb = Regex(
            """(?i)\b(?:debited|credited|withdrawn|spent|deducted|transferred|paid|received|successful|completed)\b"""
        ).containsMatchIn(body)

        // Reject authentication/verification OTPs (including pending-txn OTP alerts like "123456 is your OTP for txn of Rs.500")
        val isAuthOtpOnly = (lower.contains("is your otp") ||
                lower.contains("one time password") ||
                lower.contains("verification code is") ||
                lower.contains("secret code") ||
                lower.contains("login code") ||
                lower.contains("otp to login") ||
                lower.contains("use code") ||
                lower.contains("otp to verify")) &&
                !hasCompletedMovementVerb

        if (isAuthOtpOnly) return null
        if (!skipPromoFilter && isPromotionalOrNonTransaction(body)) return null

        // Try PhonePe / Google Pay / UPI specific parsing first for highest accuracy
        val upiParsed = parsePhonePeOrGooglePayInternal(
            text = body,
            source = ExtractionSource.SMS,
            timestampMillis = timestampMillis,
            observations = null,
            fallbackSender = sanitizeSender(sender)
        )
        if (upiParsed != null) {
            if (timestampMillis != null && timestampMillis > 0L && upiParsed.date == getTodayFormatted()) {
                val formatted = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMillis))
                return upiParsed.copy(date = formatted)
            }
            return upiParsed
        }

        val isDebit = debitKeywordPatterns.any { it.containsMatchIn(body) }
        val isCredit = creditKeywordPatterns.any { it.containsMatchIn(body) }
        val hasTxnContext = Regex("""(?i)\b(?:txn|transaction|a/c|acct|account)\b""").containsMatchIn(body)

        if (!isDebit && !isCredit && !hasTxnContext) {
            return null
        }

        val amount = extractAmount(body) ?: return null
        if (amount <= 0.0) return null

        val type = if (isCredit && !isDebit) TransactionType.CREDIT else TransactionType.DEBIT
        val merchant = extractMerchant(body) ?: sanitizeSender(sender)
        val validTs = timestampMillis?.takeIf { it > 0L }
        val date = extractDate(body) ?: (if (validTs != null) SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(validTs)) else getTodayFormatted())
        val timestamp = extractTime(body) ?: validTs?.let { formatTime(it) } ?: getCurrentTimeFormatted()
        val account = extractAccount(body)
        val paymentMethod = detectPaymentMethod(body)
        val (category, subcategory) = categorize(merchant, body)

        val transaction = ExtractedTransaction(
            date = date,
            amount = amount,
            merchant = merchant,
            note = "Extracted from SMS: $sender",
            type = type,
            category = category,
            subcategory = subcategory,
            paymentMethod = paymentMethod,
            source = ExtractionSource.SMS,
            rawText = body,
            accountOrCard = account,
            timestamp = timestamp
        )

        validateAndCheckDuplicate(transaction)
        return transaction
    }

    /**
     * Parses standard raw upi://pay URI strings shared by payment apps or QR scanners.
     */
    fun parseUpiUri(text: String, source: ExtractionSource): ExtractedTransaction? {
        try {
            val startIdx = text.indexOf("upi://pay", ignoreCase = true)
            if (startIdx == -1) return null
            val rawUri = text.substring(startIdx).substringBefore(" ").substringBefore("\n").trim()
            val queryString = rawUri.substringAfter("?", "")
            if (queryString.isBlank()) return null

            val params = queryString.split("&").associate { pair ->
                val parts = pair.split("=", limit = 2)
                val key = parts[0].lowercase(Locale.ROOT)
                val value = if (parts.size > 1) {
                    try {
                        java.net.URLDecoder.decode(parts[1], "UTF-8")
                    } catch (_: Exception) {
                        parts[1]
                    }
                } else ""
                key to value
            }

            val amStr = params["am"]
            val amount = amStr?.toDoubleOrNull() ?: return null
            if (amount <= 0.0) return null

            val pn = params["pn"]
            val pa = params["pa"]
            val tr = params["tr"] ?: params["tid"]
            val merchant = sanitizeMerchantName(pn ?: pa ?: "UPI Merchant")
            val (category, subcategory) = categorize(merchant, text)

            val tx = ExtractedTransaction(
                date = getTodayFormatted(),
                amount = amount,
                merchant = merchant,
                note = if (!tr.isNullOrBlank()) "UPI Ref: $tr" else "UPI Transaction",
                type = TransactionType.DEBIT,
                category = category,
                subcategory = subcategory,
                paymentMethod = "UPI / QR",
                source = source,
                rawText = rawUri.take(300),
                accountOrCard = pa ?: (if (!tr.isNullOrBlank()) "Ref: $tr" else null),
                timestamp = extractTime(text) ?: getCurrentTimeFormatted()
            )
            validateAndCheckDuplicate(tx)
            return tx
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * Spatial OCR entry point that reconstructs visual reading order from ML Kit bounding boxes,
     * scores currency/amount candidates using font height + semantic context, and validates
     * against leading-digit OCR artifacts (e.g. ₹57 misread as ₹857).
     */
    fun extractTransactionsFromOcrObservations(
        observations: List<OcrLineObservation>,
        fallbackRawText: String,
        source: ExtractionSource = ExtractionSource.IMAGE_RECEIPT
    ): List<ExtractedTransaction> {
        if (observations.isEmpty()) {
            return extractTransactionsFromText(fallbackRawText, source)
        }

        val orderedObservations = reconstructVisualRows(observations)
        val reconstructedText = orderedObservations.joinToString("\n") { it.text }
        val normalized = normalizeFinancialText(reconstructedText)

        if (normalized.contains("upi://pay", ignoreCase = true)) {
            val upiUriResult = parseUpiUri(normalized, source)
            if (upiUriResult != null) return listOf(upiUriResult)
        }

        val upiSingle = parsePhonePeOrGooglePayInternal(
            text = normalized,
            source = source,
            timestampMillis = null,
            observations = orderedObservations
        )
        if (upiSingle != null) {
            return listOf(upiSingle)
        }

        val fallback = extractTransactionsFromText(reconstructedText, source)
        if (fallback.isNotEmpty()) return fallback
        return extractTransactionsFromText(fallbackRawText, source)
    }

    /**
     * Exposes spatial candidate scoring for DocumentExtractionService's verification crop step.
     */
    fun findTopAmountObservation(observations: List<OcrLineObservation>): Pair<OcrLineObservation, Double>? {
        if (observations.isEmpty()) return null
        val ordered = reconstructVisualRows(observations)
        val lines = ordered.map { normalizeFinancialText(it.text) }
        val best = selectBestAmountCandidate(lines, ordered) ?: return null
        val obs = best.observation ?: ordered.getOrNull(best.lineIndex) ?: return null
        return obs to best.amount
    }

    private fun normalizeFinancialText(text: String): String {
        return text
            .replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace('\u2007', ' ')
            .replace(Regex("""(?i)([₹\?]|rs\.?|inr)\s*\n+\s*([0-9])"""), "$1 $2")
            .replace(Regex("""(?i)(?:^|[\s\n])\?(\s*[0-9,]+(?:\.[0-9]{1,2})?)"""), " ₹$1")
            .replace(Regex("""(?i)(?:^|([\s\n:|/-]))r(?:s|e)\.?\s*:?\s*([0-9,]+(?:\.[0-9]{1,2})?)"""), "$1₹$2")
            // Join OCR-split decimals/commas inside numbers like "1, 500 . 00"
            .replace(Regex("""(\d)\s*,\s*(\d{2,3})"""), "$1,$2")
            .replace(Regex("""(\d)\s*\.\s*(\d{2})\b"""), "$1.$2")
    }

    /**
     * Sorts ML Kit lines into visual top-to-bottom, left-to-right reading order and merges
     * horizontally adjacent currency+number pairs (e.g. "₹" block next to "57" block).
     */
    fun reconstructVisualRows(observations: List<OcrLineObservation>): List<OcrLineObservation> {
        if (observations.isEmpty()) return emptyList()

        val statusBarRegex = Regex("""(?i)^(?:\d{1,2}:\d{2}(?:\s*[ap]m)?|\d{1,3}%|[45]g|lte|volte|wi-?fi|[\d.]+\s*[km]b/s|\d+\s*b/s)$""")
        val filtered = observations.filter { obs ->
            val trimmed = obs.text.trim()
            if (trimmed.isBlank()) return@filter false
            val isTopBar = obs.imageHeight > 0 && obs.top < obs.imageHeight * 0.048f
            if (isTopBar && !trimmed.contains("₹") && !trimmed.contains("paid", ignoreCase = true) && !trimmed.contains("payment", ignoreCase = true)) {
                val tokens = trimmed.split(Regex("""\s+"""))
                if (tokens.all { statusBarRegex.matches(it) }) {
                    return@filter false
                }
            }
            true
        }

        val sortedByTop = filtered.sortedWith(compareBy<OcrLineObservation> { it.top }.thenBy { it.left })
        val rows = mutableListOf<MutableList<OcrLineObservation>>()
        for (obs in sortedByTop) {
            val matchingRow = rows.lastOrNull()?.let { lastRow ->
                val ref = lastRow.first()
                val minH = minOf(ref.height, obs.height).coerceAtLeast(1)
                val overlap = minOf(ref.bottom, obs.bottom) - maxOf(ref.top, obs.top)
                val centerDiff = kotlin.math.abs(ref.centerY - obs.centerY)
                if (overlap >= minH * 0.42f || centerDiff <= minH * 0.48f) lastRow else null
            }
            if (matchingRow != null) {
                matchingRow.add(obs)
            } else {
                rows.add(mutableListOf(obs))
            }
        }

        val result = mutableListOf<OcrLineObservation>()
        val pureCurrencyTokenRegex = Regex("""(?i)^(?:₹|\?|rs\.?|inr|\$|€|£)$""")
        val pureAmountTokenRegex = Regex("""^$NUMBER_BODY$""")

        for (row in rows) {
            row.sortBy { it.left }
            val mergedRow = mutableListOf<OcrLineObservation>()
            var i = 0
            while (i < row.size) {
                val curr = row[i]
                if (i + 1 < row.size) {
                    val next = row[i + 1]
                    val currTrim = curr.text.trim()
                    val nextTrim = next.text.trim()
                    val gap = next.left - curr.right
                    val maxH = maxOf(curr.height, next.height)

                    // Merge adjacent currency glyph block ("₹") + number block ("57") on the same visual row
                    if (pureCurrencyTokenRegex.matches(currTrim) &&
                        pureAmountTokenRegex.matches(nextTrim) &&
                        gap in (-maxH / 2)..(maxH * 2)
                    ) {
                        val combinedCurrency = if (currTrim == "?") "₹" else currTrim
                        mergedRow.add(
                            OcrLineObservation(
                                text = "$combinedCurrency$nextTrim",
                                left = minOf(curr.left, next.left),
                                top = minOf(curr.top, next.top),
                                right = maxOf(curr.right, next.right),
                                bottom = maxOf(curr.bottom, next.bottom),
                                confidence = minOf(curr.confidence, next.confidence),
                                imageWidth = maxOf(curr.imageWidth, next.imageWidth),
                                imageHeight = maxOf(curr.imageHeight, next.imageHeight),
                                symbols = curr.symbols + next.symbols
                            )
                        )
                        i += 2
                        continue
                    }
                }
                mergedRow.add(curr)
                i++
            }

            if (mergedRow.size == 1) {
                result.add(mergedRow.first())
            } else {
                // Keep individual spatial blocks intact for font-height & symbol inspection,
                // while also emitting a space-separated row summary if left label + right value exist
                val combinedText = mergedRow.joinToString(" ") { it.text.trim() }
                val hasNumber = mergedRow.any { it.text.any(Char::isDigit) }
                val hasLabel = mergedRow.any { it.text.any(Char::isLetter) }
                if (hasNumber && hasLabel) {
                    result.add(
                        OcrLineObservation(
                            text = combinedText,
                            left = mergedRow.minOf { it.left },
                            top = mergedRow.minOf { it.top },
                            right = mergedRow.maxOf { it.right },
                            bottom = mergedRow.maxOf { it.bottom },
                            confidence = mergedRow.map { it.confidence }.average().toFloat(),
                            imageWidth = mergedRow.maxOf { it.imageWidth },
                            imageHeight = mergedRow.maxOf { it.imageHeight },
                            symbols = mergedRow.flatMap { it.symbols }
                        )
                    )
                }
                for (item in mergedRow) {
                    // Add individual right-side numeric block separately so its own hero font height is preserved
                    if (mergedRow.size > 1 && item.text.any(Char::isDigit) && !item.text.any(Char::isLetter)) {
                        result.add(item)
                    } else if (!hasNumber || !hasLabel) {
                        result.add(item)
                    }
                }
            }
        }
        return result
    }

    /**
     * Parses PhonePe, Google Pay, and UPI shared text or OCR receipts.
     * Extracts exact amount (₹/INR), merchant/payee, date, time, reference/UTR/Txn ID, type, and sets payment method to UPI / QR.
     */
    fun parsePhonePeOrGooglePay(text: String, source: ExtractionSource, timestampMillis: Long? = null): ExtractedTransaction? {
        return parsePhonePeOrGooglePayInternal(text, source, timestampMillis, observations = null)
    }

    private fun parsePhonePeOrGooglePayInternal(
        text: String,
        source: ExtractionSource,
        timestampMillis: Long? = null,
        observations: List<OcrLineObservation>? = null,
        fallbackSender: String? = null
    ): ExtractedTransaction? {
        val normalized = normalizeFinancialText(text)

        if (normalized.contains("upi://pay", ignoreCase = true)) {
            val upiUriResult = parseUpiUri(normalized, source)
            if (upiUriResult != null) return upiUriResult
        }

        val lower = normalized.lowercase(Locale.ROOT)
        val isUpiOrPaymentApp = lower.contains("phonepe") ||
                lower.contains("google pay") ||
                lower.contains("gpay") ||
                lower.contains("paytm") ||
                lower.contains("bhim") ||
                Regex("""\bcred\b""").containsMatchIn(lower) ||
                lower.contains("amazon pay") ||
                lower.contains("upi") ||
                lower.contains("utr") ||
                lower.contains("paid to") ||
                lower.contains("payment to") ||
                lower.contains("transfer to") ||
                lower.contains("banking name") ||
                lower.contains("debited from") ||
                lower.contains("transaction successful") ||
                lower.contains("payment successful") ||
                lower.contains("paid successfully") ||
                lower.contains("transaction id") ||
                lower.contains("txn id") ||
                lower.contains("money sent") ||
                lower.contains("₹") ||
                lower.contains("inr") ||
                lower.contains("rs.") ||
                source == ExtractionSource.IMAGE_RECEIPT

        if (!isUpiOrPaymentApp) return null

        val lines = normalized.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }

        val amount = selectBestAmountCandidate(lines, observations)?.amount
            ?: extractUpiReceiptAmount(lines)
            ?: extractAmount(normalized)
            ?: return null
        if (amount <= 0.0) return null

        val hasExplicitDebit = debitKeywordPatterns.any { it.containsMatchIn(normalized) }
        val hasExplicitCredit = creditKeywordPatterns.any { it.containsMatchIn(normalized) }
        val isCredit = if (hasExplicitDebit && hasExplicitCredit) {
            val firstDebitIdx = debitKeywordPatterns.mapNotNull { it.find(normalized)?.range?.first }.minOrNull() ?: Int.MAX_VALUE
            val firstCreditIdx = creditKeywordPatterns.mapNotNull { it.find(normalized)?.range?.first }.minOrNull() ?: Int.MAX_VALUE
            firstCreditIdx < firstDebitIdx
        } else {
            hasExplicitCredit || (lower.contains("cashback") && !lower.contains("win") && !lower.contains("up to"))
        }
        val type = if (isCredit) TransactionType.CREDIT else TransactionType.DEBIT

        // 1. Extract merchant / payee
        var merchant: String? = null
        if (isCredit) {
            val recMatcher = upiReceivedFromRegex.matcher(normalized)
            if (recMatcher.find()) {
                merchant = recMatcher.group(1)?.trim()
            }
        } else {
            val paidMatcher = upiPaidToRegex.matcher(normalized)
            if (paidMatcher.find()) {
                merchant = paidMatcher.group(1)?.trim()
            }
        }

        if (merchant.isNullOrBlank()) {
            val bankNameMatcher = upiBankingNameRegex.matcher(normalized)
            if (bankNameMatcher.find()) {
                merchant = bankNameMatcher.group(1)?.trim()
            }
        }

        // Multiline check: "Paid to \n <Merchant>" or "To: \n <Merchant>"
        if (merchant.isNullOrBlank()) {
            for (i in lines.indices) {
                val lineLower = lines[i].lowercase(Locale.ROOT)
                val isHeader = lineLower == "paid to" || lineLower == "payment to" ||
                        lineLower == "transfer to" || lineLower == "to" ||
                        lineLower == "paid to:" || lineLower == "payment to:" ||
                        lineLower == "transfer to:" || lineLower == "to:" ||
                        lineLower == "sent to" || lineLower == "sent to:" ||
                        lineLower == "received from" || lineLower == "received from:"

                if (isHeader && i + 1 < lines.size) {
                    val rawCandidate = stripTrailingAmountFromMerchantLine(lines[i + 1])
                    val candidate = rawCandidate.replace(Regex("""[^A-Za-z0-9\s&.-]"""), "").trim()
                    if (isPlausibleMerchantCandidate(candidate, rawCandidate)) {
                        merchant = candidate
                        break
                    }
                }

                if ((lineLower.startsWith("paid to") || lineLower.startsWith("payment to") || lineLower.startsWith("transfer to") || lineLower.startsWith("to:") || lineLower.startsWith("to ")) && lines[i].length > 3) {
                    val afterLabel = if (lineLower.startsWith("to:")) lines[i].substringAfter("to:").trim()
                    else if (lineLower.startsWith("to ")) lines[i].substringAfter("to ").trim()
                    else lines[i].substringAfter("to", "").replace(":", "").trim()
                    val candidate = stripTrailingAmountFromMerchantLine(afterLabel)

                    if (isPlausibleMerchantCandidate(candidate, afterLabel)) {
                        merchant = candidate
                        break
                    }
                }

                if (lineLower.contains("banking name") || lineLower.contains("merchant name") || lineLower.contains("payee name")) {
                    val rawCandidate = lines[i].substringAfter(":", "").trim()
                    val candidate = stripTrailingAmountFromMerchantLine(rawCandidate)
                    if (isPlausibleMerchantCandidate(candidate, rawCandidate)) {
                        merchant = candidate
                        break
                    } else if (candidate.isBlank() && i + 1 < lines.size) {
                        val nextRaw = stripTrailingAmountFromMerchantLine(lines[i + 1])
                        if (isPlausibleMerchantCandidate(nextRaw, lines[i + 1])) {
                            merchant = nextRaw
                            break
                        }
                    }
                }
            }
        }

        // Check top lines of multi-line receipt for merchant name (skip on single-line SMS alerts)
        if (merchant.isNullOrBlank() && (source != ExtractionSource.SMS || lines.size >= 3)) {
            for (line in lines.take(8)) {
                val rawWithoutAmount = stripTrailingAmountFromMerchantLine(line)
                val clean = rawWithoutAmount.replace(Regex("""[^A-Za-z0-9\s&.-]"""), "").trim()
                if (isPlausibleMerchantCandidate(clean, line)) {
                    merchant = clean
                    break
                }
            }
        }

        if (merchant.isNullOrBlank()) {
            merchant = extractMerchant(normalized) ?: when {
                lower.contains("phonepe") -> "PhonePe Payee"
                lower.contains("paytm") -> "Paytm Payee"
                lower.contains("google pay") || lower.contains("gpay") -> "Google Pay Payee"
                !fallbackSender.isNullOrBlank() -> fallbackSender
                else -> "UPI Merchant"
            }
        }

        merchant = sanitizeMerchantName(merchant)

        val date = extractDate(normalized) ?: getTodayFormatted()

        var account = extractAccount(normalized)
        if (account.isNullOrBlank()) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.ROOT)
                if (l.contains("debited from") || l.contains("from")) {
                    for (j in i..minOf(i + 3, lines.size - 1)) {
                        val numMatcher = Pattern.compile("""[xX*•]+([0-9]{3,4})""").matcher(lines[j])
                        if (numMatcher.find()) {
                            account = "A/c ending ${numMatcher.group(1)}"
                            break
                        }
                    }
                    if (!account.isNullOrBlank()) break
                }
            }
        }

        // Extract Reference / UTR
        var refId: String? = null
        val refMatcher = upiRefRegex.matcher(normalized)
        if (refMatcher.find()) {
            val candidate = refMatcher.group(1)?.trim()
            if (!candidate.isNullOrBlank() && !candidate.equals("successful", ignoreCase = true) && !candidate.equals("completed", ignoreCase = true)) {
                refId = candidate
            }
        }
        if (refId.isNullOrBlank()) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.ROOT)
                if ((l == "transaction id" || l == "txn id" || l == "utr" || l == "upi transaction id" || l == "google transaction id" || l == "utr no" || l == "upi ref no" || l == "order id") && i + 1 < lines.size) {
                    val candidate = lines[i + 1].trim()
                    if (candidate.matches(Regex("""^[A-Za-z0-9_-]{8,35}$""")) &&
                        !candidate.equals("successful", ignoreCase = true) &&
                        !candidate.equals("completed", ignoreCase = true)
                    ) {
                        refId = candidate
                        break
                    }
                }
            }
        }

        val (category, subcategory) = categorize(merchant, normalized)

        val hasCredApp = Regex("""\bcred\b""").containsMatchIn(lower)
        val appLabel = when {
            lower.contains("phonepe") -> "PhonePe"
            lower.contains("google pay") || lower.contains("gpay") -> "Google Pay"
            lower.contains("paytm") -> "Paytm"
            lower.contains("bhim") -> "BHIM"
            hasCredApp -> "CRED"
            lower.contains("amazon pay") -> "Amazon Pay"
            else -> "UPI"
        }

        val noteText = if (!refId.isNullOrBlank()) "$appLabel Ref: $refId" else "$appLabel Transaction"

        val validTs = timestampMillis?.takeIf { it > 0L }
        val timestamp = extractTime(normalized) ?: validTs?.let { formatTime(it) } ?: getCurrentTimeFormatted()

        val resolvedPaymentMethod = if (source == ExtractionSource.SMS &&
            !lower.contains("upi") && !lower.contains("vpa") && !lower.contains("phonepe") &&
            !lower.contains("gpay") && !lower.contains("google pay") && !lower.contains("paytm") &&
            !lower.contains("bhim") && !hasCredApp
        ) {
            detectPaymentMethod(normalized)
        } else {
            "UPI / QR"
        }

        val tx = ExtractedTransaction(
            date = date,
            amount = amount,
            merchant = merchant,
            note = noteText,
            type = type,
            category = category,
            subcategory = subcategory,
            paymentMethod = resolvedPaymentMethod,
            source = source,
            rawText = normalized.take(300),
            accountOrCard = if (!refId.isNullOrBlank()) "UTR: $refId" else account,
            timestamp = timestamp
        )

        validateAndCheckDuplicate(tx)
        return tx
    }

    private fun stripTrailingAmountFromMerchantLine(line: String): String {
        return line.replace(amountRegex.toRegex(), "")
            .replace(Regex("""[₹$€£]"""), "")
            .trim()
    }

    private fun isPlausibleMerchantCandidate(candidate: String, rawLine: String): Boolean {
        if (candidate.length !in 2..45) return false
        if (rawLine.contains("@")) return false // Skip UPI VPAs like tea@okaxis
        if (rawLine.trim().matches(Regex("""^(?:\+?91[\s-]?)?[0-9\s-]{8,15}$"""))) return false
        val l = candidate.lowercase(Locale.ROOT)
        if (candidate.matches(Regex("""^[0-9,.]+$"""))) return false
        if (l == "cred" || l.startsWith("cred ")) return false
        val excludedTerms = listOf(
            "successful", "completed", "transaction", "phonepe", "gpay", "google pay", "google",
            "paytm", "bhim", "amazon pay", "payment", "paid successfully", "transfer details",
            "powered by", "check balance", "view history", "split", "debited from", "credited to",
            "banking name", "upi id", "utr", "order id", "ref no", "receipt", "invoice"
        )
        return excludedTerms.none { l.contains(it) }
    }

    private data class StatementColumnBounds(
        val debitRange: IntRange? = null,
        val creditRange: IntRange? = null,
        val amountRange: IntRange? = null,
        val balanceRange: IntRange? = null,
        val descRange: IntRange? = null
    )

    private data class RowCellToken(
        val amount: Double,
        val centerX: Int,
        val hasCurrency: Boolean,
        val hasDecimal: Boolean,
        val rawMatch: String
    )

    /**
     * Spatial PDF entry point that reconstructs horizontal table rows across pages,
     * detects statement columns (Debit/Credit/Amount/Balance) via header coordinates,
     * attaches continuation metadata rows (time, UTR/Txn ID), and falls back cleanly
     * to single-receipt parsing for 1-page receipt PDFs.
     */
    fun extractTransactionsFromPdfObservations(
        pagesObservations: List<List<OcrLineObservation>>,
        fallbackFullText: String
    ): List<ExtractedTransaction> {
        val nonEmptyPages = pagesObservations.filter { it.isNotEmpty() }
        if (nonEmptyPages.isEmpty()) {
            return extractTransactionsFromText(fallbackFullText, ExtractionSource.PDF_STATEMENT)
        }

        // Check if this is a single-page UPI/payment receipt PDF rather than a multi-row statement table
        if (nonEmptyPages.size == 1) {
            val singlePageRows = groupIntoVisualRows(nonEmptyPages.first())
            val detectedCols = detectStatementColumns(singlePageRows)
            val rowsWithDatesAndAmounts = singlePageRows.count { row ->
                val text = row.joinToString(" ") { it.text }
                dateRegex.matcher(text).find() && extractRowMonetaryTokens(row, null).isNotEmpty()
            }
            if (detectedCols == null && rowsWithDatesAndAmounts <= 1) {
                val singleReceipt = extractTransactionsFromOcrObservations(
                    observations = nonEmptyPages.first(),
                    fallbackRawText = fallbackFullText,
                    source = ExtractionSource.PDF_STATEMENT
                )
                if (singleReceipt.isNotEmpty()) return singleReceipt
            }
        }

        val results = mutableListOf<ExtractedTransaction>()
        var activeColumns: StatementColumnBounds? = null
        var lastSeenDate: String? = null

        for (pageObs in nonEmptyPages) {
            val visualRows = groupIntoVisualRows(pageObs)
            val pageCols = detectStatementColumns(visualRows)
            if (pageCols != null) {
                activeColumns = pageCols
            }

            var rIdx = 0
            while (rIdx < visualRows.size) {
                val row = visualRows[rIdx]
                val rowText = row.joinToString(" | ") { it.text.trim() }
                val rowPlainText = row.joinToString(" ") { it.text.trim() }

                val rowDate = extractDate(rowPlainText)
                if (rowDate != null) {
                    lastSeenDate = rowDate
                }

                if (isStatementSummaryOrHeaderRow(rowPlainText)) {
                    rIdx++
                    continue
                }

                val extractedAmountAndType = extractStatementRowAmountAndType(row, rowPlainText, activeColumns)
                if (extractedAmountAndType == null) {
                    rIdx++
                    continue
                }
                val (amount, columnInferredType) = extractedAmountAndType

                // Attach 1-2 immediate continuation rows (e.g. "08:16 PM", "Transaction ID ...", "UTR ...")
                val rowBottom = row.maxOf { it.bottom }
                val rowHeight = row.maxOf { it.height }.coerceAtLeast(10)
                val continuationTexts = mutableListOf<String>()
                var lookahead = 1
                while (lookahead <= 2 && rIdx + lookahead < visualRows.size) {
                    val nextRow = visualRows[rIdx + lookahead]
                    val nextTop = nextRow.minOf { it.top }
                    val gap = nextTop - (if (lookahead == 1) rowBottom else visualRows[rIdx + lookahead - 1].maxOf { it.bottom })
                    val nextPlain = nextRow.joinToString(" ") { it.text.trim() }

                    val nextHasDate = dateRegex.matcher(nextPlain).find()
                    val nextHasTxnAmount = extractStatementRowAmountAndType(nextRow, nextPlain, activeColumns) != null
                    if (gap <= rowHeight * 2.8 && !nextHasDate && !nextHasTxnAmount && !isStatementSummaryOrHeaderRow(nextPlain)) {
                        continuationTexts.add(nextPlain)
                        lookahead++
                    } else {
                        break
                    }
                }

                val continuationCombined = continuationTexts.joinToString(" | ")
                val fullRowContext = if (continuationCombined.isNotBlank()) "$rowPlainText | $continuationCombined" else rowPlainText

                val date = rowDate ?: extractDate(continuationCombined) ?: lastSeenDate ?: getTodayFormatted()
                val timestamp = extractTime(rowPlainText) ?: extractTime(continuationCombined) ?: getCurrentTimeFormatted()

                val type = columnInferredType ?: detectStatementRowType(fullRowContext)
                val merchant = extractStatementMerchant(row, rowPlainText, continuationCombined, activeColumns)
                val (category, subcategory) = categorize(merchant, fullRowContext)
                val paymentMethod = detectPaymentMethod(fullRowContext)
                val accountOrRef = extractStatementRefOrAccount(fullRowContext)

                val tx = ExtractedTransaction(
                    date = date,
                    amount = amount,
                    merchant = merchant,
                    note = "Imported from ${ExtractionSource.PDF_STATEMENT.displayName}",
                    type = type,
                    category = category,
                    subcategory = subcategory,
                    paymentMethod = paymentMethod,
                    source = ExtractionSource.PDF_STATEMENT,
                    rawText = rowText.take(300),
                    accountOrCard = accountOrRef,
                    timestamp = timestamp
                )
                validateAndCheckDuplicate(tx)
                results.add(tx)

                rIdx += lookahead
            }
        }

        if (results.isNotEmpty()) return results
        return extractTransactionsFromText(fallbackFullText, ExtractionSource.PDF_STATEMENT)
    }

    private fun groupIntoVisualRows(observations: List<OcrLineObservation>): List<List<OcrLineObservation>> {
        if (observations.isEmpty()) return emptyList()
        val sortedByTop = observations
            .filter { it.text.isNotBlank() }
            .sortedWith(compareBy<OcrLineObservation> { it.top }.thenBy { it.left })
        val rows = mutableListOf<MutableList<OcrLineObservation>>()
        for (obs in sortedByTop) {
            val matchingRow = rows.lastOrNull()?.let { lastRow ->
                val ref = lastRow.first()
                val minH = minOf(ref.height, obs.height).coerceAtLeast(1)
                val overlap = minOf(ref.bottom, obs.bottom) - maxOf(ref.top, obs.top)
                val centerDiff = kotlin.math.abs(ref.centerY - obs.centerY)
                if (overlap >= minH * 0.40f || centerDiff <= minH * 0.48f) lastRow else null
            }
            if (matchingRow != null) {
                matchingRow.add(obs)
            } else {
                rows.add(mutableListOf(obs))
            }
        }

        val pureCurrencyTokenRegex = Regex("""(?i)^(?:₹|\?|rs\.?|inr|\$|€|£)$""")
        val pureAmountTokenRegex = Regex("""^$NUMBER_BODY$""")

        return rows.map { row ->
            row.sortBy { it.left }
            val merged = mutableListOf<OcrLineObservation>()
            var i = 0
            while (i < row.size) {
                val curr = row[i]
                if (i + 1 < row.size) {
                    val next = row[i + 1]
                    val currTrim = curr.text.trim()
                    val nextTrim = next.text.trim()
                    val gap = next.left - curr.right
                    val maxH = maxOf(curr.height, next.height)
                    if (pureCurrencyTokenRegex.matches(currTrim) &&
                        pureAmountTokenRegex.matches(nextTrim) &&
                        gap in (-maxH / 2)..(maxH * 2)
                    ) {
                        val sym = if (currTrim == "?") "₹" else currTrim
                        merged.add(
                            curr.copy(
                                text = "$sym$nextTrim",
                                left = minOf(curr.left, next.left),
                                top = minOf(curr.top, next.top),
                                right = maxOf(curr.right, next.right),
                                bottom = maxOf(curr.bottom, next.bottom),
                                confidence = minOf(curr.confidence, next.confidence),
                                symbols = curr.symbols + next.symbols
                            )
                        )
                        i += 2
                        continue
                    }
                }
                merged.add(curr)
                i++
            }
            merged
        }
    }

    private fun detectStatementColumns(rows: List<List<OcrLineObservation>>): StatementColumnBounds? {
        for (row in rows.take(15)) {
            val joined = row.joinToString(" ") { it.text }.lowercase(Locale.ROOT)
            val hasDateHeader = joined.contains("date")
            val hasFinancialHeader = joined.contains("amount") || joined.contains("debit") ||
                joined.contains("withdrawal") || joined.contains("credit") ||
                joined.contains("deposit") || joined.contains("balance") ||
                joined.contains("particulars") || joined.contains("narration") ||
                joined.contains("transaction details")

            if (!hasDateHeader || !hasFinancialHeader) continue

            var debitRange: IntRange? = null
            var creditRange: IntRange? = null
            var amountRange: IntRange? = null
            var balanceRange: IntRange? = null
            var descRange: IntRange? = null

            val sortedCells = row.sortedBy { it.left }
            for (idx in sortedCells.indices) {
                val cell = sortedCells[idx]
                val lower = cell.text.lowercase(Locale.ROOT)
                val leftBound = if (idx == 0) 0 else (sortedCells[idx - 1].right + cell.left) / 2
                val rightBound = if (idx == sortedCells.lastIndex) Int.MAX_VALUE else (cell.right + sortedCells[idx + 1].left) / 2
                val range = leftBound..rightBound

                when {
                    lower.contains("balance") || lower.contains("bal") -> balanceRange = range
                    lower.contains("withdrawal") || lower.contains("debit") || lower == "dr" -> debitRange = range
                    lower.contains("deposit") || lower.contains("credit") || lower == "cr" -> creditRange = range
                    lower.contains("amount") || lower == "amt" -> amountRange = range
                    lower.contains("particular") || lower.contains("narration") || lower.contains("description") || lower.contains("detail") || lower.contains("remark") -> descRange = range
                }
            }

            if (debitRange != null || creditRange != null || amountRange != null || balanceRange != null) {
                return StatementColumnBounds(
                    debitRange = debitRange,
                    creditRange = creditRange,
                    amountRange = amountRange,
                    balanceRange = balanceRange,
                    descRange = descRange
                )
            }
        }
        return null
    }

    private fun isStatementSummaryOrHeaderRow(rowText: String): Boolean {
        val lower = rowText.lowercase(Locale.ROOT)
        if (Regex("""(?i)^\s*(?:opening|closing|available|total|brought\s+forward|carried\s+forward|closing\s+avl)\s+bal""").containsMatchIn(lower)) {
            return true
        }
        if (lower.contains("opening balance") || lower.contains("closing balance") ||
            lower.contains("total balance") || lower.contains("statement period") ||
            lower.contains("account summary") || lower.contains("statement of account") ||
            lower.contains("statement summary") || lower.contains("total debit") ||
            lower.contains("total credit") || lower.contains("ifsc:") ||
            lower.contains("branch:") || lower.contains("customer id") ||
            lower.contains("generated on") || lower.contains("this is a system generated") ||
            Regex("""(?i)\bpage\s+\d+(?:\s+of\s+\d+)?\b""").containsMatchIn(lower)
        ) {
            return true
        }
        val isHeaderRow = lower.contains("date") && (
            lower.contains("description") || lower.contains("particular") ||
                lower.contains("narration") || lower.contains("transaction details") ||
                lower.contains("balance") || lower.contains("withdrawal") ||
                (lower.contains("type") && lower.contains("amount"))
            )
        return isHeaderRow
    }

    private fun extractRowMonetaryTokens(
        row: List<OcrLineObservation>,
        columns: StatementColumnBounds?
    ): List<RowCellToken> {
        val tokens = mutableListOf<RowCellToken>()
        for (cell in row) {
            val cellCenterX = (cell.left + cell.right) / 2
            if (columns?.balanceRange != null && cellCenterX in columns.balanceRange) {
                continue
            }
            val text = normalizeFinancialText(cell.text)
                .replace(Regex("""https?://\S+"""), " ")
                .replace(Regex("""[A-Za-z0-9._-]+@[A-Za-z0-9.-]+"""), " ")
            val cellWidth = (cell.right - cell.left).coerceAtLeast(1)

            // Match currency-prefixed tokens first
            val matchedRanges = mutableListOf<IntRange>()
            val cMatcher = amountRegex.matcher(text)
            while (cMatcher.find()) {
                val raw = (cMatcher.group(1) ?: cMatcher.group(2))?.replace(",", "")?.replace("/-", "")?.trim() ?: continue
                val intPart = raw.substringBefore(".")
                if (!raw.contains(".") && intPart.length >= 8) continue
                val value = raw.toDoubleOrNull() ?: continue
                if (value <= 0.0 || value >= 100_000_000.0) continue
                val prefix = text.substring(maxOf(0, cMatcher.start() - 14), cMatcher.start())
                if (accountOrRefPrefixPattern.containsMatchIn(prefix)) continue

                matchedRanges.add(cMatcher.start() until cMatcher.end())
                val approxX = cell.left + ((cMatcher.start() + cMatcher.end()) / 2f / text.length.coerceAtLeast(1) * cellWidth).toInt()
                tokens.add(RowCellToken(value, approxX, hasCurrency = true, hasDecimal = raw.contains("."), rawMatch = cMatcher.group(0) ?: raw))
            }

            // Match standalone decimal or column-aligned numbers
            val bMatcher = Pattern.compile("""\b($NUMBER_BODY)\b""").matcher(text)
            while (bMatcher.find()) {
                val start = bMatcher.start()
                val end = bMatcher.end()
                if (matchedRanges.any { start < it.last + 1 && end > it.first }) continue
                val charBefore = if (start > 0) text[start - 1] else ' '
                val charAfter = if (end < text.length) text[end] else ' '
                if (charBefore == ':' || charAfter == ':' || charAfter == '%' || charBefore == '/' || charAfter == '/') continue
                if ((charBefore == '-' || charAfter == '-') && Regex("""\d{1,2}-\d{1,2}-\d{2,4}|\d{1,2}-[A-Za-z]{3}""").containsMatchIn(text)) continue

                val raw = bMatcher.group(1)?.replace(",", "")?.trim() ?: continue
                val intPart = raw.substringBefore(".")
                if (!raw.contains(".") && intPart.length >= 7) continue
                val value = raw.toDoubleOrNull() ?: continue
                if (value <= 0.0 || value >= 100_000_000.0) continue
                val prefix = text.substring(maxOf(0, start - 14), start)
                if (accountOrRefPrefixPattern.containsMatchIn(prefix)) continue
                if (value in 2020.0..2035.0 && !raw.contains(".") && dateRegex.matcher(text).find()) continue

                val approxX = cell.left + ((start + end) / 2f / text.length.coerceAtLeast(1) * cellWidth).toInt()
                val inNumericColumn = columns != null && (
                    (columns.debitRange != null && approxX in columns.debitRange) ||
                        (columns.creditRange != null && approxX in columns.creditRange) ||
                        (columns.amountRange != null && approxX in columns.amountRange)
                    )
                // Without currency or explicit numeric column, require 2-decimal precision (e.g. 340.00) or clean trailing column placement
                if (raw.contains(".") || inNumericColumn) {
                    tokens.add(RowCellToken(value, approxX, hasCurrency = false, hasDecimal = raw.contains("."), rawMatch = raw))
                }
            }
        }
        return tokens.sortedBy { it.centerX }
    }

    private fun extractStatementRowAmountAndType(
        row: List<OcrLineObservation>,
        rowPlainText: String,
        columns: StatementColumnBounds?
    ): Pair<Double, TransactionType?>? {
        val tokens = extractRowMonetaryTokens(row, columns)
        if (tokens.isEmpty()) return null

        if (columns != null) {
            tokens.firstOrNull { columns.debitRange != null && it.centerX in columns.debitRange }?.let {
                return it.amount to TransactionType.DEBIT
            }
            tokens.firstOrNull { columns.creditRange != null && it.centerX in columns.creditRange }?.let {
                return it.amount to TransactionType.CREDIT
            }
            tokens.firstOrNull { columns.amountRange != null && it.centerX in columns.amountRange }?.let {
                return it.amount to null
            }
        }

        // If row contains currency-marked amounts (excluding balance), pick first currency amount
        val currencyTokens = tokens.filter { it.hasCurrency }
        if (currencyTokens.isNotEmpty()) {
            // If 2+ currency tokens appear on the same row and the line mentions "bal", drop the rightmost balance token
            val chosen = if (currencyTokens.size >= 2 && rowPlainText.contains("bal", ignoreCase = true)) {
                currencyTokens.first()
            } else {
                currencyTokens.first()
            }
            return chosen.amount to null
        }

        // For rows with multiple bare decimal amounts (e.g. [Withdrawal 340.00] [Closing Bal 12,345.00]),
        // the leftmost decimal token is the transaction amount and the rightmost is the running balance.
        val decimalTokens = tokens.filter { it.hasDecimal }
        if (decimalTokens.isNotEmpty()) {
            return decimalTokens.first().amount to null
        }

        return null
    }

    private fun detectStatementRowType(text: String): TransactionType {
        val hasCreditSign = Regex("""(?i)(?:\+\s*(?:₹|rs\.?|inr|\d)|\b(?:credit|credited|cr|deposit|deposited|received|refund|cashback|salary)\b)""").containsMatchIn(text)
        val hasDebitSign = Regex("""(?i)(?:-\s*(?:₹|rs\.?|inr|\d)|\b(?:debit|debited|dr|paid|withdrawal|withdrawn|spent|sent|purchase)\b)""").containsMatchIn(text)
        return when {
            hasCreditSign && !hasDebitSign -> TransactionType.CREDIT
            else -> TransactionType.DEBIT
        }
    }

    private fun extractStatementMerchant(
        row: List<OcrLineObservation>,
        rowPlainText: String,
        continuationText: String,
        columns: StatementColumnBounds?
    ): String {
        val descCellText = columns?.descRange?.let { range ->
            row.filter { ((it.left + it.right) / 2) in range }
                .joinToString(" ") { it.text.trim() }
                .trim()
        }

        val combined = listOfNotNull(descCellText?.takeIf { it.isNotBlank() }, rowPlainText, continuationText)
            .joinToString(" ")

        upiPaidToRegex.matcher(combined).let { m ->
            if (m.find()) {
                val candidate = m.group(1)?.trim().orEmpty()
                if (candidate.length >= 2) return sanitizeMerchantName(candidate)
            }
        }
        upiReceivedFromRegex.matcher(combined).let { m ->
            if (m.find()) {
                val candidate = m.group(1)?.trim().orEmpty()
                if (candidate.length >= 2) return sanitizeMerchantName(candidate)
            }
        }
        extractMerchant(combined)?.let { m ->
            if (m.length >= 2) return sanitizeMerchantName(m)
        }

        val targetText = descCellText?.takeIf { it.isNotBlank() } ?: rowPlainText
        val cleaned = targetText
            .replace(dateRegex.toRegex(), " ")
            .replace(Regex("""(?i)\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:[ap]m)?\b"""), " ")
            .replace(amountRegex.toRegex(), " ")
            .replace(Regex("""\b$NUMBER_BODY\b"""), " ")
            .replace(Regex("""(?i)\b(?:debit|credit|dr|cr|paid\s+to|received\s+from|payment\s+to|transfer\s+to|utr|txn\s*id|transaction\s*id)\b"""), " ")
            .replace(Regex("""[^A-Za-z0-9&._\s/-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return sanitizeMerchantName(cleaned.take(40).ifBlank { "Statement Item" })
    }

    private fun extractStatementRefOrAccount(text: String): String? {
        val refMatcher = upiRefRegex.matcher(text)
        if (refMatcher.find()) {
            val ref = refMatcher.group(1)?.trim()
            if (!ref.isNullOrBlank()) return "UTR: $ref"
        }
        return extractAccount(text)
    }

    /**
     * Parses bulk raw text from PDF statements, OCR-scanned receipts, or shared text into candidate transactions.
     */
    fun extractTransactionsFromText(text: String, source: ExtractionSource): List<ExtractedTransaction> {
        val normalized = normalizeFinancialText(text)

        // First check if this is a single PhonePe / Google Pay / UPI receipt or shared text
        val upiSingle = parsePhonePeOrGooglePay(normalized, source)
        if (upiSingle != null && !text.contains("--- PAGE ")) {
            return listOf(upiSingle)
        }

        val lines = normalized.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
        val results = mutableListOf<ExtractedTransaction>()
        var lastSeenDate: String? = null

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val lineDate = extractDate(line)
            if (lineDate != null) lastSeenDate = lineDate

            if (isStatementSummaryOrHeaderRow(line)) {
                i++
                continue
            }

            val amount = extractStatementLineAmount(line)
            if (amount == null || amount <= 0.0) {
                i++
                continue
            }

            // Collect 1-2 continuation lines (time / UTR / Txn ID) without a new amount or date
            val contList = mutableListOf<String>()
            var lookahead = 1
            while (lookahead <= 2 && i + lookahead < lines.size) {
                val next = lines[i + lookahead]
                if (!isStatementSummaryOrHeaderRow(next) &&
                    extractDate(next) == null &&
                    extractStatementLineAmount(next) == null
                ) {
                    contList.add(next)
                    lookahead++
                } else {
                    break
                }
            }
            val contCombined = contList.joinToString(" | ")
            val fullContext = if (contCombined.isNotBlank()) "$line | $contCombined" else line

            val date = lineDate ?: extractDate(contCombined) ?: lastSeenDate ?: getTodayFormatted()
            val timestamp = extractTime(line) ?: extractTime(contCombined) ?: getCurrentTimeFormatted()
            val type = detectStatementRowType(fullContext)
            val merchant = extractStatementMerchant(emptyList(), line, contCombined, null)
            val (category, subcategory) = categorize(merchant, fullContext)
            val paymentMethod = detectPaymentMethod(fullContext)
            val accountOrRef = extractStatementRefOrAccount(fullContext)

            val tx = ExtractedTransaction(
                date = date,
                amount = amount,
                merchant = merchant,
                note = "Imported from ${source.displayName}",
                type = type,
                category = category,
                subcategory = subcategory,
                paymentMethod = paymentMethod,
                source = source,
                rawText = line.take(300),
                accountOrCard = accountOrRef,
                timestamp = timestamp
            )

            validateAndCheckDuplicate(tx)
            results.add(tx)
            i += lookahead
        }

        // If no multi-line statement transactions found, parse as a single receipt/invoice
        if (results.isEmpty()) {
            val amount = extractReceiptTotal(normalized) ?: extractAmount(normalized)
            if (amount != null && amount > 0.0) {
                val date = extractDate(normalized) ?: getTodayFormatted()
                val timestamp = extractTime(normalized) ?: getCurrentTimeFormatted()
                val merchant = sanitizeMerchantName(extractReceiptMerchant(normalized) ?: extractMerchant(normalized) ?: "Receipt Vendor")
                val (category, subcategory) = categorize(merchant, normalized)
                val paymentMethod = detectPaymentMethod(normalized)

                val singleTx = ExtractedTransaction(
                    date = date,
                    amount = amount,
                    merchant = merchant,
                    note = "Captured from ${source.displayName}",
                    type = TransactionType.DEBIT,
                    category = category,
                    subcategory = subcategory,
                    paymentMethod = paymentMethod,
                    source = source,
                    rawText = normalized.take(200),
                    timestamp = timestamp
                )
                validateAndCheckDuplicate(singleTx)
                results.add(singleTx)
            }
        }

        return results
    }

    private fun extractStatementLineAmount(line: String): Double? {
        val clean = line.replace(Regex("""https?://\S+"""), " ")
            .replace(Regex("""[A-Za-z0-9._-]+@[A-Za-z0-9.-]+"""), " ")
        val currencyMatcher = amountRegex.matcher(clean)
        while (currencyMatcher.find()) {
            val raw = (currencyMatcher.group(1) ?: currencyMatcher.group(2))?.replace(",", "")?.replace("/-", "")?.trim() ?: continue
            val intPart = raw.substringBefore(".")
            if (!raw.contains(".") && intPart.length >= 8) continue
            val prefix = clean.substring(maxOf(0, currencyMatcher.start() - 14), currencyMatcher.start())
            if (accountOrRefPrefixPattern.containsMatchIn(prefix)) continue
            val parsed = raw.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
        }
        // Fallback: leftmost 2-decimal number (avoids picking trailing running balance)
        val decMatcher = decimalRegex.matcher(clean)
        while (decMatcher.find()) {
            val prefix = clean.substring(maxOf(0, decMatcher.start() - 14), decMatcher.start())
            if (accountOrRefPrefixPattern.containsMatchIn(prefix)) continue
            val parsed = decMatcher.group(1)?.replace(",", "")?.trim()?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
        }
        return null
    }

    private data class ScoredAmountCandidate(
        val amount: Double,
        val rawNumberToken: String,
        val score: Int,
        val lineIndex: Int,
        val hasCurrencySymbol: Boolean,
        val isExplicitLabel: Boolean,
        val isNegativeContext: Boolean,
        val hasDecimal: Boolean,
        val observation: OcrLineObservation? = null
    )

    private val balanceContextPattern = Regex(
        """(?i)(?:\b(?:avl\.?\s*bal(?:ance)?|avail\.?\s*bal(?:ance)?|available\s+bal(?:ance)?|clear\s+bal(?:ance)?|clg\.?\s*bal(?:ance)?|ledger\s+bal(?:ance)?|effective\s+bal(?:ance)?|closing\s+bal(?:ance)?|opening\s+bal(?:ance)?|wallet\s+bal(?:ance)?|current\s+bal(?:ance)?|updated\s+bal(?:ance)?|total\s+bal(?:ance)?|net\s+bal(?:ance)?|a/c\s+bal(?:ance)?|acct\.?\s+bal(?:ance)?|outstanding\s+bal(?:ance)?|avl\.?\s*(?:lmt|limit)|available\s+(?:credit\s+)?limit|credit\s+limit|card\s+limit|min(?:imum)?\s*(?:amt\s*)?due|total\s*(?:amt\s*)?due)\b|\b(?:avl|avail|clear|curr|net|tot)\.?bal\b|\bbal\s*[:=\-]|\bbal\s+(?:is\s+)?(?:₹|rs\.?|inr|usd|\$|€|£|\d))"""
    )

    private val promoContextPattern = Regex(
        """(?i)\b(?:win|won|earn|earned|get|grab|claim|cashback|reward|rewards|scratch\s*card|refer|bonus|offer|offers|loan|pre-?approved|up\s*to|save|off|discount|voucher|coupon|flat)\b"""
    )

    private val secondaryFeeContextPattern = Regex(
        """(?i)\b(?:convenience\s+fee|platform\s+fee|processing\s+fee|delivery\s+fee|packaging|gst|cgst|sgst|igst|tax|tip|surcharge|split\s+with)\b"""
    )

    private val explicitAmountLabelPattern = Regex(
        """(?i)\b(?:amount\s*paid|paid\s*amount|total\s*paid|transaction\s*amount|txn\s*amount|debited\s*amount|credited\s*amount|net\s*paid|net\s*payable|grand\s*total|bill\s*amount|transfer\s*amount|amount|amt)\b"""
    )

    private val paymentActionContextPattern = Regex(
        """(?i)\b(?:paid\s+to|paid\s+successfully|payment\s+successful|transaction\s+successful|you\s+paid|paid|sent\s+to|you\s+sent|sent|completed|debited|credited|withdrawn|deducted|deposited|spent|used\s+at|used\s+for|charged|received|payment\s+of|transfer\s+of|txn\s+of|purchase\s+of)\b"""
    )

    private val upiIdOrPhoneLinePattern = Regex(
        """(?i)\b(?:upi\s*id|vpa|mobile|mob|ph|phone|contact)\b|@[a-z]{2,}"""
    )

    /**
     * Specifically extracts the transaction amount from UPI screenshots/receipts.
     * Uses currency symbol prioritization, negative-context filtering (balances, cashback promos,
     * transaction IDs, dates, masked accounts), spatial font-height scoring, symbol-geometry checks,
     * and cross-validation against extra-digit OCR errors (e.g. ₹57 misread as ₹857).
     */
    fun extractUpiReceiptAmount(lines: List<String>): Double? {
        return selectBestAmountCandidate(lines, observations = null)?.amount
    }

    private fun selectBestAmountCandidate(
        lines: List<String>,
        observations: List<OcrLineObservation>?
    ): ScoredAmountCandidate? {
        if (lines.isEmpty()) return null

        val validHeights = observations
            ?.map { it.height }
            ?.filter { it >= 8 }
            ?.sorted()
        val medianHeight = if (!validHeights.isNullOrEmpty()) {
            validHeights[validHeights.size / 2].toFloat()
        } else {
            0f
        }

        // Identify where the bottom metadata / account / ID section begins
        var metadataStartIndex = lines.size
        if (lines.size > 1) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.ROOT)
                val isMetadataHeader = l.contains("debited from") || l.contains("credited to") ||
                        l.contains("transfer details") || l.contains("payment details") ||
                        l.contains("paid using") || l.contains("payment method") ||
                        l.startsWith("from:") || l.startsWith("from ") ||
                        l == "transaction id" || l == "upi transaction id" ||
                        l == "google transaction id" || l.startsWith("utr") ||
                        l.contains("••••") || l.contains("****") || l.contains("xxxx")
                if (isMetadataHeader) {
                    metadataStartIndex = i
                    break
                }
            }
        }

        val candidates = mutableListOf<ScoredAmountCandidate>()

        for (i in lines.indices) {
            val rawLine = lines[i]
            val obs = observations?.getOrNull(i)
            val prevLine = if (i > 0) lines[i - 1] else ""
            val nextLine = if (i + 1 < lines.size) lines[i + 1] else ""

            val sanitizedLine = rawLine
                .replace(Regex("""https?://\S+"""), " ")
                .replace(Regex("""[A-Za-z0-9._-]+@[A-Za-z0-9.-]+"""), " ")

            // Skip pure date+time lines or status-bar rate/battery lines
            val lowerLine = sanitizedLine.lowercase(Locale.ROOT)
            if (lowerLine.contains("kb/s") || lowerLine.contains("mb/s")) continue

            val heightRatio = if (obs != null && medianHeight > 0f) {
                obs.height.toFloat() / medianHeight
            } else {
                1f
            }
            val topRatio = if (obs != null && obs.imageHeight > 0) {
                obs.top.toFloat() / obs.imageHeight.toFloat()
            } else {
                0.5f
            }

            // Collect currency-anchored matches first so multi-amount single-line SMS isolate each amount's own label
            val matchedRanges = mutableListOf<IntRange>()
            val currencyEntries = mutableListOf<Pair<IntRange, Pair<String, String>>>()
            val currencyMatcher = amountRegex.matcher(sanitizedLine)
            while (currencyMatcher.find()) {
                val rawToken = (currencyMatcher.group(1) ?: currencyMatcher.group(2))
                    ?.replace(",", "")
                    ?.replace("/-", "")
                    ?.trim() ?: continue
                val start = currencyMatcher.start()
                val end = currencyMatcher.end()
                val range = start until end
                matchedRanges.add(range)
                currencyEntries.add(range to (rawToken to (currencyMatcher.group(0) ?: rawToken)))
            }

            for ((range, tokenPair) in currencyEntries) {
                val (rawToken, fullMatchText) = tokenPair
                val prevCurrencyEnd = matchedRanges.filter { it.last < range.first }.maxOfOrNull { it.last + 1 } ?: 0
                val nextCurrencyStart = matchedRanges.filter { it.first > range.last }.minOfOrNull { it.first } ?: sanitizedLine.length
                val candidate = buildScoredCandidate(
                    rawToken = rawToken,
                    fullMatchText = fullMatchText,
                    matchStart = range.first,
                    matchEnd = range.last + 1,
                    prevCurrencyEnd = prevCurrencyEnd,
                    nextCurrencyStart = nextCurrencyStart,
                    line = sanitizedLine,
                    prevLine = prevLine,
                    nextLine = nextLine,
                    lineIndex = i,
                    metadataStartIndex = metadataStartIndex,
                    hasCurrencySymbol = true,
                    heightRatio = heightRatio,
                    topRatio = topRatio,
                    observation = obs
                )
                if (candidate != null) candidates.add(candidate)
            }

            val dateRanges = mutableListOf<IntRange>()
            val dMatcher = dateRegex.matcher(sanitizedLine)
            while (dMatcher.find()) {
                dateRanges.add(dMatcher.start() until dMatcher.end())
            }

            // Pass B: Bare numbers (no currency symbol)
            val bareMatcher = Pattern.compile("""\b($NUMBER_BODY)\b""").matcher(sanitizedLine)
            while (bareMatcher.find()) {
                val start = bareMatcher.start()
                val end = bareMatcher.end()
                if (matchedRanges.any { start < it.last + 1 && end > it.first }) continue
                if (dateRanges.any { start < it.last + 1 && end > it.first }) continue

                val rawToken = bareMatcher.group(1)?.replace(",", "")?.trim() ?: continue
                // Skip if immediately part of time (10:45), date (12/01/2026), percentage (98%)
                val charBefore = if (start > 0) sanitizedLine[start - 1] else ' '
                val charAfter = if (end < sanitizedLine.length) sanitizedLine[end] else ' '
                if (charBefore == ':' || charAfter == ':' || charAfter == '%' || charBefore == '/' || charAfter == '/') {
                    continue
                }
                if ((charBefore == '-' || charAfter == '-') &&
                    Regex("""\d{1,2}-\d{1,2}-\d{2,4}|\d{1,2}-[A-Za-z]{3}""").containsMatchIn(sanitizedLine)
                ) {
                    continue
                }

                val prevCurrencyEnd = matchedRanges.filter { it.last < start }.maxOfOrNull { it.last + 1 } ?: 0
                val nextCurrencyStart = matchedRanges.filter { it.first >= end }.minOfOrNull { it.first } ?: sanitizedLine.length
                val candidate = buildScoredCandidate(
                    rawToken = rawToken,
                    fullMatchText = rawToken,
                    matchStart = start,
                    matchEnd = end,
                    prevCurrencyEnd = prevCurrencyEnd,
                    nextCurrencyStart = nextCurrencyStart,
                    line = sanitizedLine,
                    prevLine = prevLine,
                    nextLine = nextLine,
                    lineIndex = i,
                    metadataStartIndex = metadataStartIndex,
                    hasCurrencySymbol = false,
                    heightRatio = heightRatio,
                    topRatio = topRatio,
                    observation = obs
                )
                if (candidate != null) candidates.add(candidate)
            }
        }

        if (candidates.isEmpty()) return null

        // Corroboration bonus: exact same amount appearing in multiple non-negative lines
        val positiveCounts = candidates
            .filter { !it.isNegativeContext }
            .groupingBy { kotlin.math.round(it.amount * 100.0).toLong() }
            .eachCount()

        val boosted = candidates.map { c ->
            val key = kotlin.math.round(c.amount * 100.0).toLong()
            val count = positiveCounts[key] ?: 1
            val corrBonus = if (!c.isNegativeContext && count > 1) {
                minOf(90, (count - 1) * 45)
            } else {
                0
            }
            c.copy(score = c.score + corrBonus)
        }

        // Prefer non-negative candidates if any exist
        val pool = boosted.filter { !it.isNegativeContext }.ifEmpty { boosted }
        val best = pool.maxWithOrNull(
            compareBy<ScoredAmountCandidate> { it.score }
                .thenBy { if (it.hasCurrencySymbol) 1 else 0 }
                .thenBy { if (it.hasDecimal) 1 else 0 }
        ) ?: return null

        // Cross-check against extra leading-digit OCR corruption (e.g. "₹857" vs clean "₹57" elsewhere)
        val bestInt = best.amount.toLong()
        val bestIntStr = bestInt.toString()
        if (bestInt >= 100L && bestIntStr.length >= 3) {
            val suffixStr = bestIntStr.substring(1)
            val suffixDouble = suffixStr.toDoubleOrNull()
            if (suffixDouble != null && suffixDouble > 0.0) {
                val matchingClean = pool.firstOrNull { alt ->
                    val altInt = alt.amount.toLong()
                    val bestFrac = kotlin.math.round((best.amount - bestInt) * 100.0).toLong()
                    val altFrac = kotlin.math.round((alt.amount - altInt) * 100.0).toLong()
                    altInt.toString() == suffixStr &&
                        bestFrac == altFrac &&
                        !alt.isNegativeContext &&
                        (alt.hasCurrencySymbol || alt.isExplicitLabel || alt.hasDecimal || (positiveCounts[kotlin.math.round(alt.amount * 100.0).toLong()] ?: 0) >= 2) &&
                        (!best.hasDecimal || alt.hasDecimal)
                }
                if (matchingClean != null) {
                    return matchingClean
                }
            }
        }

        return best
    }

    private fun buildScoredCandidate(
        rawToken: String,
        fullMatchText: String,
        matchStart: Int,
        matchEnd: Int,
        prevCurrencyEnd: Int,
        nextCurrencyStart: Int,
        line: String,
        prevLine: String,
        nextLine: String,
        lineIndex: Int,
        metadataStartIndex: Int,
        hasCurrencySymbol: Boolean,
        heightRatio: Float,
        topRatio: Float,
        observation: OcrLineObservation?
    ): ScoredAmountCandidate? {
        val integerPart = rawToken.substringBefore(".")
        // Reject 8+ digit integer numbers (UTRs, Txn IDs, Order IDs, Phone numbers, YYYYMMDD)
        if (!rawToken.contains(".") && integerPart.length >= 8) return null
        // Without explicit currency symbol, reject 7+ digit bare numbers or 6-digit pincode/ID-like tokens
        if (!hasCurrencySymbol && integerPart.length >= 7) return null

        val parsedRaw = rawToken.toDoubleOrNull() ?: return null
        if (parsedRaw <= 0.0 || parsedRaw >= 100_000_000.0) return null

        val immediatePrefix = line.substring(maxOf(0, matchStart - 16), matchStart)
        val suffixWindow = line.substring(matchEnd, minOf(line.length, matchEnd + 24))
        val (leadingContext, trailingContext) = extractScopedContexts(
            line = line,
            matchStart = matchStart,
            matchEnd = matchEnd,
            prevCurrencyEnd = prevCurrencyEnd,
            nextCurrencyStart = nextCurrencyStart
        )
        val localClause = "$leadingContext $trailingContext"

        // Reject if immediately prefixed/suffixed by ref / UTR / account / card / masked digits / helpline
        if (accountOrRefPrefixPattern.containsMatchIn(immediatePrefix)) return null
        if (!hasCurrencySymbol && (
                Regex("""(?i)(?:\b(?:ref|utr|id|txn|order|rrn|imps|neft|chq|cheque|ifsc|a/?c|ac|acct|account|card|ending|pin|pincode|call|dial|helpline|toll\s*free|otp|mpin|cvv|passcode)\b|\b(?:sms\s+(?:\w+\s+)*to|forward\s+to|report\s+(?:on|at|to))\b|••••|\*{1,}|[xX]{2,}|\.\.\.)\s*[:=\-#.*xX•]*\s*$""").containsMatchIn(immediatePrefix) ||
                Regex("""(?i)^\s*(?:new\s+messages?|messages?|unread|notifications?|items?|days?|hrs?|hours?|mins?|minutes?|secs?|seconds?|kb|mb|gb)\b""").containsMatchIn(suffixWindow)
            )
        ) {
            return null
        }

        val isStandaloneNumericLine = line.replace(Regex("""[₹$€£,\s.]|rs\.?|inr|/-"""), "") == integerPart + rawToken.substringAfter(".", "")
        val prevLower = prevLine.lowercase(Locale.ROOT)

        // Check if previous line is an ID / Account header for a bare number
        if (!hasCurrencySymbol && isStandaloneNumericLine) {
            val prevIsIdOrAccount = prevLower.contains("transaction id") || prevLower.contains("txn id") ||
                    prevLower.contains("utr") || prevLower.contains("ref") || prevLower.contains("order id") ||
                    prevLower.contains("debited from") || prevLower.contains("credited to") ||
                    prevLower.contains("ending") || prevLower.contains("a/c") || prevLower.contains("account") ||
                    prevLower.contains("upi id")
            if (prevIsIdOrAccount) return null
        }

        // Skip phone numbers or years without explicit currency
        if (!hasCurrencySymbol) {
            if (parsedRaw in 2020.0..2035.0 && !rawToken.contains(".")) {
                if (dateRegex.matcher(line).find() || isStandaloneNumericLine || prevLower.contains("date")) {
                    return null
                }
            }
            if (upiIdOrPhoneLinePattern.containsMatchIn(localClause) && integerPart.length >= 5) {
                return null
            }
            if (Regex("""(?i)\b(?:am|pm|hrs|ist)\b""").containsMatchIn(suffixWindow) && integerPart.length <= 4) {
                return null
            }
        }

        // Validate symbol-level geometry/confidence to catch phantom leading digits (e.g. ₹57 -> ₹857)
        val sanitizedAmount = sanitizeLeadingDigitWithOcrSymbols(
            rawToken = rawToken,
            parsedAmount = parsedRaw,
            observation = observation
        )

        var score = 0
        var isNegativeContext = false

        // 1. Currency symbol priority (₹/Rs/INR prioritized first)
        if (hasCurrencySymbol) {
            val isRupee = fullMatchText.contains("₹") ||
                    fullMatchText.contains("rs", ignoreCase = true) ||
                    fullMatchText.contains("inr", ignoreCase = true) ||
                    fullMatchText.contains("/-")
            score += if (isRupee) 135 else 120
        }

        // 2. Font size / visual prominence from ML Kit boundingBox
        if (observation != null && heightRatio > 0f) {
            score += when {
                heightRatio >= 2.2f -> 145
                heightRatio >= 1.6f -> 105
                heightRatio >= 1.25f -> 55
                heightRatio < 0.8f -> -30
                else -> 0
            }
        }

        // 3. Negative monetary contexts (scoped to this candidate's own leading text or unowned trailing text)
        val unownedTrailing = stripTrailingOwnedByFollowingNumber(trailingContext)
        val contextForNegative = buildString {
            append(leadingContext)
            if (unownedTrailing.isNotBlank()) {
                append(' ')
                append(unownedTrailing)
            }
            if (isStandaloneNumericLine && prevLine.isNotBlank()) {
                append(' ')
                append(prevLine)
            }
        }
        when {
            balanceContextPattern.containsMatchIn(contextForNegative) -> {
                score -= 240
                isNegativeContext = true
            }
            promoContextPattern.containsMatchIn(contextForNegative) -> {
                score -= 200
                isNegativeContext = true
            }
            secondaryFeeContextPattern.containsMatchIn(contextForNegative) -> {
                score -= 95
                isNegativeContext = true
            }
        }

        // 4. Positive semantic context
        val contextForPositive = if (isStandaloneNumericLine) "$leadingContext $unownedTrailing $prevLine $nextLine" else "$leadingContext $unownedTrailing"
        val isExplicitLabel = explicitAmountLabelPattern.containsMatchIn(contextForPositive)
        if (isExplicitLabel) score += 95
        if (paymentActionContextPattern.containsMatchIn(contextForPositive)) score += 75
        if (isStandaloneNumericLine) score += 45

        // 5. Formatting & positional signals
        val hasDecimal = rawToken.contains(".")
        if (hasDecimal) score += 20
        if (fullMatchText.contains(",")) score += 20

        if (lineIndex < metadataStartIndex) {
            score += 35
        } else if (!isExplicitLabel) {
            score -= 55
        }

        if (topRatio < 0.05f && !hasCurrencySymbol) {
            score -= 200
            isNegativeContext = true
        }

        return ScoredAmountCandidate(
            amount = sanitizedAmount,
            rawNumberToken = rawToken,
            score = score,
            lineIndex = lineIndex,
            hasCurrencySymbol = hasCurrencySymbol,
            isExplicitLabel = isExplicitLabel,
            isNegativeContext = isNegativeContext,
            hasDecimal = hasDecimal,
            observation = observation
        )
    }

    private fun extractScopedContexts(
        line: String,
        matchStart: Int,
        matchEnd: Int,
        prevCurrencyEnd: Int,
        nextCurrencyStart: Int
    ): Pair<String, String> {
        val separators = charArrayOf('.', ';', '|', '\n')
        var clauseStart = prevCurrencyEnd.coerceIn(0, matchStart)
        for (idx in (matchStart - 1) downTo clauseStart) {
            val ch = line[idx]
            val isSentenceDot = ch == '.' && !(idx > 0 && line[idx - 1].isDigit())
            val isNonNumericComma = ch == ',' && !(idx > 0 && idx + 1 < line.length && line[idx - 1].isDigit() && line[idx + 1].isDigit())
            if ((ch in separators && (ch != '.' || isSentenceDot)) || isNonNumericComma) {
                clauseStart = idx + 1
                break
            }
        }
        var clauseEnd = nextCurrencyStart.coerceIn(matchEnd, line.length)
        for (idx in matchEnd until clauseEnd) {
            val ch = line[idx]
            val isSentenceDot = ch == '.' && !(idx + 1 < line.length && line[idx + 1].isDigit())
            val isNonNumericComma = ch == ',' && !(idx > 0 && idx + 1 < line.length && line[idx - 1].isDigit() && line[idx + 1].isDigit())
            if ((ch in separators && (ch != '.' || isSentenceDot)) || isNonNumericComma) {
                clauseEnd = idx
                break
            }
        }
        return line.substring(clauseStart, matchStart) to line.substring(matchEnd, clauseEnd)
    }

    /**
     * If a trailing segment contains a negative label (like "Avl Bal") followed later by digits
     * (like "Avl Bal 12,450.00"), that label belongs to the upcoming balance number, not this candidate.
     */
    private fun stripTrailingOwnedByFollowingNumber(trailing: String): String {
        if (trailing.isBlank()) return ""
        val firstNegIdx = listOfNotNull(
            balanceContextPattern.find(trailing)?.range?.first,
            promoContextPattern.find(trailing)?.range?.first,
            secondaryFeeContextPattern.find(trailing)?.range?.first
        ).minOrNull() ?: return trailing
        val afterNeg = trailing.substring(firstNegIdx)
        return if (afterNeg.any(Char::isDigit)) {
            trailing.substring(0, firstNegIdx)
        } else {
            trailing
        }
    }

    /**
     * Checks ML Kit Symbol-level confidence and bounding-box geometry on multi-digit amounts (>= 3 integer digits)
     * to catch phantom leading digits caused by misreading the ₹ glyph or an adjacent icon (e.g. ₹57 -> ₹857).
     * Never alters legitimate 3+ digit amounts whose digits have consistent height, spacing, and confidence.
     */
    internal fun sanitizeLeadingDigitWithOcrSymbols(
        rawToken: String,
        parsedAmount: Double,
        observation: OcrLineObservation?
    ): Double {
        if (observation == null || observation.symbols.isEmpty()) return parsedAmount

        val integerDigits = rawToken.substringBefore(".")
        if (integerDigits.length < 3) return parsedAmount

        // Find contiguous symbol sequence matching integerDigits
        val digitSymbols = observation.symbols.filter { it.text.length == 1 && it.text[0].isDigit() }
        if (digitSymbols.size < integerDigits.length) return parsedAmount

        var matchedSymbols: List<OcrSymbolInfo>? = null
        for (start in 0..(digitSymbols.size - integerDigits.length)) {
            val slice = digitSymbols.subList(start, start + integerDigits.length)
            if (slice.joinToString("") { it.text } == integerDigits) {
                matchedSymbols = slice
                break
            }
        }
        if (matchedSymbols == null || matchedSymbols.size < 3) return parsedAmount

        val lead = matchedSymbols[0]
        val rest = matchedSymbols.drop(1)
        val restAvgHeight = rest.map { (it.bottom - it.top).coerceAtLeast(1) }.average().toFloat()
        val restAvgWidth = rest.map { (it.right - it.left).coerceAtLeast(1) }.average().toFloat()
        val restAvgTop = rest.map { it.top }.average().toFloat()
        val restAvgBottom = rest.map { it.bottom }.average().toFloat()
        val restAvgConf = rest.map { it.confidence }.filter { it > 0f }.let {
            if (it.isEmpty()) 1f else it.average().toFloat()
        }

        val leadHeight = (lead.bottom - lead.top).coerceAtLeast(1).toFloat()
        val leadWidth = (lead.right - lead.left).coerceAtLeast(1).toFloat()
        val gap01 = rest[0].left - lead.right
        val maxRestGap = if (rest.size >= 2) {
            (0 until rest.size - 1).maxOf { k -> rest[k + 1].left - rest[k].right }
        } else {
            0
        }

        val lowLeadConfidence = lead.confidence in 0.001f..0.72f && restAvgConf >= 0.85f
        val abnormalGap = rest.size >= 2 &&
                gap01 > maxOf(4, (restAvgWidth * 0.55f).toInt()) &&
                maxRestGap <= (restAvgWidth * 0.30f).toInt()
        val abnormalHeight = kotlin.math.abs(leadHeight - restAvgHeight) > restAvgHeight * 0.32f
        val abnormalVerticalOffset = kotlin.math.abs(lead.top - restAvgTop) > restAvgHeight * 0.25f &&
                kotlin.math.abs(lead.bottom - restAvgBottom) > restAvgHeight * 0.25f
        val abnormalWidth = leadWidth > restAvgWidth * 1.65f || leadWidth < restAvgWidth * 0.45f

        if (lowLeadConfidence || abnormalGap || abnormalHeight || abnormalVerticalOffset || abnormalWidth) {
            val stripped = rawToken.drop(1).toDoubleOrNull()
            if (stripped != null && stripped > 0.0) {
                return stripped
            }
        }
        return parsedAmount
    }

    private fun extractAmount(text: String): Double? {
        val cleanText = normalizeFinancialText(text).replace(Regex("""https?://\S+"""), " ")
        val lines = cleanText.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }

        // First try structured scoring across lines (handles currency symbol priority, balances, promos, IDs)
        selectBestAmountCandidate(lines, observations = null)?.let {
            if (!it.isNegativeContext) return it.amount
        }

        // Fallback: Action word pattern: e.g. "debited by 500.00", "spent 45.00", "paid 120.00"
        val actionMatcher = actionAmountRegex.matcher(cleanText)
        if (actionMatcher.find()) {
            val raw = actionMatcher.group(1)?.replace(",", "")?.trim()
            val parsed = raw?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
        }

        // Fallback for bank statement rows with standalone 2-decimal numbers (e.g. "1,499.00")
        val decimalMatcher = decimalRegex.matcher(cleanText)
        if (decimalMatcher.find()) {
            val raw = decimalMatcher.group(1)?.replace(",", "")?.trim()
            val parsed = raw?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
        }

        return null
    }

    private fun extractReceiptTotal(text: String): Double? {
        val totalPattern = Pattern.compile(
            """(?i)(?:total|grand total|amount due|net amount|subtotal|balance due|total paid)\s*[:=]?\s*(?:rs\.?|inr|₹|usd|""" + "\\$" + """|eur|€|gbp|£)?\s*([0-9,]+(?:\.[0-9]{1,2})?)"""
        )
        val matcher = totalPattern.matcher(text)
        var lastFound: Double? = null
        while (matcher.find()) {
            val raw = matcher.group(1)?.replace(",", "")?.trim()
            val parsed = raw?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0) {
                lastFound = parsed
            }
        }
        return lastFound
    }

    private fun extractReceiptMerchant(text: String): String? {
        val lines = text.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
        for (line in lines.take(4)) {
            val clean = line.replace(Regex("""[^A-Za-z0-9\s&.-]"""), "").trim()
            if (clean.length in 3..35 &&
                !clean.contains("invoice", ignoreCase = true) &&
                !clean.contains("receipt", ignoreCase = true) &&
                !clean.contains("welcome", ignoreCase = true) &&
                !clean.contains("tax", ignoreCase = true)
            ) {
                return clean
            }
        }
        return null
    }

    private fun extractMerchant(text: String): String? {
        val matcher = merchantRegex.matcher(text)
        if (matcher.find()) {
            val raw = matcher.group(1)?.trim()
            if (!raw.isNullOrBlank() && raw.length > 2) {
                return raw.replace(Regex("""(?i)\b(vpa|ref|upi|txn)\b"""), "").trim()
            }
        }
        return null
    }

    private fun sanitizeMerchantName(merchant: String): String {
        return merchant
            .replace(Regex("""(?i)^(?:paid to|payment to|transfer to|sent to|you paid to|you sent to|you paid|you sent|to)\s+"""), "")
            .replace(Regex("""(?i)\s+(?:on|using|via|successful|completed|for|with|[₹$€£]|rs\.?|inr|\.|ref|txn|utr).*$"""), "")
            .trim()
            .ifBlank { "Unidentified Vendor" }
    }

    private fun extractAccount(text: String): String? {
        val matcher = accountRegex.matcher(text)
        if (matcher.find()) {
            return matcher.group(1)?.trim()
        }
        return null
    }

    private fun extractDate(text: String): String? {
        val matcher = dateRegex.matcher(text)
        if (matcher.find()) {
            return matcher.group(1)?.trim()
        }
        return null
    }

    fun extractTime(text: String): String? {
        val cleanText = text.replace(Regex("""https?://\S+"""), " ")
        val time12Regex = Regex("""(?i)\b(1[0-2]|0?[1-9]):([0-5][0-9])(?::[0-5][0-9])?\s*([ap]m)\b""")
        val lines = cleanText.split("\n", "\r")

        // Prefer a 12-hour timestamp that appears on the same line as a date
        for (line in lines) {
            if (dateRegex.matcher(line).find()) {
                val match = time12Regex.find(line)
                if (match != null) {
                    return format12HourTime(
                        hour = match.groupValues[1].toInt(),
                        minute = match.groupValues[2].toInt(),
                        amPm = match.groupValues[3]
                    )
                }
            }
        }

        // Otherwise take the first 12-hour time with AM/PM
        time12Regex.find(cleanText)?.let { match ->
            return format12HourTime(
                hour = match.groupValues[1].toInt(),
                minute = match.groupValues[2].toInt(),
                amPm = match.groupValues[3]
            )
        }

        // 24-hour time with seconds (e.g. 14:35:10) or explicit context (at 14:35 / 14:35 hrs / IST)
        val time24WithSecRegex = Regex("""\b([01]?[0-9]|2[0-3]):([0-5][0-9]):[0-5][0-9]\b""")
        time24WithSecRegex.find(cleanText)?.let { match ->
            return format24HourTime(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }

        val time24ContextRegex = Regex("""(?i)(?:\bat\b|@|\btime\s*[:=]|\bhrs\b|\bist\b|\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\s+)\s*([01]?[0-9]|2[0-3]):([0-5][0-9])\b(?!\s*[ap]m)""")
        time24ContextRegex.find(cleanText)?.let { match ->
            return format24HourTime(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }

        val time24SuffixRegex = Regex("""(?i)\b([01]?[0-9]|2[0-3]):([0-5][0-9])\s*(?:hrs|ist)\b""")
        time24SuffixRegex.find(cleanText)?.let { match ->
            return format24HourTime(match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }

        return null
    }

    private fun format12HourTime(hour: Int, minute: Int, amPm: String): String {
        val h24 = when {
            amPm.equals("am", ignoreCase = true) && hour == 12 -> 0
            amPm.equals("pm", ignoreCase = true) && hour < 12 -> hour + 12
            else -> hour
        }
        return format24HourTime(h24, minute)
    }

    private fun format24HourTime(hour24: Int, minute: Int): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour24)
        cal.set(Calendar.MINUTE, minute)
        return SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
    }

    fun formatTime(timestampMillis: Long): String {
        return SimpleDateFormat("h:mm a", Locale.US).format(Date(timestampMillis))
    }

    fun getCurrentTimeFormatted(): String {
        return SimpleDateFormat("h:mm a", Locale.US).format(Date())
    }

    private fun sanitizeSender(sender: String): String {
        return sender.replace(Regex("""^[A-Za-z]{2}-"""), "").trim().ifBlank { "Bank Alert" }
    }

    private fun cleanLineDescription(line: String): String {
        val cleaned = line.replace(amountRegex.toRegex(), "")
            .replace(dateRegex.toRegex(), "")
            .replace(Regex("""[^A-Za-z0-9\s&.-]"""), " ")
            .trim()
        return cleaned.take(28).ifBlank { "Statement Item" }
    }

    private fun detectPaymentMethod(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("paytm") -> "UPI / QR"
            lower.contains("credit card") || lower.contains("visa") || lower.contains("mastercard") || lower.contains("amex") -> "Credit card"
            lower.contains("debit card") || lower.contains("card") || lower.contains("pos") || lower.contains("atm") -> "Debit card"
            lower.contains("netbanking") || lower.contains("neft") || lower.contains("imps") || lower.contains("wire") || lower.contains("transfer") -> "Bank transfer"
            lower.contains("cash") -> "Cash"
            else -> "Debit card"
        }
    }

    /**
     * Smart categorization using keyword dictionary and financial taxonomies.
     */
    fun categorize(merchant: String, context: String): Pair<ExpenseCategory, String> {
        val combined = "$merchant $context".lowercase(Locale.ROOT)

        return when {
            // Essentials: Groceries, Utilities, Healthcare, Transit, Housing
            combined.containsAny("grocery", "groceries", "supermarket", "mart", "target", "walmart", "costco", "kroger", "aldi", "whole foods", "dmart", "blinkit", "zepto", "bigbasket", "instamart") ->
                ExpenseCategory.ESSENTIALS to "Groceries"

            combined.containsAny("pharmacy", "medicine", "cvs", "walgreens", "hospital", "clinic", "doctor", "health", "dental", "apollo", "1mg", "pharmeasy") ->
                ExpenseCategory.ESSENTIALS to "Healthcare"

            combined.containsAny("electricity", "water", "utility", "electric", "power", "energy", "bill", "broadband", "wifi", "internet", "verizon", "at&t", "airtel", "jio", "vi", "recharge") ->
                ExpenseCategory.ESSENTIALS to "Utilities"

            combined.containsAny("rent", "pg", "mortgage", "housing", "landlord", "maintenance") ->
                ExpenseCategory.ESSENTIALS to "Rent"

            combined.containsAny("fuel", "petrol", "diesel", "gas", "shell", "chevron", "bp", "exxon", "metro", "transit", "subway", "train", "hpcl", "iocl", "bpcl", "toll", "fastag") ->
                ExpenseCategory.ESSENTIALS to "Transportation"

            // Desires: Dining, Entertainment, Shopping, Travel, Streaming
            combined.containsAny("starbucks", "cafe", "coffee", "restaurant", "diner", "bistro", "bakery", "mcdonald", "kfc", "burger", "pizza", "domino", "chipotle", "subway", "bar", "pub", "food", "swiggy", "zomato", "chai") ->
                ExpenseCategory.DESIRES to "Dining Out"

            combined.containsAny("netflix", "spotify", "hulu", "disney", "prime video", "youtube", "cinema", "movie", "amc", "theatre", "ticket", "bookmyshow", "pvr", "inox") ->
                ExpenseCategory.DESIRES to "Entertainment"

            combined.containsAny("zara", "h&m", "nike", "adidas", "amazon", "flipkart", "clothing", "apparel", "shoes", "fashion", "mall", "boutique", "myntra") ->
                ExpenseCategory.DESIRES to "Shopping"

            combined.containsAny("uber", "lyft", "grab", "airline", "flight", "hotel", "airbnb", "booking", "expedia", "resort", "vacation", "trip", "ola", "rapido", "makemytrip", "indigo") ->
                ExpenseCategory.DESIRES to "Travel"

            combined.containsAny("steam", "playstation", "xbox", "nintendo", "gaming", "game") ->
                ExpenseCategory.DESIRES to "Hobbies"

            // Investments: Stocks, Crypto, Mutual Funds, Savings
            combined.containsAny("zerodha", "groww", "robinhood", "fidelity", "vanguard", "schwab", "etrade", "stock", "equity", "share", "angelone", "upstox") ->
                ExpenseCategory.INVESTMENTS to "Stocks"

            combined.containsAny("crypto", "bitcoin", "ethereum", "binance", "coinbase", "wazirx", "kraken", "coindcx") ->
                ExpenseCategory.INVESTMENTS to "Crypto"

            combined.containsAny("mutual fund", "sip", "fixed deposit", "fd", "bonds", "treasury", "deposit", "gold") ->
                ExpenseCategory.INVESTMENTS to "Funds"

            // Miscellaneous: Transfers, Subscriptions, General
            else -> ExpenseCategory.MISCELLANEOUS to "General"
        }
    }

    private fun String.containsAny(vararg words: String): Boolean {
        return words.any { this.contains(it) }
    }

    /**
     * Checks if the extracted transaction duplicates any existing expense in AppDataRepository.
     */
    fun validateAndCheckDuplicate(transaction: ExtractedTransaction) {
        val existingExpenses = AppDataRepository.expenses

        val duplicate = existingExpenses.find { existing ->
            val sameAmount = kotlin.math.abs(existing.amount - transaction.amount) < 0.01
            val sameMerchant = existing.merchant.isNotBlank() && transaction.merchant.isNotBlank() &&
                    (existing.merchant.contains(transaction.merchant, ignoreCase = true) || transaction.merchant.contains(existing.merchant, ignoreCase = true))
            val sameDate = existing.date.equals(transaction.date, ignoreCase = true)

            sameAmount && (sameMerchant || sameDate)
        }

        if (duplicate != null) {
            transaction.isDuplicate = true
            val duplicateAmount = CurrencyFormatter.formatAmount(
                amount = duplicate.amount,
                currencySymbol = AppDataRepository.currencySymbol,
                currencyCode = AppDataRepository.currencyCode
            )
            transaction.duplicateReason = "Potential duplicate of existing expense ($duplicateAmount on ${duplicate.date})"
            transaction.isSelected = false // Default to unselected so user reviews carefully
        } else {
            transaction.isDuplicate = false
            transaction.duplicateReason = null
        }
    }

    fun getTodayFormatted(): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
    }

    private val dateFormats = listOf(
        "MMM d, yyyy",
        "MMM dd, yyyy",
        "MMMM d, yyyy",
        "dd/MM/yyyy",
        "dd-MM-yyyy",
        "yyyy-MM-dd",
        "d MMM yyyy",
        "dd MMM yyyy",
        "d MMM, yyyy",
        "dd MMM, yyyy",
        "dd/MM/yy",
        "dd-MM-yy",
        "MMM d",
        "d MMM"
    )

    fun parseDate(dateStr: String): Date? {
        val trimmed = dateStr.trim()
        for (pattern in dateFormats) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.isLenient = true
                val parsed = format.parse(trimmed)
                if (parsed != null) {
                    // If year was not part of pattern, set to current year
                    if (!pattern.contains("yy")) {
                        val cal = Calendar.getInstance()
                        val currentYear = cal.get(Calendar.YEAR)
                        cal.time = parsed
                        cal.set(Calendar.YEAR, currentYear)
                        return cal.time
                    }
                    return parsed
                }
            } catch (_: Exception) {}
        }
        return null
    }

    fun isSameDay(d1: Date, d2: Date): Boolean {
        val cal1 = Calendar.getInstance().apply { time = d1 }
        val cal2 = Calendar.getInstance().apply { time = d2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameMonthAndYear(date: Date, targetMonthZeroIndexed: Int, targetYear: Int): Boolean {
        val cal = Calendar.getInstance().apply { time = date }
        return cal.get(Calendar.YEAR) == targetYear &&
                cal.get(Calendar.MONTH) == targetMonthZeroIndexed
    }

    fun isWithinPastDays(date: Date, days: Int): Boolean {
        val now = System.currentTimeMillis()
        val diffMs = now - date.time
        val daysMs = days.toLong() * 24 * 60 * 60 * 1000
        return diffMs in -86400000L..daysMs // allow future timezone jitter up to 1 day
    }
}
