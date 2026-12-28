package com.example.ui.browser

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.BrowserBookmark
import com.example.browser.BrowserHistoryEntry
import com.example.browser.BrowserTabInfo
import com.example.browser.DefaultQuickShortcuts
import com.example.browser.SearchEngine
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BrowserStartPage(
  isIncognito: Boolean,
  searchEngine: SearchEngine,
  bookmarks: List<BrowserBookmark>,
  savedTabs: List<BrowserTabInfo>,
  blockedCount: Int,
  onNavigate: (String) -> Unit,
  onSelectTab: (String) -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenHistory: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val accent = if (isIncognito) SkyAccent else TealAccent

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(accent.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isIncognito) Icons.Outlined.VisibilityOff else Icons.Outlined.Shield,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(28.dp),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = if (isIncognito) "Private Incognito Tab" else "Private Browser",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
        )
        Text(
          text =
            if (isIncognito) "Not saved to tabs or history • Cleared when closed"
            else "Tabs save privately • $blockedCount trackers blocked",
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
        )
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search ${searchEngine.displayName} or enter URL", color = TextMuted) },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = accent)
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions =
          KeyboardActions(
            onGo = {
              if (searchQuery.isNotBlank()) {
                onNavigate(searchQuery)
                searchQuery = ""
              }
            }
          ),
        modifier = Modifier.fillMaxWidth().testTag("browser_start_search"),
      )
    }

    // Quick shortcuts
    item {
      Text(
        text = "QUICK ACCESS",
        style = MaterialTheme.typography.labelSmall,
        color = accent,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DefaultQuickShortcuts.chunked(3).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { shortcut ->
              Surface(
                onClick = { onNavigate(shortcut.url) },
                shape = RoundedCornerShape(16.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f),
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier =
                      Modifier.size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = shortcut.badge,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = accent,
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = shortcut.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Quick links for Bookmarks & History
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onOpenBookmarks,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.65f)),
          modifier = Modifier.weight(1f).testTag("browser_start_bookmarks"),
        ) {
          Icon(
            imageVector = Icons.Outlined.BookmarkBorder,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Bookmarks (${bookmarks.size})", color = TextPrimary)
        }
        OutlinedButton(
          onClick = onOpenHistory,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.65f)),
          modifier = Modifier.weight(1f).testTag("browser_start_history"),
        ) {
          Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("History", color = TextPrimary)
        }
      }
    }

    // Saved open tabs strip
    val activeSaved = savedTabs.filter { !it.isIncognito && it.url.isNotBlank() }
    if (activeSaved.isNotEmpty()) {
      item {
        Text(
          text = "SAVED TABS",
          style = MaterialTheme.typography.labelSmall,
          color = accent,
          modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(items = activeSaved, key = { it.id }) { tab ->
            Surface(
              onClick = { onSelectTab(tab.id) },
              shape = RoundedCornerShape(14.dp),
              color = SurfaceElevated,
              border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
              modifier = Modifier.width(170.dp),
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = tab.title,
                  style = MaterialTheme.typography.labelLarge,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = extractHostLabel(tab.url),
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }

    // Bookmarks preview
    if (bookmarks.isNotEmpty()) {
      item {
        Text(
          text = "BOOKMARKS",
          style = MaterialTheme.typography.labelSmall,
          color = accent,
          modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          bookmarks.take(5).forEach { bm ->
            Surface(
              onClick = { onNavigate(bm.url) },
              shape = RoundedCornerShape(14.dp),
              color = SurfaceElevated,
              border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Outlined.BookmarkBorder,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = bm.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = extractHostLabel(bm.url),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
  tabs: List<BrowserTabInfo>,
  activeTabId: String,
  onSelectTab: (String) -> Unit,
  onDuplicateTab: (String) -> Unit,
  onCloseTab: (String) -> Unit,
  onNewTab: (incognito: Boolean) -> Unit,
  onCloseAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = SurfaceElevated,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Tabs (${tabs.size})",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
        )
        TextButton(onClick = onCloseAll) {
          Text("Close all", color = RoseDanger)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = { onNewTab(false) },
          colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
          modifier = Modifier.weight(1f).testTag("browser_new_saved_tab"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("New Tab", color = MaterialTheme.colorScheme.onPrimary)
        }
        OutlinedButton(
          onClick = { onNewTab(true) },
          border = BorderStroke(1.dp, SkyAccent),
          modifier = Modifier.weight(1f).testTag("browser_new_incognito_tab"),
        ) {
          Icon(
            imageVector = Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = SkyAccent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Private Tab", color = SkyAccent)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().height(340.dp),
      ) {
        items(items = tabs, key = { it.id }) { tab ->
          val isActive = tab.id == activeTabId
          val accent = if (tab.isIncognito) SkyAccent else TealAccent
          Surface(
            onClick = { onSelectTab(tab.id) },
            shape = RoundedCornerShape(16.dp),
            color = if (isActive) accent.copy(alpha = 0.14f) else SurfaceHigher,
            border =
              BorderStroke(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else OutlineSubtle.copy(alpha = 0.55f),
              ),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f),
                ) {
                  if (tab.isIncognito) {
                    Icon(
                      imageVector = Icons.Outlined.VisibilityOff,
                      contentDescription = "Private tab",
                      tint = SkyAccent,
                      modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                  }
                  Text(
                    text = if (tab.isIncognito) "Private" else "Saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                  )
                }
                IconButton(
                  onClick = { onCloseTab(tab.id) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close tab",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = tab.title.ifBlank { "New Tab" },
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = if (tab.url.isBlank()) "Start page" else extractHostLabel(tab.url),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(6.dp))
              HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.35f))
              TextButton(
                onClick = { onDuplicateTab(tab.id) },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier.fillMaxWidth().testTag("browser_duplicate_tab_${tab.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ContentCopy,
                  contentDescription = "Duplicate tab",
                  tint = accent,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Duplicate",
                  style = MaterialTheme.typography.labelSmall,
                  color = accent,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksSheet(
  bookmarks: List<BrowserBookmark>,
  onOpen: (String) -> Unit,
  onDelete: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceElevated) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
      Text("Bookmarks", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
      Spacer(modifier = Modifier.height(10.dp))
      if (bookmarks.isEmpty()) {
        Text(
          "No bookmarks yet. Tap the star icon in the browser menu to save favorite sites.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
          modifier = Modifier.padding(vertical = 20.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(300.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = bookmarks, key = { it.id }) { bm ->
            Surface(
              onClick = { onOpen(bm.url) },
              shape = RoundedCornerShape(14.dp),
              color = SurfaceHigher,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    bm.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    bm.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(onClick = { onDelete(bm.id) }) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove bookmark",
                    tint = RoseDanger,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
  history: List<BrowserHistoryEntry>,
  onOpen: (String) -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceElevated) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("History", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        if (history.isNotEmpty()) {
          TextButton(onClick = onClearAll) {
            Text("Clear all", color = RoseDanger)
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      if (history.isEmpty()) {
        Text(
          "No saved history. Private tabs never record history.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
          modifier = Modifier.padding(vertical = 20.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = history, key = { it.id }) { entry ->
            Surface(
              onClick = { onOpen(entry.url) },
              shape = RoundedCornerShape(14.dp),
              color = SurfaceHigher,
            ) {
              Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                  entry.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  extractHostLabel(entry.url),
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
  hasUrl: Boolean,
  isBookmarked: Boolean,
  isDesktopMode: Boolean,
  trackerShieldEnabled: Boolean,
  blockedCount: Int,
  saveHistoryEnabled: Boolean,
  searchEngine: SearchEngine,
  textZoom: Int,
  onToggleBookmark: () -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenFindInPage: () -> Unit,
  onDuplicateTab: () -> Unit,
  onToggleDesktopMode: () -> Unit,
  onToggleTrackerShield: () -> Unit,
  onToggleSaveHistory: () -> Unit,
  onOpenSearchEngine: () -> Unit,
  onChangeZoom: (Int) -> Unit,
  onShareUrl: () -> Unit,
  onOpenExternal: () -> Unit,
  onWipeData: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceElevated) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (hasUrl) {
        MenuActionRow(
          icon = Icons.Outlined.BookmarkBorder,
          label = if (isBookmarked) "Remove bookmark" else "Bookmark this page",
          tint = if (isBookmarked) TealAccent else TextPrimary,
          onClick = onToggleBookmark,
        )
        MenuActionRow(
          icon = Icons.Outlined.FindInPage,
          label = "Find in page",
          onClick = onOpenFindInPage,
        )
        MenuActionRow(
          icon = Icons.Outlined.Share,
          label = "Share link",
          onClick = onShareUrl,
        )
        MenuActionRow(
          icon = Icons.Outlined.OpenInBrowser,
          label = "Open in external browser",
          onClick = onOpenExternal,
        )
      }
      MenuActionRow(
        icon = Icons.Outlined.ContentCopy,
        label = "Duplicate tab",
        onClick = onDuplicateTab,
        testTag = "browser_menu_duplicate_tab",
      )
      HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.45f))

      MenuActionRow(
        icon = Icons.Outlined.BookmarkBorder,
        label = "Saved bookmarks",
        onClick = onOpenBookmarks,
      )
      MenuActionRow(
        icon = Icons.Outlined.History,
        label = "Browsing history",
        onClick = onOpenHistory,
      )
      MenuActionRow(
        icon = Icons.Outlined.Search,
        label = "Search engine: ${searchEngine.displayName}",
        onClick = onOpenSearchEngine,
      )

      HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.45f))

      MenuToggleRow(
        icon = Icons.Outlined.DesktopWindows,
        label = "Desktop site",
        checked = isDesktopMode,
        onToggle = onToggleDesktopMode,
      )
      MenuToggleRow(
        icon = Icons.Outlined.Shield,
        label = "Tracker blocker ($blockedCount blocked)",
        checked = trackerShieldEnabled,
        onToggle = onToggleTrackerShield,
      )
      MenuToggleRow(
        icon = Icons.Outlined.History,
        label = "Save history (normal tabs)",
        checked = saveHistoryEnabled,
        onToggle = onToggleSaveHistory,
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Text size", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedButton(
            onClick = { onChangeZoom((textZoom - 10).coerceAtLeast(70)) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          ) { Text("−", color = TextPrimary) }
          Text(
            "$textZoom%",
            style = MaterialTheme.typography.labelLarge,
            color = TealAccent,
            modifier = Modifier.padding(horizontal = 12.dp),
          )
          OutlinedButton(
            onClick = { onChangeZoom((textZoom + 10).coerceAtMost(160)) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          ) { Text("+", color = TextPrimary) }
        }
      }

      HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.45f))

      MenuActionRow(
        icon = Icons.Outlined.DeleteOutline,
        label = "Wipe cookies, cache & browsing data",
        tint = RoseDanger,
        onClick = onWipeData,
      )
    }
  }
}

@Composable
private fun MenuActionRow(
  icon: ImageVector,
  label: String,
  tint: Color = TextPrimary,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    color = Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth().let { if (testTag != null) it.testTag(testTag) else it },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(14.dp))
      Text(label, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
  }
}

@Composable
private fun MenuToggleRow(
  icon: ImageVector,
  label: String,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = TealAccent, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.width(14.dp))
    Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
          checkedTrackColor = TealAccent,
        ),
    )
  }
}

@Composable
fun SearchEngineDialog(
  selected: SearchEngine,
  onSelect: (SearchEngine) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text("Default Search Engine", color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SearchEngine.entries.forEach { engine ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = engine == selected,
              onClick = { onSelect(engine) },
              colors = RadioButtonDefaults.colors(selectedColor = TealAccent),
            )
            TextButton(onClick = { onSelect(engine) }) {
              Text(engine.displayName, color = TextPrimary)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Done", color = TealAccent) }
    },
  )
}

fun extractHostLabel(rawUrl: String): String {
  return try {
    Uri.parse(rawUrl).host?.removePrefix("www.") ?: rawUrl
  } catch (_: Exception) {
    rawUrl
  }
}
