package io.github.hexrelic.scorch.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Thin wrapper over androidx.biometric. No keystore-bound CryptoObject is used: this gate is a
 * local authorisation check on destructive actions, not an encryption boundary. Scorch stores no
 * secrets, so binding a key here would give the appearance of protection without the substance.
 *
 * Every entry point is total. androidx.biometric throws IllegalArgumentException for some
 * authenticator combinations on API 28 and 29, and OEM biometric HALs are a reliable source of
 * surprises, so nothing here is allowed to propagate an exception into composition.
 */
object BiometricGate {

    enum class Availability { AVAILABLE, NO_HARDWARE, NOT_ENROLLED, TEMPORARILY_UNAVAILABLE, UNKNOWN }

    private fun authenticators(allowCredential: Boolean): Int =
        if (allowCredential) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        }

    fun availability(context: Context, allowCredential: Boolean): Availability {
        val code = runCatching {
            BiometricManager.from(context).canAuthenticate(authenticators(allowCredential))
        }.getOrElse { return Availability.UNKNOWN }

        return when (code) {
            BiometricManager.BIOMETRIC_SUCCESS -> Availability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            -> Availability.NO_HARDWARE

            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Availability.NOT_ENROLLED
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> Availability.UNKNOWN
            else -> Availability.TEMPORARILY_UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        allowCredential: Boolean,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        runCatching {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult,
                    ) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        onFailure(errString.toString())
                    }
                },
            )
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setConfirmationRequired(false)
                .setAllowedAuthenticators(authenticators(allowCredential))
            if (!allowCredential) builder.setNegativeButtonText("Cancel")
            prompt.authenticate(builder.build())
        }.onFailure { error ->
            onFailure(error.message ?: error.javaClass.simpleName)
        }
    }
}
