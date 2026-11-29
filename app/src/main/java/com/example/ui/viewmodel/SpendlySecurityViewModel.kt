package com.example.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SpendlyApplication
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsDataStore
import com.example.data.security.FingerprintAuthManager
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.SecurityCheckItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpendlySecurityUiState(
    val isLocked: Boolean = false,
    val pinError: String? = null,
    val pinLockoutUntilMillis: Long = 0L,
    val fingerprintAvailability: FingerprintAvailability = FingerprintAvailability.NO_HARDWARE,
    val securityAuditItems: List<SecurityCheckItem> = emptyList()
)

/**
 * Optional on-device security controller for SPENDLY 4.0.1.
 * All locks (App Lock, 6-digit PIN, Fingerprint-only unlock) are OFF by default
 * and can be manually enabled or disabled anytime in Security Settings.
 * Zero login, zero registration, and zero cloud authentication.
 */
class SpendlySecurityViewModel(
    application: Application,
    private val settingsStore: SettingsDataStore,
    private val keystoreCrypto: KeystoreCrypto
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SpendlySecurityUiState())
    val uiState: StateFlow<SpendlySecurityUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events = _events.asSharedFlow()

    private var backgroundedAtElapsedMs: Long = 0L
    private var initialLockResolved: Boolean = false

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                val fpAvailability = FingerprintAuthManager.checkAvailability(getApplication())
                val shouldLockOnColdStart = !initialLockResolved && settings.pinLockEnabled
                initialLockResolved = true

                _uiState.update { prev ->
                    prev.copy(
                        isLocked = when {
                            !settings.pinLockEnabled -> false
                            shouldLockOnColdStart -> true
                            else -> prev.isLocked
                        },
                        pinLockoutUntilMillis = settings.pinLockoutUntilMillis,
                        fingerprintAvailability = fpAvailability,
                        securityAuditItems = buildSecurityAuditItems(settings, fpAvailability)
                    )
                }
            }
        }
    }

    fun enablePin(pin: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val validationError = validateNewSixDigitPin(pin)
        if (validationError != null) {
            onResult(false, validationError)
            return
        }
        viewModelScope.launch {
            settingsStore.setPin(pin)
            _uiState.update { it.copy(isLocked = false, pinError = null, pinLockoutUntilMillis = 0L) }
            _events.tryEmit("6-digit PIN lock enabled.")
            onResult(true, "6-digit PIN lock enabled.")
        }
    }

    fun changePin(
        currentPin: String,
        newPin: String,
        confirmNewPin: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val validationError = validateNewSixDigitPin(newPin)
        if (validationError != null) {
            onResult(false, validationError)
            return
        }
        if (newPin != confirmNewPin) {
            onResult(false, "New PIN confirmation does not match.")
            return
        }
        viewModelScope.launch {
            val verified = settingsStore.verifyPin(currentPin)
            if (!verified) {
                onResult(false, "Current PIN is incorrect.")
                return@launch
            }
            settingsStore.setPin(newPin)
            _events.tryEmit("6-digit PIN updated successfully.")
            onResult(true, "6-digit PIN updated.")
        }
    }

    fun disablePin(currentPin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val verified = settingsStore.verifyPin(currentPin)
            if (!verified) {
                onResult(false, "Incorrect PIN. Enter your current 6-digit PIN to disable App Lock.")
                return@launch
            }
            settingsStore.disablePin()
            settingsStore.setAutoLockOnBackground(false)
            _uiState.update { it.copy(isLocked = false, pinError = null, pinLockoutUntilMillis = 0L) }
            _events.tryEmit("App Lock & PIN disabled. Spendly will open directly.")
            onResult(true, "App Lock disabled.")
        }
    }

    fun verifyPinToUnlock(pin: String) {
        viewModelScope.launch {
            val settings = settingsStore.getCurrentSettings()
            if (!settings.pinLockEnabled) {
                _uiState.update { it.copy(isLocked = false, pinError = null) }
                return@launch
            }

            val now = System.currentTimeMillis()
            if (settings.pinLockoutUntilMillis > now) {
                val secs = ((settings.pinLockoutUntilMillis - now) / 1000L).coerceAtLeast(1L)
                _uiState.update {
                    it.copy(
                        pinLockoutUntilMillis = settings.pinLockoutUntilMillis,
                        pinError = "Too many attempts. Try again in ${secs}s."
                    )
                }
                return@launch
            }

            if (settingsStore.verifyPin(pin)) {
                settingsStore.recordPinAttemptState(0, 0L)
                _uiState.update {
                    it.copy(
                        isLocked = false,
                        pinError = null,
                        pinLockoutUntilMillis = 0L
                    )
                }
            } else {
                val nextAttempts = settings.pinFailedAttempts + 1
                if (nextAttempts >= 5) {
                    val lockoutUntil = now + 30_000L
                    settingsStore.recordPinAttemptState(0, lockoutUntil)
                    _uiState.update {
                        it.copy(
                            pinLockoutUntilMillis = lockoutUntil,
                            pinError = "Too many failed attempts. Locked for 30 seconds."
                        )
                    }
                } else {
                    settingsStore.recordPinAttemptState(nextAttempts, 0L)
                    val remaining = 5 - nextAttempts
                    _uiState.update {
                        it.copy(
                            pinError = "Incorrect PIN. $remaining attempt(s) remaining."
                        )
                    }
                }
            }
        }
    }

    fun unlockWithFingerprint() {
        viewModelScope.launch {
            settingsStore.recordPinAttemptState(0, 0L)
            _uiState.update {
                it.copy(
                    isLocked = false,
                    pinError = null,
                    pinLockoutUntilMillis = 0L
                )
            }
        }
    }

    fun onFingerprintEnrollmentInvalidated() {
        viewModelScope.launch {
            settingsStore.setBiometricEnabled(false)
            _uiState.update {
                it.copy(
                    fingerprintAvailability = FingerprintAvailability.ENROLLMENT_CHANGED,
                    pinError = "Device fingerprints changed. Please unlock with your 6-digit PIN and re-enable fingerprint unlock in Security Settings."
                )
            }
        }
    }

    fun setFingerprintEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val settings = settingsStore.getCurrentSettings()
            if (!enabled) {
                settingsStore.setBiometricEnabled(false)
                _events.tryEmit("Fingerprint unlock disabled.")
                return@launch
            }
            if (!settings.pinLockEnabled) {
                _events.tryEmit("Enable 6-digit PIN Lock first before turning on Fingerprint Unlock.")
                return@launch
            }
            if (keystoreCrypto.isFingerprintEnrollmentInvalidated()) {
                keystoreCrypto.resetFingerprintKey()
            }
            val availability = FingerprintAuthManager.checkAvailability(getApplication())
            if (availability != FingerprintAvailability.READY) {
                settingsStore.setBiometricEnabled(false)
                _events.tryEmit(FingerprintAuthManager.statusDescription(availability))
                return@launch
            }
            settingsStore.setBiometricEnabled(true)
            _events.tryEmit("Fingerprint-only unlock enabled (Face Unlock excluded).")
        }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        viewModelScope.launch {
            val settings = settingsStore.getCurrentSettings()
            if (enabled && !settings.pinLockEnabled) {
                _events.tryEmit("Enable 6-digit PIN Lock first to use Automatic App Lock.")
                return@launch
            }
            settingsStore.setAutoLockOnBackground(enabled)
        }
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        viewModelScope.launch {
            settingsStore.setAutoLockTimeout(timeout)
            _events.tryEmit("Auto-lock timeout set to ${timeout.label}.")
        }
    }

    fun lockManually() {
        viewModelScope.launch {
            val settings = settingsStore.getCurrentSettings()
            if (settings.pinLockEnabled) {
                _uiState.update { it.copy(isLocked = true, pinError = null) }
            } else {
                _events.tryEmit("Enable 6-digit PIN Lock in Security Settings first to lock Spendly.")
            }
        }
    }

    fun onAppBackgrounded() {
        backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
    }

    fun onAppForegrounded() {
        val bgAt = backgroundedAtElapsedMs
        if (bgAt == 0L) return
        backgroundedAtElapsedMs = 0L

        viewModelScope.launch {
            val settings = settingsStore.getCurrentSettings()
            if (!settings.pinLockEnabled || !settings.autoLockOnBackground) return@launch
            val elapsed = (SystemClock.elapsedRealtime() - bgAt).coerceAtLeast(0L)
            if (elapsed >= settings.autoLockTimeout.timeoutMillis) {
                _uiState.update { it.copy(isLocked = true, pinError = null) }
            }
        }
    }

    fun markNotificationPermissionAsked() {
        viewModelScope.launch {
            settingsStore.markNotificationPermissionAsked()
        }
    }

    private fun validateNewSixDigitPin(pin: String): String? = when {
        pin.length != 6 || !pin.all(Char::isDigit) -> "PIN must be exactly 6 numeric digits."
        pin.toSet().size == 1 -> "Avoid repeating the same digit 6 times."
        else -> null
    }

    private fun buildSecurityAuditItems(
        settings: AppSettings,
        fpAvailability: FingerprintAvailability
    ): List<SecurityCheckItem> = listOf(
        SecurityCheckItem(
            title = "Direct Local-First Access (No Account Required)",
            passed = true,
            detail = "SPENDLY 4.0.1 opens directly to your Dashboard with zero login, zero registration, and zero third-party account tracking."
        ),
        SecurityCheckItem(
            title = "Android Keystore Hardware-Backed Encryption",
            passed = keystoreCrypto.isKeystoreReady(),
            detail = "Sensitive local credentials and encrypted backups use Android Keystore AES-256-GCM."
        ),
        SecurityCheckItem(
            title = "Optional 6-Digit PIN Lock",
            passed = true,
            detail = if (settings.pinLockEnabled) {
                "Active (PBKDF2-HMAC-SHA256 120,000 iterations + brute-force lockout)."
            } else {
                "Currently OFF (default). You can enable a 6-digit PIN anytime above."
            }
        ),
        SecurityCheckItem(
            title = "Fingerprint-Only Biometrics (No Face Unlock)",
            passed = true,
            detail = if (settings.biometricEnabled && fpAvailability == FingerprintAvailability.READY) {
                "Active via BIOMETRIC_STRONG hardware fingerprint sensor only. Face Unlock is strictly excluded."
            } else {
                "Currently OFF. When enabled, only hardware fingerprint authentication is permitted."
            }
        ),
        SecurityCheckItem(
            title = "Privacy Screen (FLAG_SECURE)",
            passed = settings.secureScreenEnabled,
            detail = if (settings.secureScreenEnabled) {
                "Screenshots and Recents preview thumbnails are blocked."
            } else {
                "Disabled — screenshots and app-switcher previews are permitted."
            }
        ),
        SecurityCheckItem(
            title = "Zero Invasive Permissions & HTTPS-Only",
            passed = true,
            detail = "No READ_SMS, no broad storage permissions, no ad SDKs, and cleartext HTTP is disabled."
        )
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SpendlyApplication
                SpendlySecurityViewModel(
                    application = app,
                    settingsStore = app.container.settingsDataStore,
                    keystoreCrypto = app.container.keystoreCrypto
                )
            }
        }
    }
}
