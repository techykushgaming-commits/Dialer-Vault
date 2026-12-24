package com.example.ui.vault

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.ui.FormatUtils
import com.example.ui.MediaFilter
import com.example.ui.VaultUiState
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultHomeTab(
  state: VaultUiState,
  albums: List<VaultAlbumEntity>,
  allMedia: List<VaultMediaEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onLockVault: () -> Unit,
  onImportClick: () -> Unit,
  onSelectFilter: (MediaFilter) -> Unit,
  onSelectAlbum: (Long?) -> Unit,
  onCreateAlbum: (String) -> Unit,
  onDeleteAlbum: (Long) -> Unit,
  onToggleGridView: () -> Unit,
  onOpenMedia: (VaultMediaEntity) -> Unit,
  onToggleSelection: (Long) -> Unit,
  onClearSelection: () -> Unit,
  onMoveSelected: (List<Long>, Long?) -> Unit,
  onTrashSelected: (List<Long>) -> Unit,
) {
  var showCreateAlbumDialog by remember { mutableStateOf(false) }
  var albumPendingDelete by remember { mutableStateOf<VaultAlbumEntity?>(null) }
  var showMoveDialog by remember { mutableStateOf(false) }

  val filteredMedia =
    remember(allMedia, state.mediaFilter, state.selectedAlbumId) {
      allMedia.filter { item ->
        val matchesAlbum = state.selectedAlbumId == null || item.albumId == state.selectedAlbumId
        val matchesType =
          when (state.mediaFilter) {
            MediaFilter.ALL -> true
            MediaFilter.PHOTOS -> !item.isVideo
            MediaFilter.VIDEOS -> item.isVideo
          }
        matchesAlbum && matchesType
      }
    }

  val totalBytes = remember(allMedia) { allMedia.sumOf { it.fileSizeBytes } }
  val photoCount = remember(allMedia) { allMedia.count { !it.isVideo } }
  val videoCount = remember(allMedia) { allMedia.count { it.isVideo } }
  val selectionMode = state.selectedMediaIds.isNotEmpty()

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Top Header / Contextual Selection Bar
    if (selectionMode) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClearSelection, modifier = Modifier.testTag("clear_selection_button")) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = TextPrimary,
          )
        }
        Text(
          text = "${state.selectedMediaIds.size} selected",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { showMoveDialog = true },
          modifier = Modifier.testTag("batch_move_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
            contentDescription = stringResource(R.string.move_to_album),
            tint = TealAccent,
          )
        }
        IconButton(
          onClick = { onTrashSelected(state.selectedMediaIds.toList()) },
          modifier = Modifier.testTag("batch_trash_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = stringResource(R.string.viewer_trash),
            tint = RoseDanger,
          )
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (state.isDecoy) stringResource(R.string.vault_decoy_title)
              else stringResource(R.string.vault_title),
            style = MaterialTheme.typography.displayMedium,
            color = TextPrimary,
          )
        }
        IconButton(
          onClick = onToggleGridView,
          modifier = Modifier.testTag("toggle_grid_view_button"),
        ) {
          Icon(
            imageVector =
              if (state.isGridView) Icons.AutoMirrored.Outlined.ViewList
              else Icons.Outlined.GridView,
            contentDescription = "Toggle layout",
            tint = TextSecondary,
          )
        }
        IconButton(
          onClick = onLockVault,
          modifier = Modifier.testTag("lock_vault_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = stringResource(R.string.vault_lock_cd),
            tint = TealAccent,
          )
        }
      }
    }

    // Encrypted status banner
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color.Transparent,
      border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.28f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier =
          Modifier.background(
              Brush.horizontalGradient(
                listOf(Color(0xFF0E292B), Color(0xFF102030))
              )
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(TealAccent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(24.dp),
          )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "AES-256 Encrypted",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "$photoCount photos · $videoCount videos · ${FormatUtils.formatBytes(totalBytes)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = SkyAccent.copy(alpha = 0.9f),
          )
        }
        IconButton(
          onClick = onImportClick,
          modifier = Modifier.testTag("banner_import_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.AddPhotoAlternate,
            contentDescription = stringResource(R.string.vault_import_cd),
            tint = TealAccent,
          )
        }
      }
    }

    AnimatedVisibility(visible = state.isImporting) {
      Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
          text = stringResource(R.string.importing_media),
          style = MaterialTheme.typography.labelSmall,
          color = TealAccent,
        )
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().clip(CircleShape),
          color = TealAccent,
          trackColor = SurfaceHigher,
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Albums Horizontal Strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.albums_header),
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
      )
      TextButton(
        onClick = { showCreateAlbumDialog = true },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.testTag("new_album_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.CreateNewFolder,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.album_new), color = TealAccent)
      }
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(vertical = 4.dp),
    ) {
      item {
        AlbumChip(
          label = stringResource(R.string.album_all_media),
          count = allMedia.size,
          accent = TealAccent,
          selected = state.selectedAlbumId == null,
          onClick = { onSelectAlbum(null) },
          onLongClick = null,
        )
      }
      items(albums, key = { it.id }) { album ->
        val count = allMedia.count { it.albumId == album.id }
        val accent = AlbumAccents[album.accentIndex % AlbumAccents.size]
        AlbumChip(
          label = album.name,
          count = count,
          accent = accent,
          selected = state.selectedAlbumId == album.id,
          onClick = { onSelectAlbum(album.id) },
          onLongClick = { albumPendingDelete = album },
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Filter Chips
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      MediaFilter.entries.forEach { filter ->
        val label =
          when (filter) {
            MediaFilter.ALL -> stringResource(R.string.filter_all)
            MediaFilter.PHOTOS -> stringResource(R.string.filter_photos)
            MediaFilter.VIDEOS -> stringResource(R.string.filter_videos)
          }
        FilterChip(
          selected = state.mediaFilter == filter,
          onClick = { onSelectFilter(filter) },
          label = { Text(label) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = TealAccent.copy(alpha = 0.2f),
              selectedLabelColor = TealAccent,
              labelColor = TextSecondary,
            ),
          border =
            FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = state.mediaFilter == filter,
              borderColor = OutlineSubtle,
              selectedBorderColor = TealAccent,
            ),
          modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Media Grid / Empty State
    if (filteredMedia.isEmpty()) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        VaultEmptyIllustrationCard(
          drawableRes = R.drawable.img_empty_vault,
          title = stringResource(R.string.vault_empty_title),
          subtitle = stringResource(R.string.vault_empty_subtitle),
          buttonLabel = stringResource(R.string.vault_import_button),
          onAction = onImportClick,
        )
      }
    } else {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.privacy_gallery_notice),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
      }

      VaultMediaGrid(
        items = filteredMedia,
        selectedIds = state.selectedMediaIds,
        isGridView = state.isGridView,
        loadThumbnail = loadThumbnail,
        onItemClick = onOpenMedia,
        onItemLongClick = { onToggleSelection(it.id) },
        modifier = Modifier.weight(1f).fillMaxWidth(),
      )
    }
  }

  if (showCreateAlbumDialog) {
    CreateAlbumDialog(
      onDismiss = { showCreateAlbumDialog = false },
      onCreate = { name ->
        onCreateAlbum(name)
        showCreateAlbumDialog = false
      },
    )
  }

  albumPendingDelete?.let { album ->
    AlertDialog(
      onDismissRequest = { albumPendingDelete = null },
      containerColor = SurfaceElevated,
      title = { Text("Delete \"${album.name}\"?", color = TextPrimary) },
      text = { Text(stringResource(R.string.album_delete_hint), color = TextSecondary) },
      confirmButton = {
        Button(
          onClick = {
            onDeleteAlbum(album.id)
            albumPendingDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
        ) {
          Text(stringResource(R.string.action_delete), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { albumPendingDelete = null }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }

  if (showMoveDialog) {
    MoveToAlbumDialog(
      albums = albums,
      onDismiss = { showMoveDialog = false },
      onSelectAlbum = { albumId ->
        onMoveSelected(state.selectedMediaIds.toList(), albumId)
        showMoveDialog = false
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumChip(
  label: String,
  count: Int,
  accent: Color,
  selected: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accent.copy(alpha = 0.18f) else SurfaceElevated,
    border = BorderStroke(1.dp, if (selected) accent else OutlineSubtle.copy(alpha = 0.55f)),
    modifier =
      Modifier.height(48.dp)
        .clip(RoundedCornerShape(14.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.Folder,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected) TextPrimary else TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = count.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) accent else TextMuted,
      )
    }
  }
}

@Composable
private fun CreateAlbumDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.album_new), color = TextPrimary) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 28) name = it },
        label = { Text(stringResource(R.string.album_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("album_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name) },
        enabled = name.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        modifier = Modifier.testTag("album_create_confirm_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF04221E))
        Spacer(modifier = Modifier.width(4.dp))
        Text(stringResource(R.string.album_create), color = Color(0xFF04221E))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}

@Composable
fun MoveToAlbumDialog(
  albums: List<VaultAlbumEntity>,
  onDismiss: () -> Unit,
  onSelectAlbum: (Long?) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.move_to_album), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
          onClick = { onSelectAlbum(null) },
          shape = RoundedCornerShape(12.dp),
          color = SurfaceHigher,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = TextSecondary)
            Spacer(modifier = Modifier.width(12.dp))
            Text(stringResource(R.string.unfiled), color = TextPrimary)
          }
        }
        albums.forEach { album ->
          val accent = AlbumAccents[album.accentIndex % AlbumAccents.size]
          Surface(
            onClick = { onSelectAlbum(album.id) },
            shape = RoundedCornerShape(12.dp),
            color = SurfaceHigher,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.Folder, contentDescription = null, tint = accent)
              Spacer(modifier = Modifier.width(12.dp))
              Text(album.name, color = TextPrimary)
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}
