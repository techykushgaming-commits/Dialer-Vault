package com.example.ui.vault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VaultMediaKind
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.mediaKind
import com.example.security.VaultCrypto
import com.example.ui.FormatUtils
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DuplicateGroup(
  val key: String,
  val original: VaultMediaEntity,
  val duplicates: List<VaultMediaEntity>,
) {
  val reclaimableBytes: Long
    get() = duplicates.sumOf { it.fileSizeBytes }
}

private class HashingOutputStream : OutputStream() {
  private val digest: MessageDigest = MessageDigest.getInstance("SHA-256")

  override fun write(b: Int) {
    digest.update(b.toByte())
  }

  override fun write(b: ByteArray, off: Int, len: Int) {
    digest.update(b, off, len)
  }

  fun hex(): String = digest.digest().joinToString("") { "%02x".format(it) }
}

private suspend fun findDuplicateGroups(items: List<VaultMediaEntity>): List<DuplicateGroup> =
  withContext(Dispatchers.IO) {
    if (items.size < 2) return@withContext emptyList()
    val sizeBuckets = items.groupBy { it.fileSizeBytes }.filterValues { it.size >= 2 }
    if (sizeBuckets.isEmpty()) return@withContext emptyList()

    val groups = mutableListOf<DuplicateGroup>()
    for ((size, bucket) in sizeBuckets) {
      if (size <= 0L) continue
      val hashBuckets =
        bucket.groupBy { item ->
          val file = File(item.encryptedFilePath)
          val sha256 =
            if (file.exists()) {
              try {
                val sink = HashingOutputStream()
                val ok = VaultCrypto.decryptFileToStream(file, sink)
                if (ok) sink.hex() else null
              } catch (_: Exception) {
                null
              }
            } else {
              null
            }
          sha256 ?: "meta:${size}_${item.displayName.lowercase()}_${item.mimeType.lowercase()}"
        }
      for ((hashKey, matches) in hashBuckets) {
        if (matches.size >= 2) {
          val sorted = matches.sortedWith(compareBy<VaultMediaEntity> { it.createdAt }.thenBy { it.id })
          groups.add(
            DuplicateGroup(
              key = hashKey,
              original = sorted.first(),
              duplicates = sorted.drop(1),
            )
          )
        }
      }
    }
    groups.sortedByDescending { it.reclaimableBytes }
  }

@Composable
fun StorageCleanerScreen(
  activeMedia: List<VaultMediaEntity>,
  trashedMedia: List<VaultMediaEntity>,
  albums: List<VaultAlbumEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onDeleteForever: (List<VaultMediaEntity>) -> Unit,
  onEmptyTrash: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var scanTrigger by remember { mutableIntStateOf(0) }
  var isScanning by remember { mutableStateOf(true) }
  var duplicateGroups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
  var selectedDuplicateIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  var showConfirmDuplicatesDialog by remember { mutableStateOf(false) }
  var showConfirmEmptyTrashDialog by remember { mutableStateOf(false) }

  val albumNames = remember(albums) { albums.associate { it.id to it.name } }
  val generalName = stringResource(R.string.category_general)

  LaunchedEffect(activeMedia, scanTrigger) {
    isScanning = true
    val found = findDuplicateGroups(activeMedia)
    duplicateGroups = found
    // Pre-select extra duplicate copies so user can review & confirm (never auto-deletes)
    selectedDuplicateIds = found.flatMap { group -> group.duplicates.map { it.id } }.toSet()
    isScanning = false
  }

  val allExtraDuplicates = remember(duplicateGroups) { duplicateGroups.flatMap { it.duplicates } }
  val selectedItems =
    remember(allExtraDuplicates, selectedDuplicateIds) {
      allExtraDuplicates.filter { it.id in selectedDuplicateIds }
    }
  val selectedBytes = remember(selectedItems) { selectedItems.sumOf { it.fileSizeBytes } }
  val totalReclaimableBytes =
    remember(allExtraDuplicates) { allExtraDuplicates.sumOf { it.fileSizeBytes } }

  val photoBytes =
    remember(activeMedia) {
      activeMedia.filter { it.mediaKind() == VaultMediaKind.IMAGE }.sumOf { it.fileSizeBytes }
    }
  val videoBytes =
    remember(activeMedia) {
      activeMedia.filter { it.mediaKind() == VaultMediaKind.VIDEO }.sumOf { it.fileSizeBytes }
    }
  val audioBytes =
    remember(activeMedia) {
      activeMedia.filter { it.mediaKind() == VaultMediaKind.AUDIO }.sumOf { it.fileSizeBytes }
    }
  val fileBytes =
    remember(activeMedia) {
      activeMedia.filter { it.mediaKind() == VaultMediaKind.FILE }.sumOf { it.fileSizeBytes }
    }
  val trashBytes = remember(trashedMedia) { trashedMedia.sumOf { it.fileSizeBytes } }
  val totalVaultBytes = (photoBytes + videoBytes + audioBytes + fileBytes + trashBytes).coerceAtLeast(0L)

  Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("cleaner_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Text(
          text = stringResource(R.string.cleaner_screen_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { scanTrigger++ },
          enabled = !isScanning,
          modifier = Modifier.testTag("cleaner_rescan_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = stringResource(R.string.cleaner_rescan_cd),
            tint = TextSecondary,
          )
        }
      }

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = if (selectedItems.isNotEmpty()) 96.dp else 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // 1. DUPLICATES FIRST
        item(key = "duplicates_header_card") {
          when {
            isScanning -> {
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(18.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CircularProgressIndicator(
                    color = TealAccent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp),
                  )
                  Spacer(modifier = Modifier.width(14.dp))
                  Text(
                    text = stringResource(R.string.cleaner_scanning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                  )
                }
              }
            }
            duplicateGroups.isEmpty() -> {
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = TealAccent,
                    modifier = Modifier.size(38.dp),
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                  Text(
                    text = stringResource(R.string.cleaner_no_duplicates_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = stringResource(R.string.cleaner_no_duplicates_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
            else -> {
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.cleaner_duplicates_header, duplicateGroups.size),
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = TextPrimary,
                    )
                    Text(
                      text =
                        stringResource(
                          R.string.cleaner_duplicates_summary,
                          allExtraDuplicates.size,
                          FormatUtils.formatBytes(totalReclaimableBytes),
                        ),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                      color = AmberAccent,
                    )
                  }
                  TextButton(
                    onClick = {
                      selectedDuplicateIds =
                        if (selectedDuplicateIds.size == allExtraDuplicates.size) {
                          emptySet()
                        } else {
                          allExtraDuplicates.map { it.id }.toSet()
                        }
                    },
                    modifier = Modifier.testTag("cleaner_toggle_select_all"),
                  ) {
                    Text(
                      text =
                        if (selectedDuplicateIds.size == allExtraDuplicates.size) {
                          stringResource(R.string.cleaner_deselect_all)
                        } else {
                          stringResource(R.string.cleaner_select_extras)
                        },
                      color = TealAccent,
                    )
                  }
                }
              }
            }
          }
        }

        if (!isScanning && duplicateGroups.isNotEmpty()) {
          items(duplicateGroups, key = { "dup_${it.key}" }) { group ->
            DuplicateGroupCard(
              group = group,
              selectedIds = selectedDuplicateIds,
              albumNames = albumNames,
              generalName = generalName,
              loadThumbnail = loadThumbnail,
              onToggleItem = { id ->
                selectedDuplicateIds =
                  selectedDuplicateIds.toMutableSet().apply {
                    if (!add(id)) remove(id)
                  }
              },
            )
          }
        }

        // 2. Trash Storage Section (always asks for confirmation)
        if (trashedMedia.isNotEmpty()) {
          item(key = "trash_cleanup_card") {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = SurfaceElevated,
              border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.size(42.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(RoseDanger.copy(alpha = 0.14f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = null,
                    tint = RoseDanger,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.cleaner_trash_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                  )
                  Text(
                    text =
                      stringResource(
                        R.string.cleaner_trash_subtitle,
                        trashedMedia.size,
                        FormatUtils.formatBytes(trashBytes),
                      ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = TextMuted,
                  )
                }
                TextButton(
                  onClick = { showConfirmEmptyTrashDialog = true },
                  modifier = Modifier.testTag("cleaner_empty_trash_button"),
                ) {
                  Text(stringResource(R.string.cleaner_empty_trash_button), color = RoseDanger)
                }
              }
            }
          }
        }

        // 3. Vault Storage Breakdown
        item(key = "storage_breakdown_card") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.cleaner_storage_overview),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = TextPrimary,
                )
                Text(
                  text = FormatUtils.formatBytes(totalVaultBytes),
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                  color = TealAccent,
                )
              }

              val safeTotal = totalVaultBytes.coerceAtLeast(1L).toFloat()
              StorageBreakdownRow(
                icon = Icons.Outlined.Image,
                label = "Photos",
                bytes = photoBytes,
                fraction = photoBytes / safeTotal,
                accent = AlbumAccents.getOrElse(1) { TealAccent },
              )
              StorageBreakdownRow(
                icon = Icons.Outlined.Videocam,
                label = "Videos",
                bytes = videoBytes,
                fraction = videoBytes / safeTotal,
                accent = TealAccent,
              )
              StorageBreakdownRow(
                icon = Icons.Outlined.Audiotrack,
                label = "Audio",
                bytes = audioBytes,
                fraction = audioBytes / safeTotal,
                accent = AlbumAccents.getOrElse(2) { TealAccent },
              )
              StorageBreakdownRow(
                icon = Icons.Outlined.Description,
                label = "Files",
                bytes = fileBytes,
                fraction = fileBytes / safeTotal,
                accent = AlbumAccents.getOrElse(3) { TealAccent },
              )
              if (trashBytes > 0L) {
                StorageBreakdownRow(
                  icon = Icons.Outlined.DeleteSweep,
                  label = "Trash",
                  bytes = trashBytes,
                  fraction = trashBytes / safeTotal,
                  accent = RoseDanger,
                )
              }
            }
          }
        }
      }
    }

    // Bottom Confirm Cleanup Bar (appears whenever duplicates are selected)
    if (selectedItems.isNotEmpty() && !isScanning) {
      Surface(
        color = SurfaceElevated,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
      ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
          Button(
            onClick = { showConfirmDuplicatesDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("cleaner_confirm_trigger_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteSweep,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                stringResource(
                  R.string.cleaner_remove_selected_cta,
                  selectedItems.size,
                  FormatUtils.formatBytes(selectedBytes),
                ),
              color = Color.White,
            )
          }
        }
      }
    }
  }

  // Explicit Confirmation Dialog for Duplicate Deletion
  if (showConfirmDuplicatesDialog) {
    AlertDialog(
      onDismissRequest = { showConfirmDuplicatesDialog = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.cleaner_confirm_title), color = TextPrimary) },
      text = {
        Text(
          text =
            stringResource(
              R.string.cleaner_confirm_body,
              selectedItems.size,
              FormatUtils.formatBytes(selectedBytes),
            ),
          color = TextSecondary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmDuplicatesDialog = false
            onDeleteForever(selectedItems)
            selectedDuplicateIds = emptySet()
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
          modifier = Modifier.testTag("cleaner_dialog_confirm_delete"),
        ) {
          Text(stringResource(R.string.cleaner_confirm_action), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showConfirmDuplicatesDialog = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }

  // Explicit Confirmation Dialog for Trash Emptying
  if (showConfirmEmptyTrashDialog) {
    AlertDialog(
      onDismissRequest = { showConfirmEmptyTrashDialog = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.trash_confirm_empty_title), color = TextPrimary) },
      text = {
        Text(stringResource(R.string.trash_confirm_empty_body), color = TextSecondary)
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmEmptyTrashDialog = false
            onEmptyTrash()
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
          modifier = Modifier.testTag("cleaner_dialog_confirm_empty_trash"),
        ) {
          Text(stringResource(R.string.trash_empty_action), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showConfirmEmptyTrashDialog = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun DuplicateGroupCard(
  group: DuplicateGroup,
  selectedIds: Set<Long>,
  albumNames: Map<Long, String>,
  generalName: String,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onToggleItem: (Long) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${group.duplicates.size + 1} identical copies",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
        )
        Text(
          text = "${FormatUtils.formatBytes(group.original.fileSizeBytes)} each",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
        )
      }

      DuplicateItemRow(
        item = group.original,
        categoryName = group.original.albumId?.let { albumNames[it] } ?: generalName,
        isOriginal = true,
        selected = false,
        loadThumbnail = loadThumbnail,
        onToggle = null,
      )

      group.duplicates.forEach { dup ->
        DuplicateItemRow(
          item = dup,
          categoryName = dup.albumId?.let { albumNames[it] } ?: generalName,
          isOriginal = false,
          selected = dup.id in selectedIds,
          loadThumbnail = loadThumbnail,
          onToggle = { onToggleItem(dup.id) },
        )
      }
    }
  }
}

@Composable
private fun DuplicateItemRow(
  item: VaultMediaEntity,
  categoryName: String,
  isOriginal: Boolean,
  selected: Boolean,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onToggle: (() -> Unit)?,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      when {
        isOriginal -> TealAccent.copy(alpha = 0.08f)
        selected -> RoseDanger.copy(alpha = 0.12f)
        else -> SurfaceHigher
      },
    border =
      BorderStroke(
        1.dp,
        when {
          isOriginal -> TealAccent.copy(alpha = 0.3f)
          selected -> RoseDanger.copy(alpha = 0.45f)
          else -> OutlineSubtle.copy(alpha = 0.4f)
        },
      ),
    modifier =
      Modifier.fillMaxWidth()
        .then(
          if (onToggle != null) {
            Modifier.clickable(onClick = onToggle).testTag("cleaner_dup_row_${item.id}")
          } else {
            Modifier
          }
        ),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))) {
        DecryptedThumbnail(
          item = item,
          loadThumbnail = loadThumbnail,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "$categoryName · ${FormatUtils.formatShortDate(item.createdAt)}",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = if (isOriginal) TealAccent.copy(alpha = 0.18f) else AmberAccent.copy(alpha = 0.18f),
        ) {
          Text(
            text =
              if (isOriginal) stringResource(R.string.cleaner_original_badge)
              else stringResource(R.string.cleaner_duplicate_badge),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isOriginal) TealAccent else AmberAccent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      if (!isOriginal) {
        Spacer(modifier = Modifier.width(8.dp))
        Box(
          modifier =
            Modifier.size(24.dp)
              .clip(CircleShape)
              .background(if (selected) RoseDanger else Color.Transparent)
              .border(1.5.dp, if (selected) RoseDanger else TextMuted, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          if (selected) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StorageBreakdownRow(
  icon: ImageVector,
  label: String,
  bytes: Long,
  fraction: Float,
  accent: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = FormatUtils.formatBytes(bytes),
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
        color = TextPrimary,
      )
    }
    LinearProgressIndicator(
      progress = { fraction.coerceIn(0f, 1f) },
      color = accent,
      trackColor = SurfaceHigher,
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
    )
  }
}
