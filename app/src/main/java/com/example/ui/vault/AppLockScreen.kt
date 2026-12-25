package com.example.ui.vault

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.applock.AppLockService
import com.example.applock.InstalledAppInfo
import com.example.applock.InstalledAppsLoader
import com.example.security.AppLockMode
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AppLockScreen(
  appLockEnabled: Boolean,
  appLockMode: AppLockMode,
  lockedPackages: Set<String>,
  onSetAppLockEnabled: (Boolean) -> Unit,
  onSetAppLockMode: (AppLockMode) -> Unit,
  onToggleLockedApp: (String) -> Unit,
  onExternalLaunch: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var showModePage by remember { mutableStateOf(false) }

  if (showModePage) {
    LockModeScreen(
      selectedMode = appLockMode,
      onSelectMode = onSetAppLockMode,
      onBack = { showModePage = false },
    )
    return
  }

  BackHandler { onBack() }

  fun checkNotificationsGranted(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

  var hasUsageAccess by remember { mutableStateOf(AppLockService.hasUsageAccess(context)) }
  var hasOverlayAccess by remember { mutableStateOf(AppLockService.hasOverlayAccess(context)) }
  var hasNotifications by remember { mutableStateOf(checkNotificationsGranted()) }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifications = granted
    }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasUsageAccess = AppLockService.hasUsageAccess(context)
        hasOverlayAccess = AppLockService.hasOverlayAccess(context)
        hasNotifications = checkNotificationsGranted()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
  var isLoadingApps by remember { mutableStateOf(true) }
  var searchQuery by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    isLoadingApps = true
    installedApps = InstalledAppsLoader.loadLaunchableApps(context)
    isLoadingApps = false
  }

  val filteredApps by remember(installedApps, searchQuery, lockedPackages) {
    derivedStateOf {
      val query = searchQuery.trim().lowercase()
      val base =
        if (query.isEmpty()) installedApps
        else {
          installedApps.filter {
            it.label.lowercase().contains(query) || it.packageName.lowercase().contains(query)
          }
        }
      base.sortedWith(
        compareByDescending<InstalledAppInfo> { it.packageName in lockedPackages }
          .thenBy { it.label.lowercase() }
      )
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("app_lock_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(R.string.app_lock_screen_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }
    }

    // Master enable switch
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border =
          BorderStroke(
            width = 1.dp,
            color = if (appLockEnabled) TealAccent.copy(alpha = 0.65f) else OutlineSubtle.copy(alpha = 0.55f),
          ),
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
                .background(TealAccent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Security,
              contentDescription = null,
              tint = TealAccent,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_lock_enable_title),
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            Text(
              text = stringResource(R.string.app_lock_enable_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = TextMuted,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = appLockEnabled,
            onCheckedChange = onSetAppLockEnabled,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = TealAccent,
              ),
            modifier = Modifier.testTag("app_lock_enable_switch"),
          )
        }
      }
    }

    // Lock mode picker row
    item {
      Surface(
        onClick = { showModePage = true },
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("app_lock_mode_row"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier.size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SkyAccent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.PhonelinkLock,
              contentDescription = null,
              tint = SkyAccent,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_lock_mode_row),
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            Text(
              text =
                if (appLockMode == AppLockMode.CAMOUFLAGE) {
                  stringResource(R.string.lock_mode_camouflage_title)
                } else {
                  stringResource(R.string.lock_mode_basic_title)
                },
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

    // Required Permissions section
    item {
      Spacer(modifier = Modifier.height(4.dp))
      AppLockSectionHeader(stringResource(R.string.app_lock_section_permissions))
    }

    item {
      PermissionCard(
        icon = Icons.Outlined.Apps,
        title = stringResource(R.string.app_lock_usage_access),
        subtitle = stringResource(R.string.app_lock_usage_access_desc),
        granted = hasUsageAccess,
        onGrantClick = {
          onExternalLaunch()
          try {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
          } catch (_: Exception) {
            // Fallback to app details if device omits direct Usage Access screen
            context.startActivity(
              Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
              )
            )
          }
        },
        testTag = "app_lock_grant_usage",
      )
    }

    item {
      PermissionCard(
        icon = Icons.Outlined.Layers,
        title = stringResource(R.string.app_lock_overlay_access),
        subtitle = stringResource(R.string.app_lock_overlay_access_desc),
        granted = hasOverlayAccess,
        onGrantClick = {
          onExternalLaunch()
          try {
            context.startActivity(
              Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
              )
            )
          } catch (_: Exception) {
            context.startActivity(
              Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
              )
            )
          }
        },
        testTag = "app_lock_grant_overlay",
      )
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      item {
        PermissionCard(
          icon = Icons.Outlined.Notifications,
          title = stringResource(R.string.app_lock_notifications),
          subtitle = stringResource(R.string.app_lock_notifications_desc),
          granted = hasNotifications,
          onGrantClick = {
            onExternalLaunch()
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          },
          testTag = "app_lock_grant_notifications",
        )
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.app_lock_perm_note),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }

    // Installed Apps header + search
    item {
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        AppLockSectionHeader(stringResource(R.string.app_lock_section_apps))
        Text(
          text = stringResource(R.string.app_lock_locked_count, lockedPackages.size),
          style = MaterialTheme.typography.labelSmall,
          color = if (lockedPackages.isNotEmpty()) TealAccent else TextMuted,
        )
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(stringResource(R.string.app_lock_search_hint), color = TextMuted) },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = TextMuted)
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(
                imageVector = Icons.Outlined.Clear,
                contentDescription = stringResource(R.string.action_clear),
                tint = TextSecondary,
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("app_lock_search_input"),
      )
    }

    if (isLoadingApps) {
      item {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = TealAccent, modifier = Modifier.size(28.dp))
        }
      }
    } else if (filteredApps.isEmpty()) {
      item {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = stringResource(R.string.app_lock_no_apps),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
          )
        }
      }
    } else {
      items(items = filteredApps, key = { it.packageName }) { app ->
        InstalledAppRow(
          app = app,
          isLocked = app.packageName in lockedPackages,
          onToggle = { onToggleLockedApp(app.packageName) },
        )
      }
    }
  }
}

@Composable
private fun AppLockSectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = TealAccent,
    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
  )
}

@Composable
private fun PermissionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  onGrantClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (granted) TealAccent.copy(alpha = 0.4f) else OutlineSubtle.copy(alpha = 0.55f),
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (granted) TealAccent else SkyAccent,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
      }
      Spacer(modifier = Modifier.width(8.dp))
      if (granted) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = stringResource(R.string.app_lock_granted),
            tint = TealAccent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.app_lock_granted),
            style = MaterialTheme.typography.labelMedium,
            color = TealAccent,
          )
        }
      } else {
        OutlinedButton(
          onClick = onGrantClick,
          border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.7f)),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.testTag(testTag),
        ) {
          Text(
            text = stringResource(R.string.app_lock_grant),
            style = MaterialTheme.typography.labelMedium,
            color = SkyAccent,
          )
        }
      }
    }
  }
}

@Composable
private fun InstalledAppRow(
  app: InstalledAppInfo,
  isLocked: Boolean,
  onToggle: () -> Unit,
) {
  val iconBitmap =
    remember(app.packageName) {
      try {
        app.icon?.toBitmap(width = 96, height = 96)?.asImageBitmap()
      } catch (_: Exception) {
        null
      }
    }

  Surface(
    onClick = onToggle,
    shape = RoundedCornerShape(16.dp),
    color = if (isLocked) TealAccent.copy(alpha = 0.08f) else SurfaceElevated,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (isLocked) TealAccent.copy(alpha = 0.45f) else OutlineSubtle.copy(alpha = 0.45f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("app_lock_item_${app.packageName}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (iconBitmap != null) {
        Image(
          bitmap = iconBitmap,
          contentDescription = app.label,
          modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
        )
      } else {
        Box(
          modifier =
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceHigher),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = app.label.take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TealAccent,
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.label,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = app.packageName,
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = isLocked,
        onCheckedChange = { onToggle() },
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = TealAccent,
          ),
        modifier = Modifier.testTag("app_lock_switch_${app.packageName}"),
      )
    }
  }
}
