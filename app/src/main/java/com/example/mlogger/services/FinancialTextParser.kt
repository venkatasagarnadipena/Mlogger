package com.example.mlogger.services

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

object FinancialTextParser {

    // Supports ₹ (INR), Rs, INR, $, USD, EUR, €, GBP, £, CAD, AUD, SGD, AED
    // Requires word boundary or symbol prefix and suffix boundary so numbers like 767 in "Ref 767" are not matched as amounts
    private val amountRegex = Pattern.compile(
        """(?i)(?:(?:\b(?:rs\.?|inr|usd|cad|aud|sgd|aed)\b|[₹$€£])\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\b|\b([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\s*(?:\b(?:rs\.?|inr|usd|cad|aud|sgd|aed)\b|[₹$€£]|/-))"""
    )

    private val actionAmountRegex = Pattern.compile(
        """(?i)\b(?:debited|credited|spent|paid|withdrawn|charged|deducted|received|transfer|transferred|amount|amt|total)\s*(?:of|for|by|with|:)?\s*(?:rs\.?|inr|₹|usd|""" + "\\$" + """|eur|€|gbp|£)?\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\b"""
    )

    private val decimalRegex = Pattern.compile(
        """\b([0-9]{1,3}(?:,[0-9]{3})*\.[0-9]{2})\b"""
    )

    private val debitKeywords = listOf(
        "debited", "spent", "paid", "withdrawn", "dr", "purchase", "sent to",
        "charged", "payment of", "deducted", "transfer to", "transferred to", "txn of",
        "transaction of", "used at", "sent", "auto-debit", "mandate", "pos txn", "card txn",
        "swiped", "bill paid", "order placed"
    )

    private val creditKeywords = listOf(
        "credited", "received", "refund", "cashback", "cr", "deposited",
        "salary", "interest", "added to", "reversed", "received from", "deposit of",
        "payment received", "money added"
    )

    private val merchantRegex = Pattern.compile(
        """(?i)(?:at|to|towards|vpa|paid to|info|for|merchant)\s+([A-Za-z0-9&._\s-]{2,40}?)(?:(?:on\s+\d|\.|\s+ref|\s+avl|\s+balance|\s+thru|\s+via|\s+card|\s+a\/c|\s+upi\/)|$)"""
    )

    private val accountRegex = Pattern.compile(
        """(?i)(?:a/c|acct|card|ending|account)\s*(?:no\.?)?\s*([xX*]*[0-9]{3,4})"""
    )

    private val dateRegex = Pattern.compile(
        """(?i)\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s*\d{0,4}|\d{4}[/-]\d{1,2}[/-]\d{1,2})\b"""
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
     * Parses an individual SMS message into an ExtractedTransaction if it represents a financial event.
     */
    fun parseSms(sender: String, body: String, timestampMillis: Long? = null): ExtractedTransaction? {
        val lower = body.lowercase(Locale.ROOT)

        // Only reject pure authentication/verification code messages without financial movement
        val isAuthOtpOnly = (lower.contains("is your otp") ||
                lower.contains("one time password") ||
                lower.contains("verification code is") ||
                lower.contains("secret code") ||
                lower.contains("login code") ||
                lower.contains("otp to login") ||
                lower.contains("use code") ||
                lower.contains("otp to verify")) &&
                !lower.contains("debited") && !lower.contains("credited") && !lower.contains("spent") && !lower.contains("withdrawn") && !lower.contains("paid")

        if (isAuthOtpOnly) return null

        // Try PhonePe / Google Pay / UPI specific parsing first for highest accuracy
        val upiParsed = parsePhonePeOrGooglePay(body, ExtractionSource.SMS)
        if (upiParsed != null) {
            if (timestampMillis != null && upiParsed.date == getTodayFormatted()) {
                val formatted = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMillis))
                return upiParsed.copy(date = formatted)
            }
            return upiParsed
        }

        val isDebit = debitKeywords.any { lower.contains(it) }
        val isCredit = creditKeywords.any { lower.contains(it) }

        if (!isDebit && !isCredit && !lower.contains("txn") && !lower.contains("transact") && !lower.contains("a/c") && !lower.contains("acct")) {
            return null
        }

        val amount = extractAmount(body) ?: return null
        if (amount <= 0.0) return null

        val type = if (isCredit && !isDebit) TransactionType.CREDIT else TransactionType.DEBIT
        val merchant = extractMerchant(body) ?: sanitizeSender(sender)
        val date = extractDate(body) ?: (if (timestampMillis != null) SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(timestampMillis)) else getTodayFormatted())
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
            accountOrCard = account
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
                accountOrCard = pa ?: (if (!tr.isNullOrBlank()) "Ref: $tr" else null)
            )
            validateAndCheckDuplicate(tx)
            return tx
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * Parses PhonePe, Google Pay, and UPI shared text or OCR receipts.
     * Extracts exact amount (₹/INR), merchant/payee, date, reference/UTR/Txn ID, type, and sets payment method to UPI / QR.
     */
    fun parsePhonePeOrGooglePay(text: String, source: ExtractionSource): ExtractedTransaction? {
        val normalized = text
            .replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace('\u2007', ' ')
            .replace(Regex("""(?i)([₹\?]|rs\.?|inr)\s*\n+\s*([0-9])"""), "$1 $2")
            .replace(Regex("""(?i)(?:^|[\s\n])\?(\s*[0-9,]+(?:\.[0-9]{1,2})?)"""), " ₹$1")
            .replace(Regex("""(?i)(?:^|[\s\n])R(?:e|s)?\.?\s*([0-9,]+(?:\.[0-9]{1,2})?)"""), " ₹$1")

        if (normalized.contains("upi://pay", ignoreCase = true)) {
            val upiUriResult = parseUpiUri(normalized, source)
            if (upiUriResult != null) return upiUriResult
        }

        val lower = normalized.lowercase(Locale.ROOT)
        val isUpiOrPaymentApp = lower.contains("phonepe") ||
                lower.contains("google pay") ||
                lower.contains("gpay") ||
                lower.contains("paytm") ||
                lower.contains("upi") ||
                lower.contains("utr") ||
                lower.contains("paid to") ||
                lower.contains("payment to") ||
                lower.contains("transfer to") ||
                lower.contains("banking name") ||
                lower.contains("debited from") ||
                lower.contains("transaction successful") ||
                lower.contains("payment successful") ||
                lower.contains("successful") ||
                lower.contains("transaction id") ||
                lower.contains("txn id") ||
                lower.contains("money sent") ||
                lower.contains("completed") ||
                lower.contains("₹") ||
                lower.contains("inr") ||
                lower.contains("rs.") ||
                source == ExtractionSource.IMAGE_RECEIPT

        if (!isUpiOrPaymentApp) return null

        val lines = normalized.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }

        val amount = extractUpiReceiptAmount(lines) ?: extractAmount(normalized) ?: return null
        if (amount <= 0.0) return null

        val isCredit = lower.contains("received") || lower.contains("refund") || lower.contains("cashback") || lower.contains("credited")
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
                        lineLower == "sent to" || lineLower == "sent to:"

                if (isHeader && i + 1 < lines.size) {
                    val candidate = lines[i + 1].replace(Regex("""[^A-Za-z0-9\s&.-]"""), "").trim()
                    if (candidate.length in 2..45 &&
                        !candidate.contains("successful", ignoreCase = true) &&
                        !candidate.contains("transaction", ignoreCase = true) &&
                        !candidate.matches(Regex("""^[0-9,.]+$"""))
                    ) {
                        merchant = candidate
                        break
                    }
                }

                if ((lineLower.startsWith("paid to") || lineLower.startsWith("payment to") || lineLower.startsWith("transfer to") || lineLower.startsWith("to:") || lineLower.startsWith("to ")) && lines[i].length > 3) {
                    val candidate = if (lineLower.startsWith("to:")) lines[i].substringAfter("to:").trim()
                    else if (lineLower.startsWith("to ")) lines[i].substringAfter("to ").trim()
                    else lines[i].substringAfter("to", "").replace(":", "").trim()

                    if (candidate.length in 2..45 && !candidate.matches(Regex("""^[0-9,.]+$"""))) {
                        merchant = candidate
                        break
                    }
                }

                if (lineLower.contains("banking name") || lineLower.contains("merchant name") || lineLower.contains("payee name")) {
                    val candidate = lines[i].substringAfter(":", "").trim()
                    if (candidate.length in 2..45) {
                        merchant = candidate
                        break
                    }
                }
            }
        }

        // Check top lines of receipt for merchant name
        if (merchant.isNullOrBlank()) {
            for (line in lines.take(4)) {
                val clean = line.replace(Regex("""[^A-Za-z0-9\s&.-]"""), "").trim()
                val l = clean.lowercase(Locale.ROOT)
                if (clean.length in 3..40 &&
                    !l.contains("successful") &&
                    !l.contains("completed") &&
                    !l.contains("transaction") &&
                    !l.contains("phonepe") &&
                    !l.contains("gpay") &&
                    !l.contains("google") &&
                    !l.contains("payment") &&
                    !clean.matches(Regex("""^[0-9,.]+$"""))
                ) {
                    merchant = clean
                    break
                }
            }
        }

        if (merchant.isNullOrBlank()) {
            merchant = extractMerchant(normalized) ?: if (lower.contains("phonepe")) "PhonePe Payee" else "UPI Merchant"
        }

        merchant = sanitizeMerchantName(merchant)

        val date = extractDate(normalized) ?: getTodayFormatted()

        var account = extractAccount(normalized)
        if (account.isNullOrBlank()) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.ROOT)
                if (l.contains("debited from") || l.contains("from")) {
                    for (j in i..minOf(i + 3, lines.size - 1)) {
                        val numMatcher = Pattern.compile("""[xX*•]*([0-9]{3,4})""").matcher(lines[j])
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
                if ((l == "transaction id" || l == "txn id" || l == "utr" || l == "upi transaction id" || l == "google transaction id" || l == "utr no") && i + 1 < lines.size) {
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

        val appLabel = when {
            lower.contains("phonepe") -> "PhonePe"
            lower.contains("google pay") || lower.contains("gpay") -> "Google Pay"
            else -> "UPI"
        }

        val noteText = if (!refId.isNullOrBlank()) "$appLabel Ref: $refId" else "$appLabel Transaction"

        val tx = ExtractedTransaction(
            date = date,
            amount = amount,
            merchant = merchant,
            note = noteText,
            type = type,
            category = category,
            subcategory = subcategory,
            paymentMethod = "UPI / QR",
            source = source,
            rawText = normalized.take(300),
            accountOrCard = if (!refId.isNullOrBlank()) "UTR: $refId" else account
        )

        validateAndCheckDuplicate(tx)
        return tx
    }

    /**
     * Parses bulk raw text from PDF statements, OCR-scanned receipts, or shared text into candidate transactions.
     */
    fun extractTransactionsFromText(text: String, source: ExtractionSource): List<ExtractedTransaction> {
        val normalized = text
            .replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace('\u2007', ' ')

        // First check if this is a single PhonePe / Google Pay / UPI receipt or shared text
        val upiSingle = parsePhonePeOrGooglePay(normalized, source)
        if (upiSingle != null && !text.contains("--- PAGE ")) {
            return listOf(upiSingle)
        }

        val lines = normalized.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
        val results = mutableListOf<ExtractedTransaction>()

        for (line in lines) {
            val lower = line.lowercase(Locale.ROOT)
            if (lower.contains("total balance") || lower.contains("opening balance") || lower.contains("closing balance") ||
                lower.contains("page ") || lower.contains("statement period") || lower.contains("account summary") ||
                lower.contains("statement of account") || lower.contains("ifsc:") || lower.contains("branch:") ||
                (lower.contains("date") && lower.contains("description") && lower.contains("balance"))
            ) {
                continue
            }

            val amount = extractAmount(line) ?: continue
            if (amount <= 0.0) continue

            val date = extractDate(line) ?: getTodayFormatted()
            val isCredit = lower.contains("cr") || creditKeywords.any { lower.contains(it) } || line.contains("+")
            val type = if (isCredit) TransactionType.CREDIT else TransactionType.DEBIT
            val merchant = sanitizeMerchantName(extractMerchant(line) ?: cleanLineDescription(line))
            val (category, subcategory) = categorize(merchant, line)
            val paymentMethod = detectPaymentMethod(line)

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
                rawText = line
            )

            validateAndCheckDuplicate(tx)
            results.add(tx)
        }

        // If no multi-line statement transactions found, parse as a single receipt/invoice
        if (results.isEmpty()) {
            val amount = extractReceiptTotal(normalized) ?: extractAmount(normalized)
            if (amount != null && amount > 0.0) {
                val date = extractDate(normalized) ?: getTodayFormatted()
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
                    rawText = normalized.take(200)
                )
                validateAndCheckDuplicate(singleTx)
                results.add(singleTx)
            }
        }

        return results
    }

    /**
     * Specifically extracts the transaction amount from UPI screenshots/receipts.
     * Partitions the receipt into the payment detail block (top) vs the bank/card/debit block (bottom).
     * Prevents masked account numbers (e.g. "•••• 601" or "XXXX1234"), reference numbers,
     * and status bar clocks (e.g. "6:01") from being misidentified as the amount.
     */
    fun extractUpiReceiptAmount(lines: List<String>): Double? {
        // Step 1: Detect where the account / debited from section begins.
        // In receipts, the payment amount is ALWAYS displayed in the top/middle section (near Paid to / Successful).
        // Account numbers and bank cards are ALWAYS located at or after "Debited from", "From", "A/c", etc.
        // Only split if more than 1 line so single-line shares are not pruned
        var accountSectionIndex = lines.size
        if (lines.size > 1) {
            for (i in lines.indices) {
                val l = lines[i].lowercase(Locale.ROOT)
                val isAccountHeader = l.contains("debited from") || l.contains("credited to") ||
                        l.contains("paid using") || l.contains("payment method") ||
                        l.startsWith("from:") || l.startsWith("from ") || l.contains("to account") ||
                        l.contains("ending in") || l.contains("••••") || l.contains("****") ||
                        l.contains("xxxx")
                if (isAccountHeader) {
                    accountSectionIndex = i
                    break
                }
            }
        }

        val candidateLines = if (accountSectionIndex > 0) lines.subList(0, accountSectionIndex) else lines

        // Step 2: Look for an explicit currency amount (e.g. ₹35, Rs 35, INR 35) in candidate lines
        for (line in candidateLines) {
            val cleanUrlLine = line.replace(Regex("""https?://\S+"""), "")
            // Skip times (e.g. "6:01 PM", "10:30")
            if (cleanUrlLine.contains(":") && (cleanUrlLine.contains("am", ignoreCase = true) || cleanUrlLine.contains("pm", ignoreCase = true) || cleanUrlLine.matches(Regex(""".*\b\d{1,2}:\d{2}\b.*""")))) {
                continue
            }
            val matcher = amountRegex.matcher(cleanUrlLine)
            if (matcher.find()) {
                val str1 = matcher.group(1)
                val str2 = matcher.group(2)
                val raw = (str1 ?: str2)?.replace(",", "")?.replace("/-", "")?.trim()
                val parsed = raw?.toDoubleOrNull()
                if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) {
                    val matchStart = matcher.start()
                    val prefix = cleanUrlLine.substring(maxOf(0, matchStart - 15), matchStart).lowercase(Locale.ROOT)
                    val isRef = prefix.contains("ref") || prefix.contains("utr") || prefix.contains("id") || prefix.contains("txn")
                    if (!isRef) {
                        return parsed
                    }
                }
            }
        }

        // Step 3: Look for standalone amount line in candidate lines (e.g. "67", "35" or "35.00" on its own line)
        for (i in candidateLines.indices) {
            val line = candidateLines[i].trim()
            val l = line.lowercase(Locale.ROOT)

            // Exclude status bar, times, battery, dates, IDs
            if (line.contains(":") || line.contains("%") || l.contains("pm") || l.contains("am")) continue
            if (l.contains("ref") || l.contains("utr") || l.contains("id") || l.contains("txn") || l.contains("oct") || l.contains("nov")) continue
            if (line.contains("••••") || line.contains("****") || line.contains("xxxx", ignoreCase = true)) continue

            val clean = line.replace("₹", "").replace("Rs.", "").replace("Rs", "").replace("INR", "").trim()
            if (clean.matches(Regex("""^[0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?$""")) || clean.matches(Regex("""^[0-9]+(?:\.[0-9]{1,2})?$"""))) {
                val parsed = clean.replace(",", "").toDoubleOrNull()
                val isYear = parsed != null && parsed >= 2020.0 && parsed <= 2035.0

                if (parsed != null && parsed > 0.0 && !isYear && clean.length in 1..8) {
                    return parsed
                }
            }
        }

        return null
    }

    private fun extractAmount(text: String): Double? {
        val cleanText = text.replace(Regex("""https?://\S+"""), "")
        val lines = cleanText.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }

        // Priority 1: Check lines explicitly labeled as Amount / Total / Paid (e.g. "Amount: ₹67.00", "Total Paid: 340")
        for (line in lines) {
            val l = line.lowercase(Locale.ROOT)
            val isExplicitAmountLine = l.startsWith("amount") || l.startsWith("amt") ||
                    l.startsWith("total paid") || l.startsWith("paid amount") ||
                    l.startsWith("transaction amount") || l.startsWith("txn amount") ||
                    l.startsWith("debited amount") || l.startsWith("credited amount") ||
                    l.contains("total amount") || l.contains("amount paid")

            if (isExplicitAmountLine) {
                val lineMatcher = amountRegex.matcher(line)
                if (lineMatcher.find()) {
                    val str1 = lineMatcher.group(1)
                    val str2 = lineMatcher.group(2)
                    val raw = (str1 ?: str2)?.replace(",", "")?.replace("/-", "")?.trim()
                    val parsed = raw?.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
                }
                val decMatcher = decimalRegex.matcher(line)
                if (decMatcher.find()) {
                    val parsed = decMatcher.group(1)?.replace(",", "")?.trim()?.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
                }
            }
        }

        // Priority 2: Standard Currency symbol pattern: e.g. "₹340", "₹ 1,500.00", "Rs 500", "INR 1,200.00", "$45.20", "500/-"
        val matcher = amountRegex.matcher(cleanText)
        while (matcher.find()) {
            val str1 = matcher.group(1)
            val str2 = matcher.group(2)
            val raw = (str1 ?: str2)?.replace(",", "")?.replace("/-", "")?.trim()
            val parsed = raw?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) {
                val matchStart = matcher.start()
                val prefix = cleanText.substring(maxOf(0, matchStart - 15), matchStart).lowercase(Locale.ROOT)
                val isAccountOrRef = prefix.contains("ref") || prefix.contains("utr") || prefix.contains("id") ||
                        prefix.contains("txn") || prefix.contains("a/c") || prefix.contains("ending") ||
                        prefix.contains("card") || prefix.contains("••••") || prefix.contains("****") ||
                        prefix.contains("xxxx")
                if (!isAccountOrRef) {
                    return parsed
                }
            }
        }

        // Priority 3: Action word pattern: e.g. "debited by 500.00", "spent 45.00", "paid 120.00"
        val actionMatcher = actionAmountRegex.matcher(cleanText)
        if (actionMatcher.find()) {
            val raw = actionMatcher.group(1)?.replace(",", "")?.trim()
            val parsed = raw?.toDoubleOrNull()
            if (parsed != null && parsed > 0.0 && parsed < 100_000_000.0) return parsed
        }

        // Priority 4: Standalone line number in receipts (e.g. "67", "340" or "1500" on its own line)
        for (i in lines.indices) {
            val line = lines[i]
            val prevLine = if (i > 0) lines[i - 1].lowercase(Locale.ROOT) else ""
            val nextLine = if (i + 1 < lines.size) lines[i + 1].lowercase(Locale.ROOT) else ""

            if (line.contains("%") || line.contains(":") || line.contains("••••") || line.contains("****")) continue

            val cleanLine = line.replace("₹", "")
                .replace("Rs.", "")
                .replace("Rs", "")
                .replace("INR", "")
                .replace("$", "")
                .trim()

            if (cleanLine.matches(Regex("""^[0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?$""")) || cleanLine.matches(Regex("""^[0-9]+(?:\.[0-9]{1,2})?$"""))) {
                val parsed = cleanLine.replace(",", "").toDoubleOrNull()
                val isYear = parsed != null && parsed >= 2020.0 && parsed <= 2035.0
                val isTime = cleanLine.length == 4 && (prevLine.contains("am") || prevLine.contains("pm") || nextLine.contains("am") || nextLine.contains("pm"))
                val isRefContext = prevLine.contains("ref") || prevLine.contains("utr") || prevLine.contains("id") || prevLine.contains("txn") ||
                        nextLine.contains("ref") || nextLine.contains("utr") || nextLine.contains("id") || nextLine.contains("txn") ||
                        prevLine.contains("debited from") || prevLine.contains("ending") || prevLine.contains("a/c")

                if (parsed != null && parsed > 0.0 && !isYear && !isTime && !isRefContext && cleanLine.length in 1..8) {
                    return parsed
                }
            }
        }

        // Priority 5: Fallback for bank statement rows with standalone 2-decimal numbers (e.g. "1,499.00")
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
            transaction.duplicateReason = "Potential duplicate of existing expense ($${String.format(Locale.US, "%.2f", duplicate.amount)} on ${duplicate.date})"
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
