package com.example.data.legal

import android.os.Build
import com.example.BuildConfig
import com.example.data.update.GitHubRepoValidator

enum class SupportInquiryType(val label: String, val subjectPrefix: String) {
    BUG_REPORT("Report a Bug", "[SPENDLY Bug Report]"),
    FEEDBACK("Send Feedback", "[SPENDLY Feedback]"),
    PRIVACY_QUERY("Privacy & Data Query", "[SPENDLY Privacy / DPDP Query]"),
    GENERAL_SUPPORT("Contact Support", "[SPENDLY Support]")
}

data class ResolvedSupportConfig(
    val supportEmail: String?,
    val privacyContactEmail: String?,
    val privacyPolicyUrl: String?,
    val developerName: String?,
    val grievanceOfficerName: String?,
    val githubRepoSlug: String?
) {
    val githubIssuesUrl: String?
        get() = githubRepoSlug?.let { "https://github.com/$it/issues/new" }

    val githubRepoUrl: String?
        get() = githubRepoSlug?.let { "https://github.com/$it" }

    fun effectiveEmailFor(type: SupportInquiryType): String? = when (type) {
        SupportInquiryType.PRIVACY_QUERY -> privacyContactEmail ?: supportEmail
        else -> supportEmail ?: privacyContactEmail
    }

    val hasAnyDirectChannel: Boolean
        get() = supportEmail != null || privacyContactEmail != null || githubIssuesUrl != null
}

/**
 * Resolves publisher support, legal, and grievance metadata strictly from build configuration.
 * Never fabricates placeholder emails, domains, or developer identities.
 */
object SpendlySupportConfig {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun current(): ResolvedSupportConfig = resolve(
        rawSupportEmail = BuildConfig.SUPPORT_EMAIL,
        rawPrivacyEmail = BuildConfig.PRIVACY_CONTACT_EMAIL,
        rawPrivacyUrl = BuildConfig.PRIVACY_POLICY_URL,
        rawDeveloperName = BuildConfig.DEVELOPER_NAME,
        rawGrievanceOfficer = BuildConfig.GRIEVANCE_OFFICER_NAME,
        rawGithubRepo = BuildConfig.GITHUB_RELEASE_REPO
    )

    fun resolve(
        rawSupportEmail: String,
        rawPrivacyEmail: String,
        rawPrivacyUrl: String,
        rawDeveloperName: String,
        rawGrievanceOfficer: String,
        rawGithubRepo: String
    ): ResolvedSupportConfig {
        return ResolvedSupportConfig(
            supportEmail = sanitizeEmail(rawSupportEmail),
            privacyContactEmail = sanitizeEmail(rawPrivacyEmail),
            privacyPolicyUrl = sanitizeHttpsUrl(rawPrivacyUrl),
            developerName = sanitizeText(rawDeveloperName),
            grievanceOfficerName = sanitizeText(rawGrievanceOfficer),
            githubRepoSlug = sanitizeRepo(rawGithubRepo)
        )
    }

    fun sanitizeText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.endsWith("_PLACEHOLDER") || trimmed.equals("null", ignoreCase = true)) {
            return null
        }
        return trimmed
    }

    fun sanitizeEmail(raw: String): String? {
        val clean = sanitizeText(raw) ?: return null
        return clean.takeIf { EMAIL_REGEX.matches(it) }
    }

    fun sanitizeHttpsUrl(raw: String): String? {
        val clean = sanitizeText(raw) ?: return null
        if (!clean.startsWith("https://", ignoreCase = true)) return null
        if (clean.any { it.isWhitespace() }) return null
        val hostPart = clean.removePrefix("https://").substringBefore("/")
        if (!hostPart.contains(".") || hostPart.startsWith(".") || hostPart.endsWith(".")) return null
        return clean
    }

    fun sanitizeRepo(raw: String): String? {
        val clean = sanitizeText(raw) ?: return null
        return clean.takeIf { GitHubRepoValidator.isValidRepoSlug(it) }
    }

    /**
     * Builds a clean, privacy-safe support or bug report body containing ONLY user-entered
     * description and optional non-sensitive app/device diagnostics (zero financial records).
     */
    fun buildSupportMessageBody(
        inquiryType: SupportInquiryType,
        userMessage: String,
        includeDiagnostics: Boolean,
        appVersionName: String = BuildConfig.VERSION_NAME,
        appVersionCode: Int = BuildConfig.VERSION_CODE,
        androidRelease: String = Build.VERSION.RELEASE ?: "Unknown",
        sdkInt: Int = Build.VERSION.SDK_INT,
        deviceLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        isOnline: Boolean = true
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Category: ${inquiryType.label}")
        sb.appendLine()
        sb.appendLine(userMessage.trim().ifBlank { "(Describe your issue, feedback, or privacy request here)" })
        if (includeDiagnostics) {
            sb.appendLine()
            sb.appendLine("--- Non-Sensitive App Diagnostics ---")
            sb.appendLine("App: SPENDLY v$appVersionName (versionCode $appVersionCode)")
            sb.appendLine("Package: ${BuildConfig.APPLICATION_ID}")
            sb.appendLine("Android: $androidRelease (API $sdkInt)")
            sb.appendLine("Device: ${deviceLabel.ifBlank { "Android Device" }}")
            sb.appendLine("Network: ${if (isOnline) "Online" else "Offline"}")
            sb.appendLine("Note: No transactions, balances, PINs, or financial data are attached.")
        }
        return sb.toString().trim()
    }
}
