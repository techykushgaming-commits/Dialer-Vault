package com.example.ui.vault

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.ripple
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.VaultMediaKind
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.data.mediaKind
import com.example.ui.FormatUtils
import com.example.ui.MediaFilter
import com.example.ui.VaultUiState
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultHomeTab(
  state: VaultUiState,
  superCategories: List<VaultSuperCategoryEntity>,
  albums: List<VaultAlbumEntity>,
  allMedia: List<VaultMediaEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onLockVault: () -> Unit,
  onOpenSearch: () -> Unit,
  onImportClick: () -> Unit,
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
  onOpenMedia: (VaultMediaEntity) -> Unit,
  onToggleSelection: (Long) -> Unit,
  onSetSelection: (Set<Long>) -> Unit,
  onClearSelection: () -> Unit,
  onMoveSelected: (List<Long>, Long?) -> Unit,
  onTrashSelected: (List<Long>) -> Unit,
  showCreateCategoryDialog: Boolean,
  onDismissCreateCategoryDialog: () -> Unit,
  onRequestCreateCategory: () -> Unit,
) {
  var showCreateGroupDialog by remember { mutableStateOf(false) }
  var groupPendingRename by remember { mutableStateOf<VaultSuperCategoryEntity?>(null) }
  var groupPendingDelete by remember { mutableStateOf<VaultSuperCategoryEntity?>(null) }
  var groupMenuTarget by remember { mutableStateOf<VaultSuperCategoryEntity?>(null) }

  var albumPendingRename by remember { mutableStateOf<VaultAlbumEntity?>(null) }
  var albumPendingMoveGroup by remember { mutableStateOf<VaultAlbumEntity?>(null) }
  var albumPendingDelete by remember { mutableStateOf<VaultAlbumEntity?>(null) }
  var coverTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
  var showMoveMediaDialog by remember { mutableStateOf(false) }

  AnimatedContent(
    targetState = state.openedCategoryId,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    label = "vault_hierarchy_view",
  ) { openedId ->
    if (openedId == null) {
      CategoriesOverviewView(
        state = state,
        superCategories = superCategories,
        albums = albums,
        allMedia = allMedia,
        loadThumbnail = loadThumbnail,
        onLockVault = onLockVault,
        onOpenSearch = onOpenSearch,
        onSelectSuperCategory = onSelectSuperCategory,
        onRequestCreateGroup = { showCreateGroupDialog = true },
        onLongClickGroup = { groupMenuTarget = it },
        onOpenCategory = { onOpenCategory(it) },
        onRequestCreateCategory = onRequestCreateCategory,
        onRenameAlbum = { albumPendingRename = it },
        onChangeCover = { id, name -> coverTarget = id to name },
        onMoveAlbumGroup = { albumPendingMoveGroup = it },
        onReorderCategories = onReorderCategories,
        onDeleteAlbum = { albumPendingDelete = it },
      )
    } else {
      val currentAlbum =
        if (openedId == VaultUiState.GENERAL_CATEGORY_ID) null
        else albums.find { it.id == openedId }
      val parentGroup =
        currentAlbum?.superCategoryId?.let { groupId -> superCategories.find { it.id == groupId } }
      val categoryTitle =
        if (openedId == VaultUiState.GENERAL_CATEGORY_ID) stringResource(R.string.category_general)
        else currentAlbum?.name ?: stringResource(R.string.category_general)

      CategoryMediaDetailView(
        state = state,
        categoryTitle = categoryTitle,
        parentGroupName = parentGroup?.name,
        categoryMedia =
          remember(allMedia, openedId) {
            if (openedId == VaultUiState.GENERAL_CATEGORY_ID) {
              allMedia.filter { it.albumId == null }
            } else {
              allMedia.filter { it.albumId == openedId }
            }
          },
        loadThumbnail = loadThumbnail,
        onBack = { onOpenCategory(null) },
        onLockVault = onLockVault,
        onOpenSearch = onOpenSearch,
        onImportClick = onImportClick,
        onSelectFilter = onSelectFilter,
        onToggleGridView = onToggleGridView,
        onOpenMedia = onOpenMedia,
        onToggleSelection = onToggleSelection,
        onSetSelection = onSetSelection,
        onClearSelection = onClearSelection,
        onMoveClick = { showMoveMediaDialog = true },
        onTrashSelected = onTrashSelected,
      )
    }
  }

  // Super category (group) long-press menu dialog
  groupMenuTarget?.let { group ->
    AlertDialog(
      onDismissRequest = { groupMenuTarget = null },
      containerColor = SurfaceElevated,
      title = { Text(group.name, color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(
            onClick = {
              groupMenuTarget = null
              groupPendingRename = group
            },
            shape = RoundedCornerShape(12.dp),
            color = SurfaceHigher,
            modifier = Modifier.fillMaxWidth().testTag("group_menu_rename"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                tint = TealAccent,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.super_category_rename),
                color = TextPrimary,
              )
            }
          }
          Surface(
            onClick = {
              groupMenuTarget = null
              groupPendingDelete = group
            },
            shape = RoundedCornerShape(12.dp),
            color = SurfaceHigher,
            modifier = Modifier.fillMaxWidth().testTag("group_menu_delete"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = RoseDanger,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.super_category_delete),
                color = RoseDanger,
              )
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { groupMenuTarget = null }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }

  if (showCreateGroupDialog) {
    NameInputDialog(
      title = stringResource(R.string.super_category_new),
      label = stringResource(R.string.super_category_name_label),
      confirmText = stringResource(R.string.album_create),
      onDismiss = { showCreateGroupDialog = false },
      onConfirm = { name ->
        onCreateSuperCategory(name)
        showCreateGroupDialog = false
      },
    )
  }

  groupPendingRename?.let { group ->
    NameInputDialog(
      title = stringResource(R.string.super_category_rename),
      label = stringResource(R.string.super_category_name_label),
      initialValue = group.name,
      confirmText = stringResource(R.string.action_save),
      onDismiss = { groupPendingRename = null },
      onConfirm = { name ->
        onRenameSuperCategory(group.id, name)
        groupPendingRename = null
      },
    )
  }

  groupPendingDelete?.let { group ->
    AlertDialog(
      onDismissRequest = { groupPendingDelete = null },
      containerColor = SurfaceElevated,
      title = { Text("Delete \"${group.name}\"?", color = TextPrimary) },
      text = {
        Text(stringResource(R.string.super_category_delete_hint), color = TextSecondary)
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteSuperCategory(group.id)
            groupPendingDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
          modifier = Modifier.testTag("group_delete_confirm_button"),
        ) {
          Text(stringResource(R.string.super_category_delete), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { groupPendingDelete = null }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }

  if (showCreateCategoryDialog) {
    NameInputDialog(
      title = stringResource(R.string.album_new),
      label = stringResource(R.string.album_name_label),
      confirmText = stringResource(R.string.album_create),
      onDismiss = onDismissCreateCategoryDialog,
      onConfirm = { name ->
        onCreateAlbum(name, state.selectedSuperCategoryId)
        onDismissCreateCategoryDialog()
      },
    )
  }

  albumPendingRename?.let { album ->
    NameInputDialog(
      title = stringResource(R.string.category_rename),
      label = stringResource(R.string.album_name_label),
      initialValue = album.name,
      confirmText = stringResource(R.string.action_save),
      onDismiss = { albumPendingRename = null },
      onConfirm = { name ->
        onRenameAlbum(album.id, name)
        albumPendingRename = null
      },
    )
  }

  albumPendingMoveGroup?.let { album ->
    MoveCategoryGroupDialog(
      superCategories = superCategories,
      currentGroupId = album.superCategoryId,
      onDismiss = { albumPendingMoveGroup = null },
      onSelectGroup = { targetGroupId ->
        onMoveAlbumToSuperCategory(album.id, targetGroupId)
        albumPendingMoveGroup = null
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

  coverTarget?.let { (targetId, targetName) ->
    ChangeCategoryCoverSheet(
      categoryName = targetName,
      selectedCoverKey = state.albumCovers[targetId],
      onDismiss = { coverTarget = null },
      onSelectCover = { coverKey ->
        onSetAlbumCover(targetId, coverKey)
        coverTarget = null
      },
    )
  }

  if (showMoveMediaDialog) {
    MoveToAlbumDialog(
      albums = albums,
      onDismiss = { showMoveMediaDialog = false },
      onSelectAlbum = { albumId ->
        onMoveSelected(state.selectedMediaIds.toList(), albumId)
        showMoveMediaDialog = false
      },
    )
  }
}

@Composable
private fun CategoriesOverviewView(
  state: VaultUiState,
  superCategories: List<VaultSuperCategoryEntity>,
  albums: List<VaultAlbumEntity>,
  allMedia: List<VaultMediaEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onLockVault: () -> Unit,
  onOpenSearch: () -> Unit,
  onSelectSuperCategory: (Long?) -> Unit,
  onRequestCreateGroup: () -> Unit,
  onLongClickGroup: (VaultSuperCategoryEntity) -> Unit,
  onOpenCategory: (Long) -> Unit,
  onRequestCreateCategory: () -> Unit,
  onRenameAlbum: (VaultAlbumEntity) -> Unit,
  onChangeCover: (Long, String) -> Unit,
  onMoveAlbumGroup: (VaultAlbumEntity) -> Unit,
  onReorderCategories: (List<Long>) -> Unit,
  onDeleteAlbum: (VaultAlbumEntity) -> Unit,
) {
  val unfiledMedia = remember(allMedia) { allMedia.filter { it.albumId == null } }
  val includeGeneralInAll = unfiledMedia.isNotEmpty() || albums.isEmpty()

  val orderIndex =
    remember(state.categoryOrder) {
      state.categoryOrder.withIndex().associate { (idx, id) -> id to idx }
    }

  val allOrderedItems =
    remember(albums, includeGeneralInAll, orderIndex) {
      buildList {
        if (includeGeneralInAll) add(CategoryGridEntry.General)
        albums.forEach { add(CategoryGridEntry.Album(it)) }
      }.sortedWith(compareBy { orderIndex[it.id] ?: Int.MAX_VALUE })
    }

  val visibleItems =
    remember(allOrderedItems, state.selectedSuperCategoryId) {
      val groupId = state.selectedSuperCategoryId
      if (groupId == null) allOrderedItems
      else allOrderedItems.filter { it is CategoryGridEntry.Album && it.album.superCategoryId == groupId }
    }

  val showGeneralBox = state.selectedSuperCategoryId == null && includeGeneralInAll

  val gridState = rememberLazyGridState()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val autoScrollEdgePx = with(density) { 56.dp.toPx() }
  val autoScrollStepPx = with(density) { 10.dp.toPx() }

  var draggingId by remember { mutableStateOf<Long?>(null) }
  var localOrder by remember { mutableStateOf<List<Long>?>(null) }
  var fingerPosition by remember { mutableStateOf(Offset.Zero) }
  var grabOffset by remember { mutableStateOf(Offset.Zero) }
  var draggedItemSize by remember { mutableStateOf(IntSize.Zero) }
  var autoScrollSpeed by remember { mutableFloatStateOf(0f) }

  val displayedItems =
    remember(visibleItems, localOrder) {
      val activeOrder = localOrder ?: return@remember visibleItems
      val byId = visibleItems.associateBy { it.id }
      val reordered = activeOrder.mapNotNull { byId[it] }
      val remaining = visibleItems.filterNot { it.id in activeOrder.toSet() }
      reordered + remaining
    }

  val currentDisplayedItems by rememberUpdatedState(displayedItems)
  val currentAllOrderedIds by rememberUpdatedState(allOrderedItems.map { it.id })
  val currentSelectedGroupId by rememberUpdatedState(state.selectedSuperCategoryId)
  val currentOnReorder by rememberUpdatedState(onReorderCategories)

  LaunchedEffect(draggingId, autoScrollSpeed) {
    val speed = autoScrollSpeed
    if (draggingId != null && speed != 0f) {
      while (draggingId != null && autoScrollSpeed != 0f) {
        gridState.scrollBy(autoScrollSpeed)
        delay(16L)
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.vault_title),
        style = MaterialTheme.typography.displayMedium,
        color = TextPrimary,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onOpenSearch,
        modifier = Modifier.testTag("vault_search_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = stringResource(R.string.search_cd),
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

    AnimatedVisibility(visible = state.isImporting) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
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

    Spacer(modifier = Modifier.height(4.dp))

    // Super Categories strip (top-level groups)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.super_categories_header),
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
      )
      TextButton(
        onClick = onRequestCreateGroup,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.testTag("new_super_category_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Layers,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.super_category_new), color = TealAccent)
      }
    }

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(vertical = 4.dp),
    ) {
      item {
        SuperCategoryChip(
          label = stringResource(R.string.super_category_all),
          count = albums.size + if (unfiledMedia.isNotEmpty() || albums.isEmpty()) 1 else 0,
          accent = TealAccent,
          selected = state.selectedSuperCategoryId == null,
          onClick = { onSelectSuperCategory(null) },
          onLongClick = null,
          testTag = "super_category_chip_all",
        )
      }
      items(superCategories, key = { it.id }) { group ->
        val count = albums.count { it.superCategoryId == group.id }
        val accent = AlbumAccents[group.accentIndex % AlbumAccents.size]
        SuperCategoryChip(
          label = group.name,
          count = count,
          accent = accent,
          selected = state.selectedSuperCategoryId == group.id,
          onClick = { onSelectSuperCategory(group.id) },
          onLongClick = { onLongClickGroup(group) },
          testTag = "super_category_chip_${group.id}",
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Section Header for Category Boxes
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val selectedGroupName =
        state.selectedSuperCategoryId?.let { id -> superCategories.find { it.id == id }?.name }
      Text(
        text =
          if (selectedGroupName != null) "$selectedGroupName · Categories"
          else stringResource(R.string.categories_header),
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
      )
      TextButton(
        onClick = onRequestCreateCategory,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.testTag("new_category_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.CreateNewFolder,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.album_new), color = TealAccent)
      }
    }

    // 2-Column Grid of Category Boxes (each box holds its own videos & images)
    LazyVerticalGrid(
      state = gridState,
      columns = GridCells.Fixed(2),
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
              onDragStart = { startOffset ->
                val hit =
                  gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    val key = item.key
                    key is Long &&
                      startOffset.x >= item.offset.x &&
                      startOffset.x <= item.offset.x + item.size.width &&
                      startOffset.y >= item.offset.y &&
                      startOffset.y <= item.offset.y + item.size.height
                  }
                if (hit != null) {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  draggingId = hit.key as Long
                  localOrder = currentDisplayedItems.map { it.id }
                  fingerPosition = startOffset
                  grabOffset =
                    Offset(
                      x = startOffset.x - hit.offset.x.toFloat(),
                      y = startOffset.y - hit.offset.y.toFloat(),
                    )
                  draggedItemSize = hit.size
                  autoScrollSpeed = 0f
                }
              },
              onDrag = { change, dragAmount ->
                val activeId = draggingId ?: return@detectDragGesturesAfterLongPress
                change.consume()
                fingerPosition += dragAmount

                val viewportEnd = gridState.layoutInfo.viewportEndOffset.toFloat()
                autoScrollSpeed =
                  when {
                    fingerPosition.y < autoScrollEdgePx -> -autoScrollStepPx
                    fingerPosition.y > viewportEnd - autoScrollEdgePx -> autoScrollStepPx
                    else -> 0f
                  }

                val currentVisualTopLeft = fingerPosition - grabOffset
                val visualCenter =
                  Offset(
                    x = currentVisualTopLeft.x + draggedItemSize.width / 2f,
                    y = currentVisualTopLeft.y + draggedItemSize.height / 2f,
                  )

                val target =
                  gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    val key = item.key
                    key is Long &&
                      key != activeId &&
                      visualCenter.x >= item.offset.x &&
                      visualCenter.x <= item.offset.x + item.size.width &&
                      visualCenter.y >= item.offset.y &&
                      visualCenter.y <= item.offset.y + item.size.height
                  }

                if (target != null) {
                  val targetId = target.key as Long
                  val order = (localOrder ?: currentDisplayedItems.map { it.id }).toMutableList()
                  val fromIndex = order.indexOf(activeId)
                  val toIndex = order.indexOf(targetId)
                  if (fromIndex != -1 && toIndex != -1 && fromIndex != toIndex) {
                    val moved = order.removeAt(fromIndex)
                    order.add(toIndex, moved)
                    localOrder = order
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                }
              },
              onDragEnd = {
                val finalVisibleOrder = localOrder
                if (finalVisibleOrder != null) {
                  val mergedOrder =
                    if (currentSelectedGroupId == null) {
                      finalVisibleOrder
                    } else {
                      val visibleSet = finalVisibleOrder.toSet()
                      val replacementIter = finalVisibleOrder.iterator()
                      currentAllOrderedIds.map { id ->
                        if (id in visibleSet && replacementIter.hasNext()) replacementIter.next()
                        else id
                      }
                    }
                  currentOnReorder(mergedOrder)
                }
                draggingId = null
                localOrder = null
                autoScrollSpeed = 0f
              },
              onDragCancel = {
                draggingId = null
                localOrder = null
                autoScrollSpeed = 0f
              },
            )
          },
      contentPadding = PaddingValues(bottom = 24.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(displayedItems, key = { it.id }) { entry ->
        val isDragging = draggingId == entry.id
        val currentSlotOffset =
          if (isDragging) {
            gridState.layoutInfo.visibleItemsInfo
              .firstOrNull { it.key == entry.id }
              ?.offset
          } else {
            null
          }
        val dragModifier =
          if (isDragging && currentSlotOffset != null) {
            val visualTopLeft = fingerPosition - grabOffset
            Modifier.zIndex(1f)
              .graphicsLayer {
                translationX = visualTopLeft.x - currentSlotOffset.x.toFloat()
                translationY = visualTopLeft.y - currentSlotOffset.y.toFloat()
                scaleX = 1.05f
                scaleY = 1.05f
                shadowElevation = 18.dp.toPx()
                shape = RoundedCornerShape(20.dp)
                clip = false
              }
          } else {
            Modifier.animateItem()
          }

        when (entry) {
          CategoryGridEntry.General -> {
            val generalTitle = stringResource(R.string.category_general)
            CategoryBoxCard(
              name = generalTitle,
              media = unfiledMedia,
              accent = TealAccent,
              coverKey = state.albumCovers[VaultUiState.GENERAL_CATEGORY_ID],
              isDragging = isDragging,
              loadThumbnail = loadThumbnail,
              onClick = { onOpenCategory(VaultUiState.GENERAL_CATEGORY_ID) },
              onRename = null,
              onChangeCover = { onChangeCover(VaultUiState.GENERAL_CATEGORY_ID, generalTitle) },
              onMoveGroup = null,
              onDelete = null,
              testTag = "category_box_general",
              modifier = dragModifier,
            )
          }
          is CategoryGridEntry.Album -> {
            val album = entry.album
            val albumMedia = allMedia.filter { it.albumId == album.id }
            val accent = AlbumAccents[album.accentIndex % AlbumAccents.size]
            CategoryBoxCard(
              name = album.name,
              media = albumMedia,
              accent = accent,
              coverKey = state.albumCovers[album.id],
              isDragging = isDragging,
              loadThumbnail = loadThumbnail,
              onClick = { onOpenCategory(album.id) },
              onRename = { onRenameAlbum(album) },
              onChangeCover = { onChangeCover(album.id, album.name) },
              onMoveGroup = { onMoveAlbumGroup(album) },
              onDelete = { onDeleteAlbum(album) },
              testTag = "category_box_${album.id}",
              modifier = dragModifier,
            )
          }
        }
      }

      // Dashed "+ New Category" box right inside the grid
      item(key = "add_category_box") {
        AddCategoryBoxCard(onClick = onRequestCreateCategory)
      }

      if (displayedItems.isEmpty() && !showGeneralBox) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "empty_group_hint") {
          Text(
            text = stringResource(R.string.categories_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
          )
        }
      }
    }
  }
}

private sealed interface CategoryGridEntry {
  val id: Long

  data object General : CategoryGridEntry {
    override val id: Long = VaultUiState.GENERAL_CATEGORY_ID
  }

  data class Album(val album: VaultAlbumEntity) : CategoryGridEntry {
    override val id: Long = album.id
  }
}

@Composable
private fun CategoryBoxCard(
  name: String,
  media: List<VaultMediaEntity>,
  accent: Color,
  coverKey: String?,
  isDragging: Boolean = false,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onClick: () -> Unit,
  onRename: (() -> Unit)?,
  onChangeCover: (() -> Unit)?,
  onMoveGroup: (() -> Unit)?,
  onDelete: (() -> Unit)?,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val coverItem = media.firstOrNull()
  val customCover = remember(coverKey) { CategoryCoverCatalog.find(coverKey) }
  val showingPhoto =
    customCover == null &&
      coverItem != null &&
      (coverItem.mediaKind() == VaultMediaKind.IMAGE ||
        coverItem.mediaKind() == VaultMediaKind.VIDEO)

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = SurfaceElevated,
    border =
      BorderStroke(
        width = if (isDragging) 2.dp else 1.dp,
        color = if (isDragging) accent else OutlineSubtle.copy(alpha = 0.65f),
      ),
    modifier = modifier.fillMaxWidth().aspectRatio(0.95f).testTag(testTag),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Cover Preview
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(
              if (customCover != null) {
                Brush.verticalGradient(
                  listOf(
                    customCover.accentColor.copy(alpha = 0.10f),
                    SurfaceElevated,
                  )
                )
              } else {
                Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), SurfaceHigher))
              }
            ),
        contentAlignment = Alignment.Center,
      ) {
        if (customCover != null) {
          CategoryCoverTile(
            style = customCover,
            size = 76.dp,
            modifier = Modifier.padding(top = 6.dp),
          )
        } else if (coverItem != null) {
          val coverKind = coverItem.mediaKind()
          DecryptedThumbnail(
            item = coverItem,
            loadThumbnail = loadThumbnail,
            modifier = Modifier.fillMaxSize(),
          )
          if (coverKind == VaultMediaKind.IMAGE || coverKind == VaultMediaKind.VIDEO) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))
                    )
                  )
            )
          }
          if (coverKind == VaultMediaKind.VIDEO) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.55f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        } else {
          Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = accent.copy(alpha = 0.85f),
            modifier = Modifier.size(40.dp),
          )
        }

        if (onRename != null || onChangeCover != null || onMoveGroup != null || onDelete != null) {
          Box(modifier = Modifier.align(Alignment.TopEnd)) {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.testTag("${testTag}_menu"),
            ) {
              Box(
                modifier =
                  Modifier.size(28.dp)
                    .clip(CircleShape)
                    .background(
                      if (showingPhoto) Color.Black.copy(alpha = 0.48f) else Color.Transparent
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "Category options",
                  tint = if (showingPhoto) Color.White else TextSecondary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            DropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false },
              containerColor = SurfaceHigher,
              shape = RoundedCornerShape(16.dp),
            ) {
              onRename?.let { rename ->
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.category_edit_name), color = TextPrimary) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = null,
                      tint = TextSecondary,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                  onClick = {
                    menuExpanded = false
                    rename()
                  },
                  modifier = Modifier.testTag("${testTag}_menu_edit_name"),
                )
              }
              onChangeCover?.let { changeCover ->
                DropdownMenuItem(
                  text = {
                    Text(stringResource(R.string.category_change_cover), color = TextPrimary)
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.Image,
                      contentDescription = null,
                      tint = TealAccent,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                  onClick = {
                    menuExpanded = false
                    changeCover()
                  },
                  modifier = Modifier.testTag("${testTag}_menu_change_cover"),
                )
              }
              onMoveGroup?.let { move ->
                DropdownMenuItem(
                  text = {
                    Text(stringResource(R.string.category_move_group), color = TextPrimary)
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.Layers,
                      contentDescription = null,
                      tint = TextSecondary,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                  onClick = {
                    menuExpanded = false
                    move()
                  },
                  modifier = Modifier.testTag("${testTag}_menu_move_group"),
                )
              }
              onDelete?.let { delete ->
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.action_delete), color = RoseDanger) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = null,
                      tint = RoseDanger,
                      modifier = Modifier.size(20.dp),
                    )
                  },
                  onClick = {
                    menuExpanded = false
                    delete()
                  },
                  modifier = Modifier.testTag("${testTag}_menu_delete"),
                )
              }
            }
          }
        }
      }

      // Bottom Metadata Area
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(accent)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = if (media.isEmpty()) "Empty" else formatCountSummary(media),
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AddCategoryBoxCard(onClick: () -> Unit) {
  val strokeColor = OutlineSubtle.copy(alpha = 0.8f)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = SurfaceElevated.copy(alpha = 0.4f),
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(0.95f)
        .drawBehind {
          drawRoundRect(
            color = strokeColor,
            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
            style =
              Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
              ),
          )
        }
        .testTag("add_category_box_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(TealAccent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = stringResource(R.string.album_new),
          tint = TealAccent,
          modifier = Modifier.size(26.dp),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.album_new),
        style = MaterialTheme.typography.titleSmall,
        color = TealAccent,
      )
    }
  }
}

@Composable
private fun CategoryMediaDetailView(
  state: VaultUiState,
  categoryTitle: String,
  parentGroupName: String?,
  categoryMedia: List<VaultMediaEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onBack: () -> Unit,
  onLockVault: () -> Unit,
  onOpenSearch: () -> Unit,
  onImportClick: () -> Unit,
  onSelectFilter: (MediaFilter) -> Unit,
  onToggleGridView: () -> Unit,
  onOpenMedia: (VaultMediaEntity) -> Unit,
  onToggleSelection: (Long) -> Unit,
  onSetSelection: (Set<Long>) -> Unit,
  onClearSelection: () -> Unit,
  onMoveClick: () -> Unit,
  onTrashSelected: (List<Long>) -> Unit,
) {
  val filteredMedia =
    remember(categoryMedia, state.mediaFilter) {
      categoryMedia.filter { item ->
        val kind = item.mediaKind()
        when (state.mediaFilter) {
          MediaFilter.ALL -> true
          MediaFilter.PHOTOS -> kind == VaultMediaKind.IMAGE
          MediaFilter.VIDEOS -> kind == VaultMediaKind.VIDEO
          MediaFilter.AUDIO -> kind == VaultMediaKind.AUDIO
          MediaFilter.FILES -> kind == VaultMediaKind.FILE
        }
      }
    }
  val totalCategoryBytes =
    remember(categoryMedia) { categoryMedia.sumOf { it.fileSizeBytes } }
  val selectionMode = state.selectedMediaIds.isNotEmpty()

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Top Header / Multi-Select Bar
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
        val allVisibleSelected =
          filteredMedia.isNotEmpty() && filteredMedia.all { it.id in state.selectedMediaIds }
        IconButton(
          onClick = {
            if (allVisibleSelected) {
              onClearSelection()
            } else {
              onSetSelection(filteredMedia.map { it.id }.toSet())
            }
          },
          modifier = Modifier.testTag("batch_select_all_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SelectAll,
            contentDescription = if (allVisibleSelected) "Deselect all" else "Select all",
            tint = if (allVisibleSelected) TealAccent else TextSecondary,
          )
        }
        IconButton(onClick = onMoveClick, modifier = Modifier.testTag("batch_move_button")) {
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
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("category_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = categoryTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val sub = buildString {
            if (!parentGroupName.isNullOrBlank()) {
              append(parentGroupName)
              append(" · ")
            }
            append(formatCountSummary(categoryMedia))
          }
          Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = FormatUtils.formatBytes(totalCategoryBytes),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = TealAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("category_total_size"),
          )
        }
        IconButton(
          onClick = onOpenSearch,
          modifier = Modifier.testTag("category_search_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = stringResource(R.string.search_cd),
            tint = TextSecondary,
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
        IconButton(onClick = onLockVault, modifier = Modifier.testTag("lock_vault_button")) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = stringResource(R.string.vault_lock_cd),
            tint = TealAccent,
          )
        }
      }
    }

    AnimatedVisibility(visible = state.isImporting) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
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

    // Filter chips
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MediaFilter.entries.forEach { filter ->
        val label =
          when (filter) {
            MediaFilter.ALL -> stringResource(R.string.filter_all)
            MediaFilter.PHOTOS -> stringResource(R.string.filter_photos)
            MediaFilter.VIDEOS -> stringResource(R.string.filter_videos)
            MediaFilter.AUDIO -> stringResource(R.string.filter_audio)
            MediaFilter.FILES -> stringResource(R.string.filter_files)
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

    if (filteredMedia.isEmpty()) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        VaultEmptyIllustrationCard(
          drawableRes = R.drawable.img_empty_vault,
          title = stringResource(R.string.category_empty_title),
          subtitle = stringResource(R.string.category_empty_subtitle),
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
        onSetSelection = onSetSelection,
        showItemBadges = state.showItemBadges,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuperCategoryChip(
  label: String,
  count: Int,
  accent: Color,
  selected: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  testTag: String,
) {
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accent.copy(alpha = 0.18f) else SurfaceElevated,
    border = BorderStroke(1.dp, if (selected) accent else OutlineSubtle.copy(alpha = 0.55f)),
    modifier =
      Modifier.height(48.dp)
        .clip(RoundedCornerShape(14.dp))
        .combinedClickable(
          interactionSource = interactionSource,
          indication = ripple(color = accent.copy(alpha = 0.25f)),
          onClick = onClick,
          onLongClickLabel = if (onLongClick != null) "Group options" else null,
          onLongClick =
            onLongClick?.let { callback ->
              {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                callback()
              }
            },
        )
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.Layers,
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

private fun formatCountSummary(media: List<VaultMediaEntity>): String {
  var photos = 0
  var videos = 0
  var audio = 0
  var files = 0
  media.forEach { item ->
    when (item.mediaKind()) {
      VaultMediaKind.IMAGE -> photos++
      VaultMediaKind.VIDEO -> videos++
      VaultMediaKind.AUDIO -> audio++
      VaultMediaKind.FILE -> files++
    }
  }
  val parts = buildList {
    if (photos > 0) add(if (photos == 1) "1 photo" else "$photos photos")
    if (videos > 0) add(if (videos == 1) "1 video" else "$videos videos")
    if (audio > 0) add("$audio audio")
    if (files > 0) add(if (files == 1) "1 file" else "$files files")
  }
  return if (parts.isEmpty()) "0 items" else parts.joinToString(" · ")
}

@Composable
private fun NameInputDialog(
  title: String,
  label: String,
  initialValue: String = "",
  confirmText: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember(initialValue) { mutableStateOf(initialValue) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(title, color = TextPrimary) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 28) name = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("name_input_field"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name) },
        enabled = name.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        modifier = Modifier.testTag("name_input_confirm_button"),
      ) {
        Text(confirmText, color = MaterialTheme.colorScheme.onPrimary)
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
private fun MoveCategoryGroupDialog(
  superCategories: List<VaultSuperCategoryEntity>,
  currentGroupId: Long?,
  onDismiss: () -> Unit,
  onSelectGroup: (Long?) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.category_move_group), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
          onClick = { onSelectGroup(null) },
          shape = RoundedCornerShape(12.dp),
          color = SurfaceHigher,
          border = if (currentGroupId == null) BorderStroke(1.dp, TealAccent) else null,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Outlined.Layers, contentDescription = null, tint = TextSecondary)
            Spacer(modifier = Modifier.width(12.dp))
            Text(stringResource(R.string.category_unassigned), color = TextPrimary)
          }
        }
        superCategories.forEach { group ->
          val accent = AlbumAccents[group.accentIndex % AlbumAccents.size]
          Surface(
            onClick = { onSelectGroup(group.id) },
            shape = RoundedCornerShape(12.dp),
            color = SurfaceHigher,
            border = if (currentGroupId == group.id) BorderStroke(1.dp, accent) else null,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Layers, contentDescription = null, tint = accent)
              Spacer(modifier = Modifier.width(12.dp))
              Text(group.name, color = TextPrimary)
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
