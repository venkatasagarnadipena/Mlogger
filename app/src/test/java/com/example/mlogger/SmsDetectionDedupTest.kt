package com.example.mlogger

import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.ExpenseCategory
import com.example.mlogger.data.ExpenseItem
import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.TransactionType
import com.example.mlogger.services.FinancialTextParser
import com.example.mlogger.services.TransactionNotificationListenerService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

class SmsDetectionDedupTest {

    @Before
    fun setUp() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
        AppDataRepository.clearPendingTransactionsForTest()
    }

    @After
    fun tearDown() {
        AppDataRepository.plans.clear()
        AppDataRepository.expenses.clear()
        AppDataRepository.investments.clear()
        AppDataRepository.clearPendingTransactionsForTest()
    }

    @Test
    fun testSmsReceiverAndNotificationListenerDoNotCreateDuplicatePendingEntries() {
        val rawSmsBody = "A/c XX1234 debited by Rs.500.00 on 01-Dec-26 to Swiggy UPI/433512345678. Avl Bal Rs.12,000.00"
        val tsSms = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 14, 15, 0)
        }.timeInMillis

        val smsTx = FinancialTextParser.parseSms("HDFCBK", rawSmsBody, tsSms)
        assertNotNull(smsTx)

        // Same SMS re-posted by HyperOS bundled Messaging notification 15 seconds later
        val notifBody = "2 new messages: HDFC Bank: $rawSmsBody"
        val tsNotif = tsSms + 15_000L
        val notifTx = FinancialTextParser.parseSms("2 new messages", notifBody, tsNotif)
        assertNotNull(notifTx)

        assertTrue("First detection should be staged", AppDataRepository.addPendingExtractedTransaction(smsTx!!))
        assertFalse("Second detection from notification listener must be deduplicated", AppDataRepository.addPendingExtractedTransaction(notifTx!!))
        assertEquals("Only 1 pending transaction should exist", 1, AppDataRepository.pendingExtractedTransactions.size)
    }

    @Test
    fun testTwoDistinctTransactionsWithSameAmountDifferentUtrAreBothKept() {
        val ts = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 14, 15, 0)
        }.timeInMillis

        val sms1 = "A/c XX1234 debited by Rs.67.00 on 01-Dec-26 to Chai Point. UTR: 433500000001"
        val sms2 = "A/c XX1234 debited by Rs.67.00 on 01-Dec-26 to Chai Point. UTR: 433500000002"

        val tx1 = FinancialTextParser.parseSms("HDFCBK", sms1, ts)!!
        val tx2 = FinancialTextParser.parseSms("HDFCBK", sms2, ts)!!

        assertTrue(AppDataRepository.addPendingExtractedTransaction(tx1))
        assertTrue("Distinct UTR must not be swallowed as duplicate", AppDataRepository.addPendingExtractedTransaction(tx2))
        assertEquals(2, AppDataRepository.pendingExtractedTransactions.size)
    }

    @Test
    fun testAlreadyRecordedExpenseIsSkippedForAutoNotification() {
        val sms = "A/c XX1234 debited by Rs.340.00 on 01-Dec-26 to Swiggy. UTR: 433599887766"
        val ts = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 19, 30, 0)
        }.timeInMillis

        val parsed = FinancialTextParser.parseSms("HDFCBK", sms, ts)!!
        assertFalse(AppDataRepository.isAlreadyRecordedAutoTransaction(parsed))

        AppDataRepository.expenses.add(
            ExpenseItem(
                id = "exp-existing",
                category = ExpenseCategory.ESSENTIALS,
                subcategory = parsed.subcategory,
                amount = 340.0,
                date = parsed.date,
                note = "UTR: 433599887766",
                timestamp = parsed.timestamp
            )
        )

        assertTrue(
            "Replayed notification for an already-approved transaction should be skipped",
            AppDataRepository.isAlreadyRecordedAutoTransaction(parsed)
        )
    }

    @Test
    fun testNotificationCandidateNormalizationCollapsesBundledPrefixes() {
        val a = TransactionNotificationListenerService.normalizeCandidateKey(
            "HDFC Bank: A/c XX1234 debited by Rs.500.00 to Swiggy"
        )
        val b = TransactionNotificationListenerService.normalizeCandidateKey(
            "2 new messages: HDFC Bank: A/c XX1234 debited by INR 500.00 to Swiggy"
        )
        val c = TransactionNotificationListenerService.normalizeCandidateKey(
            "A/c XX1234 debited by ₹500.00 to Swiggy"
        )
        assertEquals(a, b)
        assertEquals(b, c)
    }

    @Test
    fun testBatchAddDeduplicatesWithinSameBatch() {
        val tx1 = FinancialTextParser.parseSms(
            "HDFCBK",
            "A/c XX1234 debited by Rs.150.00 on 01-Dec-26 to Uber. Ref 1122334455"
        )!!
        val tx2 = tx1.copy(id = "different-id-same-raw", source = ExtractionSource.SMS, type = TransactionType.DEBIT)

        val added = AppDataRepository.addPendingExtractedTransactions(listOf(tx1, tx2))
        assertEquals(1, added.size)
        assertEquals(1, AppDataRepository.pendingExtractedTransactions.size)
    }

    @Test
    fun testApprovePendingTransactionByIdIsAtomicAndIdempotent() {
        val tx = FinancialTextParser.parseSms(
            "HDFCBK",
            "A/c XX1234 debited by Rs.220.00 on 01-Dec-26 to Zomato. UTR: 433577665544"
        )!!
        assertTrue(AppDataRepository.addPendingExtractedTransaction(tx))
        assertEquals(1, AppDataRepository.pendingExtractedTransactions.size)

        val approved = AppDataRepository.approvePendingTransactionById(tx.id)
        assertNotNull("First approval should succeed", approved)
        assertEquals(220.0, approved!!.amount, 0.001)
        assertEquals(0, AppDataRepository.pendingExtractedTransactions.size)
        assertEquals(1, AppDataRepository.expenses.size)

        val secondAttempt = AppDataRepository.approvePendingTransactionById(tx.id)
        assertEquals(null, secondAttempt)
        assertEquals("Second tap must not duplicate expense", 1, AppDataRepository.expenses.size)
    }

    @Test
    fun testRemovePendingExtractedTransactionReturnsAccurateStatus() {
        val tx = FinancialTextParser.parseSms(
            "HDFCBK",
            "A/c XX1234 debited by Rs.99.00 on 01-Dec-26 to Swiggy. UTR: 433500112233"
        )!!
        assertTrue(AppDataRepository.addPendingExtractedTransaction(tx))

        assertTrue(AppDataRepository.removePendingExtractedTransaction(tx.id))
        assertEquals(0, AppDataRepository.pendingExtractedTransactions.size)
        assertFalse(AppDataRepository.removePendingExtractedTransaction(tx.id))
    }
}
