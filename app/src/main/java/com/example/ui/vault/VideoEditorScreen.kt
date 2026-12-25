package com.example.ui.vault

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.VideoPlaybackSource
import com.example.data.db.VaultMediaEntity
import com.example.ui.FormatUtils
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VideoEditorScreen(
  item: VaultMediaEntity,
  prepareVideoPlayback: suspend (VaultMediaEntity) -> VideoPlaybackSource?,
  onSave: suspend (
    original: VaultMediaEntity,
    startMs: Long,
    endMs: Long,
    muteAudio: Boolean,
    replaceOriginal: Boolean,
  ) -> Boolean,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  var source by remember(item.id) { mutableStateOf<VideoPlaybackSource?>(null) }
  var loadingSource by remember(item.id) { mutableStateOf(true) }
  var loadError by remember(item.id) { mutableStateOf(false) }
  var isPrepared by remember(item.id) { mutableStateOf(false) }
  var isPlaying by remember(item.id) { mutableStateOf(false) }
  var muteAudio by remember(item.id) { mutableStateOf(false) }

  var totalDurationMs by remember(item.id) { mutableLongStateOf(item.durationMs.coerceAtLeast(1000L)) }
  var startMs by remember(item.id) { mutableLongStateOf(0L) }
  var endMs by remember(item.id) { mutableLongStateOf(item.durationMs.coerceAtLeast(1000L)) }
  var positionMs by remember(item.id) { mutableLongStateOf(0L) }

  var textureViewRef by remember(item.id) { mutableStateOf<TextureView?>(null) }
  var mediaPlayerRef by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }
  var videoSurfaceRef by remember(item.id) { mutableStateOf<Surface?>(null) }

  var showSaveDialog by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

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

  LaunchedEffect(item.id) {
    loadingSource = true
    loadError = false
    val prepared = prepareVideoPlayback(item)
    source = prepared
    loadingSource = false
    loadError = prepared == null
  }

  LaunchedEffect(source, videoSurfaceRef) {
    val activeSource = source ?: return@LaunchedEffect
    val surface = videoSurfaceRef ?: return@LaunchedEffect
    if (mediaPlayerRef != null) return@LaunchedEffect
    try {
      val mp =
        MediaPlayer().apply {
          setSurface(surface)
          when (activeSource) {
            is VideoPlaybackSource.StreamingSource -> setDataSource(activeSource.dataSource)
            is VideoPlaybackSource.LegacyTempFile -> setDataSource(activeSource.file.absolutePath)
          }
          setOnVideoSizeChangedListener { _, w, h ->
            textureViewRef?.let { tv -> applyFitTransform(tv, w, h) }
          }
          setOnPreparedListener { player ->
            isPrepared = true
            val realDuration = player.duration.toLong().coerceAtLeast(1000L)
            totalDurationMs = realDuration
            endMs = realDuration
            startMs = 0L
            player.setVolume(if (muteAudio) 0f else 1f, if (muteAudio) 0f else 1f)
            textureViewRef?.let { tv -> applyFitTransform(tv, player.videoWidth, player.videoHeight) }
            player.seekTo(0)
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

  LaunchedEffect(muteAudio, mediaPlayerRef, isPrepared) {
    if (isPrepared) {
      val v = if (muteAudio) 0f else 1f
      try {
        mediaPlayerRef?.setVolume(v, v)
      } catch (_: Exception) {
        // Ignore
      }
    }
  }

  // Loop preview strictly inside selected [startMs, endMs] range
  LaunchedEffect(isPlaying, startMs, endMs, mediaPlayerRef) {
    while (isPlaying) {
      val mp = mediaPlayerRef
      if (mp != null) {
        try {
          val current = mp.currentPosition.toLong()
          positionMs = current
          if (current >= endMs) {
            mp.seekTo(startMs.toInt())
            positionMs = startMs
          }
        } catch (_: Exception) {
          break
        }
      }
      delay(120)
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

  fun performSave(replaceOriginal: Boolean) {
    showSaveDialog = false
    try {
      if (mediaPlayerRef?.isPlaying == true) mediaPlayerRef?.pause()
    } catch (_: Exception) {
      // Ignore
    }
    isPlaying = false
    isSaving = true
    scope.launch {
      val ok = onSave(item, startMs, endMs, muteAudio, replaceOriginal)
      isSaving = false
      if (ok) onClose()
    }
  }

  val clipDurationMs = (endMs - startMs).coerceAtLeast(0L)

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("video_editor_screen")
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("video_editor_close_button")) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = Color.White,
          )
        }
        Text(
          text = stringResource(R.string.editor_video_title),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = { showSaveDialog = true },
          enabled = isPrepared && clipDurationMs >= 500L && !isSaving,
          colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(40.dp).testTag("video_editor_save_button"),
        ) {
          Text(
            text = stringResource(R.string.action_save),
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      // Live Video Preview
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          loadError -> {
            Text("Could not load this video for editing.", color = RoseDanger)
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
              modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
            )
            if (!isPrepared) {
              CircularProgressIndicator(color = TealAccent)
            }
          }
          loadingSource -> {
            CircularProgressIndicator(color = TealAccent)
          }
        }
      }

      // Bottom Trim Controls
      Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(
                text = stringResource(R.string.editor_trim_range),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
              )
              Text(
                text =
                  "${FormatUtils.formatDuration(startMs)} – ${FormatUtils.formatDuration(endMs)}  (${FormatUtils.formatDuration(clipDurationMs)})",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = TealAccent,
              )
            }

            Surface(
              onClick = { muteAudio = !muteAudio },
              shape = RoundedCornerShape(12.dp),
              color = if (muteAudio) RoseDanger.copy(alpha = 0.16f) else SurfaceHigher,
              border =
                BorderStroke(
                  1.dp,
                  if (muteAudio) RoseDanger.copy(alpha = 0.5f) else OutlineSubtle.copy(alpha = 0.55f),
                ),
              modifier = Modifier.height(40.dp).testTag("video_editor_mute_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (muteAudio) Icons.AutoMirrored.Outlined.VolumeOff
                    else Icons.AutoMirrored.Outlined.VolumeUp,
                  contentDescription = null,
                  tint = if (muteAudio) RoseDanger else TextSecondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text =
                    if (muteAudio) stringResource(R.string.editor_mute_audio)
                    else stringResource(R.string.editor_keep_audio),
                  style = MaterialTheme.typography.labelMedium,
                  color = if (muteAudio) RoseDanger else TextPrimary,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          val maxFloat = totalDurationMs.coerceAtLeast(1000L).toFloat()
          RangeSlider(
            value = startMs.toFloat().coerceIn(0f, maxFloat)..endMs.toFloat().coerceIn(0f, maxFloat),
            onValueChange = { range ->
              val minGap = 500f.coerceAtMost(maxFloat)
              val newStart = range.start.coerceIn(0f, maxFloat - minGap)
              val newEnd = range.endInclusive.coerceIn(newStart + minGap, maxFloat)
              val startChanged = newStart.toLong() != startMs
              startMs = newStart.toLong()
              endMs = newEnd.toLong()
              if (isPrepared) {
                val seekTarget = if (startChanged) startMs else endMs
                try {
                  mediaPlayerRef?.seekTo(seekTarget.toInt())
                  positionMs = seekTarget
                } catch (_: Exception) {
                  // Ignore
                }
              }
            },
            valueRange = 0f..maxFloat,
            colors =
              SliderDefaults.colors(
                thumbColor = TealAccent,
                activeTrackColor = TealAccent,
                inactiveTrackColor = OutlineSubtle.copy(alpha = 0.55f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("video_editor_range_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = FormatUtils.formatDuration(positionMs),
              fontFamily = JetBrainsMono,
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
            Surface(
              onClick = {
                val mp = mediaPlayerRef ?: return@Surface
                if (!isPrepared) return@Surface
                if (mp.isPlaying) {
                  mp.pause()
                  isPlaying = false
                } else {
                  if (mp.currentPosition >= endMs || mp.currentPosition < startMs) {
                    mp.seekTo(startMs.toInt())
                  }
                  mp.start()
                  isPlaying = true
                }
              },
              shape = CircleShape,
              color = TealAccent,
              modifier = Modifier.size(52.dp).testTag("video_editor_play_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                  contentDescription =
                    if (isPlaying) stringResource(R.string.viewer_pause_cd)
                    else stringResource(R.string.viewer_play_cd),
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
            Text(
              text = FormatUtils.formatDuration(totalDurationMs),
              fontFamily = JetBrainsMono,
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = stringResource(R.string.editor_trim_note),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    if (isSaving) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          CircularProgressIndicator(color = TealAccent)
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.editor_saving_video),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.editor_save_title), color = TextPrimary) },
      text = { Text(stringResource(R.string.editor_save_body), color = TextSecondary) },
      confirmButton = {
        Button(
          onClick = { performSave(replaceOriginal = false) },
          colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
          modifier = Modifier.testTag("video_editor_save_copy_button"),
        ) {
          Text(stringResource(R.string.editor_save_copy), color = MaterialTheme.colorScheme.onPrimary)
        }
      },
      dismissButton = {
        Row {
          TextButton(onClick = { showSaveDialog = false }) {
            Text(stringResource(R.string.action_cancel), color = TextMuted)
          }
          OutlinedButton(
            onClick = { performSave(replaceOriginal = true) },
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.testTag("video_editor_replace_original_button"),
          ) {
            Text(stringResource(R.string.editor_replace_original), color = TextPrimary)
          }
        }
      },
    )
  }
}
