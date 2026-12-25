package com.example.ui.dialer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Disguised fake-crash screen shown when Camouflage Lock mode is enabled.
 * A normal tap on OK (or pressing Back) exits the app like a real crash.
 * Pressing and holding OK reveals the dialer keypad.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CamouflageCrashScreen(
  hapticsEnabled: Boolean,
  dialogTitle: String = stringResource(R.string.camouflage_dialog_title),
  onFakeCrashExit: () -> Unit,
  onRevealDialer: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val isDark = LocalVaultPalette.current.isDark
  val backdropColor =
    if (isDark) androidx.compose.ui.graphics.Color(0xFF0A0C0F)
    else androidx.compose.ui.graphics.Color(0xFF2B2F36)

  BackHandler { onFakeCrashExit() }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(backdropColor)
        .padding(horizontal = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = SurfaceElevated,
      border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
      tonalElevation = 6.dp,
      shadowElevation = 12.dp,
      modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
    ) {
      Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text(
          text = dialogTitle,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = stringResource(R.string.camouflage_dialog_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          Box(
            modifier =
              Modifier.widthIn(min = 72.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                  indication = ripple(),
                  interactionSource = null,
                  onClick = onFakeCrashExit,
                  onLongClick = {
                    if (hapticsEnabled) {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onRevealDialer()
                  },
                )
                .padding(horizontal = 18.dp)
                .testTag("camouflage_ok_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.camouflage_ok_button),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = TextPrimary,
            )
          }
        }
      }
    }
  }
}
