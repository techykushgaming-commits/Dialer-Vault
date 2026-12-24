package com.example.ui.vault

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.VaultUiState
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultSettingsTab(
  state: VaultUiState,
  onChangePin: (current: String, newPin: String) -> String?,
  onSetDecoyPin: (String) -> String?,
  onClearDecoyPin: () -> Unit,
  onSetSecurityQuestion: (question: String, answer: String) -> String?,
  onToggleBlockScreenshots: (Boolean) -> Unit,
  onToggleAutoLock: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onLockNow: () -> Unit,
) {
  var showChangePinDialog by remember { mutableStateOf(false) }
  var showDecoyPinDialog by remember { mutableStateOf(false) }
  var showQuestionDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.displayMedium,
        color = TextPrimary,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
      )
    }

    if (!state.isDecoy) {
      item { SectionHeader(stringResource(R.string.settings_section_access)) }
      item {
        SettingsActionCard(
          icon = Icons.Outlined.Key,
          iconTint = TealAccent,
          title = stringResource(R.string.settings_change_pin),
          subtitle = stringResource(R.string.settings_change_pin_desc),
          onClick = { showChangePinDialog = true },
          testTag = "settings_change_pin",
        )
      }
      item {
        SettingsActionCard(
          icon = Icons.Outlined.Security,
          iconTint = SkyAccent,
          title = stringResource(R.string.settings_decoy_pin),
          subtitle =
            if (state.hasDecoyPin) stringResource(R.string.settings_decoy_enabled)
            else stringResource(R.string.settings_decoy_pin_desc),
          onClick = { showDecoyPinDialog = true },
          testTag = "settings_decoy_pin",
        )
      }
      item {
        SettingsActionCard(
          icon = Icons.Outlined.HelpOutline,
          iconTint = TealAccent,
          title = stringResource(R.string.settings_security_question),
          subtitle =
            state.securityQuestion ?: stringResource(R.string.settings_security_question_desc),
          onClick = { showQuestionDialog = true },
          testTag = "settings_security_question",
        )
      }
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_privacy))
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.NoPhotography,
        title = stringResource(R.string.settings_block_screenshots),
        subtitle = stringResource(R.string.settings_block_screenshots_desc),
        checked = state.blockScreenshots,
        onCheckedChange = onToggleBlockScreenshots,
        testTag = "settings_toggle_screenshots",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.LockClock,
        title = stringResource(R.string.settings_auto_lock),
        subtitle = stringResource(R.string.settings_auto_lock_desc),
        checked = state.autoLockOnBackground,
        onCheckedChange = onToggleAutoLock,
        testTag = "settings_toggle_autolock",
      )
    }
    item {
      SettingsToggleCard(
        icon = Icons.Outlined.Vibration,
        title = stringResource(R.string.settings_haptics),
        subtitle = stringResource(R.string.settings_haptics_desc),
        checked = state.hapticsEnabled,
        onCheckedChange = onToggleHaptics,
        testTag = "settings_toggle_haptics",
      )
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      SectionHeader(stringResource(R.string.settings_section_storage))
    }
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(22.dp).padding(top = 2.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = stringResource(R.string.settings_storage_note),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(8.dp))
      Button(
        onClick = onLockNow,
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_lock_now_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.settings_lock_now),
          color = TealAccent,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }

  if (showChangePinDialog) {
    ChangePinDialog(
      onDismiss = { showChangePinDialog = false },
      onConfirm = { current, newPin ->
        val err = onChangePin(current, newPin)
        if (err == null) showChangePinDialog = false
        err
      },
    )
  }

  if (showDecoyPinDialog) {
    DecoyPinDialog(
      hasExisting = state.hasDecoyPin,
      onDismiss = { showDecoyPinDialog = false },
      onSave = { pin ->
        val err = onSetDecoyPin(pin)
        if (err == null) showDecoyPinDialog = false
        err
      },
      onClear = {
        onClearDecoyPin()
        showDecoyPinDialog = false
      },
    )
  }

  if (showQuestionDialog) {
    SecurityQuestionDialog(
      existingQuestion = state.securityQuestion.orEmpty(),
      onDismiss = { showQuestionDialog = false },
      onSave = { q, a ->
        val err = onSetSecurityQuestion(q, a)
        if (err == null) showQuestionDialog = false
        err
      },
    )
  }
}

@Composable
private fun SectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = TealAccent,
    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
  )
}

@Composable
private fun SettingsActionCard(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(iconTint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = TextMuted,
      )
    }
  }
}

@Composable
private fun SettingsToggleCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = TealAccent, modifier = Modifier.size(22.dp))
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = Color(0xFF04221E),
            checkedTrackColor = TealAccent,
          ),
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}

@Composable
private fun ChangePinDialog(
  onDismiss: () -> Unit,
  onConfirm: (current: String, newPin: String) -> String?,
) {
  var current by remember { mutableStateOf("") }
  var newPin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_change_pin), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = current,
          onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { current = it; error = null } },
          label = { Text("Current PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = newPin,
          onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { newPin = it; error = null } },
          label = { Text("New PIN (4–8 digits)") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onConfirm(current, newPin) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_save), color = Color(0xFF04221E))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
    },
  )
}

@Composable
private fun DecoyPinDialog(
  hasExisting: Boolean,
  onDismiss: () -> Unit,
  onSave: (String) -> String?,
  onClear: () -> Unit,
) {
  var decoyPin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_decoy_pin), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Dialing this separate PIN opens an isolated empty vault with its own albums and notes.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = decoyPin,
          onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { decoyPin = it; error = null } },
          label = { Text("Decoy PIN (4–8 digits)") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onSave(decoyPin) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_save), color = Color(0xFF04221E))
      }
    },
    dismissButton = {
      Row {
        if (hasExisting) {
          TextButton(onClick = onClear) {
            Text(stringResource(R.string.action_clear), color = RoseDanger)
          }
        }
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.action_cancel), color = TextSecondary)
        }
      }
    },
  )
}

@Composable
fun SecurityQuestionDialog(
  existingQuestion: String,
  onDismiss: () -> Unit,
  onSave: (question: String, answer: String) -> String?,
) {
  var question by remember { mutableStateOf(existingQuestion.ifBlank { "What was your first pet's name?" }) }
  var answer by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.settings_security_question), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Used if you ever forget your PIN. Dial *#0000# and press Call on the dialer to recover access.",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = question,
          onValueChange = { question = it; error = null },
          label = { Text("Security question") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = answer,
          onValueChange = { answer = it; error = null },
          label = { Text("Answer (case-insensitive)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onSave(question, answer) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
      ) {
        Text(stringResource(R.string.action_save), color = Color(0xFF04221E))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}
