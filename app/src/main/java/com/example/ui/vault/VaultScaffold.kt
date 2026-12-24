package com.example.ui.vault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.ui.MediaFilter
import com.example.ui.VaultTab
import com.example.ui.VaultUiState
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.io.File

@Composable
fun VaultScaffold(
  state: VaultUiState,
  albums: List<VaultAlbumEntity>,
  activeMedia: List<VaultMediaEntity>,
  trashedMedia: List<VaultMediaEntity>,
  notes: List<VaultNoteEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  decryptVideo: suspend (VaultMediaEntity) -> File?,
  onSelectTab: (VaultTab) -> Unit,
  onLockVault: () -> Unit,
  onImportClick: () -> Unit,
  onSelectFilter: (MediaFilter) -> Unit,
  onSelectAlbum: (Long?) -> Unit,
  onCreateAlbum: (String) -> Unit,
  onDeleteAlbum: (Long) -> Unit,
  onToggleGridView: () -> Unit,
  onOpenMedia: (Long, Boolean) -> Unit,
  onCloseViewer: () -> Unit,
  onToggleSelection: (Long) -> Unit,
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
  onClearDecoyPin: () -> Unit,
  onSetSecurityQuestion: (String, String) -> String?,
  onDismissPostSetupPrompt: () -> Unit,
  onToggleBlockScreenshots: (Boolean) -> Unit,
  onToggleAutoLock: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
) {
  BackHandler(enabled = state.activeViewerMediaId == null && !state.isCreatingNote && state.editingNote == null) {
    if (state.selectedMediaIds.isNotEmpty()) {
      onClearSelection()
    } else if (state.vaultTab != VaultTab.VAULT) {
      onSelectTab(VaultTab.VAULT)
    } else {
      onLockVault()
    }
  }

  val navItems =
    listOf(
      Triple(VaultTab.VAULT, stringResource(R.string.nav_vault), Pair(Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary)),
      Triple(VaultTab.NOTES, stringResource(R.string.nav_notes), Pair(Icons.Filled.NoteAlt, Icons.Outlined.NoteAlt)),
      Triple(VaultTab.TRASH, stringResource(R.string.nav_trash), Pair(Icons.Filled.DeleteOutline, Icons.Outlined.DeleteOutline)),
      Triple(VaultTab.SETTINGS, stringResource(R.string.nav_settings), Pair(Icons.Filled.Settings, Icons.Outlined.Settings)),
    )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    val showFab =
      (state.vaultTab == VaultTab.VAULT && state.selectedMediaIds.isEmpty()) ||
        (state.vaultTab == VaultTab.NOTES && !state.isCreatingNote && state.editingNote == null)

    Scaffold(
      containerColor = ObsidianBg,
      contentWindowInsets = WindowInsets.navigationBars,
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = Color(0xFF0F161F),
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
          FloatingActionButton(
            onClick = {
              if (state.vaultTab == VaultTab.VAULT) onImportClick() else onStartNewNote()
            },
            containerColor = TealAccent,
            contentColor = Color(0xFF04221E),
            shape = RoundedCornerShape(18.dp),
            modifier =
              Modifier.testTag(
                if (state.vaultTab == VaultTab.VAULT) "fab_import_media" else "fab_new_note"
              ),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription =
                if (state.vaultTab == VaultTab.VAULT) stringResource(R.string.vault_import_cd)
                else stringResource(R.string.notes_new_cd),
            )
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(listOf(Color(0xFF0D151F), ObsidianBg))
            )
            .padding(innerPadding)
      ) {
        if (useRail) {
          NavigationRail(
            containerColor = Color(0xFF0F161F),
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
            AnimatedContent(
              targetState = state.vaultTab,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "vault_tab_content",
            ) { tab ->
              when (tab) {
                VaultTab.VAULT ->
                  VaultHomeTab(
                    state = state,
                    albums = albums,
                    allMedia = activeMedia,
                    loadThumbnail = loadThumbnail,
                    onLockVault = onLockVault,
                    onImportClick = onImportClick,
                    onSelectFilter = onSelectFilter,
                    onSelectAlbum = onSelectAlbum,
                    onCreateAlbum = onCreateAlbum,
                    onDeleteAlbum = onDeleteAlbum,
                    onToggleGridView = onToggleGridView,
                    onOpenMedia = { onOpenMedia(it.id, false) },
                    onToggleSelection = onToggleSelection,
                    onClearSelection = onClearSelection,
                    onMoveSelected = onMoveSelected,
                    onTrashSelected = onTrashSelected,
                  )
                VaultTab.NOTES ->
                  VaultNotesTab(
                    notes = notes,
                    editingNote = state.editingNote,
                    isCreatingNote = state.isCreatingNote,
                    onStartNewNote = onStartNewNote,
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
                    loadThumbnail = loadThumbnail,
                    onOpenMedia = { onOpenMedia(it.id, true) },
                    onToggleSelection = onToggleSelection,
                    onClearSelection = onClearSelection,
                    onRestoreIds = onRestoreSelected,
                    onRestoreAll = onRestoreAllTrashed,
                    onDeleteForever = onDeleteForever,
                    onEmptyTrash = onEmptyTrash,
                  )
                VaultTab.SETTINGS ->
                  VaultSettingsTab(
                    state = state,
                    onChangePin = onChangePin,
                    onSetDecoyPin = onSetDecoyPin,
                    onClearDecoyPin = onClearDecoyPin,
                    onSetSecurityQuestion = onSetSecurityQuestion,
                    onToggleBlockScreenshots = onToggleBlockScreenshots,
                    onToggleAutoLock = onToggleAutoLock,
                    onToggleHaptics = onToggleHaptics,
                    onLockNow = onLockVault,
                  )
              }
            }
          }
        }
      }
    }

    // Full-screen media viewer overlay
    val viewerMediaId = state.activeViewerMediaId
    if (viewerMediaId != null) {
      val sourceList = if (state.activeViewerFromTrash) trashedMedia else activeMedia
      MediaViewerOverlay(
        items = sourceList,
        initialMediaId = viewerMediaId,
        albums = albums,
        fromTrash = state.activeViewerFromTrash,
        loadFullImage = loadFullImage,
        decryptVideo = decryptVideo,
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
