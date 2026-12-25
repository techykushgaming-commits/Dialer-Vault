package com.example.security

import android.content.Context
import android.content.SharedPreferences

/**
 * Private preference store holding salted PBKDF2 hashes of passcodes and
 * security toggles. Never stores plaintext PINs or recovery answers.
 */
class VaultPreferences(context: Context) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun hasMainPin(): Boolean = !prefs.getString(KEY_MAIN_PIN_HASH, null).isNullOrBlank()

  fun setMainPin(pin: String) {
    prefs.edit().putString(KEY_MAIN_PIN_HASH, VaultCrypto.hashSecret(pin)).apply()
  }

  fun verifyMainPin(candidate: String): Boolean =
    VaultCrypto.verifySecret(candidate, prefs.getString(KEY_MAIN_PIN_HASH, null))

  fun hasDecoyPin(): Boolean = !prefs.getString(KEY_DECOY_PIN_HASH, null).isNullOrBlank()

  fun setDecoyPin(pin: String) {
    prefs.edit().putString(KEY_DECOY_PIN_HASH, VaultCrypto.hashSecret(pin)).apply()
  }

  fun clearDecoyPin() {
    prefs.edit().remove(KEY_DECOY_PIN_HASH).apply()
  }

  fun verifyDecoyPin(candidate: String): Boolean =
    VaultCrypto.verifySecret(candidate, prefs.getString(KEY_DECOY_PIN_HASH, null))

  fun getSecurityQuestion(): String? = prefs.getString(KEY_SECURITY_QUESTION, null)

  fun hasSecurityQuestion(): Boolean =
    !getSecurityQuestion().isNullOrBlank() &&
      !prefs.getString(KEY_SECURITY_ANSWER_HASH, null).isNullOrBlank()

  fun setSecurityQuestionAndAnswer(question: String, answer: String) {
    val normalized = answer.trim().lowercase()
    prefs
      .edit()
      .putString(KEY_SECURITY_QUESTION, question.trim())
      .putString(KEY_SECURITY_ANSWER_HASH, VaultCrypto.hashSecret(normalized))
      .apply()
  }

  fun verifySecurityAnswer(answer: String): Boolean =
    VaultCrypto.verifySecret(
      answer.trim().lowercase(),
      prefs.getString(KEY_SECURITY_ANSWER_HASH, null),
    )

  var blockScreenshots: Boolean
    get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true)
    set(value) = prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, value).apply()

  var autoLockOnBackground: Boolean
    get() = prefs.getBoolean(KEY_AUTO_LOCK, true)
    set(value) = prefs.edit().putBoolean(KEY_AUTO_LOCK, value).apply()

  var hapticsEnabled: Boolean
    get() = prefs.getBoolean(KEY_HAPTICS, true)
    set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

  var wrappedDekBase64: String?
    get() = prefs.getString(KEY_WRAPPED_DEK, null)
    set(value) {
      if (value == null) prefs.edit().remove(KEY_WRAPPED_DEK).apply()
      else prefs.edit().putString(KEY_WRAPPED_DEK, value).apply()
    }

  companion object {
    private const val PREFS_NAME = "dialer_vault_prefs"
    private const val KEY_MAIN_PIN_HASH = "main_pin_hash"
    private const val KEY_DECOY_PIN_HASH = "decoy_pin_hash"
    private const val KEY_SECURITY_QUESTION = "security_question"
    private const val KEY_SECURITY_ANSWER_HASH = "security_answer_hash"
    private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
    private const val KEY_AUTO_LOCK = "auto_lock"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_WRAPPED_DEK = "wrapped_dek_v2"
  }
}
