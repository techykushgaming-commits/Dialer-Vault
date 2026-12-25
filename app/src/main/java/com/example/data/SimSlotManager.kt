package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

data class SimAccountOption(
  val slotIndex: Int,
  val displayLabel: String,
  val carrierName: String,
  val handle: PhoneAccountHandle?,
)

/**
 * Detects active calling SIM accounts (SIM 1 / SIM 2) using SubscriptionManager and
 * TelecomManager when READ_PHONE_STATE is granted, and attaches the chosen SIM handle
 * to outgoing call/USSD intents.
 */
object SimSlotManager {
  fun hasPhoneStatePermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  fun loadAvailableSims(context: Context): List<SimAccountOption> {
    if (!hasPhoneStatePermission(context)) return emptyList()

    val subManager = context.getSystemService(SubscriptionManager::class.java)
    val telecomManager = context.getSystemService(TelecomManager::class.java)

    val subscriptions: List<SubscriptionInfo> =
      try {
        subManager?.activeSubscriptionInfoList
          ?.sortedBy { it.simSlotIndex }
          .orEmpty()
      } catch (_: Exception) {
        emptyList()
      }

    val accounts: List<PhoneAccountHandle> =
      try {
        telecomManager?.callCapablePhoneAccounts.orEmpty()
      } catch (_: Exception) {
        emptyList()
      }

    if (subscriptions.size >= 2) {
      return subscriptions.mapIndexed { idx, info ->
        val slotNumber = if (info.simSlotIndex >= 0) info.simSlotIndex + 1 else idx + 1
        val carrier =
          info.carrierName?.toString()?.trim().orEmpty()
            .ifBlank { info.displayName?.toString()?.trim().orEmpty() }
            .ifBlank { "SIM $slotNumber" }
        val matchedHandle = matchHandleForSubscription(info, accounts, idx)
        SimAccountOption(
          slotIndex = if (info.simSlotIndex >= 0) info.simSlotIndex else idx,
          displayLabel = "SIM $slotNumber",
          carrierName = carrier,
          handle = matchedHandle,
        )
      }
    }

    if (accounts.size >= 2) {
      return accounts.mapIndexed { idx, handle ->
        val slotNumber = idx + 1
        val label =
          try {
            telecomManager?.getPhoneAccount(handle)?.label?.toString()?.trim().orEmpty()
          } catch (_: Exception) {
            ""
          }.ifBlank { "SIM $slotNumber" }
        SimAccountOption(
          slotIndex = idx,
          displayLabel = "SIM $slotNumber",
          carrierName = label,
          handle = handle,
        )
      }
    }

    return emptyList()
  }

  fun attachSimHandle(intent: Intent, simOption: SimAccountOption?) {
    val handle = simOption?.handle ?: return
    intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
  }

  private fun matchHandleForSubscription(
    info: SubscriptionInfo,
    handles: List<PhoneAccountHandle>,
    fallbackIndex: Int,
  ): PhoneAccountHandle? {
    if (handles.isEmpty()) return null
    val subIdStr = info.subscriptionId.toString()
    val iccId =
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        @Suppress("DEPRECATION")
        info.iccId.orEmpty()
      } else {
        ""
      }

    return handles.firstOrNull { handle ->
      val id = handle.id.orEmpty()
      id == subIdStr ||
        id.contains(subIdStr) ||
        (iccId.isNotBlank() && id.contains(iccId, ignoreCase = true))
    } ?: handles.getOrNull(fallbackIndex)
  }
}
