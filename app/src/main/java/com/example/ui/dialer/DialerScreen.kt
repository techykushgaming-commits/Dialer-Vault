package com.example.ui.dialer

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CallMade
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DeviceContact
import com.example.data.db.DialHistoryEntity
import com.example.ui.DialerTab
import com.example.ui.FormatUtils
import com.example.ui.SetupStage
import com.example.ui.VaultUiState
import com.example.ui.vault.AboutScreen
import com.example.ui.theme.BgGradientBottom
import com.example.ui.theme.BgGradientTop
import com.example.ui.theme.DialerBg
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.KeypadPressedBg
import com.example.ui.theme.NavBarBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceWell
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class KeypadButtonSpec(val digit: String, val letters: String)

private val KeypadRows =
  listOf(
    listOf(
      KeypadButtonSpec("1", ""),
      KeypadButtonSpec("2", "ABC"),
      KeypadButtonSpec("3", "DEF"),
    ),
    listOf(
      KeypadButtonSpec("4", "GHI"),
      KeypadButtonSpec("5", "JKL"),
      KeypadButtonSpec("6", "MNO"),
    ),
    listOf(
      KeypadButtonSpec("7", "PQRS"),
      KeypadButtonSpec("8", "TUV"),
      KeypadButtonSpec("9", "WXYZ"),
    ),
    listOf(
      KeypadButtonSpec("*", ""),
      KeypadButtonSpec("0", "+"),
      KeypadButtonSpec("#", ""),
    ),
  )

@Composable
fun DialerScreen(
  state: VaultUiState,
  dialHistory: List<DialHistoryEntity>,
  contacts: List<DeviceContact>,
  isLoadingContacts: Boolean,
  onTabSelected: (DialerTab) -> Unit,
  onDigitPressed: (String) -> Unit,
  onBackspace: () -> Unit,
  onClearInput: () -> Unit,
  onCallPressed: () -> Unit,
  onDirectCall: (String) -> Unit,
  onRedialNumber: (String) -> Unit,
  onClearHistory: () -> Unit,
  onRefreshContacts: () -> Unit,
  onExternalLaunch: () -> Unit,
  onFingerprintUnlock: () -> Unit,
  onSelectSimSlot: (Int) -> Unit,
  onDismissRecovery: () -> Unit,
  onVerifyAndResetPin: (String, String) -> String?,
) {
  val context = LocalContext.current
  LaunchedEffect(Unit) {
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED && contacts.isEmpty()
    ) {
      onRefreshContacts()
    }
  }

  Scaffold(
    containerColor = DialerBg,
    contentWindowInsets = WindowInsets.navigationBars,
    bottomBar = {
      NavigationBar(
        containerColor = NavBarBg,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets.navigationBars,
      ) {
        NavigationBarItem(
          selected = state.dialerTab == DialerTab.FAVORITES,
          onClick = { onTabSelected(DialerTab.FAVORITES) },
          icon = {
            Icon(
              imageVector =
                if (state.dialerTab == DialerTab.FAVORITES) Icons.Filled.Star
                else Icons.Outlined.StarOutline,
              contentDescription = stringResource(R.string.tab_favorites),
            )
          },
          label = { Text(stringResource(R.string.tab_favorites), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
          colors = dialerNavColors(),
          modifier = Modifier.testTag("dialer_tab_favorites"),
        )
        NavigationBarItem(
          selected = state.dialerTab == DialerTab.RECENTS,
          onClick = { onTabSelected(DialerTab.RECENTS) },
          icon = {
            Icon(
              imageVector =
                if (state.dialerTab == DialerTab.RECENTS) Icons.Filled.History
                else Icons.Outlined.History,
              contentDescription = stringResource(R.string.tab_recents),
            )
          },
          label = { Text(stringResource(R.string.tab_recents), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
          colors = dialerNavColors(),
          modifier = Modifier.testTag("dialer_tab_recents"),
        )
        NavigationBarItem(
          selected = state.dialerTab == DialerTab.CONTACTS,
          onClick = { onTabSelected(DialerTab.CONTACTS) },
          icon = {
            Icon(
              imageVector =
                if (state.dialerTab == DialerTab.CONTACTS) Icons.Filled.Contacts
                else Icons.Outlined.Contacts,
              contentDescription = stringResource(R.string.tab_contacts),
            )
          },
          label = { Text(stringResource(R.string.tab_contacts), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
          colors = dialerNavColors(),
          modifier = Modifier.testTag("dialer_tab_contacts"),
        )
        NavigationBarItem(
          selected = state.dialerTab == DialerTab.KEYPAD,
          onClick = { onTabSelected(DialerTab.KEYPAD) },
          icon = {
            Icon(
              imageVector =
                if (state.dialerTab == DialerTab.KEYPAD) Icons.Filled.Dialpad
                else Icons.Outlined.Dialpad,
              contentDescription = stringResource(R.string.tab_keypad),
            )
          },
          label = { Text(stringResource(R.string.tab_keypad), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
          colors = dialerNavColors(),
          modifier = Modifier.testTag("dialer_tab_keypad"),
        )
        NavigationBarItem(
          selected = state.dialerTab == DialerTab.ABOUT,
          onClick = { onTabSelected(DialerTab.ABOUT) },
          icon = {
            Icon(
              imageVector =
                if (state.dialerTab == DialerTab.ABOUT) Icons.Filled.Info
                else Icons.Outlined.Info,
              contentDescription = stringResource(R.string.tab_about),
            )
          },
          label = { Text(stringResource(R.string.tab_about), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
          colors = dialerNavColors(),
          modifier = Modifier.testTag("dialer_tab_about"),
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(BgGradientTop, DialerBg, BgGradientBottom)
            )
          )
          .statusBarsPadding()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Box(modifier = Modifier.fillMaxSize().widthIn(max = 520.dp)) {
        AnimatedContent(
          targetState = state.dialerTab,
          transitionSpec = { fadeIn() togetherWith fadeOut() },
          label = "dialer_tab_content",
        ) { tab ->
          when (tab) {
            DialerTab.KEYPAD ->
              KeypadView(
                state = state,
                onDigitPressed = onDigitPressed,
                onBackspace = onBackspace,
                onClearInput = onClearInput,
                onCallPressed = onCallPressed,
                onFingerprintUnlock = onFingerprintUnlock,
                onSelectSimSlot = onSelectSimSlot,
              )
            DialerTab.RECENTS ->
              RecentsView(
                history = dialHistory,
                onDial = onRedialNumber,
                onClear = onClearHistory,
              )
            DialerTab.CONTACTS ->
              ContactsTab(
                contacts = contacts,
                isLoading = isLoadingContacts,
                onPermissionGranted = onRefreshContacts,
                onExternalLaunch = onExternalLaunch,
                onCallNumber = onDirectCall,
                onLoadToKeypad = onRedialNumber,
              )
            DialerTab.FAVORITES ->
              FavoritesView(
                starredContacts = remember(contacts) { contacts.filter { it.isStarred } },
                onCallNumber = onDirectCall,
                onLoadToKeypad = onRedialNumber,
              )
            DialerTab.ABOUT ->
              AboutScreen(
                onExternalLaunch = onExternalLaunch,
                onBack = { onTabSelected(DialerTab.KEYPAD) },
                showBackButton = false,
              )
          }
        }
      }
    }
  }

  if (state.showRecoveryDialog) {
    RecoveryDialog(
      question = state.securityQuestion,
      onDismiss = onDismissRecovery,
      onReset = onVerifyAndResetPin,
    )
  }
}

@Composable
private fun dialerNavColors() =
  NavigationBarItemDefaults.colors(
    selectedIconColor = EmeraldPrimary,
    selectedTextColor = TextPrimary,
    indicatorColor = EmeraldPrimary.copy(alpha = 0.16f),
    unselectedIconColor = TextMuted,
    unselectedTextColor = TextMuted,
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadView(
  state: VaultUiState,
  onDigitPressed: (String) -> Unit,
  onBackspace: () -> Unit,
  onClearInput: () -> Unit,
  onCallPressed: () -> Unit,
  onFingerprintUnlock: () -> Unit,
  onSelectSimSlot: (Int) -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val isSetup = state.setupStage != SetupStage.NONE

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Bottom,
  ) {
    // First-time setup banner (disappears completely once PIN is configured)
    AnimatedVisibility(visible = isSetup) {
      Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(1.dp, TealAccent.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text =
              if (state.setupStage == SetupStage.CREATE_PIN)
                stringResource(R.string.dialer_setup_title)
              else stringResource(R.string.dialer_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (state.setupStage == SetupStage.CREATE_PIN)
                stringResource(R.string.dialer_setup_subtitle)
              else stringResource(R.string.dialer_confirm_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
          )
          if (state.setupStage == SetupStage.CREATE_PIN) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.dialer_setup_tip),
              style = MaterialTheme.typography.labelSmall,
              color = TealAccent,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.weight(1f))

    // Numeric display area
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val displayText =
        if (isSetup && state.dialInput.isNotEmpty()) {
          "•".repeat(state.dialInput.length)
        } else {
          state.dialInput
        }

      Box(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = displayText,
          style =
            MaterialTheme.typography.displayLarge.copy(
              fontSize =
                when {
                  state.dialInput.length > 13 -> 28.sp
                  state.dialInput.length > 9 -> 34.sp
                  else -> 42.sp
                },
              letterSpacing = if (isSetup) 8.sp else 1.5.sp,
            ),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("dialer_number_display"),
        )
      }

      AnimatedVisibility(visible = state.dialerFeedback != null) {
        Text(
          text = state.dialerFeedback.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // 3x4 keypad grid
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      KeypadRows.forEach { row ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          row.forEach { key ->
            DialerKeyButton(
              digit = key.digit,
              letters = key.letters,
              onClick = {
                if (state.hapticsEnabled) {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onDigitPressed(key.digit)
              },
              onLongClick =
                if (key.digit == "0") {
                  {
                    if (state.hapticsEnabled) {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onDigitPressed("+")
                  }
                } else null,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(if (!isSetup && state.availableSims.size >= 2) 12.dp else 22.dp))

    // Dual SIM picker (only shown when 2+ active calling SIMs are available)
    if (!isSetup && state.availableSims.size >= 2) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        state.availableSims.take(2).forEach { sim ->
          val selected = sim.slotIndex == state.selectedSimSlot
          Surface(
            onClick = {
              if (state.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onSelectSimSlot(sim.slotIndex)
            },
            shape = RoundedCornerShape(24.dp),
            color = if (selected) EmeraldPrimary.copy(alpha = 0.16f) else SurfaceWell,
            border =
              androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (selected) EmeraldPrimary else OutlineSubtle.copy(alpha = 0.55f),
              ),
            modifier =
              Modifier.height(48.dp)
                .weight(1f, fill = false)
                .widthIn(min = 120.dp, max = 180.dp)
                .testTag("dialer_sim_chip_${sim.slotIndex}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.SimCard,
                contentDescription = null,
                tint = if (selected) EmeraldPrimary else TextMuted,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column {
                Text(
                  text = sim.displayLabel,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = if (selected) EmeraldPrimary else TextPrimary,
                  maxLines = 1,
                  softWrap = false,
                )
                if (sim.carrierName != sim.displayLabel) {
                  Text(
                    text = sim.carrierName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) TextPrimary.copy(alpha = 0.85f) else TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Bottom Call + Backspace row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        if (state.fingerprintUnlockEnabled && !isSetup) {
          IconButton(
            onClick = {
              if (state.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onFingerprintUnlock()
            },
            modifier = Modifier.size(56.dp).clip(CircleShape).testTag("dialer_fingerprint_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Fingerprint,
              contentDescription = stringResource(R.string.dialer_fingerprint_cd),
              tint = TealAccent.copy(alpha = 0.85f),
              modifier = Modifier.size(28.dp),
            )
          }
        }
      }

      // Emerald Call Button
      val callInteraction = remember { MutableInteractionSource() }
      val callPressed by callInteraction.collectIsPressedAsState()
      val callScale by
        animateFloatAsState(
          targetValue = if (callPressed) 0.92f else 1f,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "call_btn_scale",
        )
      Box(
        modifier =
          Modifier.size(74.dp)
            .scale(callScale)
            .clip(CircleShape)
            .background(
              Brush.linearGradient(listOf(EmeraldPrimary, Color(0xFF16A364)))
            )
            .combinedClickable(
              interactionSource = callInteraction,
              indication = androidx.compose.material3.ripple(color = Color.White),
              onClick = {
                if (state.hapticsEnabled) {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onCallPressed()
              },
            )
            .testTag("dialer_call_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Call,
          contentDescription = stringResource(R.string.dialer_call_cd),
          tint = Color(0xFF042214),
          modifier = Modifier.size(30.dp),
        )
      }

      Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        if (state.dialInput.isNotEmpty()) {
          Box(
            modifier =
              Modifier.size(56.dp)
                .clip(CircleShape)
                .combinedClickable(
                  onClick = {
                    if (state.hapticsEnabled) {
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onBackspace()
                  },
                  onLongClick = {
                    if (state.hapticsEnabled) {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClearInput()
                  },
                )
                .testTag("dialer_backspace_button"),
            contentAlignment = Alignment.Center,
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

    Spacer(modifier = Modifier.height(14.dp))
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialerKeyButton(
  digit: String,
  letters: String,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.92f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessHigh),
      label = "key_scale_$digit",
    )

  Box(
    modifier =
      Modifier.size(76.dp)
        .scale(scale)
        .clip(CircleShape)
        .background(if (pressed) KeypadPressedBg else SurfaceWell)
        .border(1.dp, OutlineSubtle.copy(alpha = 0.5f), CircleShape)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = androidx.compose.material3.ripple(color = EmeraldPrimary.copy(alpha = 0.3f)),
          onClick = onClick,
          onLongClick = onLongClick,
        )
        .testTag("dialer_key_$digit"),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = digit,
        fontFamily = JetBrainsMono,
        fontSize = 27.sp,
        fontWeight = FontWeight.Medium,
        color = TextPrimary,
        lineHeight = 29.sp,
      )
      if (letters.isNotEmpty()) {
        Text(
          text = letters,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
          color = TextMuted,
        )
      }
    }
  }
}

@Composable
private fun RecentsView(
  history: List<DialHistoryEntity>,
  onDial: (String) -> Unit,
  onClear: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.tab_recents),
        style = MaterialTheme.typography.displayMedium,
        color = TextPrimary,
      )
      if (history.isNotEmpty()) {
        TextButton(onClick = onClear, modifier = Modifier.testTag("clear_recents_button")) {
          Text(stringResource(R.string.dialer_clear_history), color = TealAccent)
        }
      }
    }

    if (history.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.dialer_no_recents),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.dialer_no_recents_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        items(history, key = { it.id }) { entry ->
          Surface(
            onClick = { onDial(entry.phoneNumber) },
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.CallMade,
                contentDescription = null,
                tint = EmeraldPrimary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.phoneNumber,
                  style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                  color = TextPrimary,
                )
                Text(
                  text = FormatUtils.formatRelativeTime(entry.dialedAt),
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextMuted,
                )
              }
              IconButton(onClick = { onDial(entry.phoneNumber) }) {
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = stringResource(R.string.dialer_call_cd),
                  tint = EmeraldPrimary,
                )
              }
            }
          }
          HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.3f))
        }
      }
    }
  }
}

@Composable
private fun FavoritesView(
  starredContacts: List<DeviceContact>,
  onCallNumber: (String) -> Unit,
  onLoadToKeypad: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
    Text(
      text = stringResource(R.string.tab_favorites),
      style = MaterialTheme.typography.displayMedium,
      color = TextPrimary,
      modifier = Modifier.padding(top = 18.dp, bottom = 12.dp),
    )
    if (starredContacts.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            imageVector = Icons.Outlined.StarOutline,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.dialer_no_favorites),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.contacts_favorite_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        items(starredContacts, key = { it.id }) { contact ->
          ContactListRow(
            contact = contact,
            onRowClick = { onLoadToKeypad(contact.primaryNumber) },
            onCallClick = { onCallNumber(contact.primaryNumber) },
          )
          HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.25f))
        }
      }
    }
  }
}

@Composable
private fun RecoveryDialog(
  question: String?,
  onDismiss: () -> Unit,
  onReset: (String, String) -> String?,
) {
  var answer by remember { mutableStateOf("") }
  var newPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    icon = {
      Icon(
        imageVector = Icons.Outlined.LockReset,
        contentDescription = null,
        tint = TealAccent,
      )
    },
    title = { Text(stringResource(R.string.recovery_title), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (question.isNullOrBlank()) {
          Text(
            text = stringResource(R.string.recovery_no_question),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        } else {
          Text(
            text = question,
            style = MaterialTheme.typography.titleSmall,
            color = TealAccent,
          )
          OutlinedTextField(
            value = answer,
            onValueChange = {
              answer = it
              errorText = null
            },
            label = { Text(stringResource(R.string.recovery_answer_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("recovery_answer_input"),
          )
          OutlinedTextField(
            value = newPin,
            onValueChange = { value ->
              if (value.length <= 8 && value.all { it.isDigit() }) {
                newPin = value
                errorText = null
              }
            },
            label = { Text(stringResource(R.string.recovery_new_pin_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("recovery_new_pin_input"),
          )
          errorText?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      if (!question.isNullOrBlank()) {
        Button(
          onClick = { errorText = onReset(answer, newPin) },
          colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
          modifier = Modifier.testTag("recovery_submit_button"),
        ) {
          Text(stringResource(R.string.recovery_reset_button), color = MaterialTheme.colorScheme.onPrimary)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close), color = TextSecondary)
      }
    },
  )
}
