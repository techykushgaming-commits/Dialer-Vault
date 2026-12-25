package com.example.applock

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
  val packageName: String,
  val label: String,
  val icon: Drawable?,
)

/**
 * Loads launchable installed apps using the targeted launcher <queries> filter
 * (no QUERY_ALL_PACKAGES required).
 */
object InstalledAppsLoader {
  suspend fun loadLaunchableApps(context: Context): List<InstalledAppInfo> =
    withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val ownPackage = context.packageName
      val intent =
        Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }

      val resolveInfos =
        try {
          pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        } catch (_: Exception) {
          emptyList()
        }

      resolveInfos
        .mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          if (pkg == ownPackage) return@mapNotNull null
          val label =
            try {
              info.loadLabel(pm).toString().ifBlank { pkg }
            } catch (_: Exception) {
              pkg
            }
          val icon =
            try {
              info.loadIcon(pm)
            } catch (_: Exception) {
              null
            }
          InstalledAppInfo(packageName = pkg, label = label, icon = icon)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
    }
}
