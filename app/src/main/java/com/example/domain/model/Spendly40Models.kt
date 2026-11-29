package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AutoLockTimeout(val label: String, val timeoutMillis: Long, val seconds: Int) {
    IMMEDIATELY("Immediately", 0L, 0),
    THIRTY_SECONDS("30 seconds", 30_000L, 30),
    ONE_MINUTE("1 minute", 60_000L, 60),
    FIVE_MINUTES("5 minutes", 300_000L, 300);

    companion object {
        fun fromName(value: String?): AutoLockTimeout =
            entries.firstOrNull { it.name == value } ?: IMMEDIATELY

        fun fromSeconds(seconds: Int): AutoLockTimeout =
            entries.firstOrNull { it.seconds == seconds } ?: IMMEDIATELY
    }
}

@Serializable
enum class AccountMode {
    UNAUTHENTICATED,
    GOOGLE_SUPABASE,
    LOCAL_OFFLINE
}

@Serializable
data class UserProfile(
    val userId: String,
    val email: String,
    val fullName: String,
    val avatarUrl: String = "",
    val emailVerified: Boolean = false,
    val createdAtIso: String = ""
)

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val profile: UserProfile
) {
    fun isExpired(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): Boolean =
        nowEpochSeconds >= (expiresAtEpochSeconds - 60L)
}

enum class FingerprintAvailability {
    READY,
    NO_HARDWARE,
    NONE_ENROLLED,
    HARDWARE_UNAVAILABLE,
    SECURITY_UPDATE_REQUIRED,
    ENROLLMENT_CHANGED
}

enum class PermissionGrantStatus(val label: String) {
    GRANTED("Granted"),
    DENIED("Denied"),
    PERMANENTLY_DENIED("Denied (Open Settings)"),
    UNAVAILABLE("Unavailable"),
    NOT_REQUIRED("Auto-Granted")
}

enum class ManagedPermissionKey {
    INTERNET,
    NOTIFICATIONS,
    NOTIFICATION_LISTENER,
    FINGERPRINT_HARDWARE
}

data class PermissionAuditItem(
    val key: ManagedPermissionKey,
    val title: String,
    val purpose: String,
    val status: PermissionGrantStatus,
    val isRuntimeRequestable: Boolean,
    val isOptional: Boolean,
    val policyNote: String
)

enum class SyncPhase {
    IDLE,
    SYNCING,
    SUCCEEDED,
    OFFLINE_QUEUED,
    CONFLICT_DETECTED,
    ERROR,
    NOT_CONFIGURED
}

data class SyncConflictRecord(
    val id: Long = 0L,
    val ownerUserId: String,
    val entityType: String,
    val syncUuid: String,
    val title: String,
    val localSummary: String,
    val cloudSummary: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long,
    val localJson: String,
    val cloudJson: String,
    val detectedAtMillis: Long = System.currentTimeMillis()
)

data class CloudBackupRecord(
    val backupId: String,
    val ownerUserId: String,
    val createdAtMillis: Long,
    val recordCount: Int,
    val isAutomatic: Boolean,
    val status: String,
    val payloadSha256: String
)

data class SyncStatusOverview(
    val phase: SyncPhase = SyncPhase.IDLE,
    val isCloudConfigured: Boolean = false,
    val isSignedInToCloud: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val pendingUploadCount: Int = 0,
    val conflictCount: Int = 0,
    val statusMessage: String = "Ready",
    val lastError: String? = null
)

enum class OnboardingStage {
    WELCOME,
    PERMISSIONS,
    GOOGLE_LOGIN,
    PIN_CREATE,
    PIN_CONFIRM,
    FINGERPRINT_SETUP,
    COMPLETE
}

data class SecurityCheckItem(
    val title: String,
    val passed: Boolean,
    val detail: String
)
