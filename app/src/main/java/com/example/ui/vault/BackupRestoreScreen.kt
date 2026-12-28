package com.example.ui.vault

import android.app.Activity
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.backup.BackupDestination
import com.example.backup.BackupOutcome
import com.example.backup.BackupProgress
import com.example.backup.DestinationStatus
import com.example.backup.DriveAuthExpiredException
import com.example.backup.DriveBackupFile
import com.example.backup.GoogleDriveBackupClient
import com.example.backup.RestoreOutcome
import com.example.backup.VaultBackupManager
import com.example.backup.VaultBackupSummary
import com.example.ui.FormatUtils
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
  onExternalLaunch: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val manager = remember { VaultBackupManager(context.applicationContext) }

  var selectedDestination by remember { mutableStateOf(BackupDestination.PHONE) }
  var driveAccessToken by remember { mutableStateOf<String?>(null) }
  var driveAccountEmail by remember { mutableStateOf<String?>(null) }
  var driveBackups by remember { mutableStateOf<List<DriveBackupFile>>(emptyList()) }
  var isConnectingDrive by remember { mutableStateOf(false) }
  var isLoadingDriveList by remember { mutableStateOf(false) }
  var showDriveBackupsSheet by remember { mutableStateOf(false) }
  var pendingDriveRestoreFile by remember { mutableStateOf<DriveBackupFile?>(null) }

  var destinations by remember { mutableStateOf(manager.getDestinationStatuses(null)) }
  var summary by remember { mutableStateOf<VaultBackupSummary?>(null) }

  var showBackupPassphraseDialog by remember { mutableStateOf(false) }
  var pendingBackupPassphrase by remember { mutableStateOf("") }

  var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
  var showRestorePassphraseDialog by remember { mutableStateOf(false) }

  var activeProgress by remember { mutableStateOf<BackupProgress?>(null) }
  var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

  fun refreshData() {
    destinations = manager.getDestinationStatuses(driveAccountEmail)
    scope.launch { summary = manager.loadCurrentSummary() }
  }

  fun disconnectDrive(message: String? = null) {
    driveAccessToken = null
    driveAccountEmail = null
    driveBackups = emptyList()
    showDriveBackupsSheet = false
    destinations = manager.getDestinationStatuses(null)
    if (message != null) {
      statusBanner = false to message
    }
  }

  fun loadDriveAccountAndBackups(token: String) {
    scope.launch {
      isLoadingDriveList = true
      try {
        val email = GoogleDriveBackupClient.fetchAccountEmail(token)
        if (!email.isNullOrBlank()) {
          driveAccountEmail = email
          destinations = manager.getDestinationStatuses(email)
        }
        driveBackups = GoogleDriveBackupClient.listBackups(token)
      } catch (e: DriveAuthExpiredException) {
        disconnectDrive(e.message ?: "Google Drive session expired. Please reconnect.")
      } catch (e: Exception) {
        statusBanner = false to (e.message ?: "Could not load Google Drive backups.")
      } finally {
        isLoadingDriveList = false
      }
    }
  }

  val driveAuthLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      isConnectingDrive = false
      if (result.resultCode != Activity.RESULT_OK || result.data == null) {
        return@rememberLauncherForActivityResult
      }
      try {
        val authResult =
          Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data)
        val token = authResult.accessToken
        if (!token.isNullOrBlank()) {
          driveAccessToken = token
          statusBanner = true to "Google Drive connected."
          loadDriveAccountAndBackups(token)
        } else {
          statusBanner = false to "Google Drive did not return an access token."
        }
      } catch (e: Exception) {
        statusBanner =
          false to
            (e.localizedMessage
              ?: "Google Drive sign-in failed. You can still use the file picker instead.")
      }
    }

  fun connectGoogleDrive() {
    isConnectingDrive = true
    statusBanner = null
    val request = GoogleDriveBackupClient.buildAuthorizationRequest()
    Identity.getAuthorizationClient(context)
      .authorize(request)
      .addOnSuccessListener { result ->
        if (result.hasResolution()) {
          val pendingIntent = result.pendingIntent
          if (pendingIntent != null) {
            onExternalLaunch()
            driveAuthLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
          } else {
            isConnectingDrive = false
            statusBanner = false to "Could not launch Google Drive consent screen."
          }
        } else {
          isConnectingDrive = false
          val token = result.accessToken
          if (!token.isNullOrBlank()) {
            driveAccessToken = token
            statusBanner = true to "Google Drive connected."
            loadDriveAccountAndBackups(token)
          } else {
            statusBanner = false to "Google Drive authorization returned no token."
          }
        }
      }
      .addOnFailureListener { e ->
        isConnectingDrive = false
        statusBanner =
          false to
            "Direct Google Drive sign-in unavailable (${e.localizedMessage ?: "auth error"}). Use \"Use file picker instead\" anytime."
      }
  }

  LaunchedEffect(Unit) { refreshData() }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        destinations = manager.getDestinationStatuses(driveAccountEmail)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val createBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uri = result.data?.data
      val passphrase = pendingBackupPassphrase
      pendingBackupPassphrase = ""
      if (result.resultCode != Activity.RESULT_OK || uri == null || passphrase.isEmpty()) {
        return@rememberLauncherForActivityResult
      }
      scope.launch {
        statusBanner = null
        activeProgress = BackupProgress(0, 1, "Preparing backup…")
        val outcome =
          manager.createEncryptedBackup(
            destinationUri = uri,
            passphrase = passphrase,
            onProgress = { progress -> activeProgress = progress },
          )
        activeProgress = null
        statusBanner =
          when (outcome) {
            is BackupOutcome.Success -> {
              val s = outcome.summary
              val sizeLabel = Formatter.formatFileSize(context, s.totalBytes)
              true to
                "Backup saved: ${s.groupsCount} groups, ${s.categoriesCount} categories, ${s.mediaCount} media, ${s.notesCount} notes ($sizeLabel)."
            }
            is BackupOutcome.Failure -> false to outcome.message
          }
        refreshData()
      }
    }

  val openBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uri = result.data?.data
      if (result.resultCode == Activity.RESULT_OK && uri != null) {
        pendingRestoreUri = uri
        showRestorePassphraseDialog = true
      }
    }

  val isDirectDriveActive =
    selectedDestination == BackupDestination.GOOGLE_DRIVE && !driveAccessToken.isNullOrBlank()

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { if (activeProgress == null) onBack() },
          modifier = Modifier.testTag("backup_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(R.string.backup_screen_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }
    }

    // Hero Backup <-> Restore action tiles
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HeroActionTile(
          icon = Icons.Outlined.CloudUpload,
          accent = TealAccent,
          title = stringResource(R.string.backup_action_title),
          subtitle = stringResource(R.string.backup_action_subtitle),
          enabled = activeProgress == null,
          onClick = { showBackupPassphraseDialog = true },
          modifier = Modifier.weight(1f).testTag("backup_start_tile"),
        )
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(SurfaceHigher)
              .border(1.dp, OutlineSubtle.copy(alpha = 0.55f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.SyncAlt,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp),
          )
        }
        HeroActionTile(
          icon = Icons.Outlined.CloudDownload,
          accent = SkyAccent,
          title = stringResource(R.string.restore_action_title),
          subtitle = stringResource(R.string.restore_action_subtitle),
          enabled = activeProgress == null,
          onClick = {
            if (isDirectDriveActive) {
              showDriveBackupsSheet = true
              driveAccessToken?.let { loadDriveAccountAndBackups(it) }
            } else {
              onExternalLaunch()
              openBackupLauncher.launch(manager.buildOpenBackupIntent(selectedDestination))
            }
          },
          modifier = Modifier.weight(1f).testTag("restore_start_tile"),
        )
      }
    }

    // Inline progress card while working
    activeProgress?.let { progress ->
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = progress.stage,
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            if (progress.total > 1) {
              LinearProgressIndicator(
                progress = { (progress.current.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f) },
                color = TealAccent,
                trackColor = SurfaceHigher,
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
              )
            } else {
              LinearProgressIndicator(
                color = TealAccent,
                trackColor = SurfaceHigher,
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
              )
            }
          }
        }
      }
    }

    // Result banner
    statusBanner?.let { (success, message) ->
      item {
        val accent = if (success) TealAccent else RoseDanger
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = accent.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("backup_status_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(20.dp).padding(top = 1.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = message,
              style = MaterialTheme.typography.bodyMedium,
              color = TextPrimary,
            )
          }
        }
      }
    }

    // Destination selector: Phone, SD card, Google Drive
    item {
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = stringResource(R.string.backup_destination_header).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TealAccent,
        modifier = Modifier.padding(start = 4.dp),
      )
    }

    destinations.forEach { destStatus ->
      item(key = destStatus.destination.name) {
        DestinationCard(
          status = destStatus,
          selected = selectedDestination == destStatus.destination,
          onClick = { selectedDestination = destStatus.destination },
        )
      }
    }

    if (selectedDestination == BackupDestination.GOOGLE_DRIVE) {
      item(key = "google_drive_direct_panel") {
        GoogleDriveConnectionCard(
          isConnected = !driveAccessToken.isNullOrBlank(),
          accountEmail = driveAccountEmail,
          backupsCount = driveBackups.size,
          isConnecting = isConnectingDrive,
          isLoadingBackups = isLoadingDriveList,
          enabled = activeProgress == null,
          onConnect = { connectGoogleDrive() },
          onDisconnect = { disconnectDrive() },
          onRefresh = { driveAccessToken?.let { loadDriveAccountAndBackups(it) } },
          onBrowseBackups = {
            showDriveBackupsSheet = true
            driveAccessToken?.let { loadDriveAccountAndBackups(it) }
          },
          onUseFilePicker = {
            onExternalLaunch()
            openBackupLauncher.launch(manager.buildOpenBackupIntent(BackupDestination.GOOGLE_DRIVE))
          },
        )
      }
    }

    // Current vault contents summary
    item {
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = stringResource(R.string.backup_summary_header).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TealAccent,
        modifier = Modifier.padding(start = 4.dp),
      )
    }

    item {
      val s = summary
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (s == null) {
          Text(
            text = "Loading…",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            modifier = Modifier.padding(16.dp),
          )
        } else {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              SummaryPill(stringResource(R.string.backup_summary_groups, s.groupsCount))
              SummaryPill(stringResource(R.string.backup_summary_categories, s.categoriesCount))
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              SummaryPill(stringResource(R.string.backup_summary_items, s.mediaCount))
              SummaryPill(stringResource(R.string.backup_summary_notes, s.notesCount))
            }
            Text(
              text = "Estimated size: ${Formatter.formatFileSize(context, s.totalBytes)}",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
        }
      }
    }

    // Structure preservation & picker tip
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = TealAccent,
              modifier = Modifier.size(18.dp).padding(top = 1.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.backup_structure_note),
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
          Text(
            text =
              if (selectedDestination == BackupDestination.GOOGLE_DRIVE) {
                stringResource(R.string.backup_drive_hint)
              } else {
                stringResource(R.string.backup_dest_picker_hint)
              },
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier = Modifier.padding(start = 28.dp),
          )
        }
      }
    }
  }

  if (showBackupPassphraseDialog) {
    val uploadingToDrive = isDirectDriveActive
    BackupPassphraseDialog(
      confirmLabel =
        if (uploadingToDrive) stringResource(R.string.backup_drive_upload_button)
        else stringResource(R.string.backup_continue_button),
      onDismiss = { showBackupPassphraseDialog = false },
      onConfirm = { passphrase ->
        showBackupPassphraseDialog = false
        val token = driveAccessToken
        if (uploadingToDrive && !token.isNullOrBlank()) {
          scope.launch {
            statusBanner = null
            activeProgress = BackupProgress(0, 1, "Preparing encrypted backup…")
            val tempFile = manager.allocateWorkFile("drive_export")
            try {
              val outcome =
                manager.createEncryptedBackupToFile(
                  outputFile = tempFile,
                  passphrase = passphrase,
                  onProgress = { progress -> activeProgress = progress },
                )
              when (outcome) {
                is BackupOutcome.Failure -> {
                  statusBanner = false to outcome.message
                }
                is BackupOutcome.Success -> {
                  val fileName = manager.buildSuggestedFileName()
                  activeProgress = BackupProgress(0, 100, "Uploading to Google Drive…")
                  val uploaded =
                    GoogleDriveBackupClient.uploadEncryptedBackup(
                      accessToken = token,
                      sourceFile = tempFile,
                      fileName = fileName,
                      onProgress = { sent, total ->
                        val pct = ((sent * 100L) / total.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                        activeProgress =
                          BackupProgress(
                            current = pct,
                            total = 100,
                            stage =
                              "Uploading to Drive… ${FormatUtils.formatBytes(sent)} / ${FormatUtils.formatBytes(total)}",
                          )
                      },
                    )
                  val s = outcome.summary
                  statusBanner =
                    true to
                      "Uploaded ${uploaded.name} (${FormatUtils.formatBytes(uploaded.sizeBytes)}) • ${s.mediaCount} media, ${s.notesCount} notes."
                  loadDriveAccountAndBackups(token)
                }
              }
            } catch (e: DriveAuthExpiredException) {
              disconnectDrive(e.message ?: "Google Drive session expired. Please reconnect.")
            } catch (e: Exception) {
              statusBanner = false to (e.message ?: "Google Drive upload failed.")
            } finally {
              manager.deleteWorkFile(tempFile)
              activeProgress = null
              refreshData()
            }
          }
        } else {
          pendingBackupPassphrase = passphrase
          onExternalLaunch()
          createBackupLauncher.launch(manager.buildCreateBackupIntent(selectedDestination))
        }
      },
    )
  }

  if (showDriveBackupsSheet) {
    DriveBackupsSheet(
      backups = driveBackups,
      isLoading = isLoadingDriveList,
      onRefresh = { driveAccessToken?.let { loadDriveAccountAndBackups(it) } },
      onSelectRestore = { file ->
        showDriveBackupsSheet = false
        pendingDriveRestoreFile = file
      },
      onDelete = { file ->
        val token = driveAccessToken ?: return@DriveBackupsSheet
        scope.launch {
          try {
            GoogleDriveBackupClient.deleteBackup(token, file.id)
            driveBackups = driveBackups.filterNot { it.id == file.id }
            statusBanner = true to "Deleted ${file.name} from Google Drive."
          } catch (e: DriveAuthExpiredException) {
            disconnectDrive(e.message ?: "Google Drive session expired. Please reconnect.")
          } catch (e: Exception) {
            statusBanner = false to (e.message ?: "Could not delete backup from Google Drive.")
          }
        }
      },
      onUseLocalPicker = {
        showDriveBackupsSheet = false
        onExternalLaunch()
        openBackupLauncher.launch(manager.buildOpenBackupIntent(BackupDestination.GOOGLE_DRIVE))
      },
      onDismiss = { showDriveBackupsSheet = false },
    )
  }

  pendingDriveRestoreFile?.let { targetFile ->
    RestorePassphraseDialog(
      onDismiss = { pendingDriveRestoreFile = null },
      onConfirm = { passphrase ->
        pendingDriveRestoreFile = null
        val token = driveAccessToken
        if (token.isNullOrBlank()) {
          disconnectDrive("Please reconnect Google Drive and try again.")
          return@RestorePassphraseDialog
        }
        scope.launch {
          statusBanner = null
          activeProgress = BackupProgress(0, 100, "Downloading from Google Drive…")
          val tempFile = manager.allocateWorkFile("drive_import")
          try {
            GoogleDriveBackupClient.downloadBackup(
              accessToken = token,
              fileId = targetFile.id,
              targetFile = tempFile,
              expectedSizeBytes = targetFile.sizeBytes,
              onProgress = { received, total ->
                val pct = ((received * 100L) / total.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                activeProgress =
                  BackupProgress(
                    current = pct,
                    total = 100,
                    stage =
                      "Downloading… ${FormatUtils.formatBytes(received)} / ${FormatUtils.formatBytes(total)}",
                  )
              },
            )
            val outcome =
              manager.restoreEncryptedBackupFromFile(
                sourceFile = tempFile,
                passphrase = passphrase,
                onProgress = { progress -> activeProgress = progress },
              )
            statusBanner =
              when (outcome) {
                is RestoreOutcome.Success -> {
                  val r = outcome.result
                  val dupNote =
                    if (r.mediaSkippedDuplicates > 0)
                      " (${r.mediaSkippedDuplicates} duplicates skipped)"
                    else ""
                  true to
                    "Restored ${r.groupsRestored} groups, ${r.categoriesRestored} categories, ${r.mediaRestored} media, and ${r.notesRestored} notes$dupNote."
                }
                is RestoreOutcome.Failure -> false to outcome.message
              }
          } catch (e: DriveAuthExpiredException) {
            disconnectDrive(e.message ?: "Google Drive session expired. Please reconnect.")
          } catch (e: Exception) {
            statusBanner = false to (e.message ?: "Google Drive restore failed.")
          } finally {
            manager.deleteWorkFile(tempFile)
            activeProgress = null
            refreshData()
          }
        }
      },
    )
  }

  if (showRestorePassphraseDialog && pendingRestoreUri != null) {
    val targetUri = pendingRestoreUri!!
    RestorePassphraseDialog(
      onDismiss = {
        showRestorePassphraseDialog = false
        pendingRestoreUri = null
      },
      onConfirm = { passphrase ->
        showRestorePassphraseDialog = false
        pendingRestoreUri = null
        scope.launch {
          statusBanner = null
          activeProgress = BackupProgress(0, 1, "Verifying passphrase…")
          val outcome =
            manager.restoreEncryptedBackup(
              sourceUri = targetUri,
              passphrase = passphrase,
              onProgress = { progress -> activeProgress = progress },
            )
          activeProgress = null
          statusBanner =
            when (outcome) {
              is RestoreOutcome.Success -> {
                val r = outcome.result
                val dupNote =
                  if (r.mediaSkippedDuplicates > 0) " (${r.mediaSkippedDuplicates} duplicates skipped)"
                  else ""
                true to
                  "Restored ${r.groupsRestored} groups, ${r.categoriesRestored} categories, ${r.mediaRestored} media, and ${r.notesRestored} notes$dupNote."
              }
              is RestoreOutcome.Failure -> false to outcome.message
            }
          refreshData()
        }
      },
    )
  }
}

@Composable
private fun GoogleDriveConnectionCard(
  isConnected: Boolean,
  accountEmail: String?,
  backupsCount: Int,
  isConnecting: Boolean,
  isLoadingBackups: Boolean,
  enabled: Boolean,
  onConnect: () -> Unit,
  onDisconnect: () -> Unit,
  onRefresh: () -> Unit,
  onBrowseBackups: () -> Unit,
  onUseFilePicker: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("google_drive_connection_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Outlined.Cloud,
          contentDescription = null,
          tint = SkyAccent,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isConnected) "Google Drive connected" else "Direct Google Drive",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
          )
          Text(
            text =
              when {
                isConnected && isLoadingBackups -> "Checking saved backups…"
                isConnected && !accountEmail.isNullOrBlank() ->
                  "$accountEmail · $backupsCount saved backup(s)"
                isConnected -> "$backupsCount saved backup(s) in Dialer Vault Backups"
                else -> "Saves encrypted .vlbk files in Dialer Vault Backups"
              },
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
        if (isConnected) {
          IconButton(
            onClick = onRefresh,
            enabled = enabled && !isLoadingBackups,
            modifier = Modifier.testTag("drive_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = "Refresh Drive backups",
              tint = SkyAccent,
            )
          }
        }
      }

      if (isConnected) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onBrowseBackups,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = SkyAccent),
            modifier = Modifier.weight(1f).testTag("drive_browse_backups_button"),
          ) {
            Text(
              stringResource(R.string.backup_drive_browse),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
          OutlinedButton(
            onClick = onDisconnect,
            enabled = enabled,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.testTag("drive_disconnect_button"),
          ) {
            Text(stringResource(R.string.backup_drive_disconnect), color = TextSecondary)
          }
        }
      } else {
        Button(
          onClick = onConnect,
          enabled = enabled && !isConnecting,
          colors = ButtonDefaults.buttonColors(containerColor = SkyAccent),
          modifier = Modifier.fillMaxWidth().testTag("drive_connect_button"),
        ) {
          if (isConnecting) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              stringResource(R.string.backup_drive_connecting),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Text(
              stringResource(R.string.backup_drive_connect),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }
      }

      TextButton(
        onClick = onUseFilePicker,
        enabled = enabled,
        modifier = Modifier.align(Alignment.End).testTag("drive_use_picker_fallback"),
      ) {
        Text(stringResource(R.string.backup_drive_use_picker), color = TealAccent)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveBackupsSheet(
  backups: List<DriveBackupFile>,
  isLoading: Boolean,
  onRefresh: () -> Unit,
  onSelectRestore: (DriveBackupFile) -> Unit,
  onDelete: (DriveBackupFile) -> Unit,
  onUseLocalPicker: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = SurfaceElevated,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.backup_drive_sheet_title),
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
        )
        IconButton(onClick = onRefresh, enabled = !isLoading) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "Refresh",
            tint = SkyAccent,
          )
        }
      }

      if (isLoading) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = SkyAccent)
        }
      } else if (backups.isEmpty()) {
        Text(
          text = stringResource(R.string.backup_drive_sheet_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
          modifier = Modifier.padding(vertical = 18.dp),
        )
      } else {
        backups.forEach { file ->
          Surface(
            onClick = { onSelectRestore(file) },
            shape = RoundedCornerShape(14.dp),
            color = SurfaceHigher,
            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = file.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                )
                val dateLabel =
                  if (file.modifiedTimeMs > 0L) FormatUtils.formatRelativeTime(file.modifiedTimeMs)
                  else "Saved on Drive"
                Text(
                  text = "${FormatUtils.formatBytes(file.sizeBytes)} · $dateLabel",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
              IconButton(onClick = { onDelete(file) }) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = "Delete backup",
                  tint = RoseDanger,
                )
              }
            }
          }
        }
      }

      TextButton(
        onClick = onUseLocalPicker,
        modifier = Modifier.align(Alignment.End),
      ) {
        Text(stringResource(R.string.backup_drive_use_picker), color = TealAccent)
      }
    }
  }
}

@Composable
private fun HeroActionTile(
  icon: ImageVector,
  accent: Color,
  title: String,
  subtitle: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(22.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.2.dp, accent.copy(alpha = if (enabled) 0.55f else 0.2f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = accent,
          modifier = Modifier.size(30.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = TextPrimary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun DestinationCard(
  status: DestinationStatus,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val (icon, titleRes) =
    when (status.destination) {
      BackupDestination.PHONE -> Icons.Outlined.PhoneAndroid to R.string.backup_dest_phone
      BackupDestination.SD_CARD -> Icons.Outlined.SdCard to R.string.backup_dest_sd_card
      BackupDestination.GOOGLE_DRIVE -> Icons.Outlined.Cloud to R.string.backup_dest_google_drive
    }
  val accent = if (status.destination == BackupDestination.GOOGLE_DRIVE) SkyAccent else TealAccent

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = if (selected) accent.copy(alpha = 0.10f) else SurfaceElevated,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) accent else OutlineSubtle.copy(alpha = 0.55f),
      ),
    modifier =
      Modifier.fillMaxWidth().testTag("backup_dest_${status.destination.name.lowercase()}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(titleRes),
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
        )
        Text(
          text = status.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
        )
      }
      RadioButton(
        selected = selected,
        onClick = onClick,
        colors = RadioButtonDefaults.colors(selectedColor = accent, unselectedColor = TextMuted),
      )
    }
  }
}

@Composable
private fun SummaryPill(text: String) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = SurfaceHigher,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = TextPrimary,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun BackupPassphraseDialog(
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var pass by remember { mutableStateOf("") }
  var confirm by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  val tooShortMsg = stringResource(R.string.backup_passphrase_too_short)
  val mismatchMsg = stringResource(R.string.backup_passphrase_mismatch)

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.backup_passphrase_title), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.backup_passphrase_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = pass,
          onValueChange = {
            pass = it
            error = null
          },
          label = { Text(stringResource(R.string.backup_passphrase_label)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_input"),
        )
        OutlinedTextField(
          value = confirm,
          onValueChange = {
            confirm = it
            error = null
          },
          label = { Text(stringResource(R.string.backup_confirm_passphrase_label)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("backup_confirm_passphrase_input"),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            pass.length < VaultBackupManager.MIN_PASSPHRASE_LENGTH -> error = tooShortMsg
            pass != confirm -> error = mismatchMsg
            else -> onConfirm(pass)
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        modifier = Modifier.testTag("backup_passphrase_confirm"),
      ) {
        Text(
          confirmLabel,
          color = MaterialTheme.colorScheme.onPrimary,
        )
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
private fun RestorePassphraseDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var pass by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.restore_passphrase_title), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.restore_passphrase_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = pass,
          onValueChange = {
            pass = it
            error = null
          },
          label = { Text(stringResource(R.string.backup_passphrase_label)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("restore_passphrase_input"),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (pass.isEmpty()) error = "Enter your backup passphrase."
          else onConfirm(pass)
        },
        colors = ButtonDefaults.buttonColors(containerColor = SkyAccent),
        modifier = Modifier.testTag("restore_passphrase_confirm"),
      ) {
        Text(
          stringResource(R.string.restore_start_button),
          color = MaterialTheme.colorScheme.onPrimary,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}
