package com.example

import com.example.data.preferences.AppSettings
import com.example.data.security.BackupCrypto
import com.example.domain.model.AutoLockTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class Spendly40SecurityAndSyncTest {

    @Test
    fun defaultAppSettingsDisableAllLocksForDirectDashboardAccess() {
        val defaults = AppSettings()
        assertFalse("PIN lock must be OFF by default in SPENDLY 4.0.1", defaults.pinLockEnabled)
        assertFalse("Fingerprint lock must be OFF by default in SPENDLY 4.0.1", defaults.biometricEnabled)
        assertFalse("Background auto-lock must be OFF by default in SPENDLY 4.0.1", defaults.autoLockOnBackground)
        assertFalse("Screenshot blocking must be OFF so screenshots work normally", defaults.secureScreenEnabled)
    }

    @Test
    fun pinHashingUsesV2PrefixAndConstantTimeVerification() {
        val (salt, hash) = BackupCrypto.hashPin("482916")
        assertTrue("Expected pbkdf2_v2 prefix for 120k iteration PIN hash", hash.startsWith("pbkdf2_v2:"))
        assertTrue(BackupCrypto.verifyPin("482916", salt, hash))
        assertFalse(BackupCrypto.verifyPin("482915", salt, hash))
        assertFalse(BackupCrypto.verifyPin("000000", salt, hash))
        assertFalse(BackupCrypto.verifyPin("", salt, hash))
    }

    @Test
    fun pinVerificationRemainsBackwardCompatibleWithSpendly30LegacyHash() {
        val salt = ByteArray(16) { it.toByte() }
        val spec = PBEKeySpec("1234".toCharArray(), salt, 20_000, 256)
        val legacyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val legacyHashB64 = Base64.getEncoder().encodeToString(legacyBytes)

        assertTrue(BackupCrypto.verifyPin("1234", saltB64, legacyHashB64))
        assertFalse(BackupCrypto.verifyPin("9999", saltB64, legacyHashB64))
    }

    @Test
    fun sha256IntegrityHashIsDeterministic() {
        val hex = BackupCrypto.sha256Hex("spendly-4-0-1-integrity")
        assertEquals(64, hex.length)
        assertEquals(hex, BackupCrypto.sha256Hex("spendly-4-0-1-integrity"))
        assertNotEquals(hex, BackupCrypto.sha256Hex("spendly-4-0-1-tampered"))
    }

    @Test
    fun encryptedBackupRoundTripProtectsIntegrity() {
        val sampleJson = """{"version":3,"transactions":[{"id":1,"amount":25000}]}"""
        val encrypted = BackupCrypto.encryptBackup(sampleJson, "StrongVaultKey!401")
        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("25000"))

        val decrypted = BackupCrypto.decryptBackup(encrypted, "StrongVaultKey!401")
        assertEquals(sampleJson, decrypted)

        val wrongKeyFailed = runCatching {
            BackupCrypto.decryptBackup(encrypted, "WrongPassphrase")
        }.isFailure
        assertTrue("Decryption with wrong key must fail GCM tag verification", wrongKeyFailed)
    }

    @Test
    fun autoLockTimeoutMappingCoversAllRequiredIntervals() {
        assertEquals(0L, AutoLockTimeout.IMMEDIATELY.timeoutMillis)
        assertEquals(30_000L, AutoLockTimeout.THIRTY_SECONDS.timeoutMillis)
        assertEquals(60_000L, AutoLockTimeout.ONE_MINUTE.timeoutMillis)
        assertEquals(300_000L, AutoLockTimeout.FIVE_MINUTES.timeoutMillis)

        assertEquals(AutoLockTimeout.THIRTY_SECONDS, AutoLockTimeout.fromName("THIRTY_SECONDS"))
        assertEquals(AutoLockTimeout.IMMEDIATELY, AutoLockTimeout.fromName("UNKNOWN_FALLBACK"))
    }
}
