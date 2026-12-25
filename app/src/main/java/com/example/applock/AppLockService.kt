package com.example.applock

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.security.VaultPreferences
import java.util.concurrent.ConcurrentHashMap

/**
 * Monitors foreground app switches via Usage Access (UsageStatsManager) and opens
 * AppLockActivity whenever a user-selected locked app moves to the foreground.
 * Uses no Accessibility Service.
 */
class AppLockService : Service() {
  private val handler = Handler(Looper.getMainLooper())
  private var usageStatsManager: UsageStatsManager? = null
  private var powerManager: PowerManager? = null
  private lateinit var prefs: VaultPreferences

  private var lastForegroundPkg: String? = null
  private var lastEventTimeMs: Long = 0L

  private val screenOffReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_SCREEN_OFF) {
          unlockedSessionPackages.clear()
          lastForegroundPkg = null
        }
      }
    }

  private val pollRunnable =
    object : Runnable {
      override fun run() {
        checkForegroundApp()
        val delay = if (powerManager?.isInteractive == false) SCREEN_OFF_POLL_MS else POLL_INTERVAL_MS
        handler.postDelayed(this, delay)
      }
    }

  override fun onCreate() {
    super.onCreate()
    prefs = VaultPreferences(applicationContext)
    usageStatsManager = getSystemService(UsageStatsManager::class.java)
    powerManager = getSystemService(PowerManager::class.java)
    lastEventTimeMs = System.currentTimeMillis() - 2_000L

    registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    startAsForeground()
    handler.post(pollRunnable)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (!prefs.appLockEnabled || !hasUsageAccess(this)) {
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  override fun onDestroy() {
    handler.removeCallbacks(pollRunnable)
    try {
      unregisterReceiver(screenOffReceiver)
    } catch (_: Exception) {
      // Ignore if not registered
    }
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun checkForegroundApp() {
    if (!prefs.appLockEnabled || !hasUsageAccess(this)) {
      stopSelf()
      return
    }
    if (powerManager?.isInteractive == false) return

    val lockedSet = prefs.lockedAppPackages
    if (lockedSet.isEmpty()) return

    val detected = detectCurrentForegroundPackage() ?: return
    if (detected == lastForegroundPkg) return

    // Ignore transitions onto our own app lock activity
    if (detected == packageName) {
      lastForegroundPkg = detected
      return
    }

    val previous = lastForegroundPkg
    lastForegroundPkg = detected

    // Clear previous app's unlocked state once the user switches away from it
    if (previous != null && previous != detected && previous != packageName) {
      unlockedSessionPackages.remove(previous)
    }

    if (detected in lockedSet && !unlockedSessionPackages.contains(detected)) {
      val appLabel = resolveAppLabel(detected)
      launchLockScreen(detected, appLabel)
    }
  }

  private fun detectCurrentForegroundPackage(): String? {
    val usm = usageStatsManager ?: return null
    val now = System.currentTimeMillis()
    val start = (lastEventTimeMs - 1_000L).coerceAtLeast(now - 10_000L)
    var latestPkg: String? = null
    var latestTs = lastEventTimeMs

    try {
      val events = usm.queryEvents(start, now)
      val event = UsageEvents.Event()
      while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val isForegroundEvent =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
          } else {
            @Suppress("DEPRECATION")
            event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
          }
        if (isForegroundEvent && event.timeStamp >= latestTs) {
          latestTs = event.timeStamp
          latestPkg = event.packageName
        }
      }
      if (latestTs > lastEventTimeMs) {
        lastEventTimeMs = latestTs
      }
    } catch (_: Exception) {
      return null
    }
    return latestPkg
  }

  private fun resolveAppLabel(pkg: String): String {
    return try {
      val ai = packageManager.getApplicationInfo(pkg, 0)
      packageManager.getApplicationLabel(ai).toString().ifBlank { pkg }
    } catch (_: Exception) {
      pkg
    }
  }

  private fun launchLockScreen(targetPackage: String, targetLabel: String) {
    val lockIntent =
      Intent(this, AppLockActivity::class.java).apply {
        putExtra(AppLockActivity.EXTRA_LOCKED_PACKAGE, targetPackage)
        putExtra(AppLockActivity.EXTRA_LOCKED_APP_NAME, targetLabel)
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
      }
    try {
      startActivity(lockIntent)
    } catch (_: Exception) {
      // Silently ignore if the OS refuses background start without overlay permission
    }
  }

  private fun startAsForeground() {
    ensureChannel()
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        this,
        NOTIFICATION_ID,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_dialer_vault_logo)
        .setContentTitle(getString(R.string.app_name))
        .setContentText(getString(R.string.app_lock_service_notification))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(pendingIntent)
        .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.app_lock_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.app_lock_channel_desc)
        setShowBadge(false)
      }
    manager.createNotificationChannel(channel)
  }

  companion object {
    private const val CHANNEL_ID = "app_lock_protection"
    private const val NOTIFICATION_ID = 4208
    private const val POLL_INTERVAL_MS = 450L
    private const val SCREEN_OFF_POLL_MS = 2_000L

    private val unlockedSessionPackages = ConcurrentHashMap.newKeySet<String>()

    fun markPackageUnlocked(pkg: String) {
      unlockedSessionPackages.add(pkg)
    }

    fun clearUnlockedSession() {
      unlockedSessionPackages.clear()
    }

    fun hasUsageAccess(context: Context): Boolean {
      val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
      val mode =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
          )
        } else {
          @Suppress("DEPRECATION")
          appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
          )
        }
      return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayAccess(context: Context): Boolean =
      Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    fun startIfNeeded(context: Context) {
      val prefs = VaultPreferences(context.applicationContext)
      if (!prefs.appLockEnabled || !hasUsageAccess(context)) {
        stop(context)
        return
      }
      val intent = Intent(context.applicationContext, AppLockService::class.java)
      try {
        ContextCompat.startForegroundService(context.applicationContext, intent)
      } catch (_: Exception) {
        // Ignore if OS restricts start temporarily
      }
    }

    fun stop(context: Context) {
      unlockedSessionPackages.clear()
      context.applicationContext.stopService(
        Intent(context.applicationContext, AppLockService::class.java)
      )
    }
  }
}
