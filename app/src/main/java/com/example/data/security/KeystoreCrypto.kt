package com.example.data.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreCrypto {

    private val notesKeyAlias = "SpendlyNotesMasterKey"
    private val securityKeyAlias = "SpendlySecurityMasterKeyV4"
    private val fingerprintKeyAlias = "SpendlyFingerprintKeyV4"
    private val prefix = "enc1:"

    private val isKeystoreAvailable: Boolean by lazy {
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            true
        }.getOrDefault(false)
    }

    fun isKeystoreReady(): Boolean = isKeystoreAvailable

    fun encrypt(plainText: String): String = encryptWithAlias(plainText, notesKeyAlias)

    fun decrypt(storedValue: String): String = decryptWithAlias(storedValue, notesKeyAlias)

    /**
     * Encrypts sensitive authentication secrets (session tokens, PIN salt/hash)
     * with a dedicated Android Keystore AES-256-GCM key.
     */
    fun encryptSecret(plainText: String): String = encryptWithAlias(plainText, securityKeyAlias)

    fun decryptSecret(storedValue: String): String = decryptWithAlias(storedValue, securityKeyAlias)

    /**
     * Prepares an Android Keystore AES-GCM cipher bound strictly to enrolled strong biometrics.
     * Throws KeyPermanentlyInvalidatedException if the user added or changed fingerprints,
     * allowing Spendly 4.0 to require 6-digit PIN verification before re-enabling fingerprint unlock.
     */
    fun createFingerprintCipher(): Cipher? {
        if (!isKeystoreAvailable) return null
        val key = getOrCreateFingerprintKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher
    }

    fun resetFingerprintKey() {
        if (!isKeystoreAvailable) return
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(fingerprintKeyAlias)) {
                ks.deleteEntry(fingerprintKeyAlias)
            }
        }
    }

    fun isFingerprintEnrollmentInvalidated(): Boolean {
        if (!isKeystoreAvailable) return false
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(fingerprintKeyAlias, null) as? SecretKey ?: return false
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, existing)
            false
        } catch (_: KeyPermanentlyInvalidatedException) {
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun encryptWithAlias(plainText: String, alias: String): String {
        if (plainText.isEmpty()) return ""
        if (!isKeystoreAvailable) return plainText
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey(alias))
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            prefix + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault(plainText)
    }

    private fun decryptWithAlias(storedValue: String, alias: String): String {
        if (storedValue.isEmpty()) return ""
        if (!storedValue.startsWith(prefix)) return storedValue
        if (!isKeystoreAvailable) return ""
        return runCatching {
            val raw = Base64.decode(storedValue.removePrefix(prefix), Base64.NO_WRAP)
            if (raw.size <= 12) return ""
            val iv = raw.copyOfRange(0, 12)
            val cipherBytes = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(alias), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun getOrCreateAesKey(alias: String): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun getOrCreateFingerprintKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(fingerprintKeyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            fingerprintKeyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        }
        generator.init(builder.build())
        return generator.generateKey()
    }
}
