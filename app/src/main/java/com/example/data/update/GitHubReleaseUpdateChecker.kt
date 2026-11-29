package com.example.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Real HTTPS update-check client using GitHub's official Releases REST API
 * and SPENDLY's `release-manifest.json` artifact.
 *
 * Security & Play Policy guarantees:
 * - Never installs APKs silently.
 * - Never declares REQUEST_INSTALL_PACKAGES or performs Dynamic Code Loading.
 * - Opens only allowlisted HTTPS `github.com/<owner>/<repo>/releases/...` URLs
 *   in Android's browser so Android handles download & explicit user installation consent.
 */
class GitHubReleaseUpdateChecker(
    private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun configuredRepoSlug(): String = BuildConfig.GITHUB_RELEASE_REPO.trim()

    fun isConfigured(): Boolean = GitHubRepoValidator.isValidRepoSlug(configuredRepoSlug())

    fun installedSigningCertSha256(): String? = runCatching {
        val pm = context.packageManager
        val pkgName = context.packageName
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val signatures = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            signatures?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        certBytes?.let { bytes ->
            MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }
        }
    }.getOrNull()

    suspend fun checkForUpdates(): UpdateCheckState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val repo = configuredRepoSlug()
        if (!GitHubRepoValidator.isValidRepoSlug(repo)) {
            return@withContext UpdateCheckState.NotConfigured(
                reason = "Set GITHUB_RELEASE_REPO (format: owner/repo) in Secrets or build via GitHub Actions to enable official GitHub Release update checks."
            )
        }

        val apiUrl = "https://api.github.com/repos/$repo/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SPENDLY-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckState.Error(
                        message = "No published GitHub Releases found yet for $repo. Push tag v${BuildConfig.VERSION_NAME} to publish the first release.",
                        checkedAtMillis = now
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckState.Error(
                        message = "GitHub Releases API returned HTTP ${response.code}. Please try again later.",
                        checkedAtMillis = now
                    )
                }
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) {
                    return@withContext UpdateCheckState.Error(
                        message = "Empty response from GitHub Releases API.",
                        checkedAtMillis = now
                    )
                }
                parseAndEvaluateRelease(repo, bodyStr, now)
            }
        }.getOrElse { err ->
            UpdateCheckState.Error(
                message = "Unable to check GitHub Releases: ${err.localizedMessage ?: "Network unavailable"}",
                checkedAtMillis = now
            )
        }
    }

    private fun parseAndEvaluateRelease(
        repo: String,
        releaseJson: String,
        checkedAtMillis: Long
    ): UpdateCheckState {
        val root = json.parseToJsonElement(releaseJson).jsonObject
        val isDraft = root["draft"]?.jsonPrimitive?.booleanOrNull ?: false
        val isPrerelease = root["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false
        if (isDraft || isPrerelease) {
            return UpdateCheckState.Error(
                message = "Latest GitHub entry is a draft or prerelease and was skipped for safety.",
                checkedAtMillis = checkedAtMillis
            )
        }

        val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val releaseBody = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val assets = root["assets"]?.jsonArray.orEmpty()

        var apkName: String? = null
        var apkDownloadUrl: String? = null
        var apkSizeBytes = 0L
        var manifestUrl: String? = null

        assets.forEach { element ->
            val obj = element.jsonObject
            val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = obj["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
            when {
                name.equals("release-manifest.json", ignoreCase = true) -> {
                    manifestUrl = url
                }
                name.endsWith(".apk", ignoreCase = true) && apkDownloadUrl == null -> {
                    apkName = name
                    apkDownloadUrl = url
                    apkSizeBytes = size
                }
            }
        }

        val manifest = manifestUrl?.let { fetchReleaseManifest(repo, it) }

        val metadata = GitHubReleaseMetadata(
            repositorySlug = repo,
            tagName = manifest?.tagName?.takeIf { it.isNotBlank() } ?: tagName,
            versionName = manifest?.versionName?.takeIf { it.isNotBlank() } ?: tagName.removePrefix("v"),
            versionCode = manifest?.versionCode?.takeIf { it > 0 },
            applicationId = manifest?.applicationId?.takeIf { it.isNotBlank() },
            minSdk = manifest?.minSdk?.takeIf { it > 0 },
            publishedAtIso = manifest?.publishedAt?.takeIf { it.isNotBlank() } ?: publishedAt,
            releaseNotes = when {
                releaseBody.isNotBlank() -> releaseBody
                !manifest?.releaseNotes.isNullOrBlank() -> manifest!!.releaseNotes
                else -> "Official signed SPENDLY release published on GitHub."
            },
            htmlReleaseUrl = htmlUrl,
            apkFileName = manifest?.apkFileName?.takeIf { it.isNotBlank() } ?: apkName,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = if (apkSizeBytes > 0L) apkSizeBytes else (manifest?.apkSizeBytes ?: 0L),
            apkSha256 = manifest?.apkSha256?.takeIf { it.isNotBlank() },
            signingCertSha256 = manifest?.signingCertSha256?.takeIf { it.isNotBlank() },
            verifiedViaManifest = manifest != null
        )

        return when (
            val verdict = ReleaseCompatibilityValidator.evaluate(
                release = metadata,
                installedApplicationId = BuildConfig.APPLICATION_ID,
                installedVersionName = BuildConfig.VERSION_NAME,
                installedVersionCode = BuildConfig.VERSION_CODE,
                deviceSdkInt = Build.VERSION.SDK_INT,
                installedSigningCertSha256 = installedSigningCertSha256()
            )
        ) {
            is UpdateCompatibilityResult.UpToDate -> UpdateCheckState.UpToDate(
                latestVersionName = verdict.latestVersionName,
                latestTagName = verdict.latestTagName,
                publishedAtIso = verdict.publishedAtIso,
                checkedAtMillis = checkedAtMillis
            )
            is UpdateCompatibilityResult.Compatible -> UpdateCheckState.UpdateAvailable(
                release = verdict.release,
                signatureVerifiedMatch = verdict.signatureVerifiedMatch,
                signatureWarning = null,
                checksPassed = verdict.checksPassed,
                checkedAtMillis = checkedAtMillis
            )
            is UpdateCompatibilityResult.SignatureMismatch -> UpdateCheckState.UpdateAvailable(
                release = verdict.release,
                signatureVerifiedMatch = false,
                signatureWarning = verdict.warningMessage,
                checksPassed = verdict.checksPassed,
                checkedAtMillis = checkedAtMillis
            )
            is UpdateCompatibilityResult.Incompatible -> UpdateCheckState.IncompatibleRelease(
                release = verdict.release,
                reason = verdict.reason,
                checkedAtMillis = checkedAtMillis
            )
        }
    }

    private fun fetchReleaseManifest(repo: String, url: String): ReleaseManifestDto? {
        if (!GitHubRepoValidator.isTrustedGitHubHttpsUrl(url, repo)) return null
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "SPENDLY-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val text = resp.body?.string().orEmpty()
                if (text.isBlank() || text.length > 64_000) return null
                json.decodeFromString<ReleaseManifestDto>(text)
            }
        }.getOrNull()
    }

    /**
     * Opens ONLY a verified HTTPS official GitHub Release URL in the user's browser.
     * Android's standard download manager and system Package Installer handle explicit user consent.
     */
    fun openOfficialUpdateUrl(targetUrl: String, repoSlug: String): Result<Unit> {
        if (!GitHubRepoValidator.isTrustedGitHubHttpsUrl(targetUrl, repoSlug)) {
            return Result.failure(IllegalArgumentException("Blocked untrusted update URL"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
