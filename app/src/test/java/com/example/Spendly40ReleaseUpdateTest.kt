package com.example

import com.example.data.update.GitHubReleaseMetadata
import com.example.data.update.GitHubRepoValidator
import com.example.data.update.ReleaseCompatibilityValidator
import com.example.data.update.ReleaseManifestDto
import com.example.data.update.SemanticVersion
import com.example.data.update.UpdateCompatibilityResult
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Spendly40ReleaseUpdateTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val validCert = "a".repeat(64)
    private val otherCert = "b".repeat(64)
    private val validSha = "0123456789abcdef".repeat(4)

    private fun sampleRelease(
        versionName: String = "4.1.0",
        versionCode: Int? = 5,
        applicationId: String? = "com.aistudio.spendly.kpxmvr",
        minSdk: Int? = 26,
        htmlReleaseUrl: String = "https://github.com/myorg/spendly-android/releases/tag/v4.1.0",
        apkFileName: String? = "SPENDLY-v4.1.0-release.apk",
        apkDownloadUrl: String? = "https://github.com/myorg/spendly-android/releases/download/v4.1.0/SPENDLY-v4.1.0-release.apk",
        signingCertSha256: String? = validCert
    ) = GitHubReleaseMetadata(
        repositorySlug = "myorg/spendly-android",
        tagName = "v$versionName",
        versionName = versionName,
        versionCode = versionCode,
        applicationId = applicationId,
        minSdk = minSdk,
        publishedAtIso = "2026-12-01T10:00:00Z",
        releaseNotes = "- New budget charts\n- Performance improvements",
        htmlReleaseUrl = htmlReleaseUrl,
        apkFileName = apkFileName,
        apkDownloadUrl = apkDownloadUrl,
        apkSizeBytes = 24_000_000L,
        apkSha256 = validSha,
        signingCertSha256 = signingCertSha256,
        verifiedViaManifest = true
    )

    @Test
    fun semanticVersionParsesAndOrdersFutureReleasesCorrectly() {
        val v400 = SemanticVersion.parseOrNull("v4.0.0")
        val v410 = SemanticVersion.parseOrNull("4.1.0")
        val v420 = SemanticVersion.parseOrNull("v4.2")
        val v500 = SemanticVersion.parseOrNull("v5.0.0")

        assertNotNull(v400)
        assertNotNull(v410)
        assertNotNull(v420)
        assertNotNull(v500)
        assertTrue(v400!! < v410!!)
        assertTrue(v410 < v420!!)
        assertTrue(v420 < v500!!)
        assertNull(SemanticVersion.parseOrNull("not-a-version"))
    }

    @Test
    fun gitHubRepoAndHttpsUrlAllowlistEnforcesStrictSecurity() {
        assertTrue(GitHubRepoValidator.isValidRepoSlug("acme-finance/spendly-android"))
        assertFalse(GitHubRepoValidator.isValidRepoSlug("GITHUB_RELEASE_REPO_PLACEHOLDER"))
        assertFalse(GitHubRepoValidator.isValidRepoSlug("../evil/repo"))
        assertFalse(GitHubRepoValidator.isValidRepoSlug("no-slash"))

        assertTrue(
            GitHubRepoValidator.isTrustedGitHubHttpsUrl(
                "https://github.com/myorg/spendly-android/releases/download/v4.1.0/SPENDLY-v4.1.0-release.apk",
                "myorg/spendly-android"
            )
        )
        assertTrue(
            GitHubRepoValidator.isTrustedGitHubHttpsUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-123/test.apk",
                "myorg/spendly-android"
            )
        )
        assertFalse(
            GitHubRepoValidator.isTrustedGitHubHttpsUrl(
                "http://github.com/myorg/spendly-android/releases/tag/v4.1.0",
                "myorg/spendly-android"
            )
        )
        assertFalse(
            GitHubRepoValidator.isTrustedGitHubHttpsUrl(
                "https://evil-mirror.example.com/SPENDLY-v4.1.0-release.apk",
                "myorg/spendly-android"
            )
        )
        assertFalse(
            GitHubRepoValidator.isTrustedGitHubHttpsUrl(
                "https://github.com/otherorg/other-repo/releases/tag/v4.1.0",
                "myorg/spendly-android"
            )
        )
    }

    @Test
    fun compatibleNewerReleaseWithMatchingSignaturePassesAllChecks() {
        val result = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(result is UpdateCompatibilityResult.Compatible)
        val compatible = result as UpdateCompatibilityResult.Compatible
        assertTrue(compatible.signatureVerifiedMatch)
        assertTrue(compatible.checksPassed.size >= 4)
    }

    @Test
    fun sameOrOlderVersionReportsUpToDate() {
        val same = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(versionName = "4.0.0", versionCode = 4),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(same is UpdateCompatibilityResult.UpToDate)

        val downgrade = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(versionName = "3.0.0", versionCode = 3),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(downgrade is UpdateCompatibilityResult.UpToDate)
    }

    @Test
    fun mismatchedApplicationIdBlocksUpdateToProtectUserData() {
        val result = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(applicationId = "com.other.fakeapp"),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(result is UpdateCompatibilityResult.Incompatible)
        assertTrue((result as UpdateCompatibilityResult.Incompatible).reason.contains("Package ID mismatch"))
    }

    @Test
    fun deviceBelowMinSdkBlocksIncompatibleApk() {
        val result = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(minSdk = 33),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 30,
            installedSigningCertSha256 = validCert
        )
        assertTrue(result is UpdateCompatibilityResult.Incompatible)
        assertTrue((result as UpdateCompatibilityResult.Incompatible).reason.contains("Requires Android API 33"))
    }

    @Test
    fun untrustedApkHostOrMissingApkIsBlocked() {
        val badHost = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(apkDownloadUrl = "https://untrusted.host/spendly.apk"),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(badHost is UpdateCompatibilityResult.Incompatible)

        val missingApk = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(apkFileName = null, apkDownloadUrl = null),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = validCert
        )
        assertTrue(missingApk is UpdateCompatibilityResult.Incompatible)
    }

    @Test
    fun differentSigningCertProducesExplicitSignatureMismatchWarning() {
        val result = ReleaseCompatibilityValidator.evaluate(
            release = sampleRelease(signingCertSha256 = validCert),
            installedApplicationId = "com.aistudio.spendly.kpxmvr",
            installedVersionName = "4.0.0",
            installedVersionCode = 4,
            deviceSdkInt = 34,
            installedSigningCertSha256 = otherCert
        )
        assertTrue(result is UpdateCompatibilityResult.SignatureMismatch)
        assertTrue((result as UpdateCompatibilityResult.SignatureMismatch).warningMessage.contains("Back up"))
    }

    @Test
    fun releaseManifestJsonDeserializesExactWorkflowSchema() {
        val raw = """
            {
              "schemaVersion": 1,
              "applicationId": "com.aistudio.spendly.kpxmvr",
              "versionName": "4.1.0",
              "versionCode": 5,
              "minSdk": 26,
              "targetSdk": 36,
              "tagName": "v4.1.0",
              "publishedAt": "2026-12-01T12:00:00Z",
              "apkFileName": "SPENDLY-v4.1.0-release.apk",
              "apkSha256": "$validSha",
              "apkSizeBytes": 24123456,
              "aabFileName": "SPENDLY-v4.1.0-release.aab",
              "aabSha256": "$validSha",
              "signingCertSha256": "$validCert",
              "releaseNotes": "- Added budget insights"
            }
        """.trimIndent()
        val parsed = json.decodeFromString<ReleaseManifestDto>(raw)
        assertEquals("com.aistudio.spendly.kpxmvr", parsed.applicationId)
        assertEquals("4.1.0", parsed.versionName)
        assertEquals(5, parsed.versionCode)
        assertEquals(26, parsed.minSdk)
        assertEquals("SPENDLY-v4.1.0-release.apk", parsed.apkFileName)
        assertEquals(validCert, parsed.signingCertSha256)
    }
}
