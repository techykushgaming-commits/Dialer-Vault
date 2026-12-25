package com.example.ui.vault

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.DecoyPinEntry
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DecoyPinsScreen(
  decoyPins: List<DecoyPinEntry>,
  onAddDecoyPin: (String) -> String?,
  onRemoveDecoyPin: (String) -> Unit,
  onClearAllDecoyPins: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  var showAddDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("decoy_pins_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(R.string.settings_decoy_pin),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = SkyAccent,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.decoy_pins_hint),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }

    if (decoyPins.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.Security,
              contentDescription = null,
              tint = TextMuted,
              modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.decoy_pins_empty_title),
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.decoy_pins_empty_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted,
            )
          }
        }
      }
    } else {
      items(items = decoyPins, key = { it.id }) { entry ->
        val pinDisplay = entry.displayPin ?: "••••"
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("decoy_pin_row_${entry.id}"),
        ) {
          Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(SkyAccent.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = null,
                tint = SkyAccent,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${entry.label} - $pinDisplay",
                style =
                  MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = JetBrainsMono,
                  ),
                color = TextPrimary,
              )
              Text(
                text = stringResource(R.string.decoy_pin_row_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
              )
            }
            IconButton(
              onClick = { onRemoveDecoyPin(entry.id) },
              modifier = Modifier.testTag("decoy_pin_delete_${entry.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                tint = RoseDanger,
              )
            }
          }
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(6.dp))
      Button(
        onClick = { showAddDialog = true },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("add_fake_pin_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Add,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.decoy_add_fake_pin),
          color = MaterialTheme.colorScheme.onPrimary,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }

    if (decoyPins.size >= 2) {
      item {
        OutlinedButton(
          onClick = onClearAllDecoyPins,
          border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.6f)),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clear_all_fake_pins_button"),
        ) {
          Text(
            text = stringResource(R.string.decoy_clear_all),
            color = RoseDanger,
          )
        }
      }
    }
  }

  if (showAddDialog) {
    AddFakePinDialog(
      onDismiss = { showAddDialog = false },
      onAdd = { pin ->
        val err = onAddDecoyPin(pin)
        if (err == null) showAddDialog = false
        err
      },
    )
  }
}

@Composable
private fun AddFakePinDialog(
  onDismiss: () -> Unit,
  onAdd: (String) -> String?,
) {
  var fakePin by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    title = { Text(stringResource(R.string.decoy_add_fake_pin), color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.decoy_add_dialog_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = fakePin,
          onValueChange = {
            if (it.length <= 8 && it.all(Char::isDigit)) {
              fakePin = it
              error = null
            }
          },
          label = { Text(stringResource(R.string.decoy_pin_input_label)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("fake_pin_input"),
        )
        error?.let { Text(it, color = RoseDanger, style = MaterialTheme.typography.bodyMedium) }
      }
    },
    confirmButton = {
      Button(
        onClick = { error = onAdd(fakePin) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        modifier = Modifier.testTag("fake_pin_save_button"),
      ) {
        Text(stringResource(R.string.action_save), color = MaterialTheme.colorScheme.onPrimary)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}
