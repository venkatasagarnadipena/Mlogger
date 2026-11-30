package com.example.mlogger

import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.services.FinancialTextParser
import org.junit.Assert.*
import org.junit.Test

class FinancialTextParserTest {

    @Test
    fun testGooglePayScreenshotText() {
        val gpayText = """
            Google Pay
            Payment to
            Starbucks Coffee
            ₹67
            Completed
            Oct 24, 2024, 4:15 PM
            UPI transaction ID: 433412345678
            To: starbucks@okhdfcbank
            From: State Bank of India (...1234)
            Google transaction ID: CICAgODV_4eLHQ
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(gpayText, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse Google Pay screenshot", tx)
        assertEquals(67.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Starbucks", ignoreCase = true))
    }

    @Test
    fun testPhonePeScreenshotText() {
        val phonePeText = """
            PhonePe
            Transaction Successful
            Paid to
            Sharma General Store
            ₹340.50
            02:15 PM on 12 Nov 2024
            Transaction ID
            T2411121415201234567890
            Debited from
            XXXX1234
            UTR: 431712345678
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(phonePeText, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse PhonePe screenshot", tx)
        assertEquals(340.50, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Sharma", ignoreCase = true))
    }

    @Test
    fun testAmountNotCorruptedByRefNumber() {
        // Case: actual transaction is 67, but text contains Ref 767 or similar
        val text = """
            Paid to Chai Point
            ₹67
            Ref: 76712345
            UPI Txn ID: 987654321
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(tx)
        assertEquals(67.0, tx!!.amount, 0.001)
    }

    @Test
    fun testBankSmsDebit() {
        val sms = "Dear SBI User, your A/c ending 1234 is debited by Rs.1,500.00 on 25-Nov-24 to Swiggy UPI/432198765432. Avl Bal: Rs.12,345.00"
        val tx = FinancialTextParser.parseSms("SBI", sms)
        assertNotNull("Should parse bank SMS", tx)
        assertEquals(1500.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Swiggy", ignoreCase = true))
    }

    @Test
    fun testAmountWithRefPrefixDoesNotCorrupt() {
        val text = """
            Payment of ₹67 to Tea Stall
            Ref 76789012
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(tx)
        assertEquals(67.0, tx!!.amount, 0.001)
    }

    @Test
    fun testPaytmScreenshot() {
        val paytmText = """
            Paytm Payments Bank
            Payment Successful
            ₹120
            To: Ramesh Store
            UPI Ref No: 432112345678
            From: A/c 5678
            24 Nov 2024, 01:30 PM
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(paytmText, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(tx)
        assertEquals(120.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh", ignoreCase = true))
    }
}
