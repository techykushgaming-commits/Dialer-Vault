package com.example.ui.vault

import android.Manifest
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.BreakInAlertManager
import com.example.security.BreakInAlertRecord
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BreakInAlertsScreen(
  enabled: Boolean,
  onToggleEnabled: (Boolean) -> Unit,
  onAlertsChanged: () -> Unit,
  onExternalLaunch: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var alerts by remember { mutableStateOf<List<BreakInAlertRecord>>(emptyList()) }
  var previewRecord by remember { mutableStateOf<BreakInAlertRecord?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }

  fun reloadAlerts() {
    scope.launch {
      val loaded = withContext(Dispatchers.IO) { BreakInAlertManager.loadAlerts(context) }
      alerts = loaded
      onAlertsChanged()
    }
  }

  LaunchedEffect(Unit) { reloadAlerts() }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onToggleEnabled(true)
      } else {
        Toast.makeText(
            context,
            context.getString(R.string.break_in_camera_required),
            Toast.LENGTH_LONG,
          )
          .show()
      }
    }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("break_in_back_button")) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.viewer_back_cd),
          tint = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.settings_break_in_alerts),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
        modifier = Modifier.weight(1f),
      )
      if (alerts.isNotEmpty()) {
        TextButton(
          onClick = { showClearConfirm = true },
          modifier = Modifier.testTag("break_in_clear_all_button"),
        ) {
          Text(
            text = stringResource(R.string.action_clear),
            color = RoseDanger,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
    ) {
      // Enable / Disable switch card
      item(span = { GridItemSpan(2) }) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (enabled) TealAccent.copy(alpha = 0.16f)
                    else SurfaceHigher
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.CameraFront,
                contentDescription = null,
                tint = if (enabled) TealAccent else TextMuted,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.break_in_enable_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
              )
              Text(
                text =
                  if (enabled) stringResource(R.string.break_in_status_on)
                  else stringResource(R.string.break_in_status_off),
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) TealAccent else TextMuted,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
              checked = enabled,
              onCheckedChange = { shouldEnable ->
                if (shouldEnable) {
                  if (BreakInAlertManager.hasCameraPermission(context)) {
                    onToggleEnabled(true)
                  } else {
                    onExternalLaunch()
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                  }
                } else {
                  onToggleEnabled(false)
                }
              },
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                  checkedTrackColor = TealAccent,
                ),
              modifier = Modifier.testTag("break_in_toggle_switch"),
            )
          }
        }
      }

      // Privacy explanation banner
      item(span = { GridItemSpan(2) }) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfaceElevated.copy(alpha = 0.78f),
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = SkyAccent,
              modifier = Modifier.size(18.dp).padding(top = 1.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.break_in_privacy_note),
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }
      }

      // Section header
      item(span = { GridItemSpan(2) }) {
        Text(
          text =
            stringResource(R.string.break_in_saved_header, alerts.size).uppercase(Locale.ROOT),
          style = MaterialTheme.typography.labelSmall,
          color = TealAccent,
          modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
      }

      if (alerts.isEmpty()) {
        item(span = { GridItemSpan(2) }) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Outlined.NoPhotography,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(36.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = stringResource(R.string.break_in_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.break_in_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
              )
            }
          }
        }
      } else {
        items(items = alerts, key = { it.id }) { record ->
          BreakInAlertCard(
            record = record,
            onClick = { previewRecord = record },
          )
        }
      }
    }
  }

  previewRecord?.let { record ->
    BreakInAlertPreviewDialog(
      record = record,
      onDismiss = { previewRecord = null },
      onDelete = {
        scope.launch {
          withContext(Dispatchers.IO) { BreakInAlertManager.deleteAlert(context, record.id) }
          previewRecord = null
          reloadAlerts()
        }
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = SurfaceElevated,
      title = { Text(stringResource(R.string.break_in_clear_title), color = TextPrimary) },
      text = {
        Text(
          text = stringResource(R.string.break_in_clear_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            scope.launch {
              withContext(Dispatchers.IO) { BreakInAlertManager.clearAllAlerts(context) }
              reloadAlerts()
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
        ) {
          Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.onError)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun BreakInAlertCard(
  record: BreakInAlertRecord,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  var bitmap by remember(record.id) { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(record.id) {
    bitmap = withContext(Dispatchers.IO) { BreakInAlertManager.loadAlertBitmap(context, record) }
  }

  val formattedTime = remember(record.timestampMs) { formatAlertTimestamp(record.timestampMs) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("break_in_card_${record.id}"),
  ) {
    Column {
      Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(0.95f).background(SurfaceHigher),
        contentAlignment = Alignment.Center,
      ) {
        val loaded = bitmap
        if (loaded != null) {
          Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = stringResource(R.string.break_in_photo_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Outlined.CameraFront,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(28.dp),
          )
        }
      }
      Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(
          text = formattedTime,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            if (!record.attemptedPin.isNullOrBlank()) {
              "${record.source} · ${record.attemptedPin}"
            } else {
              record.source
            },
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
private fun BreakInAlertPreviewDialog(
  record: BreakInAlertRecord,
  onDismiss: () -> Unit,
  onDelete: () -> Unit,
) {
  val context = LocalContext.current
  var bitmap by remember(record.id) { mutableStateOf<Bitmap?>(null) }

  LaunchedEffect(record.id) {
    bitmap = withContext(Dispatchers.IO) { BreakInAlertManager.loadAlertBitmap(context, record) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = formatAlertTimestamp(record.timestampMs),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = TextPrimary,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(0.85f)
              .clip(RoundedCornerShape(14.dp))
              .background(SurfaceHigher),
          contentAlignment = Alignment.Center,
        ) {
          val loaded = bitmap
          if (loaded != null) {
            Image(
              bitmap = loaded.asImageBitmap(),
              contentDescription = stringResource(R.string.break_in_photo_cd),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Icon(
              imageVector = Icons.Outlined.CameraFront,
              contentDescription = null,
              tint = TextMuted,
              modifier = Modifier.size(36.dp),
            )
          }
        }
        Text(
          text =
            if (!record.attemptedPin.isNullOrBlank()) {
              "Source: ${record.source}\nWrong PIN entered: ${record.attemptedPin}"
            } else {
              "Source: ${record.source}"
            },
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
          color = TextSecondary,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close), color = TealAccent)
      }
    },
    dismissButton = {
      TextButton(onClick = onDelete, modifier = Modifier.testTag("break_in_delete_button")) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = null,
          tint = RoseDanger,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(stringResource(R.string.action_delete), color = RoseDanger)
      }
    },
  )
}

private fun formatAlertTimestamp(timestampMs: Long): String {
  val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
  return fmt.format(Date(timestampMs))
}
