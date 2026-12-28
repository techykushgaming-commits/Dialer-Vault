package com.example.ui.vault

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VaultMediaKind
import com.example.data.db.VaultMediaEntity
import com.example.data.mediaKind
import com.example.ui.FormatUtils
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DecryptedThumbnail(
  item: VaultMediaEntity,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  modifier: Modifier = Modifier,
) {
  val bitmap by
    produceState<Bitmap?>(initialValue = null, key1 = item.id, key2 = item.encryptedThumbPath) {
      value = loadThumbnail(item)
    }

  val kind = item.mediaKind()
  val audioAccent = AlbumAccents.getOrElse(2) { TealAccent }
  val fileAccent = AlbumAccents.getOrElse(3) { TealAccent }

  Box(
    modifier =
      modifier.background(
        when (kind) {
          VaultMediaKind.AUDIO ->
            Brush.linearGradient(listOf(audioAccent.copy(alpha = 0.22f), SurfaceHigher))
          VaultMediaKind.FILE ->
            Brush.linearGradient(listOf(fileAccent.copy(alpha = 0.20f), SurfaceHigher))
          else -> Brush.linearGradient(listOf(SurfaceHigher, SurfaceHigher))
        }
      ),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = item.displayName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      when (kind) {
        VaultMediaKind.AUDIO -> {
          Box(
            modifier =
              Modifier.size(44.dp).clip(CircleShape).background(audioAccent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Audiotrack,
              contentDescription = item.displayName,
              tint = audioAccent,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        VaultMediaKind.FILE -> {
          val extBadge =
            item.displayName
              .substringAfterLast('.', "")
              .uppercase()
              .filter { it.isLetterOrDigit() }
              .take(4)
              .ifBlank { "FILE" }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Outlined.Description,
              contentDescription = item.displayName,
              tint = fileAccent,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = fileAccent.copy(alpha = 0.22f),
            ) {
              Text(
                text = extBadge,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fileAccent,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
        VaultMediaKind.VIDEO -> {
          Icon(
            imageVector = Icons.Outlined.Videocam,
            contentDescription = item.displayName,
            tint = TextMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(28.dp),
          )
        }
        VaultMediaKind.IMAGE -> {
          Icon(
            imageVector =
              if (item.encryptedThumbPath == null) Icons.Outlined.BrokenImage
              else Icons.Outlined.Image,
            contentDescription = item.displayName,
            tint = TextMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(28.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultMediaGrid(
  items: List<VaultMediaEntity>,
  selectedIds: Set<Long>,
  isGridView: Boolean,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onItemClick: (VaultMediaEntity) -> Unit,
  onItemLongClick: (VaultMediaEntity) -> Unit,
  modifier: Modifier = Modifier,
  showItemBadges: Boolean = true,
  contentPadding: PaddingValues = PaddingValues(bottom = 96.dp),
) {
  val selectionMode = selectedIds.isNotEmpty()
  if (isGridView) {
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 108.dp),
      modifier = modifier,
      contentPadding = contentPadding,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(items, key = { it.id }) { item ->
        val selected = item.id in selectedIds
        Box(
          modifier =
            Modifier.aspectRatio(1f)
              .clip(RoundedCornerShape(14.dp))
              .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
              )
              .combinedClickable(
                onClick = { if (selectionMode) onItemLongClick(item) else onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
              )
              .testTag("media_tile_${item.id}")
        ) {
          DecryptedThumbnail(
            item = item,
            loadThumbnail = loadThumbnail,
            modifier = Modifier.fillMaxSize(),
          )

          val kind = item.mediaKind()
          if (showItemBadges && kind == VaultMediaKind.VIDEO) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .align(Alignment.BottomCenter)
                  .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                  )
                  .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                  text = FormatUtils.formatDuration(item.durationMs),
                  fontFamily = JetBrainsMono,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
              }
            }
          } else if (showItemBadges && kind == VaultMediaKind.AUDIO && item.durationMs > 0) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .align(Alignment.BottomCenter)
                  .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))
                  )
                  .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
              Text(
                text = FormatUtils.formatDuration(item.durationMs),
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
              )
            }
          } else if (showItemBadges && kind == VaultMediaKind.FILE) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .align(Alignment.BottomCenter)
                  .background(Color.Black.copy(alpha = 0.45f))
                  .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
              Text(
                text = item.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          AnimatedVisibility(
            visible = selected,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
          ) {
            Box(
              modifier = Modifier.fillMaxSize().background(TealAccent.copy(alpha = 0.28f))
            )
          }

          if (selectionMode) {
            Box(
              modifier =
                Modifier.align(Alignment.TopEnd)
                  .padding(6.dp)
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(if (selected) TealAccent else Color.Black.copy(alpha = 0.5f))
                  .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          }
        }
      }
    }
  } else {
    LazyColumn(
      modifier = modifier,
      contentPadding = contentPadding,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(items, key = { it.id }) { item ->
        val selected = item.id in selectedIds
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (selected) TealAccent.copy(alpha = 0.14f) else SurfaceElevated,
          border =
            androidx.compose.foundation.BorderStroke(
              1.dp,
              if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.5f),
            ),
          modifier =
            Modifier.fillMaxWidth()
              .combinedClickable(
                onClick = { if (selectionMode) onItemLongClick(item) else onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
              )
              .testTag("media_row_${item.id}"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))) {
              DecryptedThumbnail(
                item = item,
                loadThumbnail = loadThumbnail,
                modifier = Modifier.fillMaxSize(),
              )
              val rowKind = item.mediaKind()
              if (rowKind == VaultMediaKind.VIDEO) {
                Box(
                  modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)),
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
              Spacer(modifier = Modifier.height(3.dp))
              val meta = buildString {
                append(
                  when (item.mediaKind()) {
                    VaultMediaKind.VIDEO -> "Video"
                    VaultMediaKind.IMAGE -> "Photo"
                    VaultMediaKind.AUDIO -> "Audio"
                    VaultMediaKind.FILE -> "File"
                  }
                )
                append(" · ")
                append(FormatUtils.formatBytes(item.fileSizeBytes))
                if (
                  (item.mediaKind() == VaultMediaKind.VIDEO ||
                    item.mediaKind() == VaultMediaKind.AUDIO) && item.durationMs > 0
                ) {
                  append(" · ")
                  append(FormatUtils.formatDuration(item.durationMs))
                }
              }
              Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = TextMuted,
              )
            }
            if (selectionMode) {
              Box(
                modifier =
                  Modifier.padding(end = 6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) TealAccent else Color.Transparent)
                    .border(1.5.dp, if (selected) TealAccent else TextMuted, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                if (selected) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp),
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

@Composable
fun VaultEmptyIllustrationCard(
  drawableRes: Int,
  title: String,
  subtitle: String,
  buttonLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    AsyncImage(
      model = drawableRes,
      contentDescription = title,
      placeholder = previewPainter,
      error = previewPainter,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxWidth(0.76f)
          .aspectRatio(4f / 3f)
          .clip(RoundedCornerShape(24.dp)),
    )
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = TextPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = TextSecondary,
      textAlign = TextAlign.Center,
    )
    if (buttonLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(20.dp))
      Button(
        onClick = onAction,
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.height(48.dp).testTag("empty_state_action_button"),
      ) {
        Text(
          text = buttonLabel,
          color = MaterialTheme.colorScheme.onPrimary,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }
}
