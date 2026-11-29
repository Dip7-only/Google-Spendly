package com.example.data.auth

import com.example.data.security.BackupCrypto
import com.example.domain.model.AuthSession
import com.example.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>
    data class Failure(val message: String, val isSessionExpired: Boolean = false) : AuthResult<Nothing>
}

/**
 * Real HTTPS client for Supabase GoTrue Auth & PostgREST profile endpoints.
 * Uses only the public anon key and authenticated user Bearer JWTs — never a service-role key.
 */
class SupabaseAuthClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Exchanges a real Google OAuth ID token obtained from Jetpack Credential Manager
     * with Supabase Auth (`/auth/v1/token?grant_type=id_token`).
     */
    suspend fun signInWithGoogleIdToken(
        idToken: String,
        rawNonce: String
    ): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val payload = buildJsonObject {
            put("provider", "google")
            put("id_token", idToken)
            put("nonce", rawNonce)
        }.toString()

        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/auth/v1/token?grant_type=id_token")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeSessionRequest(request)
    }

    /**
     * Builds a PKCE OAuth URL for Google Sign-In browser fallback (`spendly://auth-callback`).
     */
    fun buildGooglePkceAuthorizeUrl(): Pair<String, String> {
        val codeVerifier = BackupCrypto.generateSecureRandomUrlSafe(48)
        val codeChallenge = BackupCrypto.sha256Base64Url(codeVerifier)
        val encodedRedirect = URLEncoder.encode(SupabaseConfig.OAUTH_REDIRECT_URI, "UTF-8")
        val url = "${SupabaseConfig.supabaseUrl}/auth/v1/authorize" +
            "?provider=google" +
            "&redirect_to=$encodedRedirect" +
            "&code_challenge=$codeChallenge" +
            "&code_challenge_method=s256" +
            "&access_type=offline" +
            "&prompt=select_account"
        return url to codeVerifier
    }

    /**
     * Exchanges a PKCE authorization code returned to our Android deep-link callback.
     */
    suspend fun exchangePkceCode(
        authCode: String,
        codeVerifier: String
    ): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val payload = buildJsonObject {
            put("auth_code", authCode)
            put("code_verifier", codeVerifier)
        }.toString()

        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/auth/v1/token?grant_type=pkce")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeSessionRequest(request)
    }

    /**
     * Refreshes an expired Supabase session using its encrypted refresh token.
     */
    suspend fun refreshSession(refreshToken: String): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val payload = buildJsonObject {
            put("refresh_token", refreshToken)
        }.toString()

        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/auth/v1/token?grant_type=refresh_token")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        executeSessionRequest(request)
    }

    /**
     * Verifies the active session against Supabase `/auth/v1/user` and retrieves fresh profile fields.
     */
    suspend fun verifyAndFetchProfile(session: AuthSession): AuthResult<UserProfile> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/auth/v1/user")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return@withContext AuthResult.Failure("Session expired. Please sign in again.", isSessionExpired = true)
                }
                if (!response.isSuccessful) {
                    return@withContext AuthResult.Failure(extractSupabaseError(body, "Unable to verify session (${response.code})."))
                }
                val userObj = json.parseToJsonElement(body).jsonObject
                AuthResult.Success(parseUserProfile(userObj))
            }
        }.getOrElse { err ->
            AuthResult.Failure("Network error verifying session: ${err.localizedMessage ?: "offline"}")
        }
    }

    /**
     * Upserts the user's profile row into `public.profiles` (protected by RLS `auth.uid() = user_id`).
     */
    suspend fun upsertProfile(session: AuthSession): AuthResult<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val payload = buildJsonObject {
            put("user_id", session.profile.userId)
            put("email", session.profile.email)
            put("full_name", session.profile.fullName)
            put("avatar_url", session.profile.avatarUrl)
        }.toString()

        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/rest/v1/profiles?on_conflict=user_id")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    AuthResult.Success(Unit)
                } else {
                    val body = response.body?.string().orEmpty()
                    AuthResult.Failure(extractSupabaseError(body, "Profile sync failed (${response.code})."))
                }
            }
        }.getOrElse { err ->
            AuthResult.Failure("Profile sync error: ${err.localizedMessage ?: "offline"}")
        }
    }

    /**
     * Revokes the current session token in Supabase Auth without deleting cloud financial data.
     */
    suspend fun logout(accessToken: String): AuthResult<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) return@withContext AuthResult.Success(Unit)
        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/auth/v1/logout")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer $accessToken")
            .post("{}".toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 401) {
                    AuthResult.Success(Unit)
                } else {
                    AuthResult.Failure("Server logout failed (${response.code}).")
                }
            }
        }.getOrElse { err ->
            AuthResult.Failure("Network error during logout: ${err.localizedMessage ?: "offline"}")
        }
    }

    /**
     * Permanently deletes the authenticated user's cloud records and Supabase auth user
     * via the RLS-verified `delete_my_account` RPC function.
     */
    suspend fun deleteAccount(accessToken: String): AuthResult<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext AuthResult.Failure(SupabaseConfig.missingConfigSummary())
        }
        val request = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/rest/v1/rpc/delete_my_account")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .post("{}".toRequestBody(jsonMediaType))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    AuthResult.Success(Unit)
                } else if (response.code == 401 || response.code == 403) {
                    AuthResult.Failure("Session expired. Sign in again to delete your account.", isSessionExpired = true)
                } else {
                    AuthResult.Failure(extractSupabaseError(body, "Account deletion failed (${response.code}). Ensure the SPENDLY 4.0 SQL migration has been applied."))
                }
            }
        }.getOrElse { err ->
            AuthResult.Failure("Network error deleting account: ${err.localizedMessage ?: "offline"}")
        }
    }

    private fun executeSessionRequest(request: Request): AuthResult<AuthSession> {
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val isExpired = response.code == 401 || response.code == 403
                    return AuthResult.Failure(
                        extractSupabaseError(body, "Authentication failed (${response.code})."),
                        isSessionExpired = isExpired
                    )
                }
                val root = json.parseToJsonElement(body).jsonObject
                val accessToken = root["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val refreshToken = root["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val expiresAt = root["expires_at"]?.jsonPrimitive?.longOrNull
                    ?: ((System.currentTimeMillis() / 1000L) + (root["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L))
                val userObj = root["user"]?.jsonObject
                    ?: return AuthResult.Failure("Supabase returned an incomplete user payload.")

                if (accessToken.isBlank()) {
                    return AuthResult.Failure("Supabase returned an empty access token.")
                }

                val profile = parseUserProfile(userObj)
                AuthResult.Success(
                    AuthSession(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAtEpochSeconds = expiresAt,
                        profile = profile
                    )
                )
            }
        }.getOrElse { err ->
            AuthResult.Failure("Unable to reach Supabase Auth: ${err.localizedMessage ?: "Check your internet connection"}")
        }
    }

    private fun parseUserProfile(userObj: JsonObject): UserProfile {
        val userId = userObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val email = userObj["email"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val createdAt = userObj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val meta = userObj["user_metadata"]?.jsonObject
        val fullName = meta?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("name")?.jsonPrimitive?.contentOrNull
            ?: email.substringBefore("@").ifBlank { "Spendly User" }
        val avatarUrl = meta?.get("avatar_url")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("picture")?.jsonPrimitive?.contentOrNull
            ?: ""
        val emailVerified = meta?.get("email_verified")?.jsonPrimitive?.booleanOrNull
            ?: !userObj["email_confirmed_at"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()

        return UserProfile(
            userId = userId,
            email = email,
            fullName = fullName,
            avatarUrl = avatarUrl,
            emailVerified = emailVerified,
            createdAtIso = createdAt
        )
    }

    private fun extractSupabaseError(body: String, fallback: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error_description"]?.jsonPrimitive?.contentOrNull
                ?: obj["msg"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: obj["error"]?.jsonPrimitive?.contentOrNull
                ?: fallback
        }.getOrDefault(fallback)
    }
}
