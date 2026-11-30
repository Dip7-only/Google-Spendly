package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.BackupCrypto
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AiLanguage
import com.example.domain.model.AppLanguage
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.CurrencyOption
import com.example.domain.model.NotificationPreferences
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.spendlyDataStore: DataStore<Preferences> by preferencesDataStore(name = "spendly_settings")

data class AppSettings(
    val currency: CurrencyOption = CurrencyOption.INR,
    val theme: ThemePreference = ThemePreference.DARK,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val defaultMonthlyBudgetMinor: Long = 0L,
    val budgetAlertThresholdPercent: Int = 80,
    val notificationsEnabled: Boolean = true,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val pinLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockOnBackground: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATELY,
    val secureScreenEnabled: Boolean = false,
    val lastBackupAtMillis: Long = 0L,
    val autoBackupEnabled: Boolean = false,
    val lastCloudSyncAtMillis: Long = 0L,
    val lastCloudBackupAtMillis: Long = 0L,
    val autoCloudBackupEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val notificationPermissionAsked: Boolean = false,
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val aiEnabled: Boolean = true,
    val aiConsentGranted: Boolean = false,
    val aiLanguage: AiLanguage = AiLanguage.AUTO,
    val autoTrackingEnabled: Boolean = false,
    val autoApproveHighConfidence: Boolean = false,
    val privacyPolicyAcceptedVersion: String = "",
    val privacyPolicyAcceptedAtMillis: Long = 0L,
    val lastBackupStatus: String = "",
    val lastBackupMessage: String = ""
)

class SettingsDataStore(
    private val context: Context,
    private val crypto: KeystoreCrypto = KeystoreCrypto()
) {

    private object Keys {
        val CURRENCY = stringPreferencesKey("currency_code")
        val THEME = stringPreferencesKey("theme_preference")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DEFAULT_BUDGET = longPreferencesKey("default_monthly_budget_minor")
        val ALERT_THRESHOLD = intPreferencesKey("budget_alert_threshold")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIF_BUDGET_MILESTONES = booleanPreferencesKey("notif_budget_milestones")
        val NOTIF_EMI_DUE = booleanPreferencesKey("notif_emi_due")
        val NOTIF_SUBSCRIPTION = booleanPreferencesKey("notif_subscription")
        val NOTIF_BILLS = booleanPreferencesKey("notif_bills")
        val NOTIF_LOW_BALANCE = booleanPreferencesKey("notif_low_balance")
        val NOTIF_DAILY_SUMMARY = booleanPreferencesKey("notif_daily_summary")
        val NOTIF_UNUSUAL = booleanPreferencesKey("notif_unusual")
        val NOTIF_SAVINGS = booleanPreferencesKey("notif_savings")
        val PIN_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until_millis")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_BG = booleanPreferencesKey("auto_lock_on_background")
        val AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        val SECURE_SCREEN = booleanPreferencesKey("secure_screen_enabled")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync_at")
        val LAST_CLOUD_BACKUP = longPreferencesKey("last_cloud_backup_at")
        val AUTO_CLOUD_BACKUP = booleanPreferencesKey("auto_cloud_backup_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed_v4")
        val NOTIF_PERM_ASKED = booleanPreferencesKey("notif_permission_asked")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val AI_CONSENT_GRANTED = booleanPreferencesKey("ai_consent_granted")
        val AI_LANGUAGE = stringPreferencesKey("ai_language")
        val AUTO_TRACKING_ENABLED = booleanPreferencesKey("auto_tracking_enabled")
        val AUTO_APPROVE_HIGH_CONF = booleanPreferencesKey("auto_approve_high_confidence")
        val SENT_ALERT_KEYS = stringSetPreferencesKey("sent_alert_keys")
        val PRIVACY_POLICY_VERSION = stringPreferencesKey("privacy_policy_accepted_version")
        val PRIVACY_POLICY_ACCEPTED_AT = longPreferencesKey("privacy_policy_accepted_at")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_BACKUP_MESSAGE = stringPreferencesKey("last_backup_message")
    }

    val settingsFlow: Flow<AppSettings> = context.spendlyDataStore.data.map { prefs ->
        AppSettings(
            currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY] ?: CurrencyOption.INR.code),
            theme = ThemePreference.fromString(prefs[Keys.THEME] ?: ThemePreference.DARK.name),
            appLanguage = AppLanguage.fromString(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ENGLISH.name),
            defaultMonthlyBudgetMinor = prefs[Keys.DEFAULT_BUDGET] ?: 0L,
            budgetAlertThresholdPercent = (prefs[Keys.ALERT_THRESHOLD] ?: 80).coerceIn(50, 99),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            notificationPreferences = NotificationPreferences(
                budgetMilestonesEnabled = prefs[Keys.NOTIF_BUDGET_MILESTONES] ?: true,
                emiDueEnabled = prefs[Keys.NOTIF_EMI_DUE] ?: true,
                subscriptionRenewalEnabled = prefs[Keys.NOTIF_SUBSCRIPTION] ?: true,
                upcomingBillsEnabled = prefs[Keys.NOTIF_BILLS] ?: true,
                lowBalanceEnabled = prefs[Keys.NOTIF_LOW_BALANCE] ?: true,
                dailySummaryEnabled = prefs[Keys.NOTIF_DAILY_SUMMARY] ?: true,
                unusualTransactionEnabled = prefs[Keys.NOTIF_UNUSUAL] ?: true,
                savingsMilestoneEnabled = prefs[Keys.NOTIF_SAVINGS] ?: true
            ),
            pinLockEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockOnBackground = prefs[Keys.AUTO_LOCK_BG] ?: false,
            autoLockTimeout = AutoLockTimeout.fromName(prefs[Keys.AUTO_LOCK_TIMEOUT]),
            secureScreenEnabled = false,
            lastBackupAtMillis = prefs[Keys.LAST_BACKUP] ?: 0L,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            lastCloudSyncAtMillis = prefs[Keys.LAST_CLOUD_SYNC] ?: 0L,
            lastCloudBackupAtMillis = prefs[Keys.LAST_CLOUD_BACKUP] ?: 0L,
            autoCloudBackupEnabled = prefs[Keys.AUTO_CLOUD_BACKUP] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            notificationPermissionAsked = prefs[Keys.NOTIF_PERM_ASKED] ?: false,
            pinFailedAttempts = prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0,
            pinLockoutUntilMillis = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L,
            aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
            aiConsentGranted = prefs[Keys.AI_CONSENT_GRANTED] ?: false,
            aiLanguage = AiLanguage.fromString(prefs[Keys.AI_LANGUAGE] ?: AiLanguage.AUTO.name),
            autoTrackingEnabled = prefs[Keys.AUTO_TRACKING_ENABLED] ?: false,
            autoApproveHighConfidence = prefs[Keys.AUTO_APPROVE_HIGH_CONF] ?: false,
            privacyPolicyAcceptedVersion = prefs[Keys.PRIVACY_POLICY_VERSION].orEmpty(),
            privacyPolicyAcceptedAtMillis = prefs[Keys.PRIVACY_POLICY_ACCEPTED_AT] ?: 0L,
            lastBackupStatus = prefs[Keys.LAST_BACKUP_STATUS].orEmpty(),
            lastBackupMessage = prefs[Keys.LAST_BACKUP_MESSAGE].orEmpty()
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun setCurrency(currency: CurrencyOption) {
        context.spendlyDataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.spendlyDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.spendlyDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setDefaultMonthlyBudget(amountMinor: Long) {
        context.spendlyDataStore.edit { it[Keys.DEFAULT_BUDGET] = amountMinor.coerceAtLeast(0L) }
    }

    suspend fun setBudgetAlertThreshold(percent: Int) {
        context.spendlyDataStore.edit { it[Keys.ALERT_THRESHOLD] = percent.coerceIn(50, 99) }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotificationPreferences(np: NotificationPreferences) {
        context.spendlyDataStore.edit {
            it[Keys.NOTIF_BUDGET_MILESTONES] = np.budgetMilestonesEnabled
            it[Keys.NOTIF_EMI_DUE] = np.emiDueEnabled
            it[Keys.NOTIF_SUBSCRIPTION] = np.subscriptionRenewalEnabled
            it[Keys.NOTIF_BILLS] = np.upcomingBillsEnabled
            it[Keys.NOTIF_LOW_BALANCE] = np.lowBalanceEnabled
            it[Keys.NOTIF_DAILY_SUMMARY] = np.dailySummaryEnabled
            it[Keys.NOTIF_UNUSUAL] = np.unusualTransactionEnabled
            it[Keys.NOTIF_SAVINGS] = np.savingsMilestoneEnabled
        }
    }

    /**
     * Hashes the 6-digit PIN with PBKDF2-HMAC-SHA256 (120,000 iterations) and wraps
     * both salt and hash with Android Keystore AES-256-GCM before persisting.
     */
    suspend fun setPin(pin: String) {
        val (salt, hash) = BackupCrypto.hashPin(pin)
        val encSalt = crypto.encryptSecret(salt)
        val encHash = crypto.encryptSecret(hash)
        context.spendlyDataStore.edit {
            it[Keys.PIN_SALT] = encSalt
            it[Keys.PIN_HASH] = encHash
            it[Keys.PIN_ENABLED] = true
            it[Keys.PIN_FAILED_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.spendlyDataStore.data.first()
        val storedSalt = prefs[Keys.PIN_SALT].orEmpty()
        val storedHash = prefs[Keys.PIN_HASH].orEmpty()
        val salt = crypto.decryptSecret(storedSalt)
        val hash = crypto.decryptSecret(storedHash)
        return BackupCrypto.verifyPin(pin, salt, hash)
    }

    suspend fun recordPinAttemptState(failedAttempts: Int, lockoutUntilMillis: Long) {
        context.spendlyDataStore.edit {
            it[Keys.PIN_FAILED_ATTEMPTS] = failedAttempts.coerceAtLeast(0)
            it[Keys.PIN_LOCKOUT_UNTIL] = lockoutUntilMillis.coerceAtLeast(0L)
        }
    }

    suspend fun disablePin() {
        context.spendlyDataStore.edit {
            it[Keys.PIN_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
            it[Keys.PIN_FAILED_ATTEMPTS] = 0
            it[Keys.PIN_LOCKOUT_UNTIL] = 0L
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.PIN_HASH)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AUTO_LOCK_BG] = enabled }
    }

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        context.spendlyDataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setSecureScreenEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.SECURE_SCREEN] = enabled }
    }

    suspend fun updateLastBackup(timestampMillis: Long = System.currentTimeMillis()) {
        context.spendlyDataStore.edit { it[Keys.LAST_BACKUP] = timestampMillis }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun updateLastCloudSync(timestampMillis: Long = System.currentTimeMillis()) {
        context.spendlyDataStore.edit { it[Keys.LAST_CLOUD_SYNC] = timestampMillis }
    }

    suspend fun updateLastCloudBackup(timestampMillis: Long = System.currentTimeMillis()) {
        context.spendlyDataStore.edit { it[Keys.LAST_CLOUD_BACKUP] = timestampMillis }
    }

    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AUTO_CLOUD_BACKUP] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.spendlyDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun markNotificationPermissionAsked() {
        context.spendlyDataStore.edit { it[Keys.NOTIF_PERM_ASKED] = true }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setAiConsentGranted(granted: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AI_CONSENT_GRANTED] = granted }
    }

    suspend fun setAiLanguage(language: AiLanguage) {
        context.spendlyDataStore.edit { it[Keys.AI_LANGUAGE] = language.name }
    }

    suspend fun setAutoTrackingEnabled(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AUTO_TRACKING_ENABLED] = enabled }
    }

    suspend fun setAutoApproveHighConfidence(enabled: Boolean) {
        context.spendlyDataStore.edit { it[Keys.AUTO_APPROVE_HIGH_CONF] = enabled }
    }

    suspend fun hasSentAlertKey(key: String): Boolean {
        val prefs = context.spendlyDataStore.data.first()
        return prefs[Keys.SENT_ALERT_KEYS]?.contains(key) == true
    }

    suspend fun markAlertKeySent(key: String) {
        context.spendlyDataStore.edit { prefs ->
            val current = prefs[Keys.SENT_ALERT_KEYS].orEmpty()
            val trimmed = if (current.size > 150) current.drop(50).toSet() else current
            prefs[Keys.SENT_ALERT_KEYS] = trimmed + key
        }
    }

    suspend fun setPrivacyPolicyAccepted(version: String, acceptedAtMillis: Long = System.currentTimeMillis()) {
        context.spendlyDataStore.edit { prefs ->
            prefs[Keys.PRIVACY_POLICY_VERSION] = version
            prefs[Keys.PRIVACY_POLICY_ACCEPTED_AT] = acceptedAtMillis
        }
    }

    suspend fun clearPrivacyPolicyAcceptance() {
        context.spendlyDataStore.edit { prefs ->
            prefs.remove(Keys.PRIVACY_POLICY_VERSION)
            prefs.remove(Keys.PRIVACY_POLICY_ACCEPTED_AT)
        }
    }

    suspend fun recordBackupOutcome(
        success: Boolean,
        message: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        context.spendlyDataStore.edit { prefs ->
            if (success) {
                prefs[Keys.LAST_BACKUP] = timestampMillis
                prefs[Keys.LAST_BACKUP_STATUS] = "SUCCESS"
            } else {
                prefs[Keys.LAST_BACKUP_STATUS] = "FAILED"
            }
            prefs[Keys.LAST_BACKUP_MESSAGE] = message.take(200)
        }
    }
}
