package com.example.ui.vault

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.graphics.Bitmap
import com.example.DialerSecretCodeReceiver
import com.example.R
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.security.AppLockMode
import com.example.security.AppThemeMode
import com.example.security.DialerIconManager
import com.example.security.DialerTriggerMode
import com.example.security.VaultDeviceAdminReceiver
import com.example.ui.VaultUiState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultSettingsTab(
  state: VaultUiState,
  activeMedia: List<VaultMediaEntity>,
  trashedMedia: List<VaultMediaEntity>,
  albums: List<VaultAlbumEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onDeleteForever: (List<VaultMediaEntity>) -> Unit,
  onEmptyTrash: () -> Unit,
  onChangePin: (current: String, newPin: String) -> String?,
  onSetDecoyPin: (String) -> String?,
  onRemoveDecoyPin: (String) -> Unit,
  onClearDecoyPin: () -> Unit,
  onSetSecurityQuestion: (question: String, answer: String) -> String?,
  onToggleBlockScreenshots: (Boolean) -> Unit,
  onToggleAutoLock: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleSwipeVideos: (Boolean) -> Unit,
  onToggleDefaultGridView: (Boolean) -> Unit,
  onToggleShowItemBadges: (Boolean) -> Unit,
  onToggleAutoPlayVideos: (Boolean) -> Unit,
  onSetDialerTriggerMode: (DialerTriggerMode) -> Unit,
  onSetSecretDialerCode: (String) -> Unit,
  onToggleFacedownLock: (Boolean) -> Unit,
  onToggleShakeToLock: (Boolean) -> Unit,
  onToggleBreakInAlerts: (Boolean) -> Unit,
  onBreakInAlertsChanged: () -> Unit,
  onToggleFingerprintUnlock: (Boolean) -> Unit,
  onSetThemeMode: (AppThemeMode) -> Unit,
  onSetAppLockMode: (AppLockMode) -> Unit,
  onSetAppLockEnabled: (Boolean) -> Unit,
  onToggleLockedApp: (String) -> Unit,
  onToggleRemoveTaskOnBackground: (Boolean) -> Unit,
  onExternalLaunch: () -> Unit,
  onLockNow: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var showChangePinDialog by remember { mutableStateOf(false) }
  var showDecoyPinsPage by remember { mutableStateOf(false) }
  var showQuestionDialog by remember { mutableStateOf(false) }
  var showTriggerDialog by remember { mutableStateOf(false) }
  var showThemePage by remember { mutableStateOf(false) }
  var showDialerIconPage by remember { mutableStateOf(false) }
  var showAppLockPage by remember { mutableStateOf(false) }
  var showBackupPage by remember { mutableStateOf(false) }
  var showStorageCleanerPage by remember { mutableStateOf(false) }
  var showBreakInAlertsPage by remember { mutableStateOf(false) }
  var showAboutPage by remember { mutableStateOf(false) }
  var showHealthDashboardPage by remember { mutableStateOf(false) }
  var activeDialerIcon by remember { mutableStateOf(DialerIconManager.getActiveIcon(context)) }
  var isDeviceAdminActive by remember { mutableStateOf(VaultDeviceAdminReceiver.isActive(context)) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        isDeviceAdminActive = VaultDeviceAdminReceiver.isActive(context)
        activeDialerIcon = DialerIconManager.getActiveIcon(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  if (showThemePage) {
    ThemeModeScreen(
      selectedMode = state.themeMode,
      onSelectMode = onSetThemeMode,
      onBack = { showThemePage = false },
    )
    return
  }

  if (showDialerIconPage) {
    DialerIconScreen(
      onBack = {
        activeDialerIcon = DialerIconManager.getActiveIcon(context)
        showDialerIconPage = false
      }
    )
    return
  }

  if (showAppLockPage) {
    AppLockScreen(
      appLockEnabled = state.appLockEnabled,
      appLockMode = state.appLockMode,
      lockedPackages = state.lockedAppPackages,
      onSetAppLockEnabled = onSetAppLockEnabled,
      onSetAppLockMode = onSetAppLockMode,
      onToggleLockedApp = onToggleLockedApp,
      onExternalLaunch = onExternalLaunch,
      onBack = { showAppLockPage = false },
    )
    return
  }

  if (showBackupPage) {
    BackupRestoreScreen(
      onExternalLaunch = onExternalLaunch,
      onBack = { showBackupPage = false },
    )
    return
  }

  if (showStorageCleanerPage) {
    StorageCleanerScreen(
      activeMedia = activeMedia,
      trashedMedia = trashedMedia,
      albums = albums,
      loadThumbnail = loadThumbnail,
      onDeleteForever = onDeleteForever,
      onEmptyTrash = onEmptyTrash,
      onBack = { showStorageCleanerPage = false },
    )
    return
  }

  if (showDecoyPinsPage) {
    DecoyPinsScreen(
      decoyPins = state.decoyPins,
      onAddDecoyPin = onSetDecoyPin,
      onRemoveDecoyPin = onRemoveDecoyPin,
      onClearAllDecoyPins = onClearDecoyPin,
      onBack = { showDecoyPinsPage = false },
    )
    return
  }

  if (showBreakInAlertsPage) {
    BreakInAlertsScreen(
      enabled = state.breakInAlertsEnabled,
      onToggleEnabled = onToggleBreakInAlerts,
      onAlertsChanged = onBreakInAlertsChanged,
      onExternalLaunch = onExternalLaunch,
      onBack = {
        onBreakInAlertsChanged()
        showBreakInAlertsPage = false
      },
    )
    return
  }

  if (showAboutPage) {
    AboutScreen(
      onExternalLaunch = onExternalLaunch,
      onBack = { showAboutPage = false },
    )
    return
  }

  if (showHealthDashboardPage) {
    VaultHealthDashboardScreen(
      state = state,
      activeMedia = activeMedia,
      trashedMedia = trashedMedia,
      albums = albums,
      onBack = { showHealthDashboardPage = false },
    )
    return
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.displayMedium,
        color = TextPrimary,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
      )
    }

    if (!state.isDecoy) {
      item { SectionHeader(stringResource(R.string.settings_section_access)) }
      item {
        SettingsActionCard(
          icon = Icons.Outlined.Key,
          iconTint = TealAccent,
          title = stringResource(R.string.settings_change_pin),
          subtitle = stringResource(R.string.settings_change_pin_desc),
          onClick = { showChangePinDialog = true },
          testTag = "settings_change_pin",
        )
      }
      item {
        val decoySubtitle =
          when (state.decoyPins.size) {
            0 -> stringResource(R.string.settings_decoy_pin_desc)
            1 -> "1 fake PIN configured (tap to manage)"
            else -> "${state.decoyPins.size} fake PINs configured (tap to manage)"
          }
        SettingsActionCard(
          icon = Icons.Outlined.Security,
          iconTint = SkyAccent,
          title = stringResource(R.string.settings_decoy_pin),
          subtitle = decoySubtitle,
          onClick = { showDecoyPinsPage = true },
          testTag = "settings_decoy_pin",
        )
      }
      item {
        SettingsActionCard(
          icon = Icons.Outlined.HelpOutline,
          iconTint = TealAccent,
          title = stringResource(R.string.settings_security_question),
          subtitle =
            state.securityQuestion ?: stringResource(R.string.settings_security_question_desc),
          onClick = { showQuestionDialog = true },
          testTag = "settings_security_question",
        )
      }
      item {
        SettingsToggleCard(
          icon = Icons.Outlined.Fingerprint,
          title = stringResource(R.string.settings_fingerprint_unlock),
          subtitle = stringResource(R.string.settings_fingerprint_unlock_desc),
          checked = state.fingerprintUnlockEnabled,
          onCheckedChange = onToggleFingerprintUnlock,
          testTag = "settings_toggle_fingerprint",
        )
      }
      item {
        val modeLabel =
          if (state.appLockMode == AppLockMode.CAMOUFLAGE) {
            stringResource(R.string.lock_mode_camouflage_title)
          } else {
            stringResource(R.string.lock_mode_basic_title)
          }
        val appLockSubtitle =
          if (!state.appLockEnabled) {
            "Off · $modeLabel"
          } else {
            "Active · ${state.lockedAppPackages.size} locked · $modeLabel"
          }
        SettingsActionCard(
          icon = Icons.Outlined.PhonelinkLock,
          iconTint = SkyAccent,
          title = stringResource(R.string.settings_app_lock),
          subtitle = appLockSubtitle,
          onClick = { showAppLockPage = true },
          testTag = "settings_app_lock",
        )
      }
      item {
        val alertSubtitle =
          when {
            !state.breakInAlertsEnabled -> stringResource(R.string.settings_break_in_alerts_off)
            state.breakInAlertCount == 0 -> stringResource(R.string.settings_break_in_alerts_on_empty)
            state.breakInAlertCount == 1 -> stringResource(R.string.settings_break_in_alerts_on_one)
            else -> stringResource(R.string.settings_break_in_alerts_on_many, state.breakInAlertCount)
          }
        SettingsActionCard(
          icon = Icons.Outlined.CameraFront,
          iconTint = RoseDanger,
          title = stringResource(R.string.settings_break_in_alerts),
          subtitle = alertSubtitle,
          onClick = { showBreakInAlertsPage = true },
          testTag = "settings_break_in_alerts",
        )
      }
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_privacy))
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.NoPhotography,
        title = stringResource(R.string.settings_block_screenshots),
        subtitle = stringResource(R.string.settings_block_screenshots_desc),
        checked = state.blockScreenshots,
        onCheckedChange = onToggleBlockScreenshots,
        testTag = "settings_toggle_screenshots",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.LockClock,
        title = stringResource(R.string.settings_auto_lock),
        subtitle = stringResource(R.string.settings_auto_lock_desc),
        checked = state.autoLockOnBackground,
        onCheckedChange = onToggleAutoLock,
        testTag = "settings_toggle_autolock",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.ScreenLockPortrait,
        title = stringResource(R.string.settings_facedown_lock),
        subtitle = stringResource(R.string.settings_facedown_lock_desc),
        checked = state.facedownLockEnabled,
        onCheckedChange = onToggleFacedownLock,
        testTag = "settings_toggle_facedown",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.Vibration,
        title = stringResource(R.string.settings_shake_to_lock),
        subtitle = stringResource(R.string.settings_shake_to_lock_desc),
        checked = state.shakeToLockEnabled,
        onCheckedChange = onToggleShakeToLock,
        testTag = "settings_toggle_shake_lock",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.CleaningServices,
        title = "Auto-clear from Recents",
        subtitle = "Clears the app from recent tasks list when backgrounded",
        checked = state.removeTaskOnBackground,
        onCheckedChange = onToggleRemoveTaskOnBackground,
        testTag = "settings_toggle_remove_task",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.Vibration,
        title = stringResource(R.string.settings_haptics),
        subtitle = stringResource(R.string.settings_haptics_desc),
        checked = state.hapticsEnabled,
        onCheckedChange = onToggleHaptics,
        testTag = "settings_toggle_haptics",
      )
    }
    item {
      val dialCodeText = DialerSecretCodeReceiver.formatDialString(state.secretDialerCode)
      val triggerSubtitle =
        when (state.dialerTriggerMode) {
          DialerTriggerMode.OFF -> stringResource(R.string.settings_secret_code_off)
          DialerTriggerMode.NOTIFICATION ->
            "${stringResource(R.string.settings_secret_code_mode_notification)} · $dialCodeText"
          DialerTriggerMode.DIRECT_LAUNCH ->
            "${stringResource(R.string.settings_secret_code_mode_direct)} · $dialCodeText"
        }
      SettingsActionCard(
        icon = Icons.Outlined.Dialpad,
        iconTint = SkyAccent,
        title = stringResource(R.string.settings_secret_code),
        subtitle = triggerSubtitle,
        onClick = { showTriggerDialog = true },
        testTag = "settings_dialer_trigger",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.AdminPanelSettings,
        title = stringResource(R.string.settings_device_admin),
        subtitle = stringResource(R.string.settings_device_admin_desc),
        checked = isDeviceAdminActive,
        onCheckedChange = { enable ->
          if (enable) {
            onExternalLaunch()
            context.startActivity(VaultDeviceAdminReceiver.createActivationIntent(context))
          } else {
            VaultDeviceAdminReceiver.deactivate(context)
            isDeviceAdminActive = VaultDeviceAdminReceiver.isActive(context)
          }
        },
        testTag = "settings_toggle_device_admin",
      )
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_items_preview))
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.GridView,
        title = stringResource(R.string.settings_default_grid_view),
        subtitle = stringResource(R.string.settings_default_grid_view_desc),
        checked = state.isGridView,
        onCheckedChange = onToggleDefaultGridView,
        testTag = "settings_toggle_grid_view",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.Label,
        title = stringResource(R.string.settings_show_item_badges),
        subtitle = stringResource(R.string.settings_show_item_badges_desc),
        checked = state.showItemBadges,
        onCheckedChange = onToggleShowItemBadges,
        testTag = "settings_toggle_item_badges",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.PlayCircle,
        title = stringResource(R.string.settings_autoplay_videos),
        subtitle = stringResource(R.string.settings_autoplay_videos_desc),
        checked = state.autoPlayVideos,
        onCheckedChange = onToggleAutoPlayVideos,
        testTag = "settings_toggle_autoplay_videos",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.Swipe,
        title = stringResource(R.string.settings_swipe_videos),
        subtitle = stringResource(R.string.settings_swipe_videos_desc),
        checked = state.swipeToNextVideo,
        onCheckedChange = onToggleSwipeVideos,
        testTag = "settings_toggle_swipe_videos",
      )
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_appearance))
    }
    item {
      val (themeIcon, themeLabel) =
        when (state.themeMode) {
          AppThemeMode.DARK -> Icons.Outlined.DarkMode to stringResource(R.string.theme_mode_dark)
          AppThemeMode.LIGHT -> Icons.Outlined.LightMode to stringResource(R.string.theme_mode_light)
          AppThemeMode.SYSTEM ->
            Icons.Outlined.BrightnessAuto to stringResource(R.string.theme_mode_system)
        }
      SettingsActionCard(
        icon = themeIcon,
        iconTint = TealAccent,
        title = stringResource(R.string.settings_theme_title),
        subtitle = themeLabel,
        onClick = { showThemePage = true },
        testTag = "settings_theme_mode",
      )
    }
    item {
      Surface(
        onClick = { showDialerIconPage = true },
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("settings_dialer_icon"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DialerIconArtwork(option = activeDialerIcon, size = 40.dp)
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_dialer_icon),
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            Text(
              text = activeDialerIcon.label,
              style = MaterialTheme.typography.bodyMedium,
              color = TextMuted,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted,
          )
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_storage))
    }
    item {
      SettingsActionCard(
        icon = Icons.Outlined.CleaningServices,
        iconTint = TealAccent,
        title = stringResource(R.string.settings_storage_cleaner),
        subtitle = stringResource(R.string.settings_storage_cleaner_desc),
        onClick = { showStorageCleanerPage = true },
        testTag = "settings_storage_cleaner",
      )
    }
    item {
      SettingsActionCard(
        icon = Icons.Outlined.AdminPanelSettings,
        iconTint = SkyAccent,
        title = "Vault Health & Security Stats",
        subtitle = "Security score, intruder logs & content breakdown",
        onClick = { showHealthDashboardPage = true },
        testTag = "settings_health_dashboard",
      )
    }
    if (!state.isDecoy) {
      item {
        SettingsActionCard(
          icon = Icons.Outlined.CloudSync,
          iconTint = SkyAccent,
          title = stringResource(R.string.settings_backup_restore),
          subtitle = stringResource(R.string.settings_backup_restore_desc),
          onClick = { showBackupPage = true },
          testTag = "settings_backup_restore",
        )
      }
    }
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(22.dp).padding(top = 2.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = stringResource(R.string.settings_storage_note),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }

    item {
      SettingsActionCard(
        icon = Icons.Outlined.Info,
        iconTint = TealAccent,
        title = stringResource(R.string.settings_about),
        subtitle = stringResource(R.string.settings_about_desc),
        onClick = { showAboutPage = true },
        testTag = "settings_about",
      )
    }

    item {
      Spacer(modifier = Modifier.height(8.dp))
      Button(
        onClick = onLockNow,
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_lock_now_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.settings_lock_now),
          color = TealAccent,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }

  if (showChangePinDialog) {
    ChangePinDialog(
      onDismiss = { showChangePinDialog = false },
      onConfirm = { current, newPin ->
        val err = onChangePin(current, newPin)
        if (err == null) showChangePinDialog = false
        err
      },
    )
  }

  if (showQuestionDialog) {
    SecurityQuestionDialog(
      existingQuestion = state.securityQuestion.orEmpty(),
      onDismiss = { showQuestionDialog = false },
      onSave = { q, a ->
        val err = onSetSecurityQuestion(q, a)
        if (err == null) showQuestionDialog = false
        err
      },
    )
  }

  if (showTriggerDialog) {
    DialerTriggerDialog(
      mode = state.dialerTriggerMode,
      selectedCode = state.secretDialerCode,
      onSelectMode = onSetDialerTriggerMode,
      onSelectCode = onSetSecretDialerCode,
      onExternalLaunch = onExternalLaunch,
      onDismiss = { showTriggerDialog = false },
    )
  }
}

@Composable
private fun DialerTriggerDialog(
  mode: DialerTriggerMode,
  selectedCode: String,
  onSelectMode: (DialerTriggerMode) -> Unit,
  onSelectCode: (String) -> Unit,
  onExternalLaunch: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  fun checkNotificationsGranted(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

  var hasNotifications by remember { mutableStateOf(checkNotificationsGranted()) }
  var hasOverlay by remember { mutableStateOf(DialerSecretCodeReceiver.canLaunchDirectly(context)) }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifications = granted
    }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasNotifications = checkNotificationsGranted()
        hasOverlay = DialerSecretCodeReceiver.canLaunchDirectly(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_secret_code), color = TextPrimary) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TriggerModeOptionRow(
          title = stringResource(R.string.settings_secret_code_mode_off),
          description = stringResource(R.string.settings_secret_code_mode_off_desc),
          selected = mode == DialerTriggerMode.OFF,
          onClick = { onSelectMode(DialerTriggerMode.OFF) },
          testTag = "trigger_mode_off",
        )
        TriggerModeOptionRow(
          title = stringResource(R.string.settings_secret_code_mode_notification),
          description = stringResource(R.string.settings_secret_code_mode_notification_desc),
          selected = mode == DialerTriggerMode.NOTIFICATION,
          onClick = {
            onSelectMode(DialerTriggerMode.NOTIFICATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifications) {
              onExternalLaunch()
              notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          testTag = "trigger_mode_notification",
        )
        TriggerModeOptionRow(
          title = stringResource(R.string.settings_secret_code_mode_direct),
          description = stringResource(R.string.settings_secret_code_mode_direct_desc),
          selected = mode == DialerTriggerMode.DIRECT_LAUNCH,
          onClick = { onSelectMode(DialerTriggerMode.DIRECT_LAUNCH) },
          testTag = "trigger_mode_direct",
        )

        if (mode != DialerTriggerMode.OFF) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.settings_secret_code_pick_label),
            style = MaterialTheme.typography.labelSmall,
            color = TealAccent,
          )
          DialerSecretCodeReceiver.SUPPORTED_CODES.chunked(2).forEach { pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              pair.forEach { code ->
                val active = code == selectedCode
                FilterChip(
                  selected = active,
                  onClick = { onSelectCode(code) },
                  label = {
                    Text(
                      text = DialerSecretCodeReceiver.formatDialString(code),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    )
                  },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = TealAccent.copy(alpha = 0.2f),
                      selectedLabelColor = TealAccent,
                      labelColor = TextSecondary,
                    ),
                  border =
                    FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = active,
                      borderColor = OutlineSubtle,
                      selectedBorderColor = TealAccent,
                    ),
                  modifier = Modifier.weight(1f).testTag("secret_code_chip_$code"),
                )
              }
              if (pair.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }

          if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OutlinedButton(
              onClick = {
                onExternalLaunch()
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              },
              border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth().testTag("grant_notifications_button"),
            ) {
              Text(stringResource(R.string.settings_grant_notifications), color = TealAccent)
            }
          }

          if (mode == DialerTriggerMode.DIRECT_LAUNCH && !hasOverlay) {
            OutlinedButton(
              onClick = {
                onExternalLaunch()
                val intent =
                  Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                  )
                context.startActivity(intent)
              },
              border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.7f)),
              modifier = Modifier.fillMaxWidth().testTag("grant_overlay_button"),
            ) {
              Text(stringResource(R.string.settings_grant_overlay), color = SkyAccent)
            }
          }

          Text(
            text = stringResource(R.string.settings_secret_code_note),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_done), color = MaterialTheme.colorScheme.onPrimary)
      }
    },
  )
}

@Composable
private fun TriggerModeOptionRow(
  title: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) TealAccent.copy(alpha = 0.12f) else Color.Transparent,
    border = BorderStroke(1.dp, if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.5f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RadioButton(
        selected = selected,
        onClick = onClick,
        colors = RadioButtonDefaults.colors(selectedColor = TealAccent, unselectedColor = TextMuted),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = description, style = MaterialTheme.typography.labelSmall, color = TextMuted)
      }
    }
  }
}

@Composable
private fun SectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = TealAccent,
    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
  )
}

@Composable
private fun SettingsActionCard(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(iconTint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = TextMuted,
      )
    }
  }
}

@Composable
private fun SettingsToggleCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = TealAccent, modifier = Modifier.size(22.dp))
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = TealAccent,
          ),
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}

@Composable
private fun ChangePinDialog(
  onDismiss: () -> Unit,
  onConfirm: (current: String, newPin: String) -> String?,
) {
  var current by remember { mutableStateOf("") }
  var newPin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_change_pin), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = current,
          onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { current = it; error = null } },
          label = { Text("Current PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = newPin,
          onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { newPin = it; error = null } },
          label = { Text("New PIN (4–8 digits)") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onConfirm(current, newPin) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_save), color = MaterialTheme.colorScheme.onPrimary)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
    },
  )
}

@Composable
fun SecurityQuestionDialog(
  existingQuestion: String,
  onDismiss: () -> Unit,
  onSave: (question: String, answer: String) -> String?,
) {
  var question by remember { mutableStateOf(existingQuestion.ifBlank { "What was your first pet's name?" }) }
  var answer by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_security_question), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Used if you ever forget your PIN. Dial *#0000# and press Call on the dialer to recover access.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = question,
          onValueChange = { question = it; error = null },
          label = { Text("Security question") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = answer,
          onValueChange = { answer = it; error = null },
          label = { Text("Answer (case-insensitive)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onSave(question, answer) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_save), color = MaterialTheme.colorScheme.onPrimary)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}
