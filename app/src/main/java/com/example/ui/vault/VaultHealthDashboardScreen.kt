package com.example.ui.vault

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.security.BreakInAlertManager
import com.example.security.BreakInAlertRecord
import com.example.ui.VaultUiState
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultHealthDashboardScreen(
  state: VaultUiState,
  activeMedia: List<VaultMediaEntity>,
  trashedMedia: List<VaultMediaEntity>,
  albums: List<VaultAlbumEntity>,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val intruderLogs = remember { BreakInAlertManager.loadAlerts(context) }

  // Calculate Security Score (0 to 100)
  var score = 40 // base PIN protection
  if (state.hasDecoyPin) score += 20
  if (state.breakInAlertsEnabled) score += 20
  if (state.fingerprintUnlockEnabled) score += 10
  if (state.shakeToLockEnabled || state.facedownLockEnabled) score += 10
  if (score > 100) score = 100

  val scoreColor = when {
    score >= 90 -> TealAccent
    score >= 70 -> SkyAccent
    else -> RoseDanger
  }

  val scoreLabel = when {
    score >= 90 -> "Vault Security: Excellent"
    score >= 70 -> "Vault Security: Good"
    else -> "Vault Security: Needs Attention"
  }

  val videoCount = activeMedia.count { it.isVideo }
  val photoCount = activeMedia.count { !it.isVideo && it.mimeType.startsWith("image/") }
  val audioCount = activeMedia.count { !it.isVideo && it.mimeType.startsWith("audio/") }
  val fileCount = activeMedia.count { !it.isVideo && !it.mimeType.startsWith("image/") && !it.mimeType.startsWith("audio/") }
  val totalItems = activeMedia.size
  val trashCount = trashedMedia.size

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Vault Health & Security Stats", color = TextPrimary) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Security Score Card
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                  shape = CircleShape,
                  color = scoreColor.copy(alpha = 0.15f),
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (score >= 80) Icons.Outlined.Shield else Icons.Outlined.Warning,
                      contentDescription = null,
                      tint = scoreColor,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
                Column {
                  Text(scoreLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                  Text("Evaluated based on your active security configurations", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
              }
              Text(
                text = "$score/100",
                style = MaterialTheme.typography.headlineMedium,
                color = scoreColor,
              )
            }

            LinearProgressIndicator(
              progress = { score / 100f },
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
              color = scoreColor,
              trackColor = OutlineSubtle.copy(alpha = 0.3f),
            )
          }
        }
      }

      // 2. Storage & Content Stats
      item {
        Text("Vault Storage & Content", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StatCard(
            title = "Photos",
            value = photoCount.toString(),
            subtitle = "Encrypted",
            modifier = Modifier.weight(1f),
          )
          StatCard(
            title = "Videos",
            value = videoCount.toString(),
            subtitle = "Encrypted",
            modifier = Modifier.weight(1f),
          )
          StatCard(
            title = "Audio",
            value = audioCount.toString(),
            subtitle = "Encrypted",
            modifier = Modifier.weight(1f),
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StatCard(
            title = "Files",
            value = fileCount.toString(),
            subtitle = "Documents",
            modifier = Modifier.weight(1f),
          )
          StatCard(
            title = "Trash Bin",
            value = trashCount.toString(),
            subtitle = "Recoverable",
            modifier = Modifier.weight(1f),
          )
          StatCard(
            title = "Albums",
            value = albums.size.toString(),
            subtitle = "Categories",
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 3. Security Checklist
      item {
        Spacer(modifier = Modifier.height(4.dp))
        Text("Security Protections Audit", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      }

      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            SecurityCheckRow(
              title = "Decoy Vault (Duress PIN)",
              active = state.hasDecoyPin,
              description = if (state.hasDecoyPin) "Configured with decoy space" else "Not set up (Recommended for duress protection)",
            )
            SecurityCheckRow(
              title = "Break-in Intruder Alerts",
              active = state.breakInAlertsEnabled,
              description = if (state.breakInAlertsEnabled) "${intruderLogs.size} intruder captures recorded" else "Disabled (Capture photo on wrong PIN)",
            )
            SecurityCheckRow(
              title = "Biometric Authentication",
              active = state.fingerprintUnlockEnabled,
              description = if (state.fingerprintUnlockEnabled) "Fingerprint / Face unlock active" else "Disabled",
            )
            SecurityCheckRow(
              title = "Shake or Face-down Lock",
              active = state.shakeToLockEnabled || state.facedownLockEnabled,
              description = if (state.shakeToLockEnabled || state.facedownLockEnabled) "Quick lock gestures enabled" else "Disabled",
            )
            SecurityCheckRow(
              title = "Screenshot Protection",
              active = state.blockScreenshots,
              description = if (state.blockScreenshots) "Prevents screen capture inside vault" else "Disabled",
            )
          }
        }
      }

      // 4. Intruder Logs Summary
      if (intruderLogs.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(4.dp))
          Text("Intruder Break-in Attempts (${intruderLogs.size})", style = MaterialTheme.typography.titleMedium, color = RoseDanger)
        }

        items(intruderLogs) { log ->
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Wrong PIN Attempt Captured", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                val dateStr = remember(log.timestampMs) {
                  SimpleDateFormat("MMM dd, yyyy - hh:mm:ss a", Locale.getDefault()).format(Date(log.timestampMs))
                }
                Text(dateStr, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Text("Attempted PIN: ${log.attemptedPin ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = RoseDanger)
              }
              Icon(
                imageVector = Icons.Outlined.NoPhotography,
                contentDescription = null,
                tint = RoseDanger,
                modifier = Modifier.size(28.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatCard(
  title: String,
  value: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(title, style = MaterialTheme.typography.bodySmall, color = TextMuted)
      Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TealAccent)
    }
  }
}

@Composable
private fun SecurityCheckRow(
  title: String,
  active: Boolean,
  description: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
      Text(description, style = MaterialTheme.typography.bodySmall, color = if (active) TextMuted else RoseDanger)
    }
    Spacer(modifier = Modifier.width(12.dp))
    Icon(
      imageVector = if (active) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
      contentDescription = null,
      tint = if (active) TealAccent else RoseDanger,
      modifier = Modifier.size(24.dp),
    )
  }
}
