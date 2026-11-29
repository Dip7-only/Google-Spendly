package com.example.ui.viewmodel

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.SpendlyApplication
import com.example.data.update.GitHubReleaseUpdateChecker
import com.example.data.update.UpdateCheckState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUpdateUiState(
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val installedApplicationId: String = BuildConfig.APPLICATION_ID,
    val deviceSdkInt: Int = Build.VERSION.SDK_INT,
    val configuredRepoSlug: String = "",
    val isRepoConfigured: Boolean = false,
    val installedCertShortFingerprint: String? = null,
    val checkState: UpdateCheckState = UpdateCheckState.Idle
)

class AppUpdateViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val checker = GitHubReleaseUpdateChecker(application)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _uiState = MutableStateFlow(
        AppUpdateUiState(
            configuredRepoSlug = checker.configuredRepoSlug(),
            isRepoConfigured = checker.isConfigured(),
            installedCertShortFingerprint = checker.installedSigningCertSha256()?.take(16)?.uppercase(),
            checkState = if (checker.isConfigured()) {
                UpdateCheckState.Idle
            } else {
                UpdateCheckState.NotConfigured(
                    "Set GITHUB_RELEASE_REPO (format: owner/repo) in Secrets or build via GitHub Actions to enable official GitHub Release update checks."
                )
            }
        )
    )
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    fun checkForUpdates() {
        if (_uiState.value.checkState is UpdateCheckState.Checking) return
        viewModelScope.launch {
            _uiState.update { it.copy(checkState = UpdateCheckState.Checking) }
            val result = checker.checkForUpdates()
            _uiState.update { it.copy(checkState = result) }
            when (result) {
                is UpdateCheckState.UpdateAvailable ->
                    _events.tryEmit("SPENDLY v${result.release.versionName} is available on GitHub Releases")
                is UpdateCheckState.UpToDate ->
                    _events.tryEmit("SPENDLY v${BuildConfig.VERSION_NAME} is up to date")
                is UpdateCheckState.IncompatibleRelease ->
                    _events.tryEmit("Update blocked: ${result.reason}")
                is UpdateCheckState.Error ->
                    _events.tryEmit(result.message)
                else -> Unit
            }
        }
    }

    fun openOfficialDownload(downloadUrl: String, repoSlug: String) {
        checker.openOfficialUpdateUrl(downloadUrl, repoSlug)
            .onSuccess {
                _events.tryEmit("Opening official GitHub Release in your browser — Android will ask for confirmation before installing.")
            }
            .onFailure { err ->
                _events.tryEmit("Could not open release link: ${err.localizedMessage ?: "Invalid URL"}")
            }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SpendlyApplication
                AppUpdateViewModel(app)
            }
        }
    }
}
