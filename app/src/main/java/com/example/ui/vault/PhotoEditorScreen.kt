package com.example.ui.vault

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultMediaEntity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PhotoEditorTab {
  FILTERS,
  ADJUST,
  TRANSFORM,
}

private enum class PhotoFilterPreset(val label: String) {
  ORIGINAL("Original"),
  VIVID("Vivid"),
  WARM("Warm"),
  COOL("Cool"),
  BW("B&W"),
  FADE("Fade"),
}

private enum class CropRatioOption(val label: String, val ratio: Float?) {
  ORIGINAL("Original", null),
  SQUARE("1:1", 1f),
  FOUR_THREE("4:3", 4f / 3f),
  SIXTEEN_NINE("16:9", 16f / 9f),
  THREE_FOUR("3:4", 3f / 4f),
  NINE_SIXTEEN("9:16", 9f / 16f),
}

@Composable
fun PhotoEditorScreen(
  item: VaultMediaEntity,
  loadFullImage: suspend (VaultMediaEntity) -> Bitmap?,
  onSave: suspend (original: VaultMediaEntity, edited: Bitmap, replaceOriginal: Boolean) -> Boolean,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }

  val sourceBitmap by produceState<Bitmap?>(initialValue = null, key1 = item.id) {
    value = loadFullImage(item)
  }

  var activeTab by remember { mutableStateOf(PhotoEditorTab.FILTERS) }
  var selectedFilter by remember { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
  var brightness by remember { mutableFloatStateOf(0f) } // -80f..80f
  var contrast by remember { mutableFloatStateOf(1f) } // 0.5f..1.8f
  var saturation by remember { mutableFloatStateOf(1f) } // 0f..2f
  var rotationDegrees by remember { mutableIntStateOf(0) }
  var flipH by remember { mutableStateOf(false) }
  var flipV by remember { mutableStateOf(false) }
  var cropOption by remember { mutableStateOf(CropRatioOption.ORIGINAL) }

  var showSaveDialog by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  val hasEdits =
    selectedFilter != PhotoFilterPreset.ORIGINAL ||
      brightness != 0f ||
      contrast != 1f ||
      saturation != 1f ||
      rotationDegrees != 0 ||
      flipH ||
      flipV ||
      cropOption != CropRatioOption.ORIGINAL

  val previewBitmap =
    remember(sourceBitmap, rotationDegrees, flipH, flipV, cropOption) {
      val src = sourceBitmap ?: return@remember null
      transformBitmapPreview(src, rotationDegrees, flipH, flipV, cropOption.ratio)
    }

  val activeColorMatrixValues =
    remember(selectedFilter, brightness, contrast, saturation) {
      buildAndroidColorMatrix(selectedFilter, brightness, contrast, saturation).array
    }

  val composeColorFilter =
    remember(activeColorMatrixValues) {
      ColorFilter.colorMatrix(ColorMatrix(activeColorMatrixValues))
    }

  fun performSave(replaceOriginal: Boolean) {
    val src = sourceBitmap ?: return
    showSaveDialog = false
    isSaving = true
    scope.launch {
      val rendered =
        withContext(Dispatchers.Default) {
          renderEditedBitmap(
            source = src,
            rotationDegrees = rotationDegrees,
            flipH = flipH,
            flipV = flipV,
            cropRatio = cropOption.ratio,
            filter = selectedFilter,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
          )
        }
      val ok = onSave(item, rendered, replaceOriginal)
      rendered.recycle()
      isSaving = false
      if (ok) onClose()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("photo_editor_screen")
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("photo_editor_close_button")) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
            tint = Color.White,
          )
        }
        Text(
          text = stringResource(R.string.editor_photo_title),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = Color.White,
          modifier = Modifier.weight(1f),
        )
        if (hasEdits) {
          IconButton(
            onClick = {
              selectedFilter = PhotoFilterPreset.ORIGINAL
              brightness = 0f
              contrast = 1f
              saturation = 1f
              rotationDegrees = 0
              flipH = false
              flipV = false
              cropOption = CropRatioOption.ORIGINAL
            },
            modifier = Modifier.testTag("photo_editor_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.editor_reset_cd),
              tint = Color.White.copy(alpha = 0.85f),
            )
          }
        }
        Button(
          onClick = { showSaveDialog = true },
          enabled = sourceBitmap != null && !isSaving,
          colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(40.dp).testTag("photo_editor_save_button"),
        ) {
          Text(
            text = stringResource(R.string.action_save),
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      // Live Preview Area
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = previewBitmap
        if (bmp == null) {
          CircularProgressIndicator(color = TealAccent)
        } else {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            colorFilter = composeColorFilter,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
          )
        }
      }

      // Bottom Editor Control Panel
      Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
          // Tool Content
          Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            when (activeTab) {
              PhotoEditorTab.FILTERS -> {
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  PhotoFilterPreset.entries.forEach { preset ->
                    val selected = selectedFilter == preset
                    val thumbFilter =
                      remember(preset) {
                        ColorFilter.colorMatrix(
                          ColorMatrix(buildAndroidColorMatrix(preset, 0f, 1f, 1f).array)
                        )
                      }
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      modifier = Modifier.width(68.dp),
                    ) {
                      Surface(
                        onClick = { selectedFilter = preset },
                        shape = RoundedCornerShape(12.dp),
                        border =
                          if (selected) BorderStroke(2.dp, TealAccent)
                          else BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
                        modifier = Modifier.size(60.dp).testTag("editor_filter_${preset.name.lowercase()}"),
                      ) {
                        val bmp = sourceBitmap
                        if (bmp != null) {
                          Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = preset.label,
                            contentScale = ContentScale.Crop,
                            colorFilter = thumbFilter,
                            modifier = Modifier.fillMaxSize(),
                          )
                        } else {
                          Box(modifier = Modifier.fillMaxSize().background(SurfaceHigher))
                        }
                      }
                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) TealAccent else TextSecondary,
                        maxLines = 1,
                      )
                    }
                  }
                }
              }
              PhotoEditorTab.ADJUST -> {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  EditorSliderRow(
                    label = stringResource(R.string.editor_brightness),
                    valueText = brightness.toInt().toString(),
                    value = brightness,
                    valueRange = -80f..80f,
                    onValueChange = { brightness = it },
                  )
                  EditorSliderRow(
                    label = stringResource(R.string.editor_contrast),
                    valueText = "${(contrast * 100).toInt()}%",
                    value = contrast,
                    valueRange = 0.5f..1.8f,
                    onValueChange = { contrast = it },
                  )
                  EditorSliderRow(
                    label = stringResource(R.string.editor_saturation),
                    valueText = "${(saturation * 100).toInt()}%",
                    value = saturation,
                    valueRange = 0f..2f,
                    onValueChange = { saturation = it },
                  )
                }
              }
              PhotoEditorTab.TRANSFORM -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    TransformActionChip(
                      icon = Icons.Outlined.Rotate90DegreesCw,
                      label = "${stringResource(R.string.editor_rotate)} (${rotationDegrees}°)",
                      selected = rotationDegrees != 0,
                      onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                      modifier = Modifier.weight(1f).testTag("editor_rotate_button"),
                    )
                    TransformActionChip(
                      icon = Icons.Outlined.Flip,
                      label = stringResource(R.string.editor_flip_h),
                      selected = flipH,
                      onClick = { flipH = !flipH },
                      modifier = Modifier.weight(1f).testTag("editor_flip_h_button"),
                    )
                    TransformActionChip(
                      icon = Icons.Outlined.Flip,
                      label = stringResource(R.string.editor_flip_v),
                      selected = flipV,
                      onClick = { flipV = !flipV },
                      modifier = Modifier.weight(1f).testTag("editor_flip_v_button"),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CropRatioOption.entries.forEach { option ->
                      FilterChip(
                        selected = cropOption == option,
                        onClick = { cropOption = option },
                        label = { Text(option.label) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TealAccent.copy(alpha = 0.2f),
                            selectedLabelColor = TealAccent,
                            labelColor = TextSecondary,
                          ),
                        border =
                          FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = cropOption == option,
                            borderColor = OutlineSubtle,
                            selectedBorderColor = TealAccent,
                          ),
                        modifier = Modifier.testTag("editor_crop_${option.name.lowercase()}"),
                      )
                    }
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          // Bottom Tab Selector
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
          ) {
            EditorTabButton(
              icon = Icons.Outlined.AutoFixHigh,
              label = stringResource(R.string.editor_tab_filters),
              selected = activeTab == PhotoEditorTab.FILTERS,
              onClick = { activeTab = PhotoEditorTab.FILTERS },
            )
            EditorTabButton(
              icon = Icons.Outlined.Tune,
              label = stringResource(R.string.editor_tab_adjust),
              selected = activeTab == PhotoEditorTab.ADJUST,
              onClick = { activeTab = PhotoEditorTab.ADJUST },
            )
            EditorTabButton(
              icon = Icons.Outlined.Crop,
              label = stringResource(R.string.editor_tab_transform),
              selected = activeTab == PhotoEditorTab.TRANSFORM,
              onClick = { activeTab = PhotoEditorTab.TRANSFORM },
            )
          }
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
            text = stringResource(R.string.editor_saving_photo),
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
          modifier = Modifier.testTag("editor_save_copy_button"),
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
            modifier = Modifier.testTag("editor_replace_original_button"),
          ) {
            Text(stringResource(R.string.editor_replace_original), color = TextPrimary)
          }
        }
      },
    )
  }
}

@Composable
private fun EditorSliderRow(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
        color = TealAccent,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      colors =
        SliderDefaults.colors(
          thumbColor = TealAccent,
          activeTrackColor = TealAccent,
          inactiveTrackColor = OutlineSubtle.copy(alpha = 0.55f),
        ),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun TransformActionChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) TealAccent.copy(alpha = 0.18f) else SurfaceHigher,
    border =
      BorderStroke(
        1.dp,
        if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.55f),
      ),
    modifier = modifier.height(48.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) TealAccent else TextSecondary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) TealAccent else TextPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun EditorTabButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) TealAccent.copy(alpha = 0.16f) else Color.Transparent,
    modifier = Modifier.height(48.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) TealAccent else TextMuted,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) TealAccent else TextSecondary,
      )
    }
  }
}

private fun buildAndroidColorMatrix(
  preset: PhotoFilterPreset,
  brightness: Float,
  contrast: Float,
  saturation: Float,
): AndroidColorMatrix {
  val matrix = AndroidColorMatrix()

  // Apply filter preset
  val presetMatrix = AndroidColorMatrix()
  when (preset) {
    PhotoFilterPreset.ORIGINAL -> Unit
    PhotoFilterPreset.VIVID -> {
      presetMatrix.setSaturation(1.38f)
      val c = 1.08f
      val t = (-0.5f * c + 0.5f) * 255f
      presetMatrix.postConcat(
        AndroidColorMatrix(
          floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
          )
        )
      )
    }
    PhotoFilterPreset.WARM -> {
      presetMatrix.set(
        floatArrayOf(
          1.12f, 0f, 0f, 0f, 12f,
          0f, 1.03f, 0f, 0f, 4f,
          0f, 0f, 0.88f, 0f, -8f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    }
    PhotoFilterPreset.COOL -> {
      presetMatrix.set(
        floatArrayOf(
          0.90f, 0f, 0f, 0f, -6f,
          0f, 1.02f, 0f, 0f, 4f,
          0f, 0f, 1.15f, 0f, 14f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    }
    PhotoFilterPreset.BW -> {
      presetMatrix.setSaturation(0f)
      val c = 1.15f
      val t = (-0.5f * c + 0.5f) * 255f
      presetMatrix.postConcat(
        AndroidColorMatrix(
          floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
          )
        )
      )
    }
    PhotoFilterPreset.FADE -> {
      presetMatrix.setSaturation(0.75f)
      presetMatrix.postConcat(
        AndroidColorMatrix(
          floatArrayOf(
            0.9f, 0f, 0f, 0f, 22f,
            0f, 0.9f, 0f, 0f, 20f,
            0f, 0f, 0.88f, 0f, 24f,
            0f, 0f, 0f, 1f, 0f,
          )
        )
      )
    }
  }
  matrix.postConcat(presetMatrix)

  // Apply saturation slider
  val satMatrix = AndroidColorMatrix().apply { setSaturation(saturation) }
  matrix.postConcat(satMatrix)

  // Apply contrast + brightness slider
  val t = (-0.5f * contrast + 0.5f) * 255f + brightness
  matrix.postConcat(
    AndroidColorMatrix(
      floatArrayOf(
        contrast, 0f, 0f, 0f, t,
        0f, contrast, 0f, 0f, t,
        0f, 0f, contrast, 0f, t,
        0f, 0f, 0f, 1f, 0f,
      )
    )
  )
  return matrix
}

private fun transformBitmapPreview(
  source: Bitmap,
  rotationDegrees: Int,
  flipH: Boolean,
  flipV: Boolean,
  cropRatio: Float?,
): Bitmap {
  if (rotationDegrees == 0 && !flipH && !flipV && cropRatio == null) return source
  val matrix = Matrix().apply {
    postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
    if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
  }
  val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
  return if (cropRatio != null) {
    val cropped = cropToRatio(rotated, cropRatio)
    if (cropped !== rotated && rotated !== source) rotated.recycle()
    cropped
  } else {
    rotated
  }
}

private fun cropToRatio(source: Bitmap, targetRatio: Float): Bitmap {
  val w = source.width
  val h = source.height
  val currentRatio = w.toFloat() / h.toFloat()
  val (cropW, cropH) =
    if (currentRatio > targetRatio) {
      ((h * targetRatio).toInt().coerceIn(1, w)) to h
    } else {
      w to ((w / targetRatio).toInt().coerceIn(1, h))
    }
  val x = ((w - cropW) / 2).coerceAtLeast(0)
  val y = ((h - cropH) / 2).coerceAtLeast(0)
  return Bitmap.createBitmap(source, x, y, cropW, cropH)
}

private fun renderEditedBitmap(
  source: Bitmap,
  rotationDegrees: Int,
  flipH: Boolean,
  flipV: Boolean,
  cropRatio: Float?,
  filter: PhotoFilterPreset,
  brightness: Float,
  contrast: Float,
  saturation: Float,
): Bitmap {
  val transformed = transformBitmapPreview(source, rotationDegrees, flipH, flipV, cropRatio)
  val output = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(output)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    colorFilter =
      ColorMatrixColorFilter(buildAndroidColorMatrix(filter, brightness, contrast, saturation))
  }
  canvas.drawBitmap(transformed, 0f, 0f, paint)
  if (transformed !== source) transformed.recycle()
  return output
}
