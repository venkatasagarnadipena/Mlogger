package com.example.mlogger.data

import java.util.UUID

enum class ExtractionSource(val displayName: String) {
    SMS("SMS Alert"),
    PDF_STATEMENT("PDF Statement"),
    IMAGE_RECEIPT("Receipt / Screenshot"),
    MANUAL("Manual Entry")
}

enum class TransactionType(val displayName: String) {
    DEBIT("Debit / Expense"),
    CREDIT("Credit / Income")
}

data class ExtractedTransaction(
    val id: String = UUID.randomUUID().toString(),
    var date: String,
    var amount: Double,
    var merchant: String,
    var note: String = "",
    var type: TransactionType = TransactionType.DEBIT,
    var category: ExpenseCategory = ExpenseCategory.MISCELLANEOUS,
    var subcategory: String = "General",
    var paymentMethod: String = "Debit card",
    val source: ExtractionSource = ExtractionSource.SMS,
    val rawText: String = "",
    val accountOrCard: String? = null,
    var isDuplicate: Boolean = false,
    var duplicateReason: String? = null,
    var isSelected: Boolean = true,
    var isVerified: Boolean = false,
    var isNotificationSent: Boolean = false,
    var notificationTimestamp: Long = 0L,
    var timestamp: String = "",
    var billingCycle: BillingCycle = BillingCycle.ONE_TIME,
    var coverageDays: Int = 1,
    var validUntil: String = ""
) {
    fun toExpenseItem(planId: String = ""): ExpenseItem {
        return ExpenseItem(
            id = id,
            category = category,
            subcategory = subcategory,
            amount = amount,
            date = date,
            merchant = "",
            note = note.ifBlank { "Imported via ${source.displayName}" },
            paymentMethod = paymentMethod,
            planId = planId,
            timestamp = timestamp,
            billingCycle = billingCycle,
            coverageDays = coverageDays,
            validUntil = validUntil
        )
    }
}
