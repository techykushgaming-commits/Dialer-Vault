package com.example.ui.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VaultNoteEntity
import com.example.ui.FormatUtils
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultNotesTab(
  notes: List<VaultNoteEntity>,
  editingNote: VaultNoteEntity?,
  isCreatingNote: Boolean,
  onStartNewNote: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenNote: (VaultNoteEntity) -> Unit,
  onTogglePin: (VaultNoteEntity) -> Unit,
  onSaveNote: (existingId: Long?, title: String, content: String, isPinned: Boolean) -> Unit,
  onDeleteNote: (Long) -> Unit,
  onCloseEditor: () -> Unit,
) {
  if (isCreatingNote || editingNote != null) {
    NoteEditorView(
      note = editingNote,
      onSave = { title, content, isPinned -> onSaveNote(editingNote?.id, title, content, isPinned) },
      onDelete = editingNote?.let { n -> { onDeleteNote(n.id) } },
      onBack = onCloseEditor,
    )
    return
  }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.notes_title),
        style = MaterialTheme.typography.displayMedium,
        color = TextPrimary,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onOpenSearch,
        modifier = Modifier.testTag("notes_search_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = stringResource(R.string.search_cd),
          tint = TextSecondary,
        )
      }
    }

    if (notes.isEmpty()) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        VaultEmptyIllustrationCard(
          drawableRes = R.drawable.img_empty_notes,
          title = stringResource(R.string.notes_empty_title),
          subtitle = stringResource(R.string.notes_empty_subtitle),
          buttonLabel = "New Note",
          onAction = onStartNewNote,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        items(notes, key = { it.id }) { note ->
          Surface(
            onClick = { onOpenNote(note) },
            shape = RoundedCornerShape(18.dp),
            color = SurfaceElevated,
            border =
              BorderStroke(
                1.dp,
                if (note.isPinned) AmberAccent.copy(alpha = 0.45f)
                else OutlineSubtle.copy(alpha = 0.55f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("note_card_${note.id}"),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = note.title.ifBlank { "Untitled Note" },
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onTogglePin(note) }) {
                  Icon(
                    imageVector =
                      if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription =
                      if (note.isPinned) stringResource(R.string.note_unpin)
                      else stringResource(R.string.note_pin),
                    tint = if (note.isPinned) AmberAccent else TextMuted,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
              if (note.content.isNotBlank()) {
                Text(
                  text = note.content,
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextSecondary,
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = FormatUtils.formatRelativeTime(note.updatedAt),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = TextMuted,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NoteEditorView(
  note: VaultNoteEntity?,
  onSave: (String, String, Boolean) -> Unit,
  onDelete: (() -> Unit)?,
  onBack: () -> Unit,
) {
  var title by remember(note?.id) { mutableStateOf(note?.title.orEmpty()) }
  var content by remember(note?.id) { mutableStateOf(note?.content.orEmpty()) }
  var isPinned by remember(note?.id) { mutableStateOf(note?.isPinned ?: false) }

  BackHandler { onSave(title, content, isPinned) }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("note_editor_back_button")) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.viewer_back_cd),
          tint = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      IconButton(onClick = { isPinned = !isPinned }) {
        Icon(
          imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
          contentDescription =
            if (isPinned) stringResource(R.string.note_unpin)
            else stringResource(R.string.note_pin),
          tint = if (isPinned) AmberAccent else TextSecondary,
        )
      }
      if (onDelete != null) {
        IconButton(onClick = onDelete, modifier = Modifier.testTag("note_delete_button")) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = stringResource(R.string.note_delete),
            tint = RoseDanger,
          )
        }
      }
      Spacer(modifier = Modifier.width(4.dp))
      Button(
        onClick = { onSave(title, content, isPinned) },
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.height(48.dp).testTag("note_save_button"),
      ) {
        Text(stringResource(R.string.note_save), color = MaterialTheme.colorScheme.onPrimary)
      }
    }

    val fieldColors =
      OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TealAccent.copy(alpha = 0.6f),
        unfocusedBorderColor = OutlineSubtle.copy(alpha = 0.5f),
        focusedContainerColor = SurfaceElevated,
        unfocusedContainerColor = SurfaceElevated,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
      )

    OutlinedTextField(
      value = title,
      onValueChange = { title = it },
      placeholder = { Text(stringResource(R.string.note_title_hint), color = TextMuted) },
      textStyle = MaterialTheme.typography.titleLarge,
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      colors = fieldColors,
      modifier = Modifier.fillMaxWidth().testTag("note_title_input"),
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
      value = content,
      onValueChange = { content = it },
      placeholder = { Text(stringResource(R.string.note_content_hint), color = TextMuted) },
      textStyle = MaterialTheme.typography.bodyLarge,
      shape = RoundedCornerShape(16.dp),
      colors = fieldColors,
      modifier =
        Modifier.fillMaxWidth()
          .weight(1f)
          .padding(bottom = 16.dp)
          .testTag("note_content_input"),
    )
  }
}
