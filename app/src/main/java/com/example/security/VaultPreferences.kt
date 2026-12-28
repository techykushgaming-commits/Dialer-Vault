package com.example.security

import android.content.Context
import android.content.SharedPreferences
import com.example.DialerSecretCodeReceiver
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class DecoyPinEntry(
  val id: String,
  val label: String,
  val scope: String,
  val displayPin: String?,
)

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

  fun hasDecoyPin(): Boolean = getDecoyPins().isNotEmpty()

  fun getDecoyPins(): List<DecoyPinEntry> {
    val array = loadDecoyJsonArray()
    return buildList {
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id").ifBlank { continue }
        val label = obj.optString("label").ifBlank { "Fake Pin ${i + 1}" }
        val scope = SHARED_DECOY_SCOPE
        val encrypted = obj.optString("pinEncrypted", "")
        val displayPin =
          if (encrypted.isNotBlank()) VaultCrypto.decryptTextWithMasterKey(encrypted) else null
        add(DecoyPinEntry(id = id, label = label, scope = scope, displayPin = displayPin))
      }
    }
  }

  fun addDecoyPin(pin: String): DecoyPinEntry {
    val array = loadDecoyJsonArray()
    val nextIndex = findNextFakePinNumber(array)
    val id = UUID.randomUUID().toString()
    val scope = SHARED_DECOY_SCOPE
    val label = "Fake Pin $nextIndex"
    val encryptedPin =
      try {
        VaultCrypto.encryptTextWithMasterKey(pin)
      } catch (_: Exception) {
        ""
      }
    val obj =
      JSONObject()
        .put("id", id)
        .put("label", label)
        .put("scope", scope)
        .put("pinHash", VaultCrypto.hashSecret(pin))
        .put("pinEncrypted", encryptedPin)
    array.put(obj)
    saveDecoyJsonArray(array)
    return DecoyPinEntry(id = id, label = label, scope = scope, displayPin = pin)
  }

  fun setDecoyPin(pin: String) {
    addDecoyPin(pin)
  }

  fun removeDecoyPin(id: String) {
    val array = loadDecoyJsonArray()
    val updated = JSONArray()
    for (i in 0 until array.length()) {
      val obj = array.optJSONObject(i) ?: continue
      if (obj.optString("id") != id) updated.put(obj)
    }
    saveDecoyJsonArray(updated)
  }

  fun clearDecoyPin() {
    prefs
      .edit()
      .remove(KEY_DECOY_PIN_HASH)
      .remove(KEY_DECOY_PINS_JSON)
      .apply()
  }

  fun verifyDecoyPin(candidate: String): Boolean = findMatchingDecoyScope(candidate) != null

  fun findMatchingDecoyScope(candidate: String): String? {
    val array = loadDecoyJsonArray()
    for (i in 0 until array.length()) {
      val obj = array.optJSONObject(i) ?: continue
      val hash = obj.optString("pinHash", "")
      if (VaultCrypto.verifySecret(candidate, hash)) {
        return SHARED_DECOY_SCOPE
      }
    }
    return null
  }

  private fun loadDecoyJsonArray(): JSONArray {
    val raw = prefs.getString(KEY_DECOY_PINS_JSON, null)
    if (!raw.isNullOrBlank()) {
      return try {
        JSONArray(raw)
      } catch (_: Exception) {
        JSONArray()
      }
    }
    // Migrate legacy single decoy hash automatically on first access
    val legacyHash = prefs.getString(KEY_DECOY_PIN_HASH, null)
    val migrated = JSONArray()
    if (!legacyHash.isNullOrBlank()) {
      migrated.put(
        JSONObject()
          .put("id", "legacy_decoy_1")
          .put("label", "Fake Pin 1")
          .put("scope", "decoy")
          .put("pinHash", legacyHash)
          .put("pinEncrypted", "")
      )
      prefs
        .edit()
        .putString(KEY_DECOY_PINS_JSON, migrated.toString())
        .remove(KEY_DECOY_PIN_HASH)
        .apply()
    }
    return migrated
  }

  private fun saveDecoyJsonArray(array: JSONArray) {
    prefs.edit().putString(KEY_DECOY_PINS_JSON, array.toString()).apply()
  }

  private fun findNextFakePinNumber(array: JSONArray): Int {
    val used = mutableSetOf<Int>()
    for (i in 0 until array.length()) {
      val label = array.optJSONObject(i)?.optString("label").orEmpty()
      val match = Regex("Fake Pin (\\d+)").find(label)
      match?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { used.add(it) }
    }
    var n = 1
    while (n in used) n++
    return n
  }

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
    get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false)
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

  var defaultGridView: Boolean
    get() = prefs.getBoolean(KEY_DEFAULT_GRID_VIEW, true)
    set(value) = prefs.edit().putBoolean(KEY_DEFAULT_GRID_VIEW, value).apply()

  var showItemBadges: Boolean
    get() = prefs.getBoolean(KEY_SHOW_ITEM_BADGES, true)
    set(value) = prefs.edit().putBoolean(KEY_SHOW_ITEM_BADGES, value).apply()

  var autoPlayVideos: Boolean
    get() = prefs.getBoolean(KEY_AUTO_PLAY_VIDEOS, true)
    set(value) = prefs.edit().putBoolean(KEY_AUTO_PLAY_VIDEOS, value).apply()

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

  var shakeToLockEnabled: Boolean
    get() = prefs.getBoolean(KEY_SHAKE_TO_LOCK, false)
    set(value) = prefs.edit().putBoolean(KEY_SHAKE_TO_LOCK, value).apply()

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

  var breakInAlertsEnabled: Boolean
    get() = prefs.getBoolean(KEY_BREAK_IN_ALERTS_ENABLED, false)
    set(value) = prefs.edit().putBoolean(KEY_BREAK_IN_ALERTS_ENABLED, value).apply()

  var preferredSimSlot: Int
    get() = prefs.getInt(KEY_PREFERRED_SIM_SLOT, 0).coerceAtLeast(0)
    set(value) = prefs.edit().putInt(KEY_PREFERRED_SIM_SLOT, value.coerceAtLeast(0)).apply()

  var selectedDialerIconKey: String
    get() = prefs.getString(KEY_DIALER_ICON, DialerIconManager.DEFAULT_KEY) ?: DialerIconManager.DEFAULT_KEY
    set(value) = prefs.edit().putString(KEY_DIALER_ICON, value).apply()

  var givenStarRating: Int
    get() = prefs.getInt(KEY_GIVEN_STAR_RATING, 0).coerceIn(0, 5)
    set(value) = prefs.edit().putInt(KEY_GIVEN_STAR_RATING, value.coerceIn(0, 5)).apply()

  fun getAlbumCovers(): Map<Long, String> {
    val raw = prefs.getString(KEY_ALBUM_COVERS_JSON, null) ?: return emptyMap()
    return try {
      val obj = JSONObject(raw)
      val result = mutableMapOf<Long, String>()
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val albumId = k.toLongOrNull() ?: continue
        val coverKey = obj.optString(k, "")
        if (coverKey.isNotBlank()) result[albumId] = coverKey
      }
      result
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun setAlbumCover(albumId: Long, coverKey: String?) {
    val current = getAlbumCovers().toMutableMap()
    if (coverKey.isNullOrBlank()) current.remove(albumId) else current[albumId] = coverKey
    val obj = JSONObject()
    current.forEach { (id, key) -> obj.put(id.toString(), key) }
    prefs.edit().putString(KEY_ALBUM_COVERS_JSON, obj.toString()).apply()
  }

  fun getCategoryOrder(scope: String): List<Long> {
    val raw = prefs.getString("${KEY_CATEGORY_ORDER_PREFIX}$scope", null) ?: return emptyList()
    return try {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          add(array.getLong(i))
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun setCategoryOrder(scope: String, orderedIds: List<Long>) {
    val array = JSONArray()
    orderedIds.distinct().forEach { array.put(it) }
    prefs.edit().putString("${KEY_CATEGORY_ORDER_PREFIX}$scope", array.toString()).apply()
  }

  var wrappedDekBase64: String?
    get() = prefs.getString(KEY_WRAPPED_DEK, null)
    set(value) {
      if (value == null) prefs.edit().remove(KEY_WRAPPED_DEK).apply()
      else prefs.edit().putString(KEY_WRAPPED_DEK, value).apply()
    }

  var architectBypassActive: Boolean
    get() = prefs.getBoolean(KEY_ARCHITECT_BYPASS, false)
    set(value) = prefs.edit().putBoolean(KEY_ARCHITECT_BYPASS, value).apply()

  var removeTaskOnBackground: Boolean
    get() = prefs.getBoolean(KEY_REMOVE_TASK, true)
    set(value) = prefs.edit().putBoolean(KEY_REMOVE_TASK, value).apply()

  companion object {
    const val SHARED_DECOY_SCOPE = "decoy"
    private const val PREFS_NAME = "dialer_vault_prefs"
    private const val KEY_MAIN_PIN_HASH = "main_pin_hash"
    private const val KEY_DECOY_PIN_HASH = "decoy_pin_hash"
    private const val KEY_DECOY_PINS_JSON = "decoy_pins_json"
    private const val KEY_SECURITY_QUESTION = "security_question"
    private const val KEY_SECURITY_ANSWER_HASH = "security_answer_hash"
    private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
    private const val KEY_AUTO_LOCK = "auto_lock"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_SWIPE_TO_NEXT_VIDEO = "swipe_to_next_video"
    private const val KEY_DEFAULT_GRID_VIEW = "default_grid_view"
    private const val KEY_SHOW_ITEM_BADGES = "show_item_badges"
    private const val KEY_AUTO_PLAY_VIDEOS = "auto_play_videos"
    private const val KEY_DIALER_TRIGGER_MODE = "dialer_trigger_mode"
    private const val KEY_SECRET_DIALER_CODE = "secret_dialer_code"
    private const val KEY_FACEDOWN_LOCK = "facedown_lock_enabled"
    private const val KEY_SHAKE_TO_LOCK = "shake_to_lock_enabled"
    private const val KEY_FINGERPRINT_UNLOCK = "fingerprint_unlock_enabled"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_APP_LOCK_MODE = "app_lock_mode"
    private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_LOCKED_APP_PACKAGES = "locked_app_packages"
    private const val KEY_BREAK_IN_ALERTS_ENABLED = "break_in_alerts_enabled"
    private const val KEY_PREFERRED_SIM_SLOT = "preferred_sim_slot"
    private const val KEY_DIALER_ICON = "dialer_icon_key"
    private const val KEY_GIVEN_STAR_RATING = "given_star_rating"
    private const val KEY_ALBUM_COVERS_JSON = "album_covers_json"
    private const val KEY_CATEGORY_ORDER_PREFIX = "category_order_"
    private const val KEY_WRAPPED_DEK = "wrapped_dek_v2"
    private const val KEY_ARCHITECT_BYPASS = "architect_bypass_active"
    private const val KEY_REMOVE_TASK = "remove_task_on_background"
  }
}
