package com.example.browser

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Patterns
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class SearchEngine(
  val storageValue: String,
  val displayName: String,
  val searchUrlPrefix: String,
) {
  DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
  BRAVE("brave", "Brave Search", "https://search.brave.com/search?q="),
  STARTPAGE("startpage", "Startpage", "https://www.startpage.com/sp/search?query="),
  GOOGLE("google", "Google", "https://www.google.com/search?q=");

  fun buildSearchUrl(query: String): String = searchUrlPrefix + Uri.encode(query.trim())

  companion object {
    fun fromStorage(value: String?): SearchEngine =
      entries.firstOrNull { it.storageValue == value } ?: DUCKDUCKGO
  }
}

data class BrowserTabInfo(
  val id: String = UUID.randomUUID().toString(),
  val url: String = "",
  val title: String = "New Tab",
  val isIncognito: Boolean = false,
  val isDesktopMode: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class BrowserBookmark(
  val id: String = UUID.randomUUID().toString(),
  val url: String,
  val title: String,
  val createdAt: Long = System.currentTimeMillis(),
)

data class BrowserHistoryEntry(
  val id: String = UUID.randomUUID().toString(),
  val url: String,
  val title: String,
  val visitedAt: Long = System.currentTimeMillis(),
)

data class QuickShortcut(
  val title: String,
  val url: String,
  val badge: String,
)

val DefaultQuickShortcuts =
  listOf(
    QuickShortcut("DuckDuckGo", "https://duckduckgo.com", "D"),
    QuickShortcut("Wikipedia", "https://en.m.wikipedia.org", "W"),
    QuickShortcut("GitHub", "https://github.com", "G"),
    QuickShortcut("Reddit", "https://www.reddit.com", "R"),
    QuickShortcut("YouTube", "https://m.youtube.com", "Y"),
    QuickShortcut("Hacker News", "https://news.ycombinator.com", "H"),
  )

/**
 * Lightweight domain-based ad & tracker shield used inside WebView.shouldInterceptRequest.
 */
object TrackerBlocker {
  private val blockedSuffixes =
    listOf(
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "google-analytics.com",
      "googletagmanager.com",
      "googletagservices.com",
      "adservice.google.com",
      "connect.facebook.net",
      "graph.facebook.com",
      "pixel.facebook.com",
      "scorecardresearch.com",
      "quantserve.com",
      "criteo.com",
      "outbrain.com",
      "taboola.com",
      "adnxs.com",
      "rubiconproject.com",
      "pubmatic.com",
      "hotjar.com",
      "mixpanel.com",
      "segment.io",
      "amplitude.com",
    )

  fun shouldBlock(uri: Uri?): Boolean {
    val host = uri?.host?.lowercase() ?: return false
    return blockedSuffixes.any { suffix -> host == suffix || host.endsWith(".$suffix") }
  }
}

/**
 * Resolves user input in the address bar into either a safe http/https URL or a search query URL.
 */
fun resolveAddressInput(rawInput: String, engine: SearchEngine): String {
  val trimmed = rawInput.trim()
  if (trimmed.isEmpty()) return ""
  val lower = trimmed.lowercase()
  if (lower.startsWith("https://") || lower.startsWith("http://")) {
    return trimmed
  }
  val hasSpaces = trimmed.any { it.isWhitespace() }
  val looksLikeDomain =
    !hasSpaces && (Patterns.DOMAIN_NAME.matcher(trimmed).matches() || lower == "localhost")
  return if (looksLikeDomain) {
    "https://$trimmed"
  } else {
    engine.buildSearchUrl(trimmed)
  }
}

/**
 * Private per-vault-scope persistence for saved browser tabs, bookmarks, history,
 * search engine preference, and tracker shield toggle.
 */
class BrowserStore(context: Context, private val scope: String) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun scopedKey(name: String): String = "${scope}_$name"

  var searchEngine: SearchEngine
    get() = SearchEngine.fromStorage(prefs.getString(scopedKey(KEY_SEARCH_ENGINE), null))
    set(value) = prefs.edit().putString(scopedKey(KEY_SEARCH_ENGINE), value.storageValue).apply()

  var trackerShieldEnabled: Boolean
    get() = prefs.getBoolean(scopedKey(KEY_TRACKER_SHIELD), true)
    set(value) = prefs.edit().putBoolean(scopedKey(KEY_TRACKER_SHIELD), value).apply()

  var saveHistoryEnabled: Boolean
    get() = prefs.getBoolean(scopedKey(KEY_SAVE_HISTORY), true)
    set(value) = prefs.edit().putBoolean(scopedKey(KEY_SAVE_HISTORY), value).apply()

  fun loadSavedTabs(): List<BrowserTabInfo> {
    val raw = prefs.getString(scopedKey(KEY_SAVED_TABS), null) ?: return listOf(BrowserTabInfo())
    return try {
      val arr = JSONArray(raw)
      val list = mutableListOf<BrowserTabInfo>()
      for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        list.add(
          BrowserTabInfo(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            url = obj.optString("url"),
            title = obj.optString("title").ifBlank { "New Tab" },
            isIncognito = false,
            isDesktopMode = obj.optBoolean("isDesktopMode", false),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
          )
        )
      }
      if (list.isEmpty()) listOf(BrowserTabInfo()) else list
    } catch (_: Exception) {
      listOf(BrowserTabInfo())
    }
  }

  fun loadActiveTabId(tabs: List<BrowserTabInfo>): String {
    val saved = prefs.getString(scopedKey(KEY_ACTIVE_TAB_ID), null)
    return tabs.firstOrNull { it.id == saved }?.id ?: tabs.first().id
  }

  fun saveTabs(tabs: List<BrowserTabInfo>, activeTabId: String) {
    // Incognito tabs are intentionally never written to disk
    val persistable = tabs.filter { !it.isIncognito }
    val arr = JSONArray()
    persistable.forEach { tab ->
      arr.put(
        JSONObject()
          .put("id", tab.id)
          .put("url", tab.url)
          .put("title", tab.title)
          .put("isDesktopMode", tab.isDesktopMode)
          .put("updatedAt", tab.updatedAt)
      )
    }
    val safeActive =
      persistable.firstOrNull { it.id == activeTabId }?.id ?: persistable.firstOrNull()?.id.orEmpty()
    prefs
      .edit()
      .putString(scopedKey(KEY_SAVED_TABS), arr.toString())
      .putString(scopedKey(KEY_ACTIVE_TAB_ID), safeActive)
      .apply()
  }

  fun loadBookmarks(): List<BrowserBookmark> {
    val raw = prefs.getString(scopedKey(KEY_BOOKMARKS), null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val url = obj.optString("url")
          if (url.isNotBlank()) {
            add(
              BrowserBookmark(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                url = url,
                title = obj.optString("title").ifBlank { url },
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
              )
            )
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun saveBookmarks(bookmarks: List<BrowserBookmark>) {
    val arr = JSONArray()
    bookmarks.forEach { bm ->
      arr.put(
        JSONObject()
          .put("id", bm.id)
          .put("url", bm.url)
          .put("title", bm.title)
          .put("createdAt", bm.createdAt)
      )
    }
    prefs.edit().putString(scopedKey(KEY_BOOKMARKS), arr.toString()).apply()
  }

  fun loadHistory(): List<BrowserHistoryEntry> {
    val raw = prefs.getString(scopedKey(KEY_HISTORY), null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val url = obj.optString("url")
          if (url.isNotBlank()) {
            add(
              BrowserHistoryEntry(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                url = url,
                title = obj.optString("title").ifBlank { url },
                visitedAt = obj.optLong("visitedAt", System.currentTimeMillis()),
              )
            )
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun saveHistory(history: List<BrowserHistoryEntry>) {
    val arr = JSONArray()
    history.take(MAX_HISTORY_ITEMS).forEach { entry ->
      arr.put(
        JSONObject()
          .put("id", entry.id)
          .put("url", entry.url)
          .put("title", entry.title)
          .put("visitedAt", entry.visitedAt)
      )
    }
    prefs.edit().putString(scopedKey(KEY_HISTORY), arr.toString()).apply()
  }

  fun clearHistory() {
    prefs.edit().remove(scopedKey(KEY_HISTORY)).apply()
  }

  companion object {
    private const val PREFS_NAME = "vault_private_browser_prefs"
    private const val KEY_SAVED_TABS = "saved_tabs"
    private const val KEY_ACTIVE_TAB_ID = "active_tab_id"
    private const val KEY_BOOKMARKS = "bookmarks"
    private const val KEY_HISTORY = "history"
    private const val KEY_SEARCH_ENGINE = "search_engine"
    private const val KEY_TRACKER_SHIELD = "tracker_shield"
    private const val KEY_SAVE_HISTORY = "save_history"
    private const val MAX_HISTORY_ITEMS = 120
  }
}
