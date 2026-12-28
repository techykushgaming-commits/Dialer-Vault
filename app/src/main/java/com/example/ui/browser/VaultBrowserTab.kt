package com.example.ui.browser

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.BrowserBookmark
import com.example.browser.BrowserHistoryEntry
import com.example.browser.BrowserStore
import com.example.browser.BrowserTabInfo
import com.example.browser.TrackerBlocker
import com.example.browser.resolveAddressInput
import com.example.ui.theme.NavBarBg
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.ByteArrayInputStream
import java.util.UUID

private const val DESKTOP_USER_AGENT =
  "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@Composable
fun VaultBrowserTab(
  vaultScope: String,
  onExternalLaunch: () -> Unit,
  onNavigateBackToVault: () -> Unit,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val store = remember(vaultScope) { BrowserStore(context, vaultScope) }

  var tabs by remember(vaultScope) { mutableStateOf(store.loadSavedTabs()) }
  var activeTabId by remember(vaultScope) { mutableStateOf(store.loadActiveTabId(tabs)) }
  var bookmarks by remember(vaultScope) { mutableStateOf(store.loadBookmarks()) }
  var history by remember(vaultScope) { mutableStateOf(store.loadHistory()) }
  var searchEngine by remember(vaultScope) { mutableStateOf(store.searchEngine) }
  var trackerShieldEnabled by remember(vaultScope) { mutableStateOf(store.trackerShieldEnabled) }
  var saveHistoryEnabled by remember(vaultScope) { mutableStateOf(store.saveHistoryEnabled) }
  var textZoom by remember(vaultScope) { mutableIntStateOf(100) }
  var blockedCount by remember(vaultScope) { mutableIntStateOf(0) }

  val webViews = remember(vaultScope) { mutableStateMapOf<String, WebView>() }

  var isLoading by remember { mutableStateOf(false) }
  var loadProgress by remember { mutableIntStateOf(0) }
  var canGoBack by remember { mutableStateOf(false) }
  var canGoForward by remember { mutableStateOf(false) }

  val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
  var addressInput by remember(activeTab.id) { mutableStateOf(activeTab.url) }
  var isEditingAddress by remember { mutableStateOf(false) }

  var showTabSwitcher by remember { mutableStateOf(false) }
  var showBookmarksSheet by remember { mutableStateOf(false) }
  var showHistorySheet by remember { mutableStateOf(false) }
  var showMenuSheet by remember { mutableStateOf(false) }
  var showSearchEngineDialog by remember { mutableStateOf(false) }

  var showFindBar by remember { mutableStateOf(false) }
  var findQuery by remember { mutableStateOf("") }
  var findMatchText by remember { mutableStateOf("0 / 0") }

  val activeWebView = webViews[activeTab.id]
  val isBookmarked =
    activeTab.url.isNotBlank() && bookmarks.any { it.url == activeTab.url }
  val accent = if (activeTab.isIncognito) SkyAccent else TealAccent

  // Persist non-incognito tabs whenever tab list or active tab changes
  LaunchedEffect(tabs, activeTabId) {
    store.saveTabs(tabs, activeTabId)
  }

  // Keep navigation button states synced with current WebView
  LaunchedEffect(activeTab.id, activeWebView) {
    addressInput = activeTab.url
    canGoBack = activeWebView?.canGoBack() == true
    canGoForward = activeWebView?.canGoForward() == true
  }

  // Apply text zoom to all live WebViews when changed
  LaunchedEffect(textZoom) {
    webViews.values.forEach { it.settings.textZoom = textZoom }
  }

  // Clean up all WebViews when leaving this scope/screen
  DisposableEffect(vaultScope) {
    onDispose {
      webViews.values.forEach { wv ->
        try {
          wv.stopLoading()
          (wv.parent as? ViewGroup)?.removeView(wv)
          wv.destroy()
        } catch (_: Exception) {
          // Ignore teardown errors
        }
      }
      webViews.clear()
    }
  }

  fun updateTab(tabId: String, transform: (BrowserTabInfo) -> BrowserTabInfo) {
    tabs = tabs.map { if (it.id == tabId) transform(it) else it }
  }

  fun recordHistory(url: String, title: String, isIncognito: Boolean) {
    if (isIncognito || !saveHistoryEnabled || url.isBlank()) return
    val cleanedTitle = title.ifBlank { extractHostLabel(url) }
    val updated =
      listOf(BrowserHistoryEntry(url = url, title = cleanedTitle)) +
        history.filterNot { it.url == url }
    history = updated.take(120)
    store.saveHistory(history)
  }

  fun destroyTabWebView(tabId: String) {
    webViews.remove(tabId)?.let { wv ->
      try {
        wv.stopLoading()
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.destroy()
      } catch (_: Exception) {
        // Ignore teardown errors
      }
    }
  }

  fun navigateCurrentTab(rawInput: String) {
    val resolved = resolveAddressInput(rawInput, searchEngine)
    if (resolved.isEmpty()) return
    isEditingAddress = false
    focusManager.clearFocus()
    addressInput = resolved
    updateTab(activeTab.id) {
      it.copy(url = resolved, title = extractHostLabel(resolved), updatedAt = System.currentTimeMillis())
    }
    webViews[activeTab.id]?.loadUrl(resolved)
  }

  fun createNewTab(incognito: Boolean, initialUrl: String = "") {
    val newTab = BrowserTabInfo(id = UUID.randomUUID().toString(), url = initialUrl, isIncognito = incognito)
    tabs = tabs + newTab
    activeTabId = newTab.id
    showTabSwitcher = false
    isEditingAddress = false
  }

  fun duplicateTab(tabId: String) {
    val sourceIndex = tabs.indexOfFirst { it.id == tabId }
    if (sourceIndex == -1) return
    val source = tabs[sourceIndex]
    val duplicate =
      source.copy(
        id = UUID.randomUUID().toString(),
        updatedAt = System.currentTimeMillis(),
      )
    tabs =
      buildList(tabs.size + 1) {
        addAll(tabs.subList(0, sourceIndex + 1))
        add(duplicate)
        addAll(tabs.subList(sourceIndex + 1, tabs.size))
      }
    activeTabId = duplicate.id
    showTabSwitcher = false
    showMenuSheet = false
    isEditingAddress = false
    addressInput = duplicate.url
    Toast.makeText(context, "Tab duplicated", Toast.LENGTH_SHORT).show()
  }

  fun closeTab(tabId: String) {
    destroyTabWebView(tabId)
    val remaining = tabs.filterNot { it.id == tabId }
    if (remaining.isEmpty()) {
      val fresh = BrowserTabInfo()
      tabs = listOf(fresh)
      activeTabId = fresh.id
    } else {
      tabs = remaining
      if (activeTabId == tabId) {
        activeTabId = remaining.last().id
      }
    }
  }

  fun closeAllTabs() {
    tabs.map { it.id }.forEach { destroyTabWebView(it) }
    val fresh = BrowserTabInfo()
    tabs = listOf(fresh)
    activeTabId = fresh.id
    showTabSwitcher = false
  }

  fun toggleBookmarkCurrentPage() {
    val url = activeTab.url
    if (url.isBlank()) return
    val updated =
      if (bookmarks.any { it.url == url }) {
        Toast.makeText(context, "Bookmark removed", Toast.LENGTH_SHORT).show()
        bookmarks.filterNot { it.url == url }
      } else {
        Toast.makeText(context, "Bookmarked", Toast.LENGTH_SHORT).show()
        listOf(BrowserBookmark(url = url, title = activeTab.title.ifBlank { extractHostLabel(url) })) +
          bookmarks
      }
    bookmarks = updated
    store.saveBookmarks(updated)
  }

  fun wipeBrowsingData() {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    WebStorage.getInstance().deleteAllData()
    webViews.values.forEach {
      it.clearCache(true)
      it.clearFormData()
      it.clearHistory()
    }
    history = emptyList()
    store.clearHistory()
    blockedCount = 0
    Toast.makeText(context, "Cookies, cache, and history wiped", Toast.LENGTH_SHORT).show()
  }

  fun getOrCreateWebView(tab: BrowserTabInfo): WebView {
    webViews[tab.id]?.let { existing ->
      (existing.parent as? ViewGroup)?.removeView(existing)
      return existing
    }

    val currentZoom = textZoom

    @SuppressLint("SetJavaScriptEnabled")
    val wv =
      WebView(context).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = !tab.isIncognito
          databaseEnabled = !tab.isIncognito
          allowFileAccess = false
          allowContentAccess = false
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
          }
          cacheMode = if (tab.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
          setSupportZoom(true)
          builtInZoomControls = true
          displayZoomControls = false
          textZoom = currentZoom
          useWideViewPort = tab.isDesktopMode
          loadWithOverviewMode = tab.isDesktopMode
          if (tab.isDesktopMode) {
            userAgentString = DESKTOP_USER_AGENT
          }
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

        setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
          findMatchText =
            if (numberOfMatches == 0) "0 / 0"
            else "${activeMatchOrdinal + 1} / $numberOfMatches"
        }

        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val uri = request?.url ?: return true
              val scheme = uri.scheme?.lowercase().orEmpty()
              return scheme != "https" && scheme != "http"
            }

            override fun shouldInterceptRequest(
              view: WebView?,
              request: WebResourceRequest?,
            ): WebResourceResponse? {
              if (trackerShieldEnabled && TrackerBlocker.shouldBlock(request?.url)) {
                view?.post { blockedCount++ }
                return WebResourceResponse(
                  "text/plain",
                  "utf-8",
                  ByteArrayInputStream(ByteArray(0)),
                )
              }
              return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
              if (tab.id == activeTabId) {
                isLoading = true
                if (!url.isNullOrBlank()) {
                  addressInput = url
                }
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
              }
              if (!url.isNullOrBlank()) {
                updateTab(tab.id) {
                  it.copy(url = url, updatedAt = System.currentTimeMillis())
                }
              }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
              val pageUrl = url.orEmpty()
              val pageTitle = view?.title?.ifBlank { extractHostLabel(pageUrl) } ?: "New Tab"
              if (tab.id == activeTabId) {
                isLoading = false
                loadProgress = 100
                canGoBack = view?.canGoBack() == true
                canGoForward = view?.canGoForward() == true
                if (!isEditingAddress && pageUrl.isNotBlank()) {
                  addressInput = pageUrl
                }
              }
              if (pageUrl.isNotBlank()) {
                updateTab(tab.id) {
                  it.copy(url = pageUrl, title = pageTitle, updatedAt = System.currentTimeMillis())
                }
                recordHistory(pageUrl, pageTitle, tab.isIncognito)
              }
            }
          }

        webChromeClient =
          object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
              if (tab.id == activeTabId) {
                loadProgress = newProgress
                isLoading = newProgress < 100
              }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
              if (!title.isNullOrBlank()) {
                updateTab(tab.id) { it.copy(title = title) }
              }
            }
          }

        if (tab.url.isNotBlank()) {
          loadUrl(tab.url)
        }
      }
    webViews[tab.id] = wv
    return wv
  }

  // Ensure system Back works intuitively inside browser
  BackHandler {
    when {
      showFindBar -> {
        showFindBar = false
        findQuery = ""
        activeWebView?.clearMatches()
      }
      isEditingAddress -> {
        isEditingAddress = false
        addressInput = activeTab.url
        focusManager.clearFocus()
      }
      activeTab.url.isNotBlank() && activeWebView?.canGoBack() == true -> {
        activeWebView.goBack()
      }
      activeTab.url.isNotBlank() -> {
        updateTab(activeTab.id) { it.copy(url = "", title = "New Tab") }
        addressInput = ""
      }
      else -> onNavigateBackToVault()
    }
  }

  Column(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
    // Top Address & Search Bar
    Surface(color = NavBarBg, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          // Address bar pill
          Row(
            modifier =
              Modifier.weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SurfaceHigher)
                .border(
                  width = 1.dp,
                  color = if (activeTab.isIncognito) SkyAccent.copy(alpha = 0.6f) else OutlineSubtle.copy(alpha = 0.6f),
                  shape = RoundedCornerShape(22.dp),
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val isHttps = activeTab.url.startsWith("https://")
            val isHttp = activeTab.url.startsWith("http://")
            Icon(
              imageVector =
                when {
                  activeTab.isIncognito && activeTab.url.isBlank() -> Icons.Outlined.VisibilityOff
                  isHttps -> Icons.Outlined.Lock
                  isHttp -> Icons.Outlined.LockOpen
                  else -> Icons.Outlined.Search
                },
              contentDescription = null,
              tint =
                when {
                  isHttp -> RoseDanger
                  isHttps || activeTab.isIncognito -> accent
                  else -> TextMuted
                },
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
              if (addressInput.isEmpty()) {
                Text(
                  text = "Search ${searchEngine.displayName} or URL",
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = addressInput,
                onValueChange = {
                  addressInput = it
                  isEditingAddress = true
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions =
                  KeyboardActions(onGo = { navigateCurrentTab(addressInput) }),
                modifier = Modifier.fillMaxWidth().testTag("browser_address_input"),
              )
            }
            if (isEditingAddress && addressInput.isNotEmpty()) {
              IconButton(
                onClick = { addressInput = "" },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Clear",
                  tint = TextMuted,
                  modifier = Modifier.size(16.dp),
                )
              }
            } else if (activeTab.url.isNotBlank()) {
              IconButton(
                onClick = { toggleBookmarkCurrentPage() },
                modifier = Modifier.size(28.dp).testTag("browser_bookmark_star"),
              ) {
                Icon(
                  imageVector = if (isBookmarked) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                  contentDescription = "Bookmark",
                  tint = if (isBookmarked) accent else TextMuted,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          // Tab switcher counter badge
          Surface(
            onClick = { showTabSwitcher = true },
            shape = RoundedCornerShape(10.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.8f)),
            modifier = Modifier.size(40.dp).testTag("browser_tabs_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = tabs.size.coerceAtMost(99).toString(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
              )
            }
          }

          // Overflow menu
          IconButton(
            onClick = { showMenuSheet = true },
            modifier = Modifier.size(44.dp).testTag("browser_menu_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MoreVert,
              contentDescription = "Browser menu",
              tint = TextPrimary,
            )
          }
        }

        // Loading progress bar
        if (isLoading && activeTab.url.isNotBlank()) {
          LinearProgressIndicator(
            progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
            color = accent,
            trackColor = SurfaceHigher,
            modifier = Modifier.fillMaxWidth().height(2.dp),
          )
        } else {
          HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.35f))
        }

        // Find in page slide-down bar
        AnimatedVisibility(visible = showFindBar) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(SurfaceElevated)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BasicTextField(
              value = findQuery,
              onValueChange = {
                findQuery = it
                if (it.isBlank()) {
                  activeWebView?.clearMatches()
                  findMatchText = "0 / 0"
                } else {
                  activeWebView?.findAllAsync(it)
                }
              },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
              cursorBrush = SolidColor(accent),
              modifier = Modifier.weight(1f),
              decorationBox = { inner ->
                Box {
                  if (findQuery.isEmpty()) {
                    Text("Find in page…", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                  }
                  inner()
                }
              },
            )
            Text(findMatchText, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            IconButton(onClick = { activeWebView?.findNext(false) }) {
              Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous", tint = TextPrimary)
            }
            IconButton(onClick = { activeWebView?.findNext(true) }) {
              Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next", tint = TextPrimary)
            }
            IconButton(
              onClick = {
                showFindBar = false
                findQuery = ""
                activeWebView?.clearMatches()
              }
            ) {
              Icon(Icons.Outlined.Close, contentDescription = "Close find", tint = TextSecondary)
            }
          }
        }
      }
    }

    // Content area: Start Page or active WebView
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (activeTab.url.isBlank()) {
        BrowserStartPage(
          isIncognito = activeTab.isIncognito,
          searchEngine = searchEngine,
          bookmarks = bookmarks,
          savedTabs = tabs,
          blockedCount = blockedCount,
          onNavigate = ::navigateCurrentTab,
          onSelectTab = { tabId -> activeTabId = tabId },
          onOpenBookmarks = { showBookmarksSheet = true },
          onOpenHistory = { showHistorySheet = true },
        )
      } else {
        androidx.compose.runtime.key(activeTab.id) {
          AndroidView(
            factory = { getOrCreateWebView(activeTab) },
            update = { view -> view.requestLayout() },
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    // Bottom Browser Toolbar
    Surface(color = NavBarBg, modifier = Modifier.fillMaxWidth()) {
      Column {
        HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.35f))
        Row(
          modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              if (activeWebView?.canGoBack() == true) activeWebView.goBack()
              else if (activeTab.url.isNotBlank()) {
                updateTab(activeTab.id) { it.copy(url = "", title = "New Tab") }
                addressInput = ""
              }
            },
            enabled = activeTab.url.isNotBlank(),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = if (activeTab.url.isNotBlank()) TextPrimary else TextMuted.copy(alpha = 0.4f),
            )
          }

          IconButton(
            onClick = { activeWebView?.goForward() },
            enabled = canGoForward,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Forward",
              tint = if (canGoForward) TextPrimary else TextMuted.copy(alpha = 0.4f),
            )
          }

          IconButton(
            onClick = {
              updateTab(activeTab.id) { it.copy(url = "", title = "New Tab") }
              addressInput = ""
            },
          ) {
            Icon(
              imageVector = Icons.Outlined.Home,
              contentDescription = "Home",
              tint = TextPrimary,
            )
          }

          IconButton(
            onClick = {
              if (isLoading) activeWebView?.stopLoading()
              else activeWebView?.reload()
            },
            enabled = activeTab.url.isNotBlank(),
          ) {
            Icon(
              imageVector = if (isLoading) Icons.Outlined.Close else Icons.Outlined.Refresh,
              contentDescription = if (isLoading) "Stop" else "Reload",
              tint = if (activeTab.url.isNotBlank()) TextPrimary else TextMuted.copy(alpha = 0.4f),
            )
          }
        }
      }
    }
  }

  // Sheets & Dialogs
  if (showTabSwitcher) {
    TabSwitcherSheet(
      tabs = tabs,
      activeTabId = activeTab.id,
      onSelectTab = { id ->
        activeTabId = id
        showTabSwitcher = false
      },
      onDuplicateTab = ::duplicateTab,
      onCloseTab = ::closeTab,
      onNewTab = { incognito -> createNewTab(incognito) },
      onCloseAll = ::closeAllTabs,
      onDismiss = { showTabSwitcher = false },
    )
  }

  if (showBookmarksSheet) {
    BookmarksSheet(
      bookmarks = bookmarks,
      onOpen = { url ->
        showBookmarksSheet = false
        navigateCurrentTab(url)
      },
      onDelete = { id ->
        val updated = bookmarks.filterNot { it.id == id }
        bookmarks = updated
        store.saveBookmarks(updated)
      },
      onDismiss = { showBookmarksSheet = false },
    )
  }

  if (showHistorySheet) {
    HistorySheet(
      history = history,
      onOpen = { url ->
        showHistorySheet = false
        navigateCurrentTab(url)
      },
      onClearAll = {
        history = emptyList()
        store.clearHistory()
      },
      onDismiss = { showHistorySheet = false },
    )
  }

  if (showMenuSheet) {
    BrowserMenuSheet(
      hasUrl = activeTab.url.isNotBlank(),
      isBookmarked = isBookmarked,
      isDesktopMode = activeTab.isDesktopMode,
      trackerShieldEnabled = trackerShieldEnabled,
      blockedCount = blockedCount,
      saveHistoryEnabled = saveHistoryEnabled,
      searchEngine = searchEngine,
      textZoom = textZoom,
      onToggleBookmark = {
        showMenuSheet = false
        toggleBookmarkCurrentPage()
      },
      onOpenBookmarks = {
        showMenuSheet = false
        showBookmarksSheet = true
      },
      onOpenHistory = {
        showMenuSheet = false
        showHistorySheet = true
      },
      onOpenFindInPage = {
        showMenuSheet = false
        showFindBar = true
      },
      onDuplicateTab = { duplicateTab(activeTab.id) },
      onToggleDesktopMode = {
        val next = !activeTab.isDesktopMode
        updateTab(activeTab.id) { it.copy(isDesktopMode = next) }
        webViews[activeTab.id]?.let { wv ->
          wv.settings.useWideViewPort = next
          wv.settings.loadWithOverviewMode = next
          wv.settings.userAgentString = if (next) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(context)
          wv.reload()
        }
      },
      onToggleTrackerShield = {
        trackerShieldEnabled = !trackerShieldEnabled
        store.trackerShieldEnabled = trackerShieldEnabled
      },
      onToggleSaveHistory = {
        saveHistoryEnabled = !saveHistoryEnabled
        store.saveHistoryEnabled = saveHistoryEnabled
      },
      onOpenSearchEngine = {
        showMenuSheet = false
        showSearchEngineDialog = true
      },
      onChangeZoom = { nextZoom -> textZoom = nextZoom },
      onShareUrl = {
        showMenuSheet = false
        if (activeTab.url.isNotBlank()) {
          onExternalLaunch()
          val intent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, activeTab.url)
            }
          context.startActivity(Intent.createChooser(intent, "Share link"))
        }
      },
      onOpenExternal = {
        showMenuSheet = false
        if (activeTab.url.isNotBlank()) {
          try {
            onExternalLaunch()
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeTab.url)))
          } catch (_: Exception) {
            Toast.makeText(context, "No browser app available", Toast.LENGTH_SHORT).show()
          }
        }
      },
      onWipeData = {
        showMenuSheet = false
        wipeBrowsingData()
      },
      onDismiss = { showMenuSheet = false },
    )
  }

  if (showSearchEngineDialog) {
    SearchEngineDialog(
      selected = searchEngine,
      onSelect = { engine ->
        searchEngine = engine
        store.searchEngine = engine
        showSearchEngineDialog = false
      },
      onDismiss = { showSearchEngineDialog = false },
    )
  }
}
