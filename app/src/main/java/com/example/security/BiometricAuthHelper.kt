package com.example.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Helper around AndroidX BiometricPrompt for optional fingerprint / biometric vault unlock.
 */
object BiometricAuthHelper {
  private const val ALLOWED_AUTHENTICATORS =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or
      BiometricManager.Authenticators.BIOMETRIC_WEAK

  sealed interface Availability {
    data object Available : Availability

    data class Unavailable(val message: String) : Availability
  }

  fun checkAvailability(context: Context): Availability {
    val manager = BiometricManager.from(context)
    return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
      BiometricManager.BIOMETRIC_SUCCESS -> Availability.Available
      BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
      BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
        Availability.Unavailable("Fingerprint sensor is not available on this device.")
      BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
        Availability.Unavailable("No fingerprint enrolled. Add one in your phone Settings first.")
      BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
        Availability.Unavailable("A security update is required to use biometrics.")
      else -> Availability.Unavailable("Biometric unlock is currently unavailable.")
    }
  }

  fun prompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeButtonText: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          super.onAuthenticationError(errorCode, errString)
          if (
            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
              errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
              errorCode != BiometricPrompt.ERROR_CANCELED
          ) {
            onError(errString.toString())
          }
        }
      }

    val promptInfo =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(negativeButtonText)
        .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
        .build()

    BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
  }
}
