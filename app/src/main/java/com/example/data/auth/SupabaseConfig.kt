package com.example.data.auth

import com.example.BuildConfig

/**
 * Reads Supabase and Google OAuth public client identifiers from BuildConfig (populated via .env).
 * NEVER stores OAuth client secrets or Supabase service-role keys.
 */
object SupabaseConfig {

    const val OAUTH_REDIRECT_URI = "com.aistudio.spendly.kpxmvr://auth-callback"

    val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val supabaseAnonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val googleWebClientId: String
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()

    fun isSupabaseConfigured(): Boolean {
        val url = supabaseUrl
        val key = supabaseAnonKey
        if (url.isBlank() || key.isBlank()) return false
        if (url.contains("PLACEHOLDER", ignoreCase = true) || key.contains("PLACEHOLDER", ignoreCase = true)) {
            return false
        }
        return url.startsWith("https://") && key.length >= 20
    }

    fun isGoogleOAuthConfigured(): Boolean {
        val id = googleWebClientId
        if (id.isBlank() || id.contains("PLACEHOLDER", ignoreCase = true)) return false
        return id.endsWith(".apps.googleusercontent.com")
    }

    fun isCloudAuthReady(): Boolean = isSupabaseConfigured() && isGoogleOAuthConfigured()

    fun missingConfigSummary(): String {
        val missing = mutableListOf<String>()
        if (!isSupabaseConfigured()) {
            missing += "SUPABASE_URL & SUPABASE_ANON_KEY"
        }
        if (!isGoogleOAuthConfigured()) {
            missing += "GOOGLE_WEB_CLIENT_ID"
        }
        return if (missing.isEmpty()) {
            "Supabase & Google OAuth configured"
        } else {
            "Add ${missing.joinToString(", ")} in the Secrets panel (see SPENDLY_4_0_MASTER_DELIVERY_REPORT.md)."
        }
    }
}
