package com.example.ui.dialer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DeviceContact
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ContactsTab(
  contacts: List<DeviceContact>,
  isLoading: Boolean,
  onPermissionGranted: () -> Unit,
  onExternalLaunch: () -> Unit,
  onCallNumber: (String) -> Unit,
  onLoadToKeypad: (String) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDeniedOnce by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var pickerContact by remember { mutableStateOf<DeviceContact?>(null) }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasPermission = granted
      if (granted) {
        onPermissionGranted()
      } else {
        permissionDeniedOnce = true
      }
    }

  LaunchedEffect(hasPermission) {
    if (hasPermission && contacts.isEmpty()) {
      onPermissionGranted()
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val nowGranted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (nowGranted != hasPermission) {
          hasPermission = nowGranted
          if (nowGranted) onPermissionGranted()
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = stringResource(R.string.tab_contacts),
          style = MaterialTheme.typography.displayMedium,
          color = TextPrimary,
        )
        if (hasPermission && contacts.isNotEmpty()) {
          Text(
            text = "${contacts.size} saved",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = TextMuted,
          )
        }
      }
      if (hasPermission) {
        IconButton(
          onClick = onPermissionGranted,
          modifier = Modifier.testTag("contacts_refresh_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = stringResource(R.string.contacts_refresh_cd),
            tint = TealAccent,
          )
        }
      }
    }

    if (!hasPermission) {
      ContactsPermissionCard(
        deniedOnce = permissionDeniedOnce,
        onAllowClick = {
          onExternalLaunch()
          permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        },
        onOpenSettings = {
          onExternalLaunch()
          val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
            }
          context.startActivity(intent)
        },
      )
      return@Column
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text(stringResource(R.string.contacts_search_hint), color = TextMuted) },
      leadingIcon = {
        Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = TextMuted)
      },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(onClick = { searchQuery = "" }) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.action_clear),
              tint = TextSecondary,
            )
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = EmeraldPrimary.copy(alpha = 0.6f),
          unfocusedBorderColor = OutlineSubtle.copy(alpha = 0.5f),
          focusedContainerColor = SurfaceElevated,
          unfocusedContainerColor = SurfaceElevated,
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
        ),
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("contacts_search_input"),
    )

    val filtered =
      remember(contacts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) contacts
        else {
          val qDigits = q.filter { it.isDigit() }
          contacts.filter { c ->
            c.displayName.lowercase().contains(q) ||
              c.phoneNumbers.any { p ->
                p.number.lowercase().contains(q) ||
                  (qDigits.isNotEmpty() && p.normalizedKey.contains(qDigits))
              }
          }
        }
      }

    when {
      isLoading && contacts.isEmpty() -> {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = EmeraldPrimary)
        }
      }
      contacts.isEmpty() -> {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Outlined.Contacts,
              contentDescription = null,
              tint = TextMuted,
              modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.contacts_empty_title),
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.contacts_empty_hint),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
      filtered.isEmpty() -> {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.contacts_no_matches),
            style = MaterialTheme.typography.titleMedium,
            color = TextSecondary,
          )
        }
      }
      else -> {
        val grouped =
          remember(filtered) {
            filtered.groupBy { contact ->
              val first = contact.displayName.firstOrNull()?.uppercaseChar()
              if (first != null && first in 'A'..'Z') first.toString() else "#"
            }
          }

        LazyColumn(
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          grouped.forEach { (letter, sectionContacts) ->
            item(key = "header_$letter") {
              Text(
                text = letter,
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldPrimary,
                modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 6.dp),
              )
            }
            items(sectionContacts, key = { it.id }) { contact ->
              ContactListRow(
                contact = contact,
                onRowClick = {
                  if (contact.phoneNumbers.size > 1) {
                    pickerContact = contact
                  } else {
                    onLoadToKeypad(contact.primaryNumber)
                  }
                },
                onCallClick = {
                  if (contact.phoneNumbers.size > 1) {
                    pickerContact = contact
                  } else {
                    onCallNumber(contact.primaryNumber)
                  }
                },
              )
              HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.25f))
            }
          }
        }
      }
    }
  }

  pickerContact?.let { contact ->
    AlertDialog(
      onDismissRequest = { pickerContact = null },
      containerColor = SurfaceElevated,
      title = { Text(contact.displayName, color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.contacts_choose_number),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          contact.phoneNumbers.forEach { phone ->
            Surface(
              onClick = {
                pickerContact = null
                onCallNumber(phone.number)
              },
              shape = RoundedCornerShape(14.dp),
              color = SurfaceHigher,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = phone.number,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = TextPrimary,
                  )
                  Text(
                    text = phone.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                  )
                }
                IconButton(
                  onClick = {
                    pickerContact = null
                    onLoadToKeypad(phone.number)
                  }
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Dialpad,
                    contentDescription = "Load to keypad",
                    tint = TextSecondary,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = stringResource(R.string.dialer_call_cd),
                  tint = EmeraldPrimary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { pickerContact = null }) {
          Text(stringResource(R.string.action_close), color = TextSecondary)
        }
      },
    )
  }
}

@Composable
fun ContactListRow(
  contact: DeviceContact,
  onRowClick: () -> Unit,
  onCallClick: () -> Unit,
) {
  Surface(
    onClick = onRowClick,
    color = Color.Transparent,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().testTag("contact_row_${contact.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ContactAvatar(contact = contact)
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = contact.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (contact.isStarred) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Filled.Star,
              contentDescription = "Favorite",
              tint = AmberAccent,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        val subtitle =
          if (contact.phoneNumbers.size > 1) {
            "${contact.primaryNumber} (+${contact.phoneNumbers.size - 1})"
          } else {
            val label = contact.phoneNumbers.firstOrNull()?.label.orEmpty()
            if (label.isNotEmpty()) "${contact.primaryNumber} · $label" else contact.primaryNumber
          }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(onClick = onCallClick) {
        Icon(
          imageVector = Icons.Filled.Call,
          contentDescription = stringResource(R.string.dialer_call_cd),
          tint = EmeraldPrimary,
        )
      }
    }
  }
}

@Composable
private fun ContactAvatar(contact: DeviceContact) {
  val accent = AlbumAccents[(contact.id.toInt() and Int.MAX_VALUE) % AlbumAccents.size]
  val initial = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
  Box(
    modifier =
      Modifier.size(44.dp)
        .clip(CircleShape)
        .background(accent.copy(alpha = 0.2f)),
    contentAlignment = Alignment.Center,
  ) {
    if (!contact.photoUri.isNullOrBlank()) {
      AsyncImage(
        model = contact.photoUri,
        contentDescription = contact.displayName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Text(
        text = initial,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = accent,
      )
    }
  }
}

@Composable
private fun ContactsPermissionCard(
  deniedOnce: Boolean,
  onAllowClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfaceElevated,
      border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(64.dp)
              .clip(CircleShape)
              .background(EmeraldPrimary.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Contacts,
            contentDescription = null,
            tint = EmeraldPrimary,
            modifier = Modifier.size(32.dp),
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = stringResource(R.string.contacts_permission_title),
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.contacts_permission_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
          onClick = onAllowClick,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("allow_contacts_button"),
        ) {
          Text(
            text = stringResource(R.string.contacts_permission_allow),
            color = Color(0xFF042214),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        if (deniedOnce) {
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_contacts_settings_button"),
          ) {
            Text(stringResource(R.string.contacts_permission_settings), color = TealAccent)
          }
        }
      }
    }
  }
}
