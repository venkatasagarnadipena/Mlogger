package com.example.mlogger

import com.example.mlogger.data.ExtractionSource
import com.example.mlogger.data.TransactionType
import com.example.mlogger.services.FinancialTextParser
import com.example.mlogger.services.OcrLineObservation
import com.example.mlogger.services.OcrSymbolInfo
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

    @Test
    fun testGooglePayWithAmountPrecedingPayee() {
        val gpay = """
            Paid
            ₹150
            To Ramesh Store
            ramesh@okaxis
            Completed
            UPI transaction ID: 433501234567
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(gpay, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse GPay with amount preceding payee", tx)
        assertEquals(150.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh", ignoreCase = true))
    }

    @Test
    fun testAmountWithoutRupeeSymbolAdjacentToPaid() {
        val text = """
            Payment Successful
            350.00
            To Ramesh Store
            Completed
            UTR: 433599887766
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse amount without rupee symbol when adjacent to payment keywords", tx)
        assertEquals(350.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh", ignoreCase = true))
    }

    @Test
    fun testScreenshotWithStatusBarBatteryPercentage() {
        val text = """
            10:45
            98%
            PhonePe
            Transaction Successful
            Paid to
            Sagar Nadipena
            ₹500
            Debited from
            State Bank of India - 1234
            UTR: 433501234567
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse PhonePe with status bar percentage", tx)
        assertEquals(500.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Sagar", ignoreCase = true))
    }

    @Test
    fun testAmount35WithAccountEndingIn601() {
        // User's exact reported case: actual amount is 35, but bank account is 601 (e.g. •••• 601)
        val text = """
            PhonePe
            Transaction Successful
            Paid to
            Sharma Tea Stall
            35
            06:01 PM on 30 Nov 2026
            Transaction ID
            T2611301801201234567890
            Debited from
            State Bank of India •••• 601
            UTR: 433501234567
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse transaction", tx)
        assertEquals(35.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Sharma", ignoreCase = true))
        assertTrue(tx.accountOrCard?.contains("T2611301801201234567890") == true)
    }

    @Test
    fun testGooglePayAmount35WithMaskedAccount601() {
        val text = """
            6:01 PM
            Google Pay
            Paid
            ₹35
            To Ramesh Store
            Completed
            UPI transaction ID: 433501234567
            From: State Bank of India (...601)
            Google transaction ID: CICAgODV_4eLHQ
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse Google Pay with 35", tx)
        assertEquals(35.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh", ignoreCase = true))
    }

    @Test
    fun testPaytmAmount35WithAccount601() {
        val text = """
            Paytm
            Payment Successful
            35.00
            To: Sagar Store
            UPI Ref No: 432112345678
            From: A/c 601
            24 Nov 2024, 01:30 PM
        """.trimIndent()
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse Paytm with 35.00", tx)
        assertEquals(35.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Sagar", ignoreCase = true))
    }

    @Test
    fun testAmount67WithTxnIdAndUrlContaining767() {
        // Case: User transaction of 67 contains a URL or Txn ID containing 767
        val text = "Paid ₹67 to Tea Stall using PhonePe. Txn ID: T241112767890. Check details at https://phon.pe/m/76712345"
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse PhonePe shared text with amount 67", tx)
        assertEquals(67.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Tea Stall", ignoreCase = true))
    }

    @Test
    fun testAmount67WherePayeePrecedesAmount() {
        val text = "Paid to Ramesh Store ₹67 via Google Pay"
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse GPay where payee precedes amount", tx)
        assertEquals(67.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh Store", ignoreCase = true))
    }

    @Test
    fun testAmount67WithSentTo() {
        val text = "Sent ₹67 to Ramesh using GPay"
        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse 'Sent ₹67 to Ramesh'", tx)
        assertEquals(67.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Ramesh", ignoreCase = true))
    }

    @Test
    fun testRawUpiPayUri() {
        val uri = "upi://pay?pa=merchant@upi&pn=Tea%20Stall&am=67&cu=INR"
        val tx = FinancialTextParser.parseUpiUri(uri, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse upi://pay URI", tx)
        assertEquals(67.0, tx!!.amount, 0.001)
        assertEquals("Tea Stall", tx.merchant)
    }

    @Test
    fun testSingleLinePaidToWithBatteryLevelOnReceipt() {
        val receiptLines = listOf(
            "67",
            "Payment Successful",
            "Paid to Sagar Store",
            "Txn: 76789"
        )
        val amount = FinancialTextParser.extractUpiReceiptAmount(receiptLines)
        assertEquals(67.0, amount ?: 0.0, 0.001)
    }

    @Test
    fun testNotificationRejectsPromosRemindersAndChatSummaries() {
        val promo = "PhonePe: Win cashback up to ₹500 on your next payment!"
        val billReminder = "Paytm: Your electricity bill of ₹1,240 is due on 5 Dec. Pay now to avoid late fee."
        val loanOffer = "CRED: Pre-approved loan offer of ₹50,000! Apply now."
        val chatSummary = "WhatsApp: You received 2 new messages"
        val substringOrder = "Android: Your order 250 is ready at store"
        val downloadComplete = "System: Backup completed 14.50 MB"

        assertNull("Promo should be ignored", FinancialTextParser.parseNotification("PhonePe", promo, isPaymentApp = true))
        assertNull("Bill reminder should be ignored", FinancialTextParser.parseNotification("Paytm", billReminder, isPaymentApp = true))
        assertNull("Loan offer should be ignored", FinancialTextParser.parseNotification("CRED", loanOffer, isPaymentApp = true))
        assertNull("Chat unread summary should be ignored", FinancialTextParser.parseNotification("WhatsApp", chatSummary, isPaymentApp = false))
        assertNull("Substring 'dr' in Android/order should be ignored", FinancialTextParser.parseNotification("Android", substringOrder, isPaymentApp = false))
        assertNull("Completed download should be ignored", FinancialTextParser.parseNotification("System", downloadComplete, isPaymentApp = false))
    }

    @Test
    fun testNotificationAcceptsGenuineUpiAndBankAlerts() {
        val gpayAlert = "Google Pay: Paid ₹67 to Tea Stall"
        val bankSmsAlert = "HDFC Bank: A/c XX1234 debited by Rs. 340.00 to Swiggy on 01-Dec-26"

        val tx1 = FinancialTextParser.parseNotification("Google Pay", gpayAlert, isPaymentApp = true)
        assertNotNull("Genuine GPay notification should parse", tx1)
        assertEquals(67.0, tx1!!.amount, 0.001)

        val tx2 = FinancialTextParser.parseNotification("HDFC Bank", bankSmsAlert, isPaymentApp = false)
        assertNotNull("Genuine bank SMS notification should parse", tx2)
        assertEquals(340.0, tx2!!.amount, 0.001)
    }

    @Test
    fun testNotificationAcceptsCompactIndianBankAndRechargeAlerts() {
        val compactRs = "HDFCBK: Rs500 debited from A/c **1234 to VPA tea@okicici on 01-12-26"
        val rechargePaid = "Airtel: Paid ₹299 for Jio recharge for 9876543210. Ref 433512345678"
        val paymentOf = "ICICI: Payment of Rs.1,250.00 to Amazon Pay completed"

        val tx1 = FinancialTextParser.parseNotification("HDFCBK", compactRs, isPaymentApp = false)
        assertNotNull("Compact Rs500 SMS notification should parse", tx1)
        assertEquals(500.0, tx1!!.amount, 0.001)

        val tx2 = FinancialTextParser.parseNotification("PhonePe", rechargePaid, isPaymentApp = true)
        assertNotNull("Paid recharge alert should not be rejected as promo", tx2)
        assertEquals(299.0, tx2!!.amount, 0.001)

        val tx3 = FinancialTextParser.parseNotification("ICICI", paymentOf, isPaymentApp = false)
        assertNotNull("Payment of Rs. alert should parse", tx3)
        assertEquals(1250.0, tx3!!.amount, 0.001)
    }

    @Test
    fun testUnfilteredSmsParsingSkipsPromoFilter() {
        val text = "HDFCBK: Paid ₹299 for recharge now and win cashback up to ₹50"
        val tx = FinancialTextParser.parseSms("HDFCBK", text, skipPromoFilter = true)
        assertNotNull("Unfiltered mode should parse transaction even if promo keywords appear", tx)
        assertEquals(299.0, tx!!.amount, 0.001)
    }

    @Test
    fun testHyperOsBundledNotificationHeaderParsesConfirmedTransaction() {
        val text = "2 new messages: HDFC Bank: A/c XX1234 debited by Rs.500.00 to Swiggy on 01-Dec-26"
        val tx = FinancialTextParser.parseSms("2 new messages", text)
        assertNotNull("HyperOS bundled notification with confirmed debit should parse", tx)
        assertEquals(500.0, tx!!.amount, 0.001)
    }

    @Test
    fun testSmartImportToExpenseItemUsesSubcategoryNaming() {
        val sms = "Dear SBI User, your A/c ending 1234 is debited by Rs.1,500.00 on 25-Nov-24 to Swiggy UPI/432198765432."
        val tx = FinancialTextParser.parseSms("SBI", sms)
        assertNotNull(tx)
        val expense = tx!!.toExpenseItem(planId = "plan-1")
        assertEquals("", expense.merchant)
        assertEquals(tx.subcategory, expense.subcategory)
        assertTrue("Timestamp should be mapped", expense.timestamp.isNotBlank())
    }

    @Test
    fun testTimestampMappedFromReceiptAndSms() {
        val gpayText = """
            Google Pay
            Payment to
            Starbucks Coffee
            ₹67
            Completed
            Oct 24, 2024, 4:15 PM
            UPI transaction ID: 433412345678
        """.trimIndent()
        val gpayTx = FinancialTextParser.parsePhonePeOrGooglePay(gpayText, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(gpayTx)
        assertEquals("4:15 PM", gpayTx!!.timestamp)

        val sms24h = "HDFCBK: Rs 500.00 debited from A/c **1234 on 01-12-26 at 14:35 to Swiggy"
        val smsTx = FinancialTextParser.parseSms("HDFCBK", sms24h)
        assertNotNull(smsTx)
        assertEquals("2:35 PM", smsTx!!.timestamp)

        val smsFallbackMillis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 1, 9, 5, 0)
        }.timeInMillis
        val smsNoTime = "Dear SBI User, A/c ending 1234 is debited by Rs.200.00 on 01-Dec-26 to Chai Point"
        val fallbackTx = FinancialTextParser.parseSms("SBI", smsNoTime, smsFallbackMillis)
        assertNotNull(fallbackTx)
        assertEquals("9:05 AM", fallbackTx!!.timestamp)
        assertEquals("9:05 AM", fallbackTx.toExpenseItem().timestamp)
    }

    @Test
    fun testClutteredPaytmScreenshotIgnoresPromosBalancesAndIds() {
        val clutteredPaytm = """
            10:45 5G 98%
            Paytm
            Paid Successfully
            ₹57
            To: Chai Point
            UPI ID: 9876543210@paytm
            08:16 PM, 01 Dec 2026
            Order ID: 20261201889911
            UPI Ref No: 433512345678
            Wallet Balance: ₹2,450.00
            Convenience Fee: ₹2.00
            Win up to ₹1000 Cashback on next scan
            Refer & Earn ₹500
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(clutteredPaytm, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse cluttered Paytm screenshot", tx)
        assertEquals(57.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Chai Point", ignoreCase = true))
        assertEquals("8:16 PM", tx.timestamp)
    }

    @Test
    fun testClutteredPhonePeRowLayoutPicksPayeeAndAmountNotUpiId() {
        val phonePeCluttered = """
            Transaction Successful
            08:16 PM on 01 Dec 2026
            Paid to
            Chai Point ₹57
            chaipoint@ybl
            Transfer Details
            Transaction ID
            T2612012016201234567890
            Debited from
            XXXXXX1234 ₹57
            UTR: 433512345678
            Available Balance
            ₹14,200.50
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(phonePeCluttered, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull("Should parse cluttered PhonePe details", tx)
        assertEquals(57.0, tx!!.amount, 0.001)
        assertTrue(tx.merchant.contains("Chai Point", ignoreCase = true))
    }

    @Test
    fun testIndianLakhCommaFormatting() {
        val text = """
            Google Pay
            Paid to
            Apex Electronics
            ₹1,25,000.00
            Completed
            UPI transaction ID: 433512345678
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(text, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(tx)
        assertEquals(125000.0, tx!!.amount, 0.001)
    }

    @Test
    fun testCrossValidationFixesExtraLeadingDigitCorruption857To57() {
        val corruptedWithDetail = """
            PhonePe
            Transaction Successful
            ₹857
            Paid to Chai Point
            Amount: ₹57.00
            UTR: 433512345678
        """.trimIndent()

        val tx = FinancialTextParser.parsePhonePeOrGooglePay(corruptedWithDetail, ExtractionSource.IMAGE_RECEIPT)
        assertNotNull(tx)
        assertEquals(57.0, tx!!.amount, 0.001)
    }

    @Test
    fun testSymbolAnomalyFixesMisreadRupeeGlyphAs857To57WhilePreservingReal857() {
        // Case A: Leading '8' has low OCR confidence & abnormal height/gap (misread ₹/icon next to 57)
        val corruptedSymbols = listOf(
            OcrSymbolInfo("8", left = 100, top = 310, right = 134, bottom = 368, confidence = 0.52f),
            OcrSymbolInfo("5", left = 160, top = 300, right = 200, bottom = 390, confidence = 0.96f),
            OcrSymbolInfo("7", left = 206, top = 300, right = 246, bottom = 390, confidence = 0.97f)
        )
        val corruptedObs = listOf(
            OcrLineObservation("PhonePe", left = 40, top = 120, right = 200, bottom = 152, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Paid to Chai Point", left = 40, top = 210, right = 420, bottom = 242, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("₹857", left = 70, top = 300, right = 246, bottom = 390, confidence = 0.78f, imageWidth = 1080, imageHeight = 2400, symbols = corruptedSymbols),
            OcrLineObservation("Win up to ₹500 cashback", left = 40, top = 900, right = 600, bottom = 930, imageWidth = 1080, imageHeight = 2400)
        )

        val fixed = FinancialTextParser.extractTransactionsFromOcrObservations(corruptedObs, "")
        assertEquals(1, fixed.size)
        assertEquals(57.0, fixed.first().amount, 0.001)

        // Case B: Legitimate ₹857 with uniform digit sizes, tight spacing, and high confidence
        val validSymbols = listOf(
            OcrSymbolInfo("₹", left = 60, top = 305, right = 95, bottom = 390, confidence = 0.94f),
            OcrSymbolInfo("8", left = 102, top = 300, right = 142, bottom = 390, confidence = 0.96f),
            OcrSymbolInfo("5", left = 148, top = 300, right = 188, bottom = 390, confidence = 0.97f),
            OcrSymbolInfo("7", left = 194, top = 300, right = 234, bottom = 390, confidence = 0.98f)
        )
        val validObs = listOf(
            OcrLineObservation("PhonePe", left = 40, top = 120, right = 200, bottom = 152, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Paid to Chai Point", left = 40, top = 210, right = 420, bottom = 242, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("₹857", left = 60, top = 300, right = 234, bottom = 390, confidence = 0.96f, imageWidth = 1080, imageHeight = 2400, symbols = validSymbols)
        )

        val valid = FinancialTextParser.extractTransactionsFromOcrObservations(validObs, "")
        assertEquals(1, valid.size)
        assertEquals(857.0, valid.first().amount, 0.001)
    }

    @Test
    fun testSpatialRowReconstructionMergesSplitCurrencyAndPrioritizesHeroFontHeight() {
        // Shuffled ML Kit block order: promo block came first in raw list, and "₹" + "57" are separate blocks on the same row
        val shuffledObs = listOf(
            OcrLineObservation("10:45", left = 30, top = 20, right = 110, bottom = 50, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("98%", left = 960, top = 20, right = 1050, bottom = 50, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Get ₹500 cashback on next bill", left = 60, top = 1400, right = 780, bottom = 1432, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Available Balance ₹12,500.00", left = 60, top = 1150, right = 680, bottom = 1182, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("57", left = 135, top = 360, right = 230, bottom = 455, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("₹", left = 80, top = 370, right = 120, bottom = 445, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Paid to", left = 80, top = 250, right = 240, bottom = 282, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Sharma General Store", left = 80, top = 295, right = 540, bottom = 330, imageWidth = 1080, imageHeight = 2400),
            OcrLineObservation("Google Pay", left = 80, top = 160, right = 320, bottom = 195, imageWidth = 1080, imageHeight = 2400)
        )

        val result = FinancialTextParser.extractTransactionsFromOcrObservations(shuffledObs, "")
        assertEquals(1, result.size)
        assertEquals(57.0, result.first().amount, 0.001)
        assertTrue(result.first().merchant.contains("Sharma", ignoreCase = true))
    }

    @Test
    fun testPdfStatementPhonePeMultiColumnTableReconstruction() {
        // Simulates ML Kit column-block observations from a PhonePe PDF statement page
        val pageObs = listOf(
            // Header row (y = 140..170)
            OcrLineObservation("Date", left = 40, top = 140, right = 180, bottom = 170),
            OcrLineObservation("Transaction Details", left = 240, top = 140, right = 600, bottom = 170),
            OcrLineObservation("Type", left = 660, top = 140, right = 760, bottom = 170),
            OcrLineObservation("Amount", left = 820, top = 140, right = 960, bottom = 170),

            // Row 1 (y = 210..240) + continuation row (y = 250..275)
            OcrLineObservation("Dec 01, 2026", left = 40, top = 210, right = 200, bottom = 240),
            OcrLineObservation("Paid to Chai Point", left = 240, top = 210, right = 540, bottom = 240),
            OcrLineObservation("DEBIT", left = 660, top = 210, right = 750, bottom = 240),
            OcrLineObservation("₹57", left = 840, top = 210, right = 920, bottom = 240),
            OcrLineObservation("08:16 PM", left = 40, top = 250, right = 180, bottom = 275),
            OcrLineObservation("UTR No: 433512345678", left = 240, top = 250, right = 560, bottom = 275),

            // Row 2 (y = 320..350) + continuation row (y = 360..385)
            OcrLineObservation("Nov 30, 2026", left = 40, top = 320, right = 200, bottom = 350),
            OcrLineObservation("Received from Rahul", left = 240, top = 320, right = 560, bottom = 350),
            OcrLineObservation("CREDIT", left = 660, top = 320, right = 760, bottom = 350),
            OcrLineObservation("₹500", left = 840, top = 320, right = 930, bottom = 350),
            OcrLineObservation("02:15 PM", left = 40, top = 360, right = 180, bottom = 385)
        )

        val txs = FinancialTextParser.extractTransactionsFromPdfObservations(listOf(pageObs), "")
        assertEquals("Should extract 2 PhonePe PDF rows", 2, txs.size)

        assertEquals(57.0, txs[0].amount, 0.001)
        assertEquals(TransactionType.DEBIT, txs[0].type)
        assertEquals("Dec 01, 2026", txs[0].date)
        assertEquals("8:16 PM", txs[0].timestamp)
        assertTrue(txs[0].merchant.contains("Chai Point", ignoreCase = true))

        assertEquals(500.0, txs[1].amount, 0.001)
        assertEquals(TransactionType.CREDIT, txs[1].type)
        assertEquals("Nov 30, 2026", txs[1].date)
        assertEquals("2:15 PM", txs[1].timestamp)
        assertTrue(txs[1].merchant.contains("Rahul", ignoreCase = true))
    }

    @Test
    fun testPdfBankStatementIgnoresClosingBalanceAndMapsDebitCreditColumns() {
        val page1 = listOf(
            // Summary line above table
            OcrLineObservation("Opening Balance: 20,000.00", left = 40, top = 80, right = 450, bottom = 110),
            // Header row
            OcrLineObservation("Date", left = 40, top = 140, right = 150, bottom = 170),
            OcrLineObservation("Narration", left = 180, top = 140, right = 480, bottom = 170),
            OcrLineObservation("Withdrawal", left = 520, top = 140, right = 680, bottom = 170),
            OcrLineObservation("Deposit", left = 710, top = 140, right = 840, bottom = 170),
            OcrLineObservation("Closing Balance", left = 870, top = 140, right = 1080, bottom = 170),

            // Debit row
            OcrLineObservation("01/12/2026", left = 40, top = 210, right = 160, bottom = 240),
            OcrLineObservation("UPI-SWIGGY-ORDER", left = 180, top = 210, right = 460, bottom = 240),
            OcrLineObservation("340.00", left = 540, top = 210, right = 650, bottom = 240),
            OcrLineObservation("19,660.00", left = 900, top = 210, right = 1050, bottom = 240),

            // Credit row
            OcrLineObservation("02/12/2026", left = 40, top = 270, right = 160, bottom = 300),
            OcrLineObservation("NEFT SALARY", left = 180, top = 270, right = 440, bottom = 300),
            OcrLineObservation("45,000.00", left = 720, top = 270, right = 840, bottom = 300),
            OcrLineObservation("64,660.00", left = 900, top = 270, right = 1050, bottom = 300)
        )

        val txs = FinancialTextParser.extractTransactionsFromPdfObservations(listOf(page1), "")
        assertEquals("Should extract 2 bank rows and ignore Opening/Closing Balance", 2, txs.size)

        assertEquals(340.0, txs[0].amount, 0.001)
        assertEquals(TransactionType.DEBIT, txs[0].type)
        assertTrue(txs[0].merchant.contains("SWIGGY", ignoreCase = true))

        assertEquals(45000.0, txs[1].amount, 0.001)
        assertEquals(TransactionType.CREDIT, txs[1].type)
        assertTrue(txs[1].merchant.contains("SALARY", ignoreCase = true))
    }

    @Test
    fun testPlainTextStatementAvoidsBalanceAndExtractsLeftmostAmount() {
        val statementText = """
            --- PAGE 1 ---
            Opening Balance: Rs. 20,000.00
            01/12/2026 UPI Paid to Chai Point 57.00 19,943.00
            08:16 PM | UTR: 433512345678
            02/12/2026 Refund from Amazon +250.00 20,193.00
            Closing Balance: Rs. 20,193.00
        """.trimIndent()

        val txs = FinancialTextParser.extractTransactionsFromText(statementText, ExtractionSource.PDF_STATEMENT)
        assertEquals(2, txs.size)
        assertEquals(57.0, txs[0].amount, 0.001)
        assertEquals(TransactionType.DEBIT, txs[0].type)
        assertEquals("8:16 PM", txs[0].timestamp)
        assertEquals(250.0, txs[1].amount, 0.001)
        assertEquals(TransactionType.CREDIT, txs[1].type)
    }

    @Test
    fun testSingleLineSmsWithAvlBalDoesNotPickBalanceAsAmount() {
        val sms1 = "A/c XX1234 debited by Rs.500 on 01-12-26 to Swiggy Avl Bal Rs.12,450.00"
        val tx1 = FinancialTextParser.parseSms("HDFCBK", sms1)
        assertNotNull("Should parse single-line SMS without periods", tx1)
        assertEquals(500.0, tx1!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, tx1.type)

        val sms2 = "Acct *4321 debited for Rs:750.00 at Zomato on 01-Dec-26. AvlBal:Rs.18,000.00"
        val tx2 = FinancialTextParser.parseSms("AXISBK", sms2)
        assertNotNull("Should parse Rs:750.00 and ignore AvlBal:Rs.18,000.00", tx2)
        assertEquals(750.0, tx2!!.amount, 0.001)

        val sms3 = "AC X9988 debited by INR 250.00 on 01-Dec-26. Total Avail.bal INR 9,850.50. Call 18002094321 if not done by you"
        val tx3 = FinancialTextParser.parseSms("KOTAKB", sms3)
        assertNotNull("Should ignore Total Avail.bal and helpline 1800 number", tx3)
        assertEquals(250.0, tx3!!.amount, 0.001)

        val sms4 = "Credit Card XX4321 spent Rs 1,299.00 at Amazon. Avl Lmt Rs 48,701.00. SMS BLOCK to 567676"
        val tx4 = FinancialTextParser.parseSms("SBICRD", sms4)
        assertNotNull("Should ignore Avl Lmt and SMS shortcode", tx4)
        assertEquals(1299.0, tx4!!.amount, 0.001)
        assertEquals("Credit card", tx4.paymentMethod)
    }

    @Test
    fun testMixedDebitAndCreditKeywordsInBankSmsResolvesCorrectDirection() {
        val iciciSms = "ICICI Bank Acct XX123 debited for Rs 500.00 on 01-Dec-26; SWIGGY credited. UPI:433512345678"
        val tx1 = FinancialTextParser.parseSms("ICICIB", iciciSms)
        assertNotNull("Should parse ICICI dual-verb SMS", tx1)
        assertEquals(500.0, tx1!!.amount, 0.001)
        assertEquals(TransactionType.DEBIT, tx1.type)

        val creditSms = "Your A/c XX5678 is credited with INR 2,500.00 on 01-12-26 via NEFT. Clear Bal INR 25,000.00"
        val tx2 = FinancialTextParser.parseSms("SBIINB", creditSms)
        assertNotNull("Should parse NEFT credit SMS and ignore Clear Bal", tx2)
        assertEquals(2500.0, tx2!!.amount, 0.001)
        assertEquals(TransactionType.CREDIT, tx2.type)
        assertEquals("Bank transfer", tx2.paymentMethod)
    }

    @Test
    fun testOtpSmsWithTransactionAmountIsRejectedWhileCompletedDebitIsAccepted() {
        val otpSms = "123456 is your OTP for txn of INR 500.00 at Amazon. Do not share with anyone."
        assertNull("Pending OTP SMS must not be logged as expense", FinancialTextParser.parseSms("HDFCBK", otpSms))

        val completedSms = "Dear Customer, A/c XX1234 is debited by INR 500.00 at Amazon on 01-12-26. Ref 433512345678"
        val tx = FinancialTextParser.parseSms("HDFCBK", completedSms)
        assertNotNull("Completed debit SMS must be accepted", tx)
        assertEquals(500.0, tx!!.amount, 0.001)
    }
}
