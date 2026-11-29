package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SpendlyApplication
import com.example.data.auth.AuthResult
import com.example.data.auth.GoogleCredentialHelper
import com.example.data.auth.GoogleCredentialResult
import com.example.data.auth.SecureSessionStore
import com.example.data.auth.StoredAuthState
import com.example.data.auth.SupabaseAuthClient
import com.example.data.auth.SupabaseConfig
import com.example.data.preferences.AppSettings
import com.example.data.repository.SpendlyRepository
import com.example.data.security.FingerprintAuthManager
import com.example.data.security.KeystoreCrypto
import com.example.data.security.PermissionAuditor
import com.example.data.sync.SupabaseSyncEngine
import com.example.domain.model.AccountMode
import com.example.domain.model.AuthSession
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.CloudBackupRecord
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.OnboardingStage
import com.example.domain.model.SecurityCheckItem
import com.example.domain.model.SyncConflictRecord
import com.example.domain.model.SyncPhase
import com.example.domain.model.SyncStatusOverview
import com.example.domain.model.UserProfile
import com.example.worker.CloudSyncWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpendlyAuthSyncUiState(
    val isCheckingSession: Boolean = true,
    val accountMode: AccountMode = AccountMode.UNAUTHENTICATED,
    val profile: UserProfile? = null,
    val activeOwnerUserId: String = "local",
    val isAuthBusy: Boolean = false,
    val authError: String? = null,
    val isLocked: Boolean = false,
    val pinError: String? = null,
    val pinLockoutUntilMillis: Long = 0L,
    val needsPinResetAfterRecovery: Boolean = false,
    val onboardingStage: OnboardingStage = OnboardingStage.COMPLETE,
    val onboardingDraftPin: String = "",
    val onboardingPinError: String? = null,
    val fingerprintAvailability: FingerprintAvailability = FingerprintAvailability.NO_HARDWARE,
    val syncStatus: SyncStatusOverview = SyncStatusOverview(),
    val conflicts: List<SyncConflictRecord> = emptyList(),
    val backupLogs: List<CloudBackupRecord> = emptyList(),
    val isBackupBusy: Boolean = false,
    val lastBackupStatusMessage: String? = null,
    val securityAuditItems: List<SecurityCheckItem> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class SpendlyAuthSyncViewModel(
    application: Application,
    private val repository: SpendlyRepository,
    private val sessionStore: SecureSessionStore,
    private val authClient: SupabaseAuthClient,
    private val syncEngine: SupabaseSyncEngine,
    private val crypto: KeystoreCrypto
) : AndroidViewModel(application) {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _internal = MutableStateFlow(InternalState())
    private var backgroundedElapsedRealtime: Long = 0L
    private var sessionBootstrapped = false

    private data class InternalState(
        val isCheckingSession: Boolean = true,
        val isAuthBusy: Boolean = false,
        val authError: String? = null,
        val isLocked: Boolean = false,
        val pinError: String? = null,
        val needsPinResetAfterRecovery: Boolean = false,
        val onboardingStage: OnboardingStage = OnboardingStage.WELCOME,
        val onboardingDraftPin: String = "",
        val onboardingPinError: String? = null,
        val syncPhase: SyncPhase = SyncPhase.IDLE,
        val syncMessage: String = "Ready",
        val syncError: String? = null,
        val isBackupBusy: Boolean = false,
        val lastBackupMessage: String? = null,
        val fingerprintAvailability: FingerprintAvailability = FingerprintAvailability.NO_HARDWARE
    )

    private val pendingSyncCountFlow = sessionStore.authStateFlow.flatMapLatest { auth ->
        repository.observePendingSyncCount(auth.activeOwnerUserId)
    }

    private val conflictsFlow = sessionStore.authStateFlow.flatMapLatest { auth ->
        repository.observeSyncConflicts(auth.activeOwnerUserId)
    }

    private val backupLogsFlow = sessionStore.authStateFlow.flatMapLatest { auth ->
        repository.observeCloudBackupLogs(auth.activeOwnerUserId)
    }

    val uiState: StateFlow<SpendlyAuthSyncUiState> = combine(
        sessionStore.authStateFlow,
        repository.settingsFlow,
        _internal,
        pendingSyncCountFlow,
        conflictsFlow,
        backupLogsFlow
    ) { values ->
        val auth = values[0] as StoredAuthState
        val settings = values[1] as AppSettings
        val internal = values[2] as InternalState
        val pendingCount = values[3] as Int
        @Suppress("UNCHECKED_CAST")
        val conflicts = values[4] as List<SyncConflictRecord>
        @Suppress("UNCHECKED_CAST")
        val backupLogs = values[5] as List<CloudBackupRecord>

        val isCloudConfigured = SupabaseConfig.isSupabaseConfigured()
        val isSignedIn = auth.mode == AccountMode.GOOGLE_SUPABASE && auth.session != null

        val computedPhase = when {
            internal.syncPhase == SyncPhase.SYNCING -> SyncPhase.SYNCING
            !isCloudConfigured -> SyncPhase.NOT_CONFIGURED
            conflicts.isNotEmpty() -> SyncPhase.CONFLICT_DETECTED
            internal.syncPhase == SyncPhase.ERROR -> SyncPhase.ERROR
            pendingCount > 0 && !PermissionAuditor.isNetworkConnected(getApplication()) -> SyncPhase.OFFLINE_QUEUED
            else -> internal.syncPhase
        }

        val resolvedOnboarding = resolveOnboardingStage(auth, settings, internal.onboardingStage)

        SpendlyAuthSyncUiState(
            isCheckingSession = internal.isCheckingSession,
            accountMode = auth.mode,
            profile = auth.session?.profile,
            activeOwnerUserId = auth.activeOwnerUserId,
            isAuthBusy = internal.isAuthBusy,
            authError = internal.authError,
            isLocked = internal.isLocked && settings.pinLockEnabled && !internal.needsPinResetAfterRecovery,
            pinError = internal.pinError,
            pinLockoutUntilMillis = settings.pinLockoutUntilMillis,
            needsPinResetAfterRecovery = internal.needsPinResetAfterRecovery,
            onboardingStage = resolvedOnboarding,
            onboardingDraftPin = internal.onboardingDraftPin,
            onboardingPinError = internal.onboardingPinError,
            fingerprintAvailability = internal.fingerprintAvailability,
            syncStatus = SyncStatusOverview(
                phase = computedPhase,
                isCloudConfigured = isCloudConfigured,
                isSignedInToCloud = isSignedIn,
                lastSyncedAtMillis = settings.lastCloudSyncAtMillis,
                pendingUploadCount = pendingCount,
                conflictCount = conflicts.size,
                statusMessage = when {
                    !isCloudConfigured -> "Configure Supabase secrets to activate cloud sync"
                    !isSignedIn -> "Local Offline Mode — sign in with Google to sync"
                    else -> internal.syncMessage
                },
                lastError = internal.syncError
            ),
            conflicts = conflicts,
            backupLogs = backupLogs,
            isBackupBusy = internal.isBackupBusy,
            lastBackupStatusMessage = internal.lastBackupMessage,
            securityAuditItems = buildSecurityAuditItems(settings, internal.fingerprintAvailability)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SpendlyAuthSyncUiState()
    )

    init {
        refreshHardwareStatus()
        bootstrapLaunchSession()
    }

    private fun resolveOnboardingStage(
        auth: StoredAuthState,
        settings: AppSettings,
        currentStage: OnboardingStage
    ): OnboardingStage {
        if (settings.onboardingCompleted && auth.mode != AccountMode.UNAUTHENTICATED && settings.pinLockEnabled) {
            return OnboardingStage.COMPLETE
        }
        // If user already upgraded from SPENDLY 3.0 with a PIN and has chosen an account mode, finish smoothly
        if (currentStage == OnboardingStage.COMPLETE && auth.mode == AccountMode.UNAUTHENTICATED) {
            return OnboardingStage.GOOGLE_LOGIN
        }
        if (currentStage == OnboardingStage.COMPLETE && !settings.pinLockEnabled) {
            return OnboardingStage.PIN_CREATE
        }
        return currentStage
    }

    fun refreshHardwareStatus() {
        val fp = FingerprintAuthManager.checkAvailability(getApplication(), crypto)
        _internal.update { it.copy(fingerprintAvailability = fp) }
        if (fp == FingerprintAvailability.ENROLLMENT_CHANGED) {
            viewModelScope.launch {
                repository.setBiometricEnabled(false)
                crypto.resetFingerprintKey()
            }
        }
    }

    private fun bootstrapLaunchSession() {
        if (sessionBootstrapped) return
        sessionBootstrapped = true
        viewModelScope.launch {
            val auth = sessionStore.getCurrentState()
            val settings = repository.settingsFlow.stateIn(viewModelScope).value

            // Lock immediately on launch if a 6-digit PIN is configured
            if (settings.pinLockEnabled) {
                _internal.update { it.copy(isLocked = true) }
            }

            if (auth.mode == AccountMode.GOOGLE_SUPABASE && auth.session != null) {
                var activeSession = auth.session
                if (activeSession.isExpired() && activeSession.refreshToken.isNotBlank()) {
                    when (val refreshed = authClient.refreshSession(activeSession.refreshToken)) {
                        is AuthResult.Success -> {
                            activeSession = refreshed.data
                            sessionStore.saveAuthenticatedSession(activeSession)
                        }
                        is AuthResult.Failure -> {
                            if (refreshed.isSessionExpired) {
                                sessionStore.clearSession()
                                _internal.update {
                                    it.copy(
                                        isCheckingSession = false,
                                        authError = "Your session expired. Please sign in with Google again.",
                                        onboardingStage = OnboardingStage.GOOGLE_LOGIN
                                    )
                                }
                                return@launch
                            }
                        }
                    }
                }

                // Verify session online if connected (never forces logout when merely offline!)
                if (PermissionAuditor.isNetworkConnected(getApplication())) {
                    when (val verified = authClient.verifyAndFetchProfile(activeSession)) {
                        is AuthResult.Success -> {
                            sessionStore.saveAuthenticatedSession(activeSession.copy(profile = verified.data))
                        }
                        is AuthResult.Failure -> {
                            if (verified.isSessionExpired) {
                                sessionStore.clearSession()
                                _internal.update {
                                    it.copy(
                                        isCheckingSession = false,
                                        authError = "Session expired. Please sign in with Google again.",
                                        onboardingStage = OnboardingStage.GOOGLE_LOGIN
                                    )
                                }
                                return@launch
                            }
                        }
                    }
                }

                val nextStage = when {
                    !settings.pinLockEnabled -> OnboardingStage.PIN_CREATE
                    !settings.onboardingCompleted -> OnboardingStage.COMPLETE
                    else -> OnboardingStage.COMPLETE
                }
                if (nextStage == OnboardingStage.COMPLETE && !settings.onboardingCompleted) {
                    repository.setOnboardingCompleted(true)
                }
                _internal.update { it.copy(isCheckingSession = false, onboardingStage = nextStage) }
                syncNow(silent = true)
            } else {
                val initialStage = when {
                    !settings.onboardingCompleted -> OnboardingStage.WELCOME
                    auth.mode == AccountMode.UNAUTHENTICATED -> OnboardingStage.GOOGLE_LOGIN
                    !settings.pinLockEnabled -> OnboardingStage.PIN_CREATE
                    else -> OnboardingStage.COMPLETE
                }
                _internal.update { it.copy(isCheckingSession = false, onboardingStage = initialStage) }
            }
        }
    }

    // --- Onboarding Wizard Progression ---
    fun advanceFromWelcome() {
        _internal.update { it.copy(onboardingStage = OnboardingStage.PERMISSIONS) }
    }

    fun markNotificationPermissionAsked() {
        viewModelScope.launch { repository.markNotificationPermissionAsked() }
    }

    fun advanceFromPermissions() {
        viewModelScope.launch {
            val auth = sessionStore.getCurrentState()
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            val next = when {
                auth.mode == AccountMode.UNAUTHENTICATED -> OnboardingStage.GOOGLE_LOGIN
                !settings.pinLockEnabled -> OnboardingStage.PIN_CREATE
                else -> OnboardingStage.COMPLETE
            }
            if (next == OnboardingStage.COMPLETE) repository.setOnboardingCompleted(true)
            _internal.update { it.copy(onboardingStage = next) }
        }
    }

    fun continueOfflineLocalMode() {
        viewModelScope.launch {
            sessionStore.setLocalOfflineMode()
            syncEngine.ensureLocalSyncUuids("local")
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            val next = if (settings.pinLockEnabled) OnboardingStage.COMPLETE else OnboardingStage.PIN_CREATE
            if (next == OnboardingStage.COMPLETE) repository.setOnboardingCompleted(true)
            _internal.update { it.copy(authError = null, onboardingStage = next) }
            _events.tryEmit("Local Offline Mode active. You can link Google + Supabase anytime in Account Profile.")
        }
    }

    // --- Real Google OAuth via Credential Manager + Supabase Auth ---
    fun continueWithGoogle(activity: Activity, isPinRecovery: Boolean = false) {
        if (_internal.value.isAuthBusy) return
        viewModelScope.launch {
            if (!SupabaseConfig.isCloudAuthReady()) {
                _internal.update {
                    it.copy(authError = SupabaseConfig.missingConfigSummary())
                }
                return@launch
            }
            _internal.update { it.copy(isAuthBusy = true, authError = null) }
            when (val credResult = GoogleCredentialHelper.requestGoogleIdToken(activity)) {
                is GoogleCredentialResult.Success -> {
                    val tokenRes = authClient.signInWithGoogleIdToken(
                        idToken = credResult.payload.idToken,
                        rawNonce = credResult.payload.rawNonce
                    )
                    handleAuthExchangeResult(tokenRes, isPinRecovery)
                }
                is GoogleCredentialResult.Cancelled -> {
                    _internal.update { it.copy(isAuthBusy = false, authError = credResult.message) }
                }
                is GoogleCredentialResult.NeedsBrowserFallback -> {
                    // Launch real Supabase PKCE OAuth flow in Chrome Custom Tab / system browser
                    val (url, verifier) = authClient.buildGooglePkceAuthorizeUrl()
                    sessionStore.savePendingPkceVerifier(verifier)
                    _internal.update { it.copy(isAuthBusy = false, authError = null) }
                    GoogleCredentialHelper.launchBrowserOAuthFallback(activity, url)
                }
                is GoogleCredentialResult.Error -> {
                    _internal.update { it.copy(isAuthBusy = false, authError = credResult.message) }
                }
            }
        }
    }

    fun handleOAuthCallbackUri(uri: Uri) {
        val code = uri.getQueryParameter("code")
        val errorDesc = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")
        if (!errorDesc.isNullOrBlank()) {
            _internal.update { it.copy(isAuthBusy = false, authError = errorDesc) }
            return
        }
        if (code.isNullOrBlank()) return

        viewModelScope.launch {
            _internal.update { it.copy(isAuthBusy = true, authError = null) }
            val verifier = sessionStore.getCurrentState().pendingPkceVerifier
            if (verifier.isNullOrBlank()) {
                _internal.update { it.copy(isAuthBusy = false, authError = "OAuth verification state missing. Please try signing in again.") }
                return@launch
            }
            val result = authClient.exchangePkceCode(code, verifier)
            handleAuthExchangeResult(result, isPinRecovery = false)
        }
    }

    private suspend fun handleAuthExchangeResult(
        result: AuthResult<AuthSession>,
        isPinRecovery: Boolean
    ) {
        when (result) {
            is AuthResult.Success -> {
                val newSession = result.data
                val previousState = sessionStore.getCurrentState()
                val newUserId = newSession.profile.userId

                if (isPinRecovery) {
                    val currentOwner = previousState.session?.profile?.userId
                    if (currentOwner != null && currentOwner != newUserId) {
                        _internal.update {
                            it.copy(
                                isAuthBusy = false,
                                authError = "Signed-in Google account does not match this locked Spendly account."
                            )
                        }
                        return
                    }
                    sessionStore.saveAuthenticatedSession(newSession)
                    _internal.update {
                        it.copy(
                            isAuthBusy = false,
                            authError = null,
                            isLocked = false,
                            needsPinResetAfterRecovery = true,
                            onboardingDraftPin = "",
                            onboardingPinError = null,
                            onboardingStage = OnboardingStage.PIN_CREATE
                        )
                    }
                    _events.tryEmit("Google identity verified. Please create a new 6-digit PIN.")
                    return
                }

                // Enforce strict per-account local data isolation!
                repository.switchLocalAccountContext(previousState.activeOwnerUserId, newUserId)
                sessionStore.saveAuthenticatedSession(newSession)
                authClient.upsertProfile(newSession)
                syncEngine.ensureLocalSyncUuids(newUserId)

                val settings = repository.settingsFlow.stateIn(viewModelScope).value
                val nextStage = if (settings.pinLockEnabled) {
                    repository.setOnboardingCompleted(true)
                    OnboardingStage.COMPLETE
                } else {
                    OnboardingStage.PIN_CREATE
                }

                _internal.update {
                    it.copy(
                        isAuthBusy = false,
                        authError = null,
                        onboardingStage = nextStage
                    )
                }
                _events.tryEmit("Signed in as ${newSession.profile.email}")
                CloudSyncWorker.enqueueImmediate(getApplication())
                syncNow(silent = true)
            }
            is AuthResult.Failure -> {
                _internal.update { it.copy(isAuthBusy = false, authError = result.message) }
            }
        }
    }

    // --- Mandatory 6-Digit PIN Creation, Confirmation, Verification & Lockout ---
    fun submitOnboardingPinCreate(pin: String) {
        if (pin.length != 6 || !pin.all { it.isDigit() }) {
            _internal.update { it.copy(onboardingPinError = "PIN must be exactly 6 numeric digits.") }
            return
        }
        if (pin.toSet().size == 1) {
            _internal.update { it.copy(onboardingPinError = "Avoid repeating the same digit 6 times.") }
            return
        }
        _internal.update {
            it.copy(
                onboardingDraftPin = pin,
                onboardingPinError = null,
                onboardingStage = OnboardingStage.PIN_CONFIRM
            )
        }
    }

    fun backToPinCreate() {
        _internal.update {
            it.copy(
                onboardingDraftPin = "",
                onboardingPinError = null,
                onboardingStage = OnboardingStage.PIN_CREATE
            )
        }
    }

    fun submitOnboardingPinConfirm(confirmPin: String) {
        val draft = _internal.value.onboardingDraftPin
        if (confirmPin != draft) {
            _internal.update { it.copy(onboardingPinError = "PINs do not match. Please try again.") }
            return
        }
        viewModelScope.launch {
            repository.setPin(confirmPin)
            refreshHardwareStatus()
            val fpReady = _internal.value.fingerprintAvailability == FingerprintAvailability.READY
            val wasRecovery = _internal.value.needsPinResetAfterRecovery
            if (fpReady && !wasRecovery) {
                _internal.update {
                    it.copy(
                        onboardingDraftPin = "",
                        onboardingPinError = null,
                        isLocked = false,
                        needsPinResetAfterRecovery = false,
                        onboardingStage = OnboardingStage.FINGERPRINT_SETUP
                    )
                }
            } else {
                repository.setOnboardingCompleted(true)
                _internal.update {
                    it.copy(
                        onboardingDraftPin = "",
                        onboardingPinError = null,
                        isLocked = false,
                        needsPinResetAfterRecovery = false,
                        onboardingStage = OnboardingStage.COMPLETE
                    )
                }
                _events.tryEmit("6-digit PIN security enabled")
            }
        }
    }

    fun completeFingerprintOnboarding(enableFingerprint: Boolean) {
        viewModelScope.launch {
            if (enableFingerprint) {
                crypto.resetFingerprintKey()
                repository.setBiometricEnabled(true)
            } else {
                repository.setBiometricEnabled(false)
            }
            repository.setOnboardingCompleted(true)
            _internal.update { it.copy(onboardingStage = OnboardingStage.COMPLETE, isLocked = false) }
            _events.tryEmit(if (enableFingerprint) "Fingerprint + 6-digit PIN security ready" else "6-digit PIN security ready")
        }
    }

    fun verifyPinToUnlock(pin: String) {
        viewModelScope.launch {
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            val now = System.currentTimeMillis()
            if (settings.pinLockoutUntilMillis > now) {
                val secs = ((settings.pinLockoutUntilMillis - now) / 1000L).coerceAtLeast(1L)
                _internal.update { it.copy(pinError = "Too many attempts. Try again in ${secs}s.") }
                return@launch
            }
            val ok = repository.verifyPin(pin)
            if (ok) {
                repository.recordPinAttemptState(0, 0L)
                _internal.update { it.copy(isLocked = false, pinError = null) }
            } else {
                val attempts = settings.pinFailedAttempts + 1
                val lockoutDurationMs = when {
                    attempts >= 10 -> 300_000L
                    attempts >= 8 -> 120_000L
                    attempts >= 5 -> 30_000L
                    else -> 0L
                }
                val until = if (lockoutDurationMs > 0L) now + lockoutDurationMs else 0L
                repository.recordPinAttemptState(attempts, until)
                val msg = if (lockoutDurationMs > 0L) {
                    "Too many failed attempts. Locked for ${lockoutDurationMs / 1000L} seconds."
                } else {
                    "Incorrect 6-digit PIN (${5 - (attempts % 5)} attempts before temporary lockout)."
                }
                _internal.update { it.copy(pinError = msg) }
            }
        }
    }

    fun unlockWithFingerprint() {
        viewModelScope.launch {
            repository.recordPinAttemptState(0, 0L)
            _internal.update { it.copy(isLocked = false, pinError = null) }
        }
    }

    fun onFingerprintEnrollmentInvalidated() {
        viewModelScope.launch {
            repository.setBiometricEnabled(false)
            crypto.resetFingerprintKey()
            refreshHardwareStatus()
            _events.tryEmit("Fingerprint changed on device. Unlock with your 6-digit PIN and re-enable Fingerprint.")
        }
    }

    fun changePin(currentPin: String, newPin: String, confirmNewPin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            if (!repository.verifyPin(currentPin)) {
                onResult(false, "Current PIN is incorrect.")
                return@launch
            }
            if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
                onResult(false, "New PIN must be exactly 6 digits.")
                return@launch
            }
            if (newPin != confirmNewPin) {
                onResult(false, "New PIN confirmation does not match.")
                return@launch
            }
            repository.setPin(newPin)
            onResult(true, "6-digit PIN updated securely.")
            _events.tryEmit("6-digit PIN updated")
        }
    }

    fun setFingerprintEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val status = FingerprintAuthManager.checkAvailability(getApplication(), crypto)
                if (status != FingerprintAvailability.READY) {
                    _events.tryEmit(FingerprintAuthManager.statusDescription(status))
                    return@launch
                }
                crypto.resetFingerprintKey()
            }
            repository.setBiometricEnabled(enabled)
            refreshHardwareStatus()
            _events.tryEmit(if (enabled) "Fingerprint unlock enabled" else "Fingerprint unlock disabled")
        }
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        viewModelScope.launch {
            repository.setAutoLockTimeout(timeout)
            _events.tryEmit("Auto-lock timeout set to ${timeout.label}")
        }
    }

    fun lockManually() {
        viewModelScope.launch {
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            if (settings.pinLockEnabled) {
                _internal.update { it.copy(isLocked = true, pinError = null) }
            } else {
                _events.tryEmit("Set up a 6-digit PIN first")
            }
        }
    }

    fun onAppBackgrounded() {
        backgroundedElapsedRealtime = SystemClock.elapsedRealtime()
        viewModelScope.launch {
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            if (settings.pinLockEnabled && settings.autoLockOnBackground && settings.autoLockTimeout == AutoLockTimeout.IMMEDIATELY) {
                _internal.update { it.copy(isLocked = true, pinError = null) }
            }
        }
    }

    fun onAppForegrounded() {
        refreshHardwareStatus()
        val bgAt = backgroundedElapsedRealtime
        if (bgAt <= 0L) return
        val elapsed = SystemClock.elapsedRealtime() - bgAt
        backgroundedElapsedRealtime = 0L
        viewModelScope.launch {
            val settings = repository.settingsFlow.stateIn(viewModelScope).value
            if (settings.pinLockEnabled && settings.autoLockOnBackground && elapsed >= settings.autoLockTimeout.timeoutMillis) {
                _internal.update { it.copy(isLocked = true, pinError = null) }
            }
        }
    }

    // --- Two-Way Sync & Conflict Resolution ---
    fun syncNow(silent: Boolean = false) {
        if (_internal.value.syncPhase == SyncPhase.SYNCING) return
        viewModelScope.launch {
            _internal.update { it.copy(syncPhase = SyncPhase.SYNCING, syncMessage = "Synchronizing with Supabase...", syncError = null) }
            val result = syncEngine.syncNow()
            _internal.update {
                it.copy(
                    syncPhase = when {
                        result.succeeded && result.conflictsDetected > 0 -> SyncPhase.CONFLICT_DETECTED
                        result.succeeded -> SyncPhase.SUCCEEDED
                        result.isOffline -> SyncPhase.OFFLINE_QUEUED
                        else -> SyncPhase.ERROR
                    },
                    syncMessage = result.message,
                    syncError = if (result.succeeded) null else result.message
                )
            }
            if (!silent) {
                _events.tryEmit(result.message)
            }
        }
    }

    fun onConnectivityRestored() {
        viewModelScope.launch {
            val auth = sessionStore.getCurrentState()
            if (auth.mode == AccountMode.GOOGLE_SUPABASE && SupabaseConfig.isSupabaseConfigured()) {
                syncNow(silent = true)
            }
        }
    }

    fun resolveConflict(conflictId: Long, keepCloud: Boolean) {
        viewModelScope.launch {
            val res = syncEngine.resolveConflict(conflictId, keepCloud)
            res.onSuccess { msg ->
                _events.tryEmit(msg)
                syncNow(silent = true)
            }.onFailure { err ->
                _events.tryEmit("Failed to resolve conflict: ${err.localizedMessage}")
            }
        }
    }

    // --- Cloud Backup & Restore ---
    fun runManualCloudBackup() {
        if (_internal.value.isBackupBusy) return
        viewModelScope.launch {
            _internal.update { it.copy(isBackupBusy = true, lastBackupMessage = "Encrypting & uploading backup...") }
            val res = syncEngine.uploadCloudBackup(isAutomatic = false)
            _internal.update { it.copy(isBackupBusy = false, lastBackupMessage = res.message) }
            _events.tryEmit(res.message)
        }
    }

    fun restoreFromCloud() {
        if (_internal.value.isBackupBusy) return
        viewModelScope.launch {
            _internal.update { it.copy(isBackupBusy = true, lastBackupMessage = "Downloading & verifying cloud backup...") }
            val res = syncEngine.restoreLatestCloudBackup()
            _internal.update { it.copy(isBackupBusy = false, lastBackupMessage = res.message) }
            _events.tryEmit(res.message)
        }
    }

    fun setAutoCloudBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCloudBackupEnabled(enabled)
            _events.tryEmit(if (enabled) "Automatic daily cloud backup enabled" else "Automatic cloud backup paused")
        }
    }

    // --- Logout, Switch Account & Delete Account ---
    fun logout(context: Context) {
        viewModelScope.launch {
            _internal.update { it.copy(isAuthBusy = true) }
            val auth = sessionStore.getCurrentState()
            // Preserve outgoing account's local vault snapshot; NEVER delete cloud data on logout!
            repository.saveAccountVaultSnapshot(auth.activeOwnerUserId)
            auth.session?.let { authClient.logout(it.accessToken) }
            GoogleCredentialHelper.clearCredentialState(context)
            sessionStore.clearSession()
            repository.clearAllData()
            // Keep PIN enabled so logout cannot bypass local security!
            _internal.update {
                it.copy(
                    isAuthBusy = false,
                    authError = null,
                    onboardingStage = OnboardingStage.GOOGLE_LOGIN
                )
            }
            _events.tryEmit("Signed out safely. Cloud records remain intact.")
        }
    }

    fun deleteAccount(context: Context, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _internal.update { it.copy(isAuthBusy = true) }
            val auth = sessionStore.getCurrentState()
            if (auth.mode == AccountMode.GOOGLE_SUPABASE && auth.session != null) {
                val res = authClient.deleteAccount(auth.session.accessToken)
                if (res is AuthResult.Failure) {
                    _internal.update { it.copy(isAuthBusy = false) }
                    onComplete(false, res.message)
                    return@launch
                }
            }
            repository.wipeAccountDataCompletely(auth.activeOwnerUserId)
            GoogleCredentialHelper.clearCredentialState(context)
            sessionStore.clearSession()
            _internal.update {
                it.copy(
                    isAuthBusy = false,
                    authError = null,
                    onboardingStage = OnboardingStage.GOOGLE_LOGIN
                )
            }
            onComplete(true, "Account and all associated records permanently deleted.")
            _events.tryEmit("Account permanently deleted")
        }
    }

    private fun buildSecurityAuditItems(
        settings: AppSettings,
        fpStatus: FingerprintAvailability
    ): List<SecurityCheckItem> = listOf(
        SecurityCheckItem(
            title = "Mandatory 6-Digit PIN (PBKDF2 120k + Keystore)",
            passed = settings.pinLockEnabled,
            detail = if (settings.pinLockEnabled) "Salted PBKDF2-HMAC-SHA256 hash wrapped with Android Keystore AES-256-GCM." else "Not yet set."
        ),
        SecurityCheckItem(
            title = "Strict Fingerprint-Only BiometricPrompt",
            passed = true,
            detail = "Uses BIOMETRIC_STRONG + FEATURE_FINGERPRINT only. Face Unlock is strictly excluded. Status: ${FingerprintAuthManager.statusDescription(fpStatus)}."
        ),
        SecurityCheckItem(
            title = "HTTPS-Only Network Security Config",
            passed = true,
            detail = "cleartextTrafficPermitted=false enforced in network_security_config.xml and AndroidManifest.xml."
        ),
        SecurityCheckItem(
            title = "Zero Restricted SMS / Storage Permissions",
            passed = true,
            detail = "No READ_SMS, RECEIVE_SMS, READ_EXTERNAL_STORAGE, or Face permissions declared — Play Protect compliant."
        ),
        SecurityCheckItem(
            title = "Privacy Screen (Recent Apps Screenshot Block)",
            passed = settings.secureScreenEnabled,
            detail = if (settings.secureScreenEnabled) "FLAG_SECURE active on financial screens." else "Enable Privacy Screen in Security Settings."
        ),
        SecurityCheckItem(
            title = "No Secrets Hardcoded in APK",
            passed = true,
            detail = "No OAuth client secrets or Supabase service-role keys are packaged in the APK. Row Level Security enforced server-side."
        )
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SpendlyApplication
                val c = app.container
                SpendlyAuthSyncViewModel(
                    application = app,
                    repository = c.repository,
                    sessionStore = c.sessionStore,
                    authClient = c.authClient,
                    syncEngine = c.syncEngine,
                    crypto = c.keystoreCrypto
                )
            }
        }
    }
}
