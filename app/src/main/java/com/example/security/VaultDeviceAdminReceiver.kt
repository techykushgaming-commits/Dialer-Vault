package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.R

/**
 * Minimal Device Admin receiver allowing users to opt in to accidental-uninstall protection
 * from Security Settings, with easy one-tap deactivation.
 */
class VaultDeviceAdminReceiver : DeviceAdminReceiver() {
  override fun onEnabled(context: Context, intent: Intent) {
    super.onEnabled(context, intent)
    Toast.makeText(context, R.string.device_admin_enabled_toast, Toast.LENGTH_SHORT).show()
  }

  override fun onDisabled(context: Context, intent: Intent) {
    super.onDisabled(context, intent)
    Toast.makeText(context, R.string.device_admin_disabled_toast, Toast.LENGTH_SHORT).show()
  }

  companion object {
    fun componentName(context: Context): ComponentName =
      ComponentName(context.applicationContext, VaultDeviceAdminReceiver::class.java)

    fun isActive(context: Context): Boolean {
      val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
      return dpm.isAdminActive(componentName(context))
    }

    fun createActivationIntent(context: Context): Intent =
      Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
        putExtra(
          DevicePolicyManager.EXTRA_ADD_EXPLANATION,
          context.getString(R.string.device_admin_explanation),
        )
      }

    fun deactivate(context: Context) {
      val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
      val cn = componentName(context)
      if (dpm.isAdminActive(cn)) {
        dpm.removeActiveAdmin(cn)
      }
    }
  }
}
