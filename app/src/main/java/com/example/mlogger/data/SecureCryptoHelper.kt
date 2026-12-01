package com.example.mlogger.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore encryption (AES-256-GCM) for sensitive local fields
 * and password-based PBKDF2 + AES-256-GCM encryption for exported backup files.
 * Uses only built-in Android/JDK crypto APIs (0 KB APK overhead).
 */
object SecureCryptoHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "mlogger_master_aes_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val ENC_PREFIX = "enc:v1:"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    private const val BACKUP_KDF = "PBKDF2WithHmacSHA256"
    private const val BACKUP_ITERATIONS = 120_000
    private const val BACKUP_SALT_BYTES = 16
    private const val BACKUP_KEY_BITS = 256

    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedKey: SecretKey? = null

    private fun getOrCreateMasterKey(): SecretKey? {
        cachedKey?.let { return it }
        return synchronized(this) {
            cachedKey?.let { return it }
            try {
                val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
                keyStore.load(null)
                val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
                if (existing != null) {
                    cachedKey = existing
                    return existing
                }

                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                val generated = keyGen.generateKey()
                cachedKey = generated
                generated
            } catch (_: Throwable) {
                null
            }
        }
    }

    /**
     * Encrypts a sensitive non-blank string with Android Keystore AES-256-GCM.
     * Blank strings remain blank; if Keystore is unavailable (e.g., JVM test), returns plaintext unchanged.
     */
    fun encryptField(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        if (plaintext.startsWith(ENC_PREFIX)) return plaintext
        val key = getOrCreateMasterKey() ?: return plaintext
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            ENC_PREFIX + base64Encode(combined)
        } catch (_: Throwable) {
            plaintext
        }
    }

    /**
     * Decrypts a field encrypted with [encryptField].
     * Legacy plaintext values without the prefix are returned as-is.
     */
    fun decryptField(stored: String): String {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(ENC_PREFIX)) return stored
        val key = getOrCreateMasterKey() ?: return ""
        return try {
            val payload = base64Decode(stored.removePrefix(ENC_PREFIX)) ?: return ""
            if (payload.size <= GCM_IV_LENGTH) return ""
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH)
            val cipherBytes = payload.copyOfRange(GCM_IV_LENGTH, payload.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    fun encryptNullableField(plaintext: String?): String? {
        return plaintext?.let { encryptField(it) }
    }

    fun decryptNullableField(stored: String?): String? {
        return stored?.let { decryptField(it) }
    }

    /**
     * Scrubs sensitive tokens (OTP/CVV/PIN) from raw SMS/OCR text and bounds length before storage.
     */
    fun scrubSensitiveRawText(rawText: String): String {
        if (rawText.isBlank()) return ""
        return rawText
            .replace(Regex("""(?i)\b(otp|cvv|pin|mpin|password)\s*[:=\-]?\s*\d{3,8}\b"""), "$1: [REDACTED]")
            .take(300)
    }

    fun isEncryptedBackupEnvelope(content: String): Boolean {
        val trimmed = content.trim()
        if (!trimmed.startsWith("{")) return false
        val hasApp = Regex(""""app"\s*:\s*"MLogger"""").containsMatchIn(trimmed)
        val isEncrypted = Regex(""""encrypted"\s*:\s*true\b""").containsMatchIn(trimmed)
        return hasApp && isEncrypted
    }

    fun encryptBackupWithPassword(plainJson: String, password: String): String {
        require(password.isNotEmpty()) { "Backup password must not be empty." }
        val salt = ByteArray(BACKUP_SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
        val secretKey = derivePasswordKey(password, salt, BACKUP_ITERATIONS)

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val saltB64 = base64Encode(salt)
        val ivB64 = base64Encode(iv)
        val cipherB64 = base64Encode(cipherBytes)

        return buildString {
            append("{\n")
            append("  \"app\": \"MLogger\",\n")
            append("  \"encrypted\": true,\n")
            append("  \"version\": 2,\n")
            append("  \"kdf\": \"").append(BACKUP_KDF).append("\",\n")
            append("  \"iterations\": ").append(BACKUP_ITERATIONS).append(",\n")
            append("  \"salt\": \"").append(saltB64).append("\",\n")
            append("  \"iv\": \"").append(ivB64).append("\",\n")
            append("  \"ciphertext\": \"").append(cipherB64).append("\"\n")
            append("}")
        }
    }

    fun decryptBackupWithPassword(envelopeJson: String, password: String): Result<String> {
        return try {
            if (password.isEmpty()) {
                return Result.failure(IllegalArgumentException("Password is required to decrypt this backup."))
            }
            if (!isEncryptedBackupEnvelope(envelopeJson)) {
                return Result.failure(IllegalArgumentException("Not a valid encrypted MLogger backup."))
            }
            val iterations = extractJsonInt(envelopeJson, "iterations")?.coerceAtLeast(10_000)
                ?: BACKUP_ITERATIONS
            val saltStr = extractJsonString(envelopeJson, "salt")
                ?: return Result.failure(IllegalArgumentException("Corrupted backup salt."))
            val ivStr = extractJsonString(envelopeJson, "iv")
                ?: return Result.failure(IllegalArgumentException("Corrupted backup IV."))
            val cipherStr = extractJsonString(envelopeJson, "ciphertext")
                ?: return Result.failure(IllegalArgumentException("Corrupted backup payload."))

            val salt = base64Decode(saltStr)
                ?: return Result.failure(IllegalArgumentException("Corrupted backup salt."))
            val iv = base64Decode(ivStr)
                ?: return Result.failure(IllegalArgumentException("Corrupted backup IV."))
            val cipherBytes = base64Decode(cipherStr)
                ?: return Result.failure(IllegalArgumentException("Corrupted backup payload."))

            val secretKey = derivePasswordKey(password, salt, iterations)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            Result.success(String(plainBytes, Charsets.UTF_8))
        } catch (_: javax.crypto.AEADBadTagException) {
            Result.failure(IllegalArgumentException("Incorrect password or modified backup file."))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Could not decrypt backup: ${e.message}"))
        }
    }

    private fun extractJsonString(json: String, field: String): String? {
        val match = Regex(""""${Regex.escape(field)}"\s*:\s*"([^"]*)"""").find(json)
        return match?.groupValues?.get(1)
    }

    private fun extractJsonInt(json: String, field: String): Int? {
        val match = Regex(""""${Regex.escape(field)}"\s*:\s*(\d+)""").find(json)
        return match?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun derivePasswordKey(password: String, salt: ByteArray, iterations: Int): SecretKey {
        val factory = SecretKeyFactory.getInstance(BACKUP_KDF)
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, BACKUP_KEY_BITS)
        val derived = factory.generateSecret(spec)
        return SecretKeySpec(derived.encoded, "AES")
    }

    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    internal fun base64Encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else -1

            sb.append(B64_ALPHABET[b0 shr 2])
            sb.append(B64_ALPHABET[((b0 and 0x03) shl 4) or (if (b1 >= 0) (b1 shr 4) else 0)])
            sb.append(if (b1 >= 0) B64_ALPHABET[((b1 and 0x0F) shl 2) or (if (b2 >= 0) (b2 shr 6) else 0)] else '=')
            sb.append(if (b2 >= 0) B64_ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    internal fun base64Decode(str: String): ByteArray? {
        val clean = str.trim().replace("\n", "").replace("\r", "")
        if (clean.isEmpty()) return ByteArray(0)
        if (clean.length % 4 != 0) return null

        val out = ByteArrayOutputStream((clean.length * 3) / 4)
        var i = 0
        while (i < clean.length) {
            val c0 = decodeB64Char(clean[i])
            val c1 = decodeB64Char(clean[i + 1])
            val ch2 = clean[i + 2]
            val ch3 = clean[i + 3]
            val c2 = if (ch2 == '=') -2 else decodeB64Char(ch2)
            val c3 = if (ch3 == '=') -2 else decodeB64Char(ch3)
            if (c0 < 0 || c1 < 0 || c2 == -1 || c3 == -1) return null

            out.write((c0 shl 2) or (c1 shr 4))
            if (c2 >= 0) {
                out.write(((c1 and 0x0F) shl 4) or (c2 shr 2))
            }
            if (c3 >= 0) {
                out.write(((c2 and 0x03) shl 6) or c3)
            }
            i += 4
        }
        return out.toByteArray()
    }

    private fun decodeB64Char(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch - 'A'
        in 'a'..'z' -> ch - 'a' + 26
        in '0'..'9' -> ch - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> -1
    }
}
