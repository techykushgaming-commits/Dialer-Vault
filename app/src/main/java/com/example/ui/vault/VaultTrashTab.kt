package com.example.ui.vault

import android.graphics.Bitmap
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultMediaEntity
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultTrashTab(
  trashedMedia: List<VaultMediaEntity>,
  selectedIds: Set<Long>,
  isGridView: Boolean,
  showItemBadges: Boolean = true,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onOpenMedia: (VaultMediaEntity) -> Unit,
  onToggleSelection: (Long) -> Unit,
  onSetSelection: (Set<Long>) -> Unit,
  onClearSelection: () -> Unit,
  onRestoreIds: (List<Long>) -> Unit,
  onRestoreAll: () -> Unit,
  onDeleteForever: (List<VaultMediaEntity>) -> Unit,
  onEmptyTrash: () -> Unit,
) {
  var showEmptyConfirm by remember { mutableStateOf(false) }
  val selectionMode = selectedIds.isNotEmpty()

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    if (selectionMode) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClearSelection) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = TextPrimary,
          )
        }
        Text(
          text = "${selectedIds.size} selected",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        val allSelected = trashedMedia.isNotEmpty() && trashedMedia.all { it.id in selectedIds }
        IconButton(
          onClick = {
            if (allSelected) {
              onClearSelection()
            } else {
              onSetSelection(trashedMedia.map { it.id }.toSet())
            }
          },
          modifier = Modifier.testTag("trash_select_all_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SelectAll,
            contentDescription = if (allSelected) "Deselect all" else "Select all",
            tint = if (allSelected) TealAccent else TextSecondary,
          )
        }
        IconButton(onClick = { onRestoreIds(selectedIds.toList()) }) {
          Icon(
            imageVector = Icons.Outlined.RestoreFromTrash,
            contentDescription = stringResource(R.string.viewer_restore),
            tint = TealAccent,
          )
        }
        IconButton(
          onClick = {
            val targets = trashedMedia.filter { it.id in selectedIds }
            onDeleteForever(targets)
          }
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteForever,
            contentDescription = stringResource(R.string.viewer_delete_permanently),
            tint = RoseDanger,
          )
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.trash_title),
          style = MaterialTheme.typography.displayMedium,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        if (trashedMedia.isNotEmpty()) {
          TextButton(onClick = onRestoreAll, modifier = Modifier.testTag("restore_all_button")) {
            Text(stringResource(R.string.trash_restore_all), color = TealAccent)
          }
          IconButton(
            onClick = { showEmptyConfirm = true },
            modifier = Modifier.testTag("empty_trash_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteSweep,
              contentDescription = stringResource(R.string.trash_empty_action),
              tint = RoseDanger,
            )
          }
        }
      }
    }

    if (trashedMedia.isEmpty()) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 24.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteSweep,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(56.dp),
          )
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = stringResource(R.string.trash_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.trash_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      VaultMediaGrid(
        items = trashedMedia,
        selectedIds = selectedIds,
        isGridView = isGridView,
        loadThumbnail = loadThumbnail,
        onItemClick = onOpenMedia,
        onItemLongClick = { onToggleSelection(it.id) },
        onSetSelection = onSetSelection,
        showItemBadges = showItemBadges,
        contentPadding = PaddingValues(bottom = 28.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
      )
    }
  }

  if (showEmptyConfirm) {
    AlertDialog(
      onDismissRequest = { showEmptyConfirm = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.trash_confirm_empty_title), color = TextPrimary) },
      text = { Text(stringResource(R.string.trash_confirm_empty_body), color = TextSecondary) },
      confirmButton = {
        Button(
          onClick = {
            onEmptyTrash()
            showEmptyConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
          modifier = Modifier.testTag("confirm_empty_trash_button"),
        ) {
          Text(stringResource(R.string.trash_empty_action), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showEmptyConfirm = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }
}
