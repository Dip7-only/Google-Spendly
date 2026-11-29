package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {

    private const val HEADER = "SPENDLY_BACKUP_ENC_V1"
    private const val PIN_HASH_V2_PREFIX = "pbkdf2_v2:"
    private const val PIN_ITERATIONS_V1 = 20_000
    private const val PIN_ITERATIONS_V2 = 120_000
    private const val BACKUP_ITERATIONS = 100_000

    /**
     * Derives a salted PBKDF2-HMAC-SHA256 hash using 120,000 iterations for SPENDLY 4.0.
     * Never logs PIN input or derived bytes.
     */
    fun hashPin(pin: String, saltBase64: String? = null): Pair<String, String> {
        val salt = if (saltBase64 != null) {
            Base64.getDecoder().decode(saltBase64)
        } else {
            ByteArray(16).also { SecureRandom().nextBytes(it) }
        }
        val hashBytes = derivePinBytes(pin, salt, PIN_ITERATIONS_V2)
        return Base64.getEncoder().encodeToString(salt) to
            (PIN_HASH_V2_PREFIX + Base64.getEncoder().encodeToString(hashBytes))
    }

    /**
     * Constant-time PIN verification supporting both SPENDLY 4.0 (120k iterations)
     * and legacy SPENDLY 3.0 (20k iterations) stored hashes without breaking upgrades.
     */
    fun verifyPin(pin: String, storedSaltBase64: String, storedHashValue: String): Boolean {
        if (storedSaltBase64.isBlank() || storedHashValue.isBlank()) return false
        return runCatching {
            val salt = Base64.getDecoder().decode(storedSaltBase64)
            val isV2 = storedHashValue.startsWith(PIN_HASH_V2_PREFIX)
            val iterations = if (isV2) PIN_ITERATIONS_V2 else PIN_ITERATIONS_V1
            val expectedBase64 = if (isV2) storedHashValue.removePrefix(PIN_HASH_V2_PREFIX) else storedHashValue
            val expectedBytes = Base64.getDecoder().decode(expectedBase64)
            val actualBytes = derivePinBytes(pin, salt, iterations)
            MessageDigest.isEqual(expectedBytes, actualBytes)
        }.getOrDefault(false)
    }

    private fun derivePinBytes(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
            spec.clearPassword()
        }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateSecureRandomUrlSafe(byteCount: Int = 32): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun encryptBackup(jsonPayload: String, passphrase: String): String {
        if (passphrase.isBlank()) return jsonPayload
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveBackupKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(jsonPayload.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        return listOf(
            HEADER,
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(ciphertext)
        ).joinToString("\n")
    }

    fun isEncryptedBackup(content: String): Boolean =
        content.trimStart().startsWith(HEADER)

    fun decryptBackup(content: String, passphrase: String): String {
        val trimmed = content.trim()
        if (!isEncryptedBackup(trimmed)) return trimmed
        require(passphrase.isNotBlank()) { "Passphrase is required to decrypt this backup." }

        val parts = trimmed.lines().filter { it.isNotBlank() }
        require(parts.size >= 4 && parts[0] == HEADER) { "Invalid encrypted backup format." }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(parts[1])
        val iv = decoder.decode(parts[2])
        val ciphertext = decoder.decode(parts[3])
        val key = deriveBackupKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveBackupKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, BACKUP_ITERATIONS, 256)
        return try {
            val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            chars.fill('\u0000')
            spec.clearPassword()
        }
    }
}
