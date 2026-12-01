package com.example.mlogger

import com.example.mlogger.data.SecureCryptoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureCryptoHelperTest {

    @Test
    fun testBackupPasswordEncryptionAndDecryptionRoundTrip() {
        val sampleJson = """{"app":"MLogger","version":1,"expenses":[{"id":"1","amount":250.5}]}"""
        val encrypted = SecureCryptoHelper.encryptBackupWithPassword(sampleJson, "MyStrongPass!2026")

        assertTrue(SecureCryptoHelper.isEncryptedBackupEnvelope(encrypted))
        assertFalse(encrypted.contains("250.5"))

        val decrypted = SecureCryptoHelper.decryptBackupWithPassword(encrypted, "MyStrongPass!2026")
        assertTrue(decrypted.isSuccess)
        assertEquals(sampleJson, decrypted.getOrNull())
    }

    @Test
    fun testBackupDecryptionFailsWithWrongPassword() {
        val sampleJson = """{"app":"MLogger","version":1,"expenses":[]}"""
        val encrypted = SecureCryptoHelper.encryptBackupWithPassword(sampleJson, "correct-pass")

        val wrong = SecureCryptoHelper.decryptBackupWithPassword(encrypted, "wrong-pass")
        assertTrue(wrong.isFailure)
    }

    @Test
    fun testPlaintextLegacyFieldDecryptsGracefully() {
        assertEquals("Groceries", SecureCryptoHelper.decryptField("Groceries"))
        assertEquals("", SecureCryptoHelper.decryptField(""))
    }

    @Test
    fun testScrubSensitiveRawTextRedactsOtpAndPin() {
        val sms = "Your OTP: 482910 for Rs.500 txn at Starbucks. Do not share PIN 1234."
        val scrubbed = SecureCryptoHelper.scrubSensitiveRawText(sms)
        assertFalse(scrubbed.contains("482910"))
        assertFalse(scrubbed.contains("1234"))
        assertTrue(scrubbed.contains("Rs.500"))
    }
}
