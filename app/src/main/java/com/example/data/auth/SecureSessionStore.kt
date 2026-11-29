package com.example.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AccountMode
import com.example.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.authVaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "spendly_auth_vault_v4")

data class StoredAuthState(
    val mode: AccountMode = AccountMode.UNAUTHENTICATED,
    val session: AuthSession? = null,
    val activeOwnerUserId: String = "local",
    val pendingPkceVerifier: String? = null
)

/**
 * Stores Supabase OAuth tokens encrypted at rest via Android Keystore AES-256-GCM.
 * Never logs access or refresh tokens.
 */
class SecureSessionStore(
    private val context: Context,
    private val crypto: KeystoreCrypto
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ACCOUNT_MODE = stringPreferencesKey("account_mode")
        val SESSION_ENCRYPTED = stringPreferencesKey("session_enc_v4")
        val ACTIVE_OWNER_ID = stringPreferencesKey("active_owner_user_id")
        val PKCE_VERIFIER_ENCRYPTED = stringPreferencesKey("pkce_verifier_enc")
    }

    val authStateFlow: Flow<StoredAuthState> = context.authVaultDataStore.data.map { prefs ->
        val mode = runCatching {
            AccountMode.valueOf(prefs[Keys.ACCOUNT_MODE] ?: AccountMode.UNAUTHENTICATED.name)
        }.getOrDefault(AccountMode.UNAUTHENTICATED)

        val encryptedSession = prefs[Keys.SESSION_ENCRYPTED].orEmpty()
        val session = if (encryptedSession.isNotBlank()) {
            runCatching {
                val decrypted = crypto.decryptSecret(encryptedSession)
                if (decrypted.isNotBlank()) json.decodeFromString<AuthSession>(decrypted) else null
            }.getOrNull()
        } else null

        val ownerId = when {
            mode == AccountMode.GOOGLE_SUPABASE && session != null -> session.profile.userId
            mode == AccountMode.LOCAL_OFFLINE -> "local"
            else -> prefs[Keys.ACTIVE_OWNER_ID] ?: "local"
        }

        val pkceEnc = prefs[Keys.PKCE_VERIFIER_ENCRYPTED].orEmpty()
        val pkce = if (pkceEnc.isNotBlank()) crypto.decryptSecret(pkceEnc).ifBlank { null } else null

        StoredAuthState(
            mode = if (mode == AccountMode.GOOGLE_SUPABASE && session == null) AccountMode.UNAUTHENTICATED else mode,
            session = session,
            activeOwnerUserId = ownerId,
            pendingPkceVerifier = pkce
        )
    }

    suspend fun getCurrentState(): StoredAuthState = authStateFlow.first()

    suspend fun saveAuthenticatedSession(session: AuthSession) {
        val encoded = json.encodeToString(session)
        val encrypted = crypto.encryptSecret(encoded)
        context.authVaultDataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_MODE] = AccountMode.GOOGLE_SUPABASE.name
            prefs[Keys.SESSION_ENCRYPTED] = encrypted
            prefs[Keys.ACTIVE_OWNER_ID] = session.profile.userId
            prefs.remove(Keys.PKCE_VERIFIER_ENCRYPTED)
        }
    }

    suspend fun setLocalOfflineMode() {
        context.authVaultDataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_MODE] = AccountMode.LOCAL_OFFLINE.name
            prefs[Keys.ACTIVE_OWNER_ID] = "local"
            prefs.remove(Keys.SESSION_ENCRYPTED)
            prefs.remove(Keys.PKCE_VERIFIER_ENCRYPTED)
        }
    }

    suspend fun savePendingPkceVerifier(verifier: String) {
        val encrypted = crypto.encryptSecret(verifier)
        context.authVaultDataStore.edit { prefs ->
            prefs[Keys.PKCE_VERIFIER_ENCRYPTED] = encrypted
        }
    }

    suspend fun clearSession() {
        context.authVaultDataStore.edit { prefs ->
            prefs[Keys.ACCOUNT_MODE] = AccountMode.UNAUTHENTICATED.name
            prefs.remove(Keys.SESSION_ENCRYPTED)
            prefs.remove(Keys.PKCE_VERIFIER_ENCRYPTED)
        }
    }
}
