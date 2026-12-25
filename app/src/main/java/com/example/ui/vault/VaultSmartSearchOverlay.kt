package com.example.ui.vault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VaultMediaKind
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.data.mediaKind
import com.example.ui.FormatUtils
import com.example.ui.VaultUiState
import com.example.ui.theme.AlbumAccents
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BgGradientTop
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class SmartSearchFilter {
  ALL,
  PHOTOS,
  VIDEOS,
  AUDIO,
  FILES,
  NOTES,
  CATEGORIES,
}

private data class CategorySearchResult(
  val id: Long,
  val name: String,
  val groupName: String?,
  val itemCount: Int,
  val accent: Color,
)

private val QuickSmartQueries = listOf("Videos", "Photos", "Audio", "PDF", "Large", "Today", "Pinned")

private const val LARGE_FILE_BYTES = 10L * 1024L * 1024L
private const val SMALL_FILE_BYTES = 500L * 1024L
private const val WEEK_MILLIS = 7L * 24L * 60L * 60L * 1000L
private const val MONTH_MILLIS = 30L * 24L * 60L * 60L * 1000L

@Composable
fun VaultSmartSearchOverlay(
  superCategories: List<VaultSuperCategoryEntity>,
  albums: List<VaultAlbumEntity>,
  activeMedia: List<VaultMediaEntity>,
  notes: List<VaultNoteEntity>,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onClose: () -> Unit,
  onOpenCategory: (Long) -> Unit,
  onOpenMedia: (VaultMediaEntity) -> Unit,
  onOpenNote: (VaultNoteEntity) -> Unit,
) {
  BackHandler { onClose() }

  var query by remember { mutableStateOf("") }
  var activeFilter by remember { mutableStateOf(SmartSearchFilter.ALL) }
  val focusRequester = remember { FocusRequester() }
  val focusManager = LocalFocusManager.current

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }

  val groupById = remember(superCategories) { superCategories.associateBy { it.id } }
  val albumById = remember(albums) { albums.associateBy { it.id } }
  val generalLabel = stringResource(R.string.category_general)
  val nowMs = remember { System.currentTimeMillis() }

  val tokens by remember(query) {
    derivedStateOf {
      query
        .trim()
        .lowercase(Locale.getDefault())
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
    }
  }

  val tealColor = TealAccent
  val albumPalette = AlbumAccents
  val allCategoryResults =
    remember(albums, activeMedia, groupById, generalLabel, tealColor, albumPalette) {
      val mediaCountByAlbum = activeMedia.groupingBy { it.albumId ?: VaultUiState.GENERAL_CATEGORY_ID }.eachCount()
      buildList {
        val generalCount = mediaCountByAlbum[VaultUiState.GENERAL_CATEGORY_ID] ?: 0
        if (generalCount > 0 || albums.isEmpty()) {
          add(
            CategorySearchResult(
              id = VaultUiState.GENERAL_CATEGORY_ID,
              name = generalLabel,
              groupName = null,
              itemCount = generalCount,
              accent = tealColor,
            )
          )
        }
        albums.forEach { album ->
          add(
            CategorySearchResult(
              id = album.id,
              name = album.name,
              groupName = album.superCategoryId?.let { groupById[it]?.name },
              itemCount = mediaCountByAlbum[album.id] ?: 0,
              accent = albumPalette[album.accentIndex % albumPalette.size],
            )
          )
        }
      }
    }

  val matchedCategories by remember(allCategoryResults, tokens) {
    derivedStateOf {
      if (tokens.isEmpty()) {
        allCategoryResults
      } else {
        allCategoryResults.filter { cat ->
          val index =
            buildString {
              append(cat.name)
              append(' ')
              if (!cat.groupName.isNullOrBlank()) {
                append(cat.groupName)
                append(' ')
              }
              append("category folder album ")
              if (cat.itemCount == 0) append("empty")
            }.lowercase(Locale.getDefault())
          tokens.all { token -> index.contains(token) }
        }
      }
    }
  }

  val matchedMediaAll by remember(activeMedia, albumById, groupById, generalLabel, tokens, nowMs) {
    derivedStateOf {
      if (tokens.isEmpty()) {
        activeMedia
      } else {
        activeMedia.filter { item ->
          val album = item.albumId?.let { albumById[it] }
          val catName = album?.name ?: generalLabel
          val groupName = album?.superCategoryId?.let { groupById[it]?.name }.orEmpty()
          val kind = item.mediaKind()
          val index =
            buildMediaSearchIndex(
              item = item,
              kind = kind,
              categoryName = catName,
              groupName = groupName,
              nowMs = nowMs,
            )
          tokens.all { token -> index.contains(token) }
        }
      }
    }
  }

  val matchedNotes by remember(notes, tokens, nowMs) {
    derivedStateOf {
      if (tokens.isEmpty()) {
        notes
      } else {
        notes.filter { note ->
          val index =
            buildString {
              append(note.title)
              append(' ')
              append(note.content)
              append(" note notes ")
              if (note.isPinned) append("pinned pin star ")
              append(buildDateKeywords(note.updatedAt, nowMs))
            }.lowercase(Locale.getDefault())
          tokens.all { token -> index.contains(token) }
        }
      }
    }
  }

  val filteredMedia by remember(matchedMediaAll, activeFilter) {
    derivedStateOf {
      when (activeFilter) {
        SmartSearchFilter.ALL -> matchedMediaAll
        SmartSearchFilter.PHOTOS -> matchedMediaAll.filter { it.mediaKind() == VaultMediaKind.IMAGE }
        SmartSearchFilter.VIDEOS -> matchedMediaAll.filter { it.mediaKind() == VaultMediaKind.VIDEO }
        SmartSearchFilter.AUDIO -> matchedMediaAll.filter { it.mediaKind() == VaultMediaKind.AUDIO }
        SmartSearchFilter.FILES -> matchedMediaAll.filter { it.mediaKind() == VaultMediaKind.FILE }
        SmartSearchFilter.NOTES,
        SmartSearchFilter.CATEGORIES -> emptyList()
      }
    }
  }

  val visibleCategories =
    if (activeFilter == SmartSearchFilter.ALL || activeFilter == SmartSearchFilter.CATEGORIES) {
      matchedCategories
    } else {
      emptyList()
    }

  val visibleNotes =
    if (activeFilter == SmartSearchFilter.ALL || activeFilter == SmartSearchFilter.NOTES) {
      matchedNotes
    } else {
      emptyList()
    }

  val hasQuery = tokens.isNotEmpty()
  val isVaultCompletelyEmpty = activeMedia.isEmpty() && notes.isEmpty() && albums.isEmpty()
  val totalVisibleMatches = visibleCategories.size + filteredMedia.size + visibleNotes.size

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(BgGradientTop, ObsidianBg)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("smart_search_overlay")
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Search Header Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("smart_search_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.45f)),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              tint = TealAccent,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
              if (query.isEmpty()) {
                Text(
                  text = stringResource(R.string.search_placeholder),
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(TealAccent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("smart_search_input"),
              )
            }
            AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
              IconButton(
                onClick = { query = "" },
                modifier = Modifier.testTag("smart_search_clear_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = stringResource(R.string.search_clear_cd),
                  tint = TextSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
      }

      // Smart Filter Chips
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SmartSearchFilter.entries.forEach { filter ->
          val baseLabel =
            when (filter) {
              SmartSearchFilter.ALL -> stringResource(R.string.filter_all)
              SmartSearchFilter.PHOTOS -> stringResource(R.string.filter_photos)
              SmartSearchFilter.VIDEOS -> stringResource(R.string.filter_videos)
              SmartSearchFilter.AUDIO -> stringResource(R.string.filter_audio)
              SmartSearchFilter.FILES -> stringResource(R.string.filter_files)
              SmartSearchFilter.NOTES -> stringResource(R.string.search_filter_notes)
              SmartSearchFilter.CATEGORIES -> stringResource(R.string.search_filter_categories)
            }
          val count =
            when (filter) {
              SmartSearchFilter.ALL -> matchedCategories.size + matchedMediaAll.size + matchedNotes.size
              SmartSearchFilter.PHOTOS -> matchedMediaAll.count { it.mediaKind() == VaultMediaKind.IMAGE }
              SmartSearchFilter.VIDEOS -> matchedMediaAll.count { it.mediaKind() == VaultMediaKind.VIDEO }
              SmartSearchFilter.AUDIO -> matchedMediaAll.count { it.mediaKind() == VaultMediaKind.AUDIO }
              SmartSearchFilter.FILES -> matchedMediaAll.count { it.mediaKind() == VaultMediaKind.FILE }
              SmartSearchFilter.NOTES -> matchedNotes.size
              SmartSearchFilter.CATEGORIES -> matchedCategories.size
            }
          val label = if (hasQuery || count > 0) "$baseLabel · $count" else baseLabel
          FilterChip(
            selected = activeFilter == filter,
            onClick = { activeFilter = filter },
            label = { Text(label, maxLines = 1) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = TealAccent.copy(alpha = 0.2f),
                selectedLabelColor = TealAccent,
                labelColor = TextSecondary,
              ),
            border =
              FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = activeFilter == filter,
                borderColor = OutlineSubtle,
                selectedBorderColor = TealAccent,
              ),
            modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      if (hasQuery && totalVisibleMatches > 0) {
        Text(
          text = stringResource(R.string.search_results_count, totalVisibleMatches),
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Quick Smart Suggestions when query is empty
        if (!hasQuery && activeFilter == SmartSearchFilter.ALL) {
          item(key = "quick_suggestions") {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.AutoAwesome,
                  contentDescription = null,
                  tint = TealAccent,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.search_suggestions_header),
                  style = MaterialTheme.typography.titleSmall,
                  color = TextSecondary,
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                QuickSmartQueries.forEach { suggestion ->
                  Surface(
                    onClick = { query = suggestion },
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceHigher,
                    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f)),
                    modifier = Modifier.height(48.dp).testTag("search_suggestion_${suggestion.lowercase()}"),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                      Text(
                        text = suggestion,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (isVaultCompletelyEmpty && !hasQuery) {
          item(key = "empty_vault") {
            SearchEmptyMessage(
              title = stringResource(R.string.search_empty_vault_title),
              subtitle = stringResource(R.string.search_empty_vault_subtitle),
            )
          }
        } else if (totalVisibleMatches == 0) {
          item(key = "no_matches") {
            SearchEmptyMessage(
              title = stringResource(R.string.search_no_results_title),
              subtitle = stringResource(R.string.search_no_results_subtitle),
            )
          }
        } else {
          // Categories section
          if (visibleCategories.isNotEmpty() && (hasQuery || activeFilter == SmartSearchFilter.CATEGORIES)) {
            item(key = "header_categories") {
              SearchSectionHeader(stringResource(R.string.search_section_categories, visibleCategories.size))
            }
            items(visibleCategories, key = { "cat_${it.id}" }) { cat ->
              SearchCategoryRow(
                category = cat,
                onClick = { onOpenCategory(cat.id) },
              )
            }
          }

          // Media & Files section
          if (filteredMedia.isNotEmpty()) {
            val mediaToShow = if (hasQuery || activeFilter != SmartSearchFilter.ALL) filteredMedia else filteredMedia.take(8)
            item(key = "header_media") {
              SearchSectionHeader(
                if (hasQuery || activeFilter != SmartSearchFilter.ALL) {
                  stringResource(R.string.search_section_media, filteredMedia.size)
                } else {
                  stringResource(R.string.search_recent_header)
                }
              )
            }
            items(mediaToShow, key = { "media_${it.id}" }) { item ->
              val catName = item.albumId?.let { albumById[it]?.name } ?: generalLabel
              SearchMediaRow(
                item = item,
                categoryName = catName,
                loadThumbnail = loadThumbnail,
                onClick = {
                  focusManager.clearFocus()
                  onOpenMedia(item)
                },
              )
            }
          }

          // Notes section
          if (visibleNotes.isNotEmpty()) {
            val notesToShow = if (hasQuery || activeFilter != SmartSearchFilter.ALL) visibleNotes else visibleNotes.take(4)
            item(key = "header_notes") {
              SearchSectionHeader(stringResource(R.string.search_section_notes, visibleNotes.size))
            }
            items(notesToShow, key = { "note_${it.id}" }) { note ->
              SearchNoteRow(
                note = note,
                onClick = {
                  focusManager.clearFocus()
                  onOpenNote(note)
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchSectionHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = TextSecondary,
    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
  )
}

@Composable
private fun SearchCategoryRow(
  category: CategorySearchResult,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("search_result_category_${category.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(category.accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Folder,
          contentDescription = null,
          tint = category.accent,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = category.name,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val subtitle = buildString {
          if (!category.groupName.isNullOrBlank()) {
            append(category.groupName)
            append(" · ")
          }
          append(if (category.itemCount == 1) "1 item" else "${category.itemCount} items")
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SearchMediaRow(
  item: VaultMediaEntity,
  categoryName: String,
  loadThumbnail: suspend (VaultMediaEntity) -> Bitmap?,
  onClick: () -> Unit,
) {
  val kind = item.mediaKind()
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth().testTag("search_result_media_${item.id}"),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))) {
        DecryptedThumbnail(
          item = item,
          loadThumbnail = loadThumbnail,
          modifier = Modifier.fillMaxSize(),
        )
        if (kind == VaultMediaKind.VIDEO) {
          Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        val kindLabel =
          when (kind) {
            VaultMediaKind.VIDEO -> "Video"
            VaultMediaKind.IMAGE -> "Photo"
            VaultMediaKind.AUDIO -> "Audio"
            VaultMediaKind.FILE -> "File"
          }
        val meta = buildString {
          append(kindLabel)
          append(" · ")
          append(categoryName)
          append(" · ")
          append(FormatUtils.formatBytes(item.fileSizeBytes))
        }
        Text(
          text = meta,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = FormatUtils.formatShortDate(item.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary.copy(alpha = 0.75f),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun SearchNoteRow(
  note: VaultNoteEntity,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = SurfaceElevated,
    border =
      BorderStroke(
        1.dp,
        if (note.isPinned) AmberAccent.copy(alpha = 0.45f) else OutlineSubtle.copy(alpha = 0.55f),
      ),
    modifier = Modifier.fillMaxWidth().testTag("search_result_note_${note.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AmberAccent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.NoteAlt,
          contentDescription = null,
          tint = AmberAccent,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = note.title.ifBlank { "Untitled Note" },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (note.content.isNotBlank()) {
          Text(
            text = note.content.replace('\n', ' '),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = FormatUtils.formatRelativeTime(note.updatedAt),
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
          color = TextMuted,
        )
      }
    }
  }
}

@Composable
private fun SearchEmptyMessage(title: String, subtitle: String) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.size(64.dp).clip(CircleShape).background(SurfaceHigher),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.SearchOff,
        contentDescription = null,
        tint = TextMuted,
        modifier = Modifier.size(30.dp),
      )
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = TextPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = TextSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

private fun buildMediaSearchIndex(
  item: VaultMediaEntity,
  kind: VaultMediaKind,
  categoryName: String,
  groupName: String,
  nowMs: Long,
): String =
  buildString {
    append(item.displayName)
    append(' ')
    append(item.displayName.substringAfterLast('.', ""))
    append(' ')
    append(item.mimeType)
    append(' ')
    append(categoryName)
    append(' ')
    if (groupName.isNotBlank()) {
      append(groupName)
      append(' ')
    }
    when (kind) {
      VaultMediaKind.VIDEO -> append("video videos clip clips movie ")
      VaultMediaKind.IMAGE -> append("photo photos image images picture pictures pic pics ")
      VaultMediaKind.AUDIO -> append("audio music song songs voice recording track ")
      VaultMediaKind.FILE -> append("file files doc docs document documents attachment ")
    }
    if (item.fileSizeBytes >= LARGE_FILE_BYTES) {
      append("large big heavy ")
    } else if (item.fileSizeBytes < SMALL_FILE_BYTES) {
      append("small tiny light ")
    }
    if (item.width > 0 && item.height > 0) {
      when {
        item.height > item.width -> append("portrait vertical ")
        item.width > item.height -> append("landscape horizontal ")
        else -> append("square ")
      }
      if (item.width >= 3840 || item.height >= 3840) append("4k uhd hd ")
      else if (item.width >= 1280 || item.height >= 1280) append("hd ")
    }
    append(buildDateKeywords(item.createdAt, nowMs))
  }.lowercase(Locale.getDefault())

private fun buildDateKeywords(timestampMs: Long, nowMs: Long): String {
  val dateFmt = SimpleDateFormat("MMM MMMM yyyy d", Locale.getDefault())
  val itemCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
  val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
  val sameYear = itemCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
  val sameDay = sameYear && itemCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
  val yesterdayCal = Calendar.getInstance().apply {
    timeInMillis = nowMs
    add(Calendar.DAY_OF_YEAR, -1)
  }
  val isYesterday =
    itemCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
      itemCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
  val ageMs = (nowMs - timestampMs).coerceAtLeast(0L)
  return buildString {
    append(dateFmt.format(Date(timestampMs)))
    append(' ')
    if (sameDay) append("today recent ")
    if (isYesterday) append("yesterday recent ")
    if (ageMs <= WEEK_MILLIS) append("week recent ")
    if (ageMs <= MONTH_MILLIS) append("month ")
  }
}
