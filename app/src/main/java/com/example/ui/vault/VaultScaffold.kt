package com.example.ui.vault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VideoPlaybackSource
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.security.AppLockMode
import com.example.security.AppThemeMode
import com.example.security.DialerTriggerMode
import com.example.ui.MediaFilter
import com.example.ui.VaultTab
import com.example.ui.VaultUiState
import com.example.ui.browser.VaultBrowserTab
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.BgGradientTop
import com.example.ui.theme.NavBarBg
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun VaultScaffold(
  state: VaultUiState,
  superCategories: List<VaultSuperCategoryEntity>,
  albums: List<VaultAlbumEntity>,
  activeMedia: List<VaultMediaEntity>,
  trashedMedia: List<VaultMediaEntity>,
  notes: List<VaultNoteEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  prepareVideoPlayback: suspend (VaultMediaEntity) -> VideoPlaybackSource?,
  onSaveEditedPhoto: suspend (VaultMediaEntity, Bitmap, Boolean) -> Boolean,
  onSaveTrimmedVideo: suspend (VaultMediaEntity, Long, Long, Boolean, Boolean) -> Boolean,
  onSelectTab: (VaultTab) -> Unit,
  onLockVault: () -> Unit,
  onImportMimeTypes: (Array<String>) -> Unit,
  onSelectFilter: (MediaFilter) -> Unit,
  onSelectSuperCategory: (Long?) -> Unit,
  onCreateSuperCategory: (String) -> Unit,
  onRenameSuperCategory: (Long, String) -> Unit,
  onDeleteSuperCategory: (Long) -> Unit,
  onOpenCategory: (Long?) -> Unit,
  onCreateAlbum: (String, Long?) -> Unit,
  onRenameAlbum: (Long, String) -> Unit,
  onSetAlbumCover: (Long, String?) -> Unit,
  onMoveAlbumToSuperCategory: (Long, Long?) -> Unit,
  onReorderCategories: (List<Long>) -> Unit,
  onDeleteAlbum: (Long) -> Unit,
  onToggleGridView: () -> Unit,
  onOpenMedia: (Long, Boolean) -> Unit,
  onCloseViewer: () -> Unit,
  onToggleSelection: (Long) -> Unit,
  onSetSelection: (Set<Long>) -> Unit,
  onClearSelection: () -> Unit,
  onMoveSelected: (List<Long>, Long?) -> Unit,
  onTrashSelected: (List<Long>) -> Unit,
  onRestoreSelected: (List<Long>) -> Unit,
  onRestoreAllTrashed: () -> Unit,
  onDeleteForever: (List<VaultMediaEntity>) -> Unit,
  onEmptyTrash: () -> Unit,
  onSaveToGallery: (VaultMediaEntity) -> Unit,
  onShareMedia: (VaultMediaEntity) -> Unit,
  onStartNewNote: () -> Unit,
  onOpenNote: (VaultNoteEntity) -> Unit,
  onTogglePinNote: (VaultNoteEntity) -> Unit,
  onSaveNote: (Long?, String, String, Boolean) -> Unit,
  onDeleteNote: (Long) -> Unit,
  onCloseNoteEditor: () -> Unit,
  onChangePin: (String, String) -> String?,
  onSetDecoyPin: (String) -> String?,
  onRemoveDecoyPin: (String) -> Unit,
  onClearDecoyPin: () -> Unit,
  onSetSecurityQuestion: (String, String) -> String?,
  onDismissPostSetupPrompt: () -> Unit,
  onToggleBlockScreenshots: (Boolean) -> Unit,
  onToggleAutoLock: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleSwipeVideos: (Boolean) -> Unit,
  onToggleDefaultGridView: (Boolean) -> Unit,
  onToggleShowItemBadges: (Boolean) -> Unit,
  onToggleAutoPlayVideos: (Boolean) -> Unit,
  onSetDialerTriggerMode: (DialerTriggerMode) -> Unit,
  onSetSecretDialerCode: (String) -> Unit,
  onToggleFacedownLock: (Boolean) -> Unit,
  onToggleShakeToLock: (Boolean) -> Unit,
  onToggleBreakInAlerts: (Boolean) -> Unit,
  onBreakInAlertsChanged: () -> Unit,
  onToggleFingerprintUnlock: (Boolean) -> Unit,
  onSetThemeMode: (AppThemeMode) -> Unit,
  onSetAppLockMode: (AppLockMode) -> Unit,
  onSetAppLockEnabled: (Boolean) -> Unit,
  onToggleLockedApp: (String) -> Unit,
  onToggleRemoveTaskOnBackground: (Boolean) -> Unit,
  onExternalLaunch: () -> Unit,
) {
  var showCreateCategoryDialog by remember { mutableStateOf(false) }
  var showImportMenu by remember { mutableStateOf(false) }
  var showSmartSearch by remember { mutableStateOf(false) }

  LaunchedEffect(state.vaultTab, state.openedCategoryId) {
    showImportMenu = false
  }

  BackHandler(
    enabled =
      !showSmartSearch &&
        state.activeViewerMediaId == null &&
        !state.isCreatingNote &&
        state.editingNote == null
  ) {
    when {
      state.selectedMediaIds.isNotEmpty() -> onClearSelection()
      state.vaultTab == VaultTab.VAULT && state.openedCategoryId != null -> onOpenCategory(null)
      state.vaultTab != VaultTab.VAULT -> onSelectTab(VaultTab.VAULT)
      else -> onLockVault()
    }
  }

  val navItems =
    buildList {
      add(Triple(VaultTab.VAULT, stringResource(R.string.nav_vault), Pair(Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary)))
      if (!state.isDecoy) {
        add(Triple(VaultTab.BROWSER, stringResource(R.string.nav_browser), Pair(Icons.Filled.Public, Icons.Outlined.Public)))
      }
      add(Triple(VaultTab.NOTES, stringResource(R.string.nav_notes), Pair(Icons.Filled.NoteAlt, Icons.Outlined.NoteAlt)))
      add(Triple(VaultTab.TRASH, stringResource(R.string.nav_trash), Pair(Icons.Filled.DeleteOutline, Icons.Outlined.DeleteOutline)))
      if (!state.isDecoy) {
        add(Triple(VaultTab.SETTINGS, stringResource(R.string.nav_settings), Pair(Icons.Filled.Settings, Icons.Outlined.Settings)))
      }
    }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    val showFab =
      (state.vaultTab == VaultTab.VAULT &&
        state.openedCategoryId != null &&
        state.selectedMediaIds.isEmpty()) ||
        (state.vaultTab == VaultTab.NOTES && !state.isCreatingNote && state.editingNote == null)

    Scaffold(
      containerColor = ObsidianBg,
      contentWindowInsets = WindowInsets.navigationBars,
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = NavBarBg,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
          ) {
            navItems.forEach { (tab, label, icons) ->
              val selected = state.vaultTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = TealAccent,
                    selectedTextColor = TextPrimary,
                    indicatorColor = TealAccent.copy(alpha = 0.16f),
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                  ),
                modifier = Modifier.testTag("vault_nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
      floatingActionButton = {
        if (showFab) {
          val isVaultImport = state.vaultTab == VaultTab.VAULT
          Box {
            FloatingActionButton(
              onClick = {
                if (isVaultImport) showImportMenu = true else onStartNewNote()
              },
              containerColor = TealAccent,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              shape = RoundedCornerShape(18.dp),
              modifier =
                Modifier.testTag(if (isVaultImport) "fab_import_media" else "fab_new_note"),
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription =
                  if (isVaultImport) stringResource(R.string.vault_import_cd)
                  else stringResource(R.string.notes_new_cd),
              )
            }

            if (isVaultImport) {
              DropdownMenu(
                expanded = showImportMenu,
                onDismissRequest = { showImportMenu = false },
                offset = DpOffset(x = 0.dp, y = (-8).dp),
                containerColor = SurfaceElevated,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.7f)),
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier.widthIn(min = 184.dp).testTag("import_type_popup"),
              ) {
                ImportOptionMenuItem(
                  label = stringResource(R.string.import_option_video),
                  icon = Icons.Outlined.Videocam,
                  accent = TealAccent,
                  testTag = "import_option_video",
                  onClick = {
                    showImportMenu = false
                    onImportMimeTypes(arrayOf("video/*"))
                  },
                )
                ImportOptionMenuItem(
                  label = stringResource(R.string.import_option_image),
                  icon = Icons.Outlined.Image,
                  accent = AlbumAccents.getOrElse(1) { TealAccent },
                  testTag = "import_option_image",
                  onClick = {
                    showImportMenu = false
                    onImportMimeTypes(arrayOf("image/*"))
                  },
                )
                ImportOptionMenuItem(
                  label = stringResource(R.string.import_option_audio),
                  icon = Icons.Outlined.Audiotrack,
                  accent = AlbumAccents.getOrElse(2) { TealAccent },
                  testTag = "import_option_audio",
                  onClick = {
                    showImportMenu = false
                    onImportMimeTypes(arrayOf("audio/*"))
                  },
                )
                ImportOptionMenuItem(
                  label = stringResource(R.string.import_option_file),
                  icon = Icons.Outlined.Description,
                  accent = AlbumAccents.getOrElse(3) { TealAccent },
                  testTag = "import_option_file",
                  onClick = {
                    showImportMenu = false
                    onImportMimeTypes(arrayOf("*/*"))
                  },
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(listOf(BgGradientTop, ObsidianBg))
            )
            .padding(innerPadding)
      ) {
        if (useRail) {
          NavigationRail(
            containerColor = NavBarBg,
            modifier = Modifier.statusBarsPadding(),
          ) {
            Spacer(modifier = Modifier.weight(1f))
            navItems.forEach { (tab, label, icons) ->
              val selected = state.vaultTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = TealAccent,
                    selectedTextColor = TextPrimary,
                    indicatorColor = TealAccent.copy(alpha = 0.16f),
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                  ),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
            NavigationRailItem(
              selected = false,
              onClick = onLockVault,
              icon = {
                Icon(
                  imageVector = Icons.Filled.Lock,
                  contentDescription = stringResource(R.string.vault_lock_cd),
                  tint = TealAccent,
                )
              },
              label = { Text("Lock", color = TealAccent) },
            )
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxSize().statusBarsPadding(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
            val effectiveTab =
              if (state.isDecoy && (state.vaultTab == VaultTab.BROWSER || state.vaultTab == VaultTab.SETTINGS)) {
                VaultTab.VAULT
              } else {
                state.vaultTab
              }
            AnimatedContent(
              targetState = effectiveTab,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "vault_tab_content",
            ) { tab ->
              when (tab) {
                VaultTab.VAULT ->
                  VaultHomeTab(
                    state = state,
                    superCategories = superCategories,
                    albums = albums,
                    allMedia = activeMedia,
                    loadThumbnail = loadThumbnail,
                    onLockVault = onLockVault,
                    onOpenSearch = { showSmartSearch = true },
                    onImportClick = { showImportMenu = true },
                    onSelectFilter = onSelectFilter,
                    onSelectSuperCategory = onSelectSuperCategory,
                    onCreateSuperCategory = onCreateSuperCategory,
                    onRenameSuperCategory = onRenameSuperCategory,
                    onDeleteSuperCategory = onDeleteSuperCategory,
                    onOpenCategory = onOpenCategory,
                    onCreateAlbum = onCreateAlbum,
                    onRenameAlbum = onRenameAlbum,
                    onSetAlbumCover = onSetAlbumCover,
                    onMoveAlbumToSuperCategory = onMoveAlbumToSuperCategory,
                    onReorderCategories = onReorderCategories,
                    onDeleteAlbum = onDeleteAlbum,
                    onToggleGridView = onToggleGridView,
                    onOpenMedia = { onOpenMedia(it.id, false) },
                    onToggleSelection = onToggleSelection,
                    onSetSelection = onSetSelection,
                    onClearSelection = onClearSelection,
                    onMoveSelected = onMoveSelected,
                    onTrashSelected = onTrashSelected,
                    showCreateCategoryDialog = showCreateCategoryDialog,
                    onDismissCreateCategoryDialog = { showCreateCategoryDialog = false },
                    onRequestCreateCategory = { showCreateCategoryDialog = true },
                  )
                VaultTab.BROWSER ->
                  VaultBrowserTab(
                    vaultScope = state.currentScope,
                    onExternalLaunch = onExternalLaunch,
                    onNavigateBackToVault = { onSelectTab(VaultTab.VAULT) },
                  )
                VaultTab.NOTES ->
                  VaultNotesTab(
                    notes = notes,
                    editingNote = state.editingNote,
                    isCreatingNote = state.isCreatingNote,
                    onStartNewNote = onStartNewNote,
                    onOpenSearch = { showSmartSearch = true },
                    onOpenNote = onOpenNote,
                    onTogglePin = onTogglePinNote,
                    onSaveNote = onSaveNote,
                    onDeleteNote = onDeleteNote,
                    onCloseEditor = onCloseNoteEditor,
                  )
                VaultTab.TRASH ->
                  VaultTrashTab(
                    trashedMedia = trashedMedia,
                    selectedIds = state.selectedMediaIds,
                    isGridView = state.isGridView,
                    showItemBadges = state.showItemBadges,
                    loadThumbnail = loadThumbnail,
                    onOpenMedia = { onOpenMedia(it.id, true) },
                    onToggleSelection = onToggleSelection,
                    onSetSelection = onSetSelection,
                    onClearSelection = onClearSelection,
                    onRestoreIds = onRestoreSelected,
                    onRestoreAll = onRestoreAllTrashed,
                    onDeleteForever = onDeleteForever,
                    onEmptyTrash = onEmptyTrash,
                  )
                VaultTab.SETTINGS ->
                  VaultSettingsTab(
                    state = state,
                    activeMedia = activeMedia,
                    trashedMedia = trashedMedia,
                    albums = albums,
                    loadThumbnail = loadThumbnail,
                    onDeleteForever = onDeleteForever,
                    onEmptyTrash = onEmptyTrash,
                    onChangePin = onChangePin,
                    onSetDecoyPin = onSetDecoyPin,
                    onRemoveDecoyPin = onRemoveDecoyPin,
                    onClearDecoyPin = onClearDecoyPin,
                    onSetSecurityQuestion = onSetSecurityQuestion,
                    onToggleBlockScreenshots = onToggleBlockScreenshots,
                    onToggleAutoLock = onToggleAutoLock,
                    onToggleHaptics = onToggleHaptics,
                    onToggleSwipeVideos = onToggleSwipeVideos,
                    onToggleDefaultGridView = onToggleDefaultGridView,
                    onToggleShowItemBadges = onToggleShowItemBadges,
                    onToggleAutoPlayVideos = onToggleAutoPlayVideos,
                    onSetDialerTriggerMode = onSetDialerTriggerMode,
                    onSetSecretDialerCode = onSetSecretDialerCode,
                    onToggleFacedownLock = onToggleFacedownLock,
                    onToggleShakeToLock = onToggleShakeToLock,
                    onToggleBreakInAlerts = onToggleBreakInAlerts,
                    onBreakInAlertsChanged = onBreakInAlertsChanged,
                    onToggleFingerprintUnlock = onToggleFingerprintUnlock,
                    onSetThemeMode = onSetThemeMode,
                    onSetAppLockMode = onSetAppLockMode,
                    onSetAppLockEnabled = onSetAppLockEnabled,
                    onToggleLockedApp = onToggleLockedApp,
                    onToggleRemoveTaskOnBackground = onToggleRemoveTaskOnBackground,
                    onExternalLaunch = onExternalLaunch,
                    onLockNow = onLockVault,
                  )
              }
            }
          }
        }
      }
    }

    if (showSmartSearch && !state.isCreatingNote && state.editingNote == null) {
      VaultSmartSearchOverlay(
        superCategories = superCategories,
        albums = albums,
        activeMedia = activeMedia,
        notes = notes,
        loadThumbnail = loadThumbnail,
        onClose = { showSmartSearch = false },
        onOpenCategory = { categoryId ->
          showSmartSearch = false
          onSelectTab(VaultTab.VAULT)
          onOpenCategory(categoryId)
        },
        onOpenMedia = { media -> onOpenMedia(media.id, false) },
        onOpenNote = { note ->
          showSmartSearch = false
          onSelectTab(VaultTab.NOTES)
          onOpenNote(note)
        },
      )
    }

    // Full-screen media viewer overlay scoped to the currently opened category
    val viewerMediaId = state.activeViewerMediaId
    if (viewerMediaId != null) {
      val sourceList =
        when {
          state.activeViewerFromTrash -> trashedMedia
          showSmartSearch -> activeMedia
          state.openedCategoryId == VaultUiState.GENERAL_CATEGORY_ID ->
            activeMedia.filter { it.albumId == null }
          state.openedCategoryId != null ->
            activeMedia.filter { it.albumId == state.openedCategoryId }
          else -> activeMedia
        }
      MediaViewerOverlay(
        items = sourceList,
        initialMediaId = viewerMediaId,
        albums = albums,
        fromTrash = state.activeViewerFromTrash,
        swipeToNextVideo = state.swipeToNextVideo,
        autoPlayVideos = state.autoPlayVideos,
        loadFullImage = loadFullImage,
        prepareVideoPlayback = prepareVideoPlayback,
        onSaveEditedPhoto = onSaveEditedPhoto,
        onSaveTrimmedVideo = onSaveTrimmedVideo,
        onClose = onCloseViewer,
        onSaveToGallery = onSaveToGallery,
        onShare = onShareMedia,
        onMoveToAlbum = { item, albumId -> onMoveSelected(listOf(item.id), albumId) },
        onTrash = { onTrashSelected(listOf(it.id)) },
        onRestore = { onRestoreSelected(listOf(it.id)) },
        onDeleteForever = { onDeleteForever(listOf(it)) },
      )
    }

    if (state.showPostSetupRecoveryPrompt && !state.isDecoy) {
      SecurityQuestionDialog(
        existingQuestion = state.securityQuestion.orEmpty(),
        onDismiss = onDismissPostSetupPrompt,
        onSave = onSetSecurityQuestion,
      )
    }
  }
}

@Composable
private fun ImportOptionMenuItem(
  label: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  DropdownMenuItem(
    text = {
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        color = TextPrimary,
      )
    },
    leadingIcon = {
      Box(
        modifier =
          Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(19.dp),
        )
      }
    },
    onClick = onClick,
    modifier = Modifier.testTag(testTag),
  )
}
