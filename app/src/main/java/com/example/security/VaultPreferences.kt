package com.example.security

import android.content.Context
import android.content.SharedPreferences
import com.example.DialerSecretCodeReceiver

enum class DialerTriggerMode(val storageValue: String) {
  OFF("off"),
  NOTIFICATION("notification"),
  DIRECT_LAUNCH("direct_launch");

  companion object {
    fun fromStorage(value: String?): DialerTriggerMode =
      entries.firstOrNull { it.storageValue == value } ?: OFF
  }
}

enum class AppThemeMode(val storageValue: String) {
  DARK("dark"),
  LIGHT("light"),
  SYSTEM("system");

  companion object {
    fun fromStorage(value: String?): AppThemeMode =
      entries.firstOrNull { it.storageValue == value } ?: DARK
  }
}

enum class AppLockMode(val storageValue: String) {
  BASIC("basic"),
  CAMOUFLAGE("camouflage");

  companion object {
    fun fromStorage(value: String?): AppLockMode =
      entries.firstOrNull { it.storageValue == value } ?: BASIC
  }
}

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

  var swipeToNextVideo: Boolean
    get() = prefs.getBoolean(KEY_SWIPE_TO_NEXT_VIDEO, true)
    set(value) = prefs.edit().putBoolean(KEY_SWIPE_TO_NEXT_VIDEO, value).apply()

  var dialerTriggerMode: DialerTriggerMode
    get() = DialerTriggerMode.fromStorage(prefs.getString(KEY_DIALER_TRIGGER_MODE, null))
    set(value) = prefs.edit().putString(KEY_DIALER_TRIGGER_MODE, value.storageValue).apply()

  var secretDialerCode: String
    get() {
      val saved = prefs.getString(KEY_SECRET_DIALER_CODE, null)
      return if (saved in DialerSecretCodeReceiver.SUPPORTED_CODES) saved!!
      else DialerSecretCodeReceiver.DEFAULT_CODE
    }
    set(value) {
      val valid =
        if (value in DialerSecretCodeReceiver.SUPPORTED_CODES) value
        else DialerSecretCodeReceiver.DEFAULT_CODE
      prefs.edit().putString(KEY_SECRET_DIALER_CODE, valid).apply()
    }

  var facedownLockEnabled: Boolean
    get() = prefs.getBoolean(KEY_FACEDOWN_LOCK, false)
    set(value) = prefs.edit().putBoolean(KEY_FACEDOWN_LOCK, value).apply()

  var fingerprintUnlockEnabled: Boolean
    get() = prefs.getBoolean(KEY_FINGERPRINT_UNLOCK, false)
    set(value) = prefs.edit().putBoolean(KEY_FINGERPRINT_UNLOCK, value).apply()

  var themeMode: AppThemeMode
    get() = AppThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null))
    set(value) = prefs.edit().putString(KEY_THEME_MODE, value.storageValue).apply()

  var appLockMode: AppLockMode
    get() = AppLockMode.fromStorage(prefs.getString(KEY_APP_LOCK_MODE, null))
    set(value) = prefs.edit().putString(KEY_APP_LOCK_MODE, value.storageValue).apply()

  var appLockEnabled: Boolean
    get() = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
    set(value) = prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, value).apply()

  var lockedAppPackages: Set<String>
    get() = prefs.getStringSet(KEY_LOCKED_APP_PACKAGES, emptySet())?.toSet() ?: emptySet()
    set(value) = prefs.edit().putStringSet(KEY_LOCKED_APP_PACKAGES, HashSet(value)).apply()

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
    private const val KEY_SWIPE_TO_NEXT_VIDEO = "swipe_to_next_video"
    private const val KEY_DIALER_TRIGGER_MODE = "dialer_trigger_mode"
    private const val KEY_SECRET_DIALER_CODE = "secret_dialer_code"
    private const val KEY_FACEDOWN_LOCK = "facedown_lock_enabled"
    private const val KEY_FINGERPRINT_UNLOCK = "fingerprint_unlock_enabled"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_APP_LOCK_MODE = "app_lock_mode"
    private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_LOCKED_APP_PACKAGES = "locked_app_packages"
    private const val KEY_WRAPPED_DEK = "wrapped_dek_v2"
  }
}
