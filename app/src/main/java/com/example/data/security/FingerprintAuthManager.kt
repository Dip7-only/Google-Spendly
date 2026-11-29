package com.example.data.security

import android.content.Context
import android.content.pm.PackageManager
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.domain.model.FingerprintAvailability

/**
 * Strict Fingerprint-Only Biometric Manager for SPENDLY 4.0.
 *
 * SECURITY POLICY:
 * - Supports ONLY hardware fingerprint authentication (BIOMETRIC_STRONG + FEATURE_FINGERPRINT).
 * - Strictly excludes Face Unlock / BIOMETRIC_WEAK / Class 2 face recognition.
 * - Uses Android Keystore CryptoObject to detect biometric enrollment changes.
 * - Always provides 6-digit PIN fallback.
 */
object FingerprintAuthManager {

    private const val ALLOWED_AUTHENTICATOR = BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun hasFingerprintHardware(context: Context): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    }

    fun checkAvailability(
        context: Context,
        crypto: KeystoreCrypto = KeystoreCrypto()
    ): FingerprintAvailability {
        if (!hasFingerprintHardware(context)) {
            return FingerprintAvailability.NO_HARDWARE
        }
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATOR)) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                if (crypto.isFingerprintEnrollmentInvalidated()) {
                    FingerprintAvailability.ENROLLMENT_CHANGED
                } else {
                    FingerprintAvailability.READY
                }
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> FingerprintAvailability.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> FingerprintAvailability.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> FingerprintAvailability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> FingerprintAvailability.SECURITY_UPDATE_REQUIRED
            else -> FingerprintAvailability.HARDWARE_UNAVAILABLE
        }
    }

    fun statusDescription(status: FingerprintAvailability): String = when (status) {
        FingerprintAvailability.READY -> "Fingerprint sensor ready"
        FingerprintAvailability.NO_HARDWARE -> "No fingerprint sensor on this device — use 6-digit PIN"
        FingerprintAvailability.NONE_ENROLLED -> "No fingerprints enrolled in Android Settings"
        FingerprintAvailability.HARDWARE_UNAVAILABLE -> "Fingerprint sensor temporarily unavailable"
        FingerprintAvailability.SECURITY_UPDATE_REQUIRED -> "Device security update required for fingerprint"
        FingerprintAvailability.ENROLLMENT_CHANGED -> "Device fingerprints changed — verify with 6-digit PIN to re-enable"
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Fingerprint Unlock",
        subtitle: String = "Touch the fingerprint sensor to unlock Spendly",
        crypto: KeystoreCrypto = KeystoreCrypto(),
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onEnrollmentInvalidated: () -> Unit = {}
    ) {
        val availability = checkAvailability(activity, crypto)
        if (availability == FingerprintAvailability.ENROLLMENT_CHANGED) {
            crypto.resetFingerprintKey()
            onEnrollmentInvalidated()
            onError("Your device fingerprints changed. Please unlock with your 6-digit PIN and re-enable Fingerprint.")
            return
        }
        if (availability != FingerprintAvailability.READY) {
            onError(statusDescription(availability))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    onError("Fingerprint not recognized. Try again or use your 6-digit PIN.")
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use 6-Digit PIN")
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATOR)
            .setConfirmationRequired(false)
            .build()

        try {
            val cipher = crypto.createFingerprintCipher()
            if (cipher != null) {
                prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } else {
                prompt.authenticate(promptInfo)
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            crypto.resetFingerprintKey()
            onEnrollmentInvalidated()
            onError("Device fingerprints changed. Verify with your 6-digit PIN to re-enable Fingerprint.")
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Fingerprint authentication unavailable. Use your 6-digit PIN.")
        }
    }
}
