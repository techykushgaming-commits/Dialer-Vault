package com.example.applock

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.security.AppLockMode
import com.example.security.BiometricAuthHelper
import com.example.security.BreakInAlertManager
import com.example.security.VaultPreferences
import com.example.ui.dialer.CamouflageCrashScreen
import com.example.ui.theme.BgGradientBottom
import com.example.ui.theme.BgGradientTop
import com.example.ui.theme.DialerBg
import com.example.ui.theme.DialerVaultTheme
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.KeypadPressedBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceWell
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Full-screen lock gate shown when a user-selected locked app is opened.
 * Honors Basic App Lock (direct PIN keypad) or Camouflage App Lock (fake crash dialog where
 * tapping OK exits to the Home screen and pressing & holding OK reveals the PIN keypad).
 */
class AppLockActivity : FragmentActivity() {
  private lateinit var prefs: VaultPreferences
  private var lockedPackage: String = ""
  private var lockedAppName: String = ""

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    prefs = VaultPreferences(applicationContext)

    if (prefs.blockScreenshots) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    lockedPackage = intent.getStringExtra(EXTRA_LOCKED_PACKAGE).orEmpty()
    lockedAppName = intent.getStringExtra(EXTRA_LOCKED_APP_NAME).orEmpty().ifBlank { "App" }

    if (lockedPackage.isEmpty() || !prefs.hasMainPin()) {
      finish()
      return
    }

    val startWithCamouflage = prefs.appLockMode == AppLockMode.CAMOUFLAGE
    val fingerprintAvailable =
      prefs.fingerprintUnlockEnabled &&
        BiometricAuthHelper.checkAvailability(this) == BiometricAuthHelper.Availability.Available

    setContent {
      DialerVaultTheme(themeMode = prefs.themeMode) {
        var showingCamouflage by remember { mutableStateOf(startWithCamouflage) }

        AnimatedContent(
          targetState = showingCamouflage,
          transitionSpec = { fadeIn() togetherWith fadeOut() },
          label = "app_lock_mode_transition",
        ) { isCamouflage ->
          if (isCamouflage) {
            CamouflageCrashScreen(
              hapticsEnabled = prefs.hapticsEnabled,
              dialogTitle = getString(R.string.app_lock_crash_title, lockedAppName),
              onFakeCrashExit = ::goHomeAndFinish,
              onRevealDialer = { showingCamouflage = false },
            )
          } else {
            AppLockPinScreen(
              appName = lockedAppName,
              hapticsEnabled = prefs.hapticsEnabled,
              fingerprintEnabled = fingerprintAvailable,
              onVerifyPin = { pin ->
                val ok = prefs.verifyMainPin(pin)
                if (!ok && prefs.breakInAlertsEnabled) {
                  BreakInAlertManager.captureSilentPhoto(
                    context = applicationContext,
                    attemptedPin = pin,
                    source = "App Lock · $lockedAppName",
                  )
                }
                ok
              },
              onUnlocked = ::unlockAndFinish,
              onBack = ::goHomeAndFinish,
              onFingerprintClick = ::promptBiometric,
            )
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    lockedPackage = intent.getStringExtra(EXTRA_LOCKED_PACKAGE).orEmpty()
    lockedAppName = intent.getStringExtra(EXTRA_LOCKED_APP_NAME).orEmpty().ifBlank { "App" }
  }

  private fun promptBiometric() {
    BiometricAuthHelper.prompt(
      activity = this,
      title = getString(R.string.biometric_prompt_title),
      subtitle = lockedAppName,
      negativeButtonText = getString(R.string.biometric_prompt_cancel),
      onSuccess = ::unlockAndFinish,
      onError = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
    )
  }

  private fun unlockAndFinish() {
    AppLockService.markPackageUnlocked(lockedPackage)
    finish()
    @Suppress("DEPRECATION")
    overridePendingTransition(0, 0)
  }

  private fun goHomeAndFinish() {
    val homeIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    startActivity(homeIntent)
    finish()
    @Suppress("DEPRECATION")
    overridePendingTransition(0, 0)
  }

  companion object {
    const val EXTRA_LOCKED_PACKAGE = "extra_locked_package"
    const val EXTRA_LOCKED_APP_NAME = "extra_locked_app_name"
  }
}

private val AppLockKeypadRows =
  listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLockPinScreen(
  appName: String,
  hapticsEnabled: Boolean,
  fingerprintEnabled: Boolean,
  onVerifyPin: (String) -> Boolean,
  onUnlocked: () -> Unit,
  onBack: () -> Unit,
  onFingerprintClick: () -> Unit,
) {
  BackHandler { onBack() }

  val haptics = LocalHapticFeedback.current
  var input by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun submitPin(candidate: String) {
    if (onVerifyPin(candidate)) {
      onUnlocked()
    } else {
      input = ""
      errorText = "Incorrect PIN. Try again."
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(BgGradientTop, DialerBg, BgGradientBottom)))
        .statusBarsPadding()
        .navigationBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 420.dp).padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 24.dp)) {
        Box(
          modifier = Modifier.size(56.dp).clip(CircleShape).background(TealAccent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(28.dp),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = appName,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = errorText ?: stringResource(R.string.app_lock_enter_pin),
          style = MaterialTheme.typography.bodyMedium,
          color = if (errorText != null) RoseDanger else TextSecondary,
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
          text = "•".repeat(input.length).ifEmpty { " " },
          fontSize = 32.sp,
          letterSpacing = 8.sp,
          color = TealAccent,
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(bottom = 16.dp),
      ) {
        AppLockKeypadRows.forEach { row ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
          ) {
            row.forEach { digit ->
              AppLockDigitKey(
                digit = digit,
                onClick = {
                  if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (input.length < 8) {
                    errorText = null
                    val next = input + digit
                    input = next
                    if (next.length >= 4 && onVerifyPin(next)) {
                      onUnlocked()
                    }
                  }
                },
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            if (fingerprintEnabled) {
              IconButton(
                onClick = onFingerprintClick,
                modifier = Modifier.size(56.dp).testTag("applock_fingerprint_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Fingerprint,
                  contentDescription = stringResource(R.string.dialer_fingerprint_cd),
                  tint = TealAccent,
                  modifier = Modifier.size(30.dp),
                )
              }
            }
          }

          AppLockDigitKey(
            digit = "0",
            onClick = {
              if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (input.length < 8) {
                errorText = null
                val next = input + "0"
                input = next
                if (next.length >= 4 && onVerifyPin(next)) {
                  onUnlocked()
                }
              }
            },
          )

          Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            if (input.isNotEmpty()) {
              IconButton(
                onClick = {
                  if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  input = input.dropLast(1)
                  errorText = null
                },
                modifier = Modifier.size(56.dp).testTag("applock_backspace_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Outlined.Backspace,
                  contentDescription = stringResource(R.string.dialer_backspace_cd),
                  tint = TextSecondary,
                  modifier = Modifier.size(24.dp),
                )
              }
            }
          }
        }

        if (input.length >= 4) {
          Text(
            text = stringResource(R.string.app_lock_verify_hint),
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier =
              Modifier.clip(CircleShape)
                .combinedClickable(onClick = { submitPin(input) })
                .padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLockDigitKey(digit: String, onClick: () -> Unit) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  Box(
    modifier =
      Modifier.size(72.dp)
        .clip(CircleShape)
        .background(if (pressed) KeypadPressedBg else SurfaceWell)
        .border(1.dp, OutlineSubtle.copy(alpha = 0.55f), CircleShape)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = ripple(color = TealAccent.copy(alpha = 0.3f)),
          onClick = onClick,
        )
        .testTag("applock_key_$digit"),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = digit,
      fontFamily = JetBrainsMono,
      fontSize = 26.sp,
      fontWeight = FontWeight.Medium,
      color = TextPrimary,
    )
  }
}
