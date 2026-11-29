package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.security.BackupCrypto
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

data class GoogleSignInCredentialPayload(
    val idToken: String,
    val rawNonce: String,
    val displayName: String?,
    val email: String?,
    val profilePictureUrl: String?
)

sealed interface GoogleCredentialResult {
    data class Success(val payload: GoogleSignInCredentialPayload) : GoogleCredentialResult
    data class Cancelled(val message: String = "Google sign-in was cancelled.") : GoogleCredentialResult
    data class NeedsBrowserFallback(val reason: String) : GoogleCredentialResult
    data class Error(val message: String) : GoogleCredentialResult
}

/**
 * Uses official Jetpack Credential Manager + Google Identity Services (`GetSignInWithGoogleOption`)
 * with a cryptographically secure SHA-256 nonce for Supabase Google OAuth verification.
 */
object GoogleCredentialHelper {

    suspend fun requestGoogleIdToken(activity: Activity): GoogleCredentialResult {
        if (!SupabaseConfig.isGoogleOAuthConfigured()) {
            return GoogleCredentialResult.Error(SupabaseConfig.missingConfigSummary())
        }
        val rawNonce = BackupCrypto.generateSecureRandomUrlSafe(32)
        val hashedNonce = BackupCrypto.sha256Hex(rawNonce)

        val googleOption = GetSignInWithGoogleOption.Builder(SupabaseConfig.googleWebClientId)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        return try {
            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleCredentialResult.Success(
                    GoogleSignInCredentialPayload(
                        idToken = googleCred.idToken,
                        rawNonce = rawNonce,
                        displayName = googleCred.displayName,
                        email = googleCred.id,
                        profilePictureUrl = googleCred.profilePictureUri?.toString()
                    )
                )
            } else {
                GoogleCredentialResult.Error("Unexpected credential type returned by Google Identity Services.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleCredentialResult.Cancelled()
        } catch (e: NoCredentialException) {
            GoogleCredentialResult.NeedsBrowserFallback(
                e.localizedMessage ?: "No Google account found on device Credential Manager."
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Google Sign-In failed."
            if (msg.contains("Developer console is not set up", ignoreCase = true) ||
                msg.contains("16:", ignoreCase = true)
            ) {
                GoogleCredentialResult.Error(
                    "Google Sign-In configuration mismatch: verify your Android SHA-1 fingerprint and GOOGLE_WEB_CLIENT_ID in Google Cloud Console."
                )
            } else {
                GoogleCredentialResult.Error(msg)
            }
        }
    }

    suspend fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    fun launchBrowserOAuthFallback(context: Context, authorizeUrl: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authorizeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
