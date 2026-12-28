package com.example.ui.vault

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.VaultMediaKind
import com.example.data.VideoPlaybackSource
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.mediaKind
import com.example.security.VaultCrypto
import com.example.ui.FormatUtils
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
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
  swipeToNextVideo: Boolean,
  autoPlayVideos: Boolean = true,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  prepareVideoPlayback: suspend (VaultMediaEntity) -> VideoPlaybackSource?,
  onSaveEditedPhoto: suspend (VaultMediaEntity, Bitmap, Boolean) -> Boolean,
  onSaveTrimmedVideo: suspend (VaultMediaEntity, Long, Long, Boolean, Boolean) -> Boolean,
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
  var editingItem by remember { mutableStateOf<VaultMediaEntity?>(null) }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    HorizontalPager(
      state = pagerState,
      userScrollEnabled = swipeToNextVideo || currentItem.mediaKind() != VaultMediaKind.VIDEO,
      modifier = Modifier.fillMaxSize(),
    ) { page ->
      val item = items[page]
      when (item.mediaKind()) {
        VaultMediaKind.VIDEO ->
          EncryptedVideoPage(
            item = item,
            isActivePage = pagerState.currentPage == page,
            autoPlayVideos = autoPlayVideos,
            prepareVideoPlayback = prepareVideoPlayback,
            onToggleChrome = { chromeVisible = !chromeVisible },
          )
        VaultMediaKind.AUDIO ->
          EncryptedAudioPage(
            item = item,
            isActivePage = pagerState.currentPage == page,
            preparePlayback = prepareVideoPlayback,
            onToggleChrome = { chromeVisible = !chromeVisible },
          )
        VaultMediaKind.IMAGE ->
          EncryptedPhotoPage(
            item = item,
            loadFullImage = loadFullImage,
            onToggleChrome = { chromeVisible = !chromeVisible },
          )
        VaultMediaKind.FILE ->
          EncryptedFilePage(
            item = item,
            fromTrash = fromTrash,
            onOpenOrShare = { onShare(item) },
            onSaveToDevice = { onSaveToGallery(item) },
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
          val currentKind = currentItem.mediaKind()
          if (currentKind == VaultMediaKind.IMAGE || currentKind == VaultMediaKind.VIDEO) {
            ViewerActionIcon(
              icon = Icons.Outlined.Edit,
              label = stringResource(R.string.viewer_edit),
              tint = TealAccent,
              onClick = { editingItem = currentItem },
            )
          }
          ViewerActionIcon(
            icon = Icons.Outlined.Download,
            label =
              if (currentKind == VaultMediaKind.IMAGE || currentKind == VaultMediaKind.VIDEO) {
                "Restore"
              } else {
                "Save"
              },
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
          if (
            (currentItem.mediaKind() == VaultMediaKind.VIDEO ||
              currentItem.mediaKind() == VaultMediaKind.AUDIO) && currentItem.durationMs > 0
          ) {
            DetailRow("Duration", FormatUtils.formatDuration(currentItem.durationMs))
          }
          DetailRow("Added", FormatUtils.formatShortDate(currentItem.createdAt))
          val encryptionLabel =
            remember(currentItem.encryptedFilePath) {
              if (VaultCrypto.isVlt2File(File(currentItem.encryptedFilePath))) {
                "AES-256-CTR (Wrapped Key)"
              } else {
                "AES-256-GCM (Legacy Keystore)"
              }
            }
          DetailRow("Encryption", encryptionLabel)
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

  editingItem?.let { target ->
    when (target.mediaKind()) {
      VaultMediaKind.IMAGE ->
        PhotoEditorScreen(
          item = target,
          loadFullImage = loadFullImage,
          onSave = onSaveEditedPhoto,
          onClose = { editingItem = null },
        )
      VaultMediaKind.VIDEO ->
        VideoEditorScreen(
          item = target,
          prepareVideoPlayback = prepareVideoPlayback,
          onSave = onSaveTrimmedVideo,
          onClose = { editingItem = null },
        )
      else -> editingItem = null
    }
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
  autoPlayVideos: Boolean,
  prepareVideoPlayback: suspend (VaultMediaEntity) -> VideoPlaybackSource?,
  onToggleChrome: () -> Unit,
) {
  var source by remember(item.id) { mutableStateOf<VideoPlaybackSource?>(null) }
  var loadingSource by remember(item.id) { mutableStateOf(true) }
  var isBuffering by remember(item.id) { mutableStateOf(false) }
  var loadError by remember(item.id) { mutableStateOf(false) }
  var isPrepared by remember(item.id) { mutableStateOf(false) }
  var isPlaying by remember(item.id) { mutableStateOf(false) }
  var positionMs by remember(item.id) { mutableLongStateOf(0L) }
  var durationMs by remember(item.id) { mutableLongStateOf(item.durationMs) }

  var textureViewRef by remember(item.id) { mutableStateOf<TextureView?>(null) }
  var mediaPlayerRef by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }
  var videoSurfaceRef by remember(item.id) { mutableStateOf<Surface?>(null) }
  var seekFeedbackDir by remember(item.id) { mutableStateOf(0) }
  var seekFeedbackSeq by remember(item.id) { mutableStateOf(0) }

  val seekBy: (Long) -> Unit = { deltaMs ->
    val mp = mediaPlayerRef
    if (mp != null && isPrepared) {
      val maxDuration =
        try {
          mp.duration.toLong().coerceAtLeast(durationMs).coerceAtLeast(0L)
        } catch (_: Exception) {
          durationMs.coerceAtLeast(0L)
        }
      val current =
        try {
          mp.currentPosition.toLong()
        } catch (_: Exception) {
          positionMs
        }
      val target = (current + deltaMs).coerceIn(0L, maxDuration)
      try {
        mp.seekTo(target.toInt())
        positionMs = target
        seekFeedbackDir = if (deltaMs < 0) -1 else 1
        seekFeedbackSeq += 1
      } catch (_: Exception) {
        // Ignore seek error
      }
    }
  }

  fun applyFitTransform(tv: TextureView, videoW: Int, videoH: Int) {
    if (videoW <= 0 || videoH <= 0 || tv.width <= 0 || tv.height <= 0) return
    val viewW = tv.width.toFloat()
    val viewH = tv.height.toFloat()
    val videoAspect = videoW.toFloat() / videoH.toFloat()
    val viewAspect = viewW / viewH

    var scaleX = 1f
    var scaleY = 1f
    if (videoAspect > viewAspect) {
      scaleY = viewAspect / videoAspect
    } else {
      scaleX = videoAspect / viewAspect
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    tv.setTransform(matrix)
  }

  LaunchedEffect(item.id, isActivePage) {
    if (!isActivePage) {
      try {
        if (mediaPlayerRef?.isPlaying == true) mediaPlayerRef?.pause()
      } catch (_: Exception) {
        // Ignore invalid state
      }
      isPlaying = false
      return@LaunchedEffect
    }
    if (source == null) {
      loadingSource = true
      loadError = false
      val prepared = prepareVideoPlayback(item)
      source = prepared
      loadingSource = false
      loadError = prepared == null
    } else if (isPrepared && autoPlayVideos) {
      try {
        mediaPlayerRef?.start()
        isPlaying = true
      } catch (_: Exception) {
        // Ignore invalid state
      }
    }
  }

  // Attach MediaPlayer as soon as both Surface and PlaybackSource are ready
  LaunchedEffect(source, videoSurfaceRef) {
    val activeSource = source ?: return@LaunchedEffect
    val surface = videoSurfaceRef ?: return@LaunchedEffect
    if (mediaPlayerRef != null) return@LaunchedEffect

    isBuffering = true
    try {
      val mp =
        MediaPlayer().apply {
          setSurface(surface)
          isLooping = true
          when (activeSource) {
            is VideoPlaybackSource.StreamingSource -> setDataSource(activeSource.dataSource)
            is VideoPlaybackSource.LegacyTempFile -> setDataSource(activeSource.file.absolutePath)
          }
          setOnVideoSizeChangedListener { _, w, h ->
            textureViewRef?.let { tv -> applyFitTransform(tv, w, h) }
          }
          setOnInfoListener { _, what, _ ->
            when (what) {
              MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
              MediaPlayer.MEDIA_INFO_BUFFERING_END,
              MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
            }
            false
          }
          setOnPreparedListener { player ->
            isPrepared = true
            isBuffering = false
            durationMs = player.duration.toLong().coerceAtLeast(item.durationMs)
            textureViewRef?.let { tv -> applyFitTransform(tv, player.videoWidth, player.videoHeight) }
            if (isActivePage && autoPlayVideos) {
              player.start()
              isPlaying = true
            } else if (isActivePage) {
              // Seek to the first frame so the user sees a crisp video preview while paused
              try {
                player.seekTo(1)
              } catch (_: Exception) {
                // Ignore seek error
              }
            }
          }
          setOnErrorListener { _, _, _ ->
            isBuffering = false
            loadError = true
            true
          }
          prepareAsync()
        }
      mediaPlayerRef = mp
    } catch (_: Exception) {
      isBuffering = false
      loadError = true
    }
  }

  DisposableEffect(item.id) {
    onDispose {
      try {
        mediaPlayerRef?.stop()
      } catch (_: Exception) {
        // Ignore
      }
      try {
        mediaPlayerRef?.release()
      } catch (_: Exception) {
        // Ignore
      }
      mediaPlayerRef = null
      videoSurfaceRef?.release()
      videoSurfaceRef = null
      when (val s = source) {
        is VideoPlaybackSource.StreamingSource -> s.dataSource.close()
        is VideoPlaybackSource.LegacyTempFile -> s.file.delete()
        null -> Unit
      }
    }
  }

  LaunchedEffect(isPlaying, mediaPlayerRef) {
    while (isPlaying) {
      val mp = mediaPlayerRef
      if (mp != null) {
        try {
          positionMs = mp.currentPosition.toLong()
          if (mp.duration > 0) durationMs = mp.duration.toLong()
        } catch (_: Exception) {
          break
        }
      }
      delay(200)
    }
  }

  LaunchedEffect(seekFeedbackSeq) {
    if (seekFeedbackSeq > 0) {
      delay(700)
      seekFeedbackDir = 0
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(item.id, isPrepared) {
          detectTapGestures(
            onTap = { onToggleChrome() },
            onDoubleTap = { offset ->
              if (offset.x < size.width / 2f) {
                seekBy(-10_000L)
              } else {
                seekBy(10_000L)
              }
            },
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    when {
      loadError -> {
        Text("Could not play this video.", color = RoseDanger)
      }
      source != null -> {
        AndroidView(
          factory = { ctx ->
            TextureView(ctx).apply {
              surfaceTextureListener =
                object : TextureView.SurfaceTextureListener {
                  override fun onSurfaceTextureAvailable(
                    st: SurfaceTexture,
                    width: Int,
                    height: Int,
                  ) {
                    videoSurfaceRef = Surface(st)
                  }

                  override fun onSurfaceTextureSizeChanged(
                    st: SurfaceTexture,
                    width: Int,
                    height: Int,
                  ) {
                    val mp = mediaPlayerRef
                    if (mp != null) applyFitTransform(this@apply, mp.videoWidth, mp.videoHeight)
                  }

                  override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                    mediaPlayerRef?.setSurface(null)
                    videoSurfaceRef?.release()
                    videoSurfaceRef = null
                    return true
                  }

                  override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
              textureViewRef = this
            }
          },
          modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering || !isPrepared) {
          CircularProgressIndicator(color = TealAccent)
        }

        // Brief visual feedback badge when double-tapping or pressing -10s / +10s
        AnimatedVisibility(
          visible = seekFeedbackDir != 0,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier =
            Modifier.align(
                if (seekFeedbackDir < 0) Alignment.CenterStart else Alignment.CenterEnd
              )
              .padding(horizontal = 32.dp),
        ) {
          Surface(
            color = Color.Black.copy(alpha = 0.72f),
            shape = CircleShape,
            border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector =
                  if (seekFeedbackDir < 0) Icons.Outlined.Replay10 else Icons.Outlined.Forward10,
                contentDescription = null,
                tint = TealAccent,
                modifier = Modifier.size(28.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (seekFeedbackDir < 0) "-10s" else "+10s",
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
              )
            }
          }
        }

        // Bottom Scrubber & Controls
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
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              val safeMax = durationMs.coerceAtLeast(1L).toFloat()
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = FormatUtils.formatDuration(positionMs),
                  fontFamily = JetBrainsMono,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                  value = positionMs.toFloat().coerceIn(0f, safeMax),
                  onValueChange = { value ->
                    positionMs = value.toLong()
                    if (isPrepared) {
                      try {
                        mediaPlayerRef?.seekTo(value.toInt())
                      } catch (_: Exception) {
                        // Ignore
                      }
                    }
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = FormatUtils.formatDuration(durationMs),
                  fontFamily = JetBrainsMono,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.78f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { seekBy(-10_000L) },
                  enabled = isPrepared,
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .testTag("viewer_video_rewind_10"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Replay10,
                    contentDescription = stringResource(R.string.viewer_rewind_10_cd),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                  )
                }
                Spacer(modifier = Modifier.width(18.dp))
                IconButton(
                  onClick = {
                    val mp = mediaPlayerRef ?: return@IconButton
                    if (!isPrepared) return@IconButton
                    if (mp.isPlaying) {
                      mp.pause()
                      isPlaying = false
                    } else {
                      mp.start()
                      isPlaying = true
                    }
                  },
                  modifier =
                    Modifier.size(52.dp)
                      .clip(CircleShape)
                      .background(TealAccent.copy(alpha = 0.2f))
                      .testTag("viewer_video_play_pause"),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription =
                      if (isPlaying) stringResource(R.string.viewer_pause_cd)
                      else stringResource(R.string.viewer_play_cd),
                    tint = TealAccent,
                    modifier = Modifier.size(30.dp),
                  )
                }
                Spacer(modifier = Modifier.width(18.dp))
                IconButton(
                  onClick = { seekBy(10_000L) },
                  enabled = isPrepared,
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .testTag("viewer_video_forward_10"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Forward10,
                    contentDescription = stringResource(R.string.viewer_forward_10_cd),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
            }
          }
        }
      }
      loadingSource -> {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          CircularProgressIndicator(color = TealAccent)
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Preparing video…",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun EncryptedAudioPage(
  item: VaultMediaEntity,
  isActivePage: Boolean,
  preparePlayback: suspend (VaultMediaEntity) -> VideoPlaybackSource?,
  onToggleChrome: () -> Unit,
) {
  val audioAccent = AlbumAccents.getOrElse(2) { TealAccent }
  var source by remember(item.id) { mutableStateOf<VideoPlaybackSource?>(null) }
  var loadingSource by remember(item.id) { mutableStateOf(true) }
  var loadError by remember(item.id) { mutableStateOf(false) }
  var isPrepared by remember(item.id) { mutableStateOf(false) }
  var isPlaying by remember(item.id) { mutableStateOf(false) }
  var positionMs by remember(item.id) { mutableLongStateOf(0L) }
  var durationMs by remember(item.id) { mutableLongStateOf(item.durationMs) }
  var mediaPlayerRef by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }

  LaunchedEffect(item.id, isActivePage) {
    if (!isActivePage) {
      try {
        if (mediaPlayerRef?.isPlaying == true) mediaPlayerRef?.pause()
      } catch (_: Exception) {
        // Ignore
      }
      isPlaying = false
      return@LaunchedEffect
    }
    if (source == null) {
      loadingSource = true
      loadError = false
      val prepared = preparePlayback(item)
      source = prepared
      loadingSource = false
      loadError = prepared == null
    }
  }

  LaunchedEffect(source) {
    val activeSource = source ?: return@LaunchedEffect
    if (mediaPlayerRef != null) return@LaunchedEffect
    try {
      val mp =
        MediaPlayer().apply {
          when (activeSource) {
            is VideoPlaybackSource.StreamingSource -> setDataSource(activeSource.dataSource)
            is VideoPlaybackSource.LegacyTempFile -> setDataSource(activeSource.file.absolutePath)
          }
          setOnPreparedListener { player ->
            isPrepared = true
            durationMs = player.duration.toLong().coerceAtLeast(item.durationMs)
          }
          setOnCompletionListener {
            isPlaying = false
            positionMs = 0L
          }
          setOnErrorListener { _, _, _ ->
            loadError = true
            isPlaying = false
            true
          }
          prepareAsync()
        }
      mediaPlayerRef = mp
    } catch (_: Exception) {
      loadError = true
    }
  }

  DisposableEffect(item.id) {
    onDispose {
      try {
        mediaPlayerRef?.stop()
      } catch (_: Exception) {
        // Ignore
      }
      try {
        mediaPlayerRef?.release()
      } catch (_: Exception) {
        // Ignore
      }
      mediaPlayerRef = null
      when (val s = source) {
        is VideoPlaybackSource.StreamingSource -> s.dataSource.close()
        is VideoPlaybackSource.LegacyTempFile -> s.file.delete()
        null -> Unit
      }
    }
  }

  LaunchedEffect(isPlaying, mediaPlayerRef) {
    while (isPlaying) {
      val mp = mediaPlayerRef
      if (mp != null) {
        try {
          positionMs = mp.currentPosition.toLong()
          if (mp.duration > 0) durationMs = mp.duration.toLong()
        } catch (_: Exception) {
          break
        }
      }
      delay(200)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(audioAccent.copy(alpha = 0.14f), ObsidianBg)))
        .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) }
        .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        modifier =
          Modifier.size(136.dp)
            .clip(CircleShape)
            .background(audioAccent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Audiotrack,
          contentDescription = item.displayName,
          tint = audioAccent,
          modifier = Modifier.size(64.dp),
        )
      }
      Spacer(modifier = Modifier.height(24.dp))
      Text(
        text = item.displayName,
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Audio · ${FormatUtils.formatBytes(item.fileSizeBytes)}",
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
        color = TextMuted,
      )
      Spacer(modifier = Modifier.height(28.dp))

      when {
        loadError -> {
          Text(
            text = stringResource(R.string.viewer_audio_error),
            color = RoseDanger,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        loadingSource -> {
          CircularProgressIndicator(color = audioAccent)
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = stringResource(R.string.viewer_preparing_audio),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        else -> {
          Surface(
            color = SurfaceElevated.copy(alpha = 0.9f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
              val safeMax = durationMs.coerceAtLeast(1L).toFloat()
              Slider(
                value = positionMs.toFloat().coerceIn(0f, safeMax),
                onValueChange = { value ->
                  positionMs = value.toLong()
                  if (isPrepared) {
                    try {
                      mediaPlayerRef?.seekTo(value.toInt())
                    } catch (_: Exception) {
                      // Ignore
                    }
                  }
                },
                valueRange = 0f..safeMax,
                colors =
                  SliderDefaults.colors(
                    thumbColor = audioAccent,
                    activeTrackColor = audioAccent,
                    inactiveTrackColor = OutlineSubtle.copy(alpha = 0.5f),
                  ),
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = FormatUtils.formatDuration(positionMs),
                  fontFamily = JetBrainsMono,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
                Text(
                  text = FormatUtils.formatDuration(durationMs),
                  fontFamily = JetBrainsMono,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                  onClick = {
                    val mp = mediaPlayerRef ?: return@Surface
                    if (!isPrepared) return@Surface
                    if (mp.isPlaying) {
                      mp.pause()
                      isPlaying = false
                    } else {
                      mp.start()
                      isPlaying = true
                    }
                  },
                  shape = CircleShape,
                  color = audioAccent,
                  modifier = Modifier.size(56.dp).testTag("audio_play_pause_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                      contentDescription =
                        if (isPlaying) stringResource(R.string.viewer_pause_audio_cd)
                        else stringResource(R.string.viewer_play_audio_cd),
                      tint = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.size(28.dp),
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
}

@Composable
private fun EncryptedFilePage(
  item: VaultMediaEntity,
  fromTrash: Boolean,
  onOpenOrShare: () -> Unit,
  onSaveToDevice: () -> Unit,
  onToggleChrome: () -> Unit,
) {
  val fileAccent = AlbumAccents.getOrElse(3) { TealAccent }
  val extBadge =
    remember(item.displayName) {
      item.displayName
        .substringAfterLast('.', "")
        .uppercase()
        .filter { it.isLetterOrDigit() }
        .take(6)
        .ifBlank { "FILE" }
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(fileAccent.copy(alpha = 0.12f), ObsidianBg)))
        .pointerInput(item.id) { detectTapGestures(onTap = { onToggleChrome() }) }
        .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfaceElevated,
      border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(84.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(fileAccent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = item.displayName,
            tint = fileAccent,
            modifier = Modifier.size(42.dp),
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = fileAccent.copy(alpha = 0.2f),
        ) {
          Text(
            text = extBadge,
            fontFamily = JetBrainsMono,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fileAccent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          textAlign = TextAlign.Center,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "${FormatUtils.formatBytes(item.fileSizeBytes)} · ${item.mimeType}",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = stringResource(R.string.viewer_encrypted_file_note),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
        if (!fromTrash) {
          Spacer(modifier = Modifier.height(22.dp))
          Button(
            onClick = onOpenOrShare,
            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("file_open_share_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Share,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.viewer_open_share),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = onSaveToDevice,
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("file_save_device_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Download,
              contentDescription = null,
              tint = TextPrimary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.viewer_save_device), color = TextPrimary)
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
