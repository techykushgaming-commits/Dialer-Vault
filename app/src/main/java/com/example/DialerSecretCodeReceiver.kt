package com.example

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.security.DialerTriggerMode
import com.example.security.VaultPreferences

/**
 * Handles Android secret dialer codes (*#*#<code>#*#*) sent by compatible system phone dialers.
 * Depending on the user's choice in Settings, either posts a discreet tap-to-open notification
 * or launches the app directly (requires "Display over other apps" on Android 10+).
 */
class DialerSecretCodeReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_SECRET_CODE) return
    val dialedCode = intent.data?.host ?: return

    val prefs = VaultPreferences(context.applicationContext)
    val mode = prefs.dialerTriggerMode
    if (mode == DialerTriggerMode.OFF) return
    if (dialedCode != prefs.secretDialerCode) return

    when (mode) {
      DialerTriggerMode.OFF -> Unit
      DialerTriggerMode.NOTIFICATION -> showDiscreetNotification(context)
      DialerTriggerMode.DIRECT_LAUNCH -> {
        if (canLaunchDirectly(context)) {
          val launched = tryLaunchMainActivity(context)
          if (!launched) {
            showDiscreetNotification(context)
          }
        } else {
          // Gracefully fall back so the code still works if overlay permission is revoked
          showDiscreetNotification(context)
        }
      }
    }
  }

  private fun tryLaunchMainActivity(context: Context): Boolean {
    return try {
      val launchIntent =
        Intent(context, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
      context.startActivity(launchIntent)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun showDiscreetNotification(context: Context) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return
    }

    ensureChannel(context)

    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        NOTIFICATION_ID,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_dialer_vault_logo)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(context.getString(R.string.secret_code_notification_body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
  }

  private fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.secret_code_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.secret_code_channel_desc)
      }
    manager.createNotificationChannel(channel)
  }

  companion object {
    const val ACTION_SECRET_CODE = "android.provider.Telephony.SECRET_CODE"
    const val CHANNEL_ID = "dialer_quick_open"
    const val NOTIFICATION_ID = 4102

    val SUPPORTED_CODES = listOf("2468", "7391", "5820", "8042", "9900", "8800", "4552")
    const val DEFAULT_CODE = "2468"

    fun canLaunchDirectly(context: Context): Boolean =
      Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    fun formatDialString(code: String): String = "*#*#$code#*#*"
  }
}
