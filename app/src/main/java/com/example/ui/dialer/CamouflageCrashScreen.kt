package com.example.ui.dialer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

private const val CLOSE_HOLD_DURATION_MS = 2_000L

/**
 * Authentic Android-style crash dialog shown in Camouflage App Lock mode:
 * - Title: "<App Name> keeps stopping"
 * - "App info" row: tapping closes the app immediately.
 * - "Close app" row: tapping closes the app immediately; pressing and holding for
 *   2 full seconds reveals the PIN keypad.
 * - Tapping outside the dialog, tapping the header, or pressing Back also closes the app.
 */
@Composable
fun CamouflageCrashScreen(
  hapticsEnabled: Boolean,
  dialogTitle: String = stringResource(R.string.camouflage_dialog_title),
  onFakeCrashExit: () -> Unit,
  onRevealDialer: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val currentOnExit = rememberUpdatedState(onFakeCrashExit)
  val currentOnReveal = rememberUpdatedState(onRevealDialer)
  val currentHaptics = rememberUpdatedState(hapticsEnabled)

  val backdropColor = Color(0xCC0B0D12)
  val dialogBg = Color(0xFFF6F7FB)
  val titleColor = Color(0xFF1F2329)
  val rowTextColor = Color(0xFF282C34)
  val iconTint = Color(0xFF475569)

  BackHandler { currentOnExit.value() }

  // Tapping anywhere outside the dialog exits like a real crash
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(backdropColor)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = { currentOnExit.value() },
        )
        .padding(horizontal = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = dialogBg,
      shadowElevation = 16.dp,
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 360.dp)
          .clip(RoundedCornerShape(28.dp))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { currentOnExit.value() },
          )
          .testTag("camouflage_crash_dialog"),
    ) {
      Column(modifier = Modifier.padding(vertical = 22.dp)) {
        Text(
          text = dialogTitle,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontSize = 18.sp,
              fontWeight = FontWeight.Medium,
            ),
          color = titleColor,
          modifier = Modifier.padding(horizontal = 24.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))

        // "App info" row — always closes the app like a real crash
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color(0xFF64748B).copy(alpha = 0.25f)),
                onClick = { currentOnExit.value() },
              )
              .padding(horizontal = 24.dp)
              .testTag("camouflage_app_info_row"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = stringResource(R.string.camouflage_app_info),
            tint = iconTint,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(18.dp))
          Text(
            text = stringResource(R.string.camouflage_app_info),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = rowTextColor,
          )
        }

        // "Close app" row — tap closes the app; hold uninterrupted for 2 seconds reveals PIN keypad
        val closeInteractionSource = remember { MutableInteractionSource() }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .indication(
                interactionSource = closeInteractionSource,
                indication = ripple(color = Color(0xFF64748B).copy(alpha = 0.25f)),
              )
              .pointerInput(Unit) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  val press = PressInteraction.Press(down.position)
                  closeInteractionSource.tryEmit(press)

                  val upOrCancel =
                    withTimeoutOrNull(CLOSE_HOLD_DURATION_MS) {
                      waitForUpOrCancellation()
                    }

                  if (upOrCancel == null) {
                    // Held for the full 2 seconds — reveal the PIN keypad
                    closeInteractionSource.tryEmit(PressInteraction.Release(press))
                    if (currentHaptics.value) {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    currentOnReveal.value()
                    // Consume the eventual finger lift so it doesn't trigger anything else
                    waitForUpOrCancellation()
                  } else {
                    // Released or cancelled early — behave like a real crash and close
                    closeInteractionSource.tryEmit(PressInteraction.Cancel(press))
                    currentOnExit.value()
                  }
                }
              }
              .padding(horizontal = 24.dp)
              .testTag("camouflage_close_app_row"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.camouflage_close_app),
            tint = iconTint,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(18.dp))
          Text(
            text = stringResource(R.string.camouflage_close_app),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = rowTextColor,
          )
        }
      }
    }
  }
}
