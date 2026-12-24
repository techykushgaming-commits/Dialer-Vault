package com.example.ui.vault

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.ui.FormatUtils
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun MediaViewerOverlay(
  items: List<VaultMediaEntity>,
  initialMediaId: Long,
  albums: List<VaultAlbumEntity>,
  fromTrash: Boolean,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  decryptVideo: suspend (VaultMediaEntity) -> File?,
  onClose: () -> Unit,
  onSaveToGallery: (VaultMediaEntity) -> Unit,
  onShare: (VaultMediaEntity) -> Unit,
  onMoveToAlbum: (VaultMediaEntity, Long?) -> Unit,
  onTrash: (VaultMediaEntity) -> Unit,
  onRestore: (VaultMediaEntity) -> Unit,
  onDeleteForever: (VaultMediaEntity) -> Unit,
) {
  BackHandler { onClose() }

  if (items.isEmpty()) {
    LaunchedEffect(Unit) { onClose() }
    return
  }

  val startIndex = remember(initialMediaId, items) {
    items.indexOfFirst { it.id == initialMediaId }.coerceAtLeast(0)
  }
  val pagerState = rememberPagerState(initialPage = startIndex) { items.size }
  val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()

  var chromeVisible by remember { mutableStateOf(true) }
  var showInfoDialog by remember { mutableStateOf(false) }
  var showMoveDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize(),
    ) { page ->
      val item = items[page]
      if (item.isVideo) {
        EncryptedVideoPage(
          item = item,
          isActivePage = pagerState.currentPage == page,
          decryptVideo = decryptVideo,
          onToggleChrome = { chromeVisible = !chromeVisible },
        )
      } else {
        EncryptedPhotoPage(
          item = item,
          loadFullImage = loadFullImage,
          onToggleChrome = { chromeVisible = !chromeVisible },
        )
      }
    }

    // Top bar
    AnimatedVisibility(
      visible = chromeVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent))
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("viewer_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = Color.White,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = currentItem.displayName,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              "${pagerState.currentPage + 1} / ${items.size} · ${FormatUtils.formatBytes(currentItem.fileSizeBytes)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = Color.White.copy(alpha = 0.75f),
          )
        }
        IconButton(
          onClick = { showInfoDialog = true },
          modifier = Modifier.testTag("viewer_info_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = stringResource(R.string.viewer_info),
            tint = Color.White,
          )
        }
      }
    }

    // Bottom action bar
    AnimatedVisibility(
      visible = chromeVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (fromTrash) {
          ViewerActionIcon(
            icon = Icons.Outlined.RestoreFromTrash,
            label = stringResource(R.string.viewer_restore),
            tint = TealAccent,
            onClick = { onRestore(currentItem) },
          )
          ViewerActionIcon(
            icon = Icons.Outlined.DeleteForever,
            label = stringResource(R.string.viewer_delete_permanently),
            tint = RoseDanger,
            onClick = { showDeleteConfirm = true },
          )
        } else {
          ViewerActionIcon(
            icon = Icons.AutoMirrored.Outlined.DriveFileMove,
            label = stringResource(R.string.viewer_move),
            tint = Color.White,
            onClick = { showMoveDialog = true },
          )
          ViewerActionIcon(
            icon = Icons.Outlined.Download,
            label = "Restore",
            tint = Color.White,
            onClick = { onSaveToGallery(currentItem) },
          )
          ViewerActionIcon(
            icon = Icons.Outlined.Share,
            label = stringResource(R.string.viewer_share),
            tint = Color.White,
            onClick = { onShare(currentItem) },
          )
          ViewerActionIcon(
            icon = Icons.Outlined.DeleteOutline,
            label = "Trash",
            tint = RoseDanger,
            onClick = { onTrash(currentItem) },
          )
        }
      }
    }
  }

  if (showInfoDialog) {
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.viewer_info), color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          DetailRow("Name", currentItem.displayName)
          DetailRow("Type", currentItem.mimeType)
          DetailRow("Size", FormatUtils.formatBytes(currentItem.fileSizeBytes))
          if (currentItem.width > 0 && currentItem.height > 0) {
            DetailRow("Dimensions", "${currentItem.width} × ${currentItem.height}")
          }
          if (currentItem.isVideo && currentItem.durationMs > 0) {
            DetailRow("Duration", FormatUtils.formatDuration(currentItem.durationMs))
          }
          DetailRow("Added", FormatUtils.formatShortDate(currentItem.createdAt))
          DetailRow("Encryption", "AES-256-GCM (Android Keystore)")
        }
      },
      confirmButton = {
        TextButton(onClick = { showInfoDialog = false }) {
          Text(stringResource(R.string.action_close), color = TealAccent)
        }
      },
    )
  }

  if (showMoveDialog) {
    MoveToAlbumDialog(
      albums = albums,
      onDismiss = { showMoveDialog = false },
      onSelectAlbum = { albumId ->
        onMoveToAlbum(currentItem, albumId)
        showMoveDialog = false
      },
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = SurfaceElevated,
      title = { Text("Delete forever?", color = TextPrimary) },
      text = {
        Text(
          "This encrypted file will be permanently wiped from this device.",
          color = TextSecondary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteForever(currentItem)
            showDeleteConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
        ) {
          Text(stringResource(R.string.action_delete), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun EncryptedPhotoPage(
  item: VaultMediaEntity,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  onToggleChrome: () -> Unit,
) {
  val bitmap by
    produceState<Bitmap?>(initialValue = null, key1 = item.id) { value = loadFullImage(item) }

  var scale by remember(item.id) { mutableFloatStateOf(1f) }
  var offsetX by remember(item.id) { mutableFloatStateOf(0f) }
  var offsetY by remember(item.id) { mutableFloatStateOf(0f) }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(item.id) {
          detectTapGestures(
            onTap = { onToggleChrome() },
            onDoubleTap = {
              if (scale > 1.2f) {
                scale = 1f
                offsetX = 0f
                offsetY = 0f
              } else {
                scale = 2.5f
              }
            },
          )
        }
        .pointerInput(item.id) {
          detectTransformGestures { _, pan, zoom, _ ->
            val newScale = (scale * zoom).coerceIn(1f, 4f)
            scale = newScale
            if (newScale > 1f) {
              offsetX += pan.x
              offsetY += pan.y
            } else {
              offsetX = 0f
              offsetY = 0f
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    if (bmp == null) {
      CircularProgressIndicator(color = TealAccent)
    } else {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = item.displayName,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize().graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offsetX,
            translationY = offsetY,
          ),
      )
    }
  }
}

@Composable
private fun EncryptedVideoPage(
  item: VaultMediaEntity,
  isActivePage: Boolean,
  decryptVideo: suspend (VaultMediaEntity) -> File?,
  onToggleChrome: () -> Unit,
) {
  var tempFile by remember(item.id) { mutableStateOf<File?>(null) }
  var loading by remember(item.id) { mutableStateOf(true) }
  var loadError by remember(item.id) { mutableStateOf(false) }
  var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
  var isPlaying by remember { mutableStateOf(false) }
  var positionMs by remember { mutableLongStateOf(0L) }
  var durationMs by remember { mutableLongStateOf(item.durationMs) }

  LaunchedEffect(item.id, isActivePage) {
    if (!isActivePage) {
      videoViewRef?.pause()
      isPlaying = false
      return@LaunchedEffect
    }
    if (tempFile == null) {
      loading = true
      loadError = false
      val file = decryptVideo(item)
      tempFile = file
      loading = false
      loadError = file == null
    }
  }

  DisposableEffect(item.id) {
    onDispose {
      videoViewRef?.stopPlayback()
      tempFile?.delete()
    }
  }

  LaunchedEffect(isPlaying, videoViewRef) {
    while (isPlaying) {
      val vv = videoViewRef
      if (vv != null) {
        positionMs = vv.currentPosition.toLong()
        if (vv.duration > 0) durationMs = vv.duration.toLong()
      }
      delay(250)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) },
    contentAlignment = Alignment.Center,
  ) {
    when {
      loading -> {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          CircularProgressIndicator(color = TealAccent)
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Decrypting video…",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
      loadError -> {
        Text("Could not play this video.", color = RoseDanger)
      }
      tempFile != null -> {
        val file = tempFile!!
        AndroidView(
          factory = { ctx ->
            VideoView(ctx).apply {
              setVideoURI(Uri.fromFile(file))
              setOnPreparedListener { mp ->
                mp.isLooping = true
                durationMs = mp.duration.toLong()
                start()
                isPlaying = true
              }
              setOnCompletionListener { isPlaying = false }
              videoViewRef = this
            }
          },
          modifier = Modifier.fillMaxSize(),
        )

        // Centered Play/Pause & Bottom Scrubber
        Column(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(horizontal = 20.dp)
              .padding(bottom = 92.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = {
                  val vv = videoViewRef ?: return@IconButton
                  if (vv.isPlaying) {
                    vv.pause()
                    isPlaying = false
                  } else {
                    vv.start()
                    isPlaying = true
                  }
                },
                modifier = Modifier.size(48.dp).clip(CircleShape),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                  contentDescription =
                    if (isPlaying) stringResource(R.string.viewer_pause_cd)
                    else stringResource(R.string.viewer_play_cd),
                  tint = TealAccent,
                )
              }
              val safeMax = durationMs.coerceAtLeast(1L).toFloat()
              Slider(
                value = positionMs.toFloat().coerceIn(0f, safeMax),
                onValueChange = { value ->
                  positionMs = value.toLong()
                  videoViewRef?.seekTo(value.toInt())
                },
                valueRange = 0f..safeMax,
                colors =
                  SliderDefaults.colors(
                    thumbColor = TealAccent,
                    activeTrackColor = TealAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                  ),
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = FormatUtils.formatDuration(positionMs),
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ViewerActionIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    IconButton(onClick = onClick) {
      Icon(imageVector = icon, contentDescription = label, tint = tint)
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = tint.copy(alpha = 0.9f),
      maxLines = 1,
    )
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
      color = TextPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
