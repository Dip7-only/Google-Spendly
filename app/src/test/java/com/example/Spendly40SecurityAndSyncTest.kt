package com.example

import com.example.data.security.BackupCrypto
import com.example.data.sync.ConflictResolutionOutcome
import com.example.data.sync.SyncConflictPolicy
import com.example.domain.model.AuthSession
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.UserProfile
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
    fun sha256AndPkceChallengeGenerationAreDeterministicAndUrlSafe() {
        val hex = BackupCrypto.sha256Hex("spendly-4-0-integrity")
        assertEquals(64, hex.length)
        assertEquals(hex, BackupCrypto.sha256Hex("spendly-4-0-integrity"))
        assertNotEquals(hex, BackupCrypto.sha256Hex("spendly-4-0-tampered"))

        val verifier = BackupCrypto.generateSecureRandomUrlSafe(32)
        assertTrue(verifier.length >= 43)
        assertFalse(verifier.contains("="))
        assertFalse(verifier.contains("+"))
        assertFalse(verifier.contains("/"))

        val challenge = BackupCrypto.sha256Base64Url(verifier)
        assertEquals(43, challenge.length)
        assertEquals(challenge, BackupCrypto.sha256Base64Url(verifier))
    }

    @Test
    fun encryptedBackupRoundTripProtectsIntegrity() {
        val sampleJson = """{"version":3,"ownerUserId":"user-abc-123","transactions":[{"id":1,"amount":25000}]}"""
        val encrypted = BackupCrypto.encryptBackup(sampleJson, "StrongVaultKey!40")
        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("user-abc-123"))

        val decrypted = BackupCrypto.decryptBackup(encrypted, "StrongVaultKey!40")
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

    @Test
    fun authSessionExpiryChecksIncludeSafetySkewWindow() {
        val profile = UserProfile(
            userId = "uid-1",
            fullName = "Test User",
            email = "test@example.com"
        )
        val active = AuthSession(
            accessToken = "tok-active",
            refreshToken = "ref-1",
            expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 3600L,
            profile = profile
        )
        val expiringSoon = active.copy(
            expiresAtEpochSeconds = (System.currentTimeMillis() / 1000L) + 20L
        )
        assertFalse(active.isExpired())
        assertTrue(expiringSoon.isExpired())
    }

    @Test
    fun syncConflictPolicyDetectsSimultaneousEditsPushPullAndInSync() {
        // Simultaneous local & remote edit -> RECORD_CONFLICT (never silent overwrite)
        assertEquals(
            ConflictResolutionOutcome.RECORD_CONFLICT,
            SyncConflictPolicy.evaluate(
                localDirty = true,
                localVersion = 3,
                lastSyncedVersion = 2,
                remoteVersion = 3,
                localUpdatedAtMillis = 10_000L,
                remoteUpdatedAtMillis = 12_000L
            )
        )

        // Local dirty, remote untouched -> PUSH_LOCAL
        assertEquals(
            ConflictResolutionOutcome.PUSH_LOCAL,
            SyncConflictPolicy.evaluate(
                localDirty = true,
                localVersion = 3,
                lastSyncedVersion = 2,
                remoteVersion = 2,
                localUpdatedAtMillis = 15_000L,
                remoteUpdatedAtMillis = 10_000L
            )
        )

        // Local clean, remote newer -> APPLY_REMOTE
        assertEquals(
            ConflictResolutionOutcome.APPLY_REMOTE,
            SyncConflictPolicy.evaluate(
                localDirty = false,
                localVersion = 2,
                lastSyncedVersion = 2,
                remoteVersion = 3,
                localUpdatedAtMillis = 10_000L,
                remoteUpdatedAtMillis = 15_000L
            )
        )

        // Clean and matching versions -> ALREADY_IN_SYNC
        assertEquals(
            ConflictResolutionOutcome.ALREADY_IN_SYNC,
            SyncConflictPolicy.evaluate(
                localDirty = false,
                localVersion = 2,
                lastSyncedVersion = 2,
                remoteVersion = 2,
                localUpdatedAtMillis = 10_000L,
                remoteUpdatedAtMillis = 10_500L
            )
        )
    }
}
