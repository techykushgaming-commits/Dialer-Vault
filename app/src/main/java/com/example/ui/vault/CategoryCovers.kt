package com.example.ui.vault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class CoverFamily {
  INDIGO_RIBBON,
  EMERALD_SOFT,
  GLASS_DUOTONE,
  VIVID_GLOW,
}

data class CategoryCoverStyle(
  val key: String,
  val label: String,
  val family: CoverFamily,
  val icon: ImageVector,
  val bgStart: Color,
  val bgEnd: Color,
  val accentColor: Color,
  val iconTint: Color = Color.White,
)

object CategoryCoverCatalog {
  val all: List<CategoryCoverStyle> =
    listOf(
      // Glassmorphic duotone set (soft dark tinted tiles with glowing layered shapes)
      CategoryCoverStyle(
        key = "glass_audio",
        label = "Audio Coral",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.GraphicEq,
        bgStart = Color(0xFF2B1A22),
        bgEnd = Color(0xFF1A1015),
        accentColor = Color(0xFFFF6B8A),
        iconTint = Color(0xFFFFE6EC),
      ),
      CategoryCoverStyle(
        key = "glass_photos",
        label = "Photos Ocean",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.PhotoLibrary,
        bgStart = Color(0xFF14243A),
        bgEnd = Color(0xFF0E1726),
        accentColor = Color(0xFF3FA9F5),
        iconTint = Color(0xFFE4F4FF),
      ),
      CategoryCoverStyle(
        key = "glass_video",
        label = "Video Lime",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.Videocam,
        bgStart = Color(0xFF162C1E),
        bgEnd = Color(0xFF0F1D14),
        accentColor = Color(0xFF53E07A),
        iconTint = Color(0xFFE6FFEC),
      ),
      CategoryCoverStyle(
        key = "glass_docs",
        label = "Documents Violet",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.Description,
        bgStart = Color(0xFF211B38),
        bgEnd = Color(0xFF141126),
        accentColor = Color(0xFFA28BFF),
        iconTint = Color(0xFFF0ECFF),
      ),
      CategoryCoverStyle(
        key = "glass_contacts",
        label = "Contacts Peach",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.Person,
        bgStart = Color(0xFF2E1F1A),
        bgEnd = Color(0xFF1C1310),
        accentColor = Color(0xFFFFA07A),
        iconTint = Color(0xFFFFEFE8),
      ),
      CategoryCoverStyle(
        key = "glass_notes",
        label = "Notes Mint",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.EditNote,
        bgStart = Color(0xFF142B26),
        bgEnd = Color(0xFF0D1D19),
        accentColor = Color(0xFF4FD6B5),
        iconTint = Color(0xFFE3FFF7),
      ),
      CategoryCoverStyle(
        key = "glass_trash",
        label = "Archive Amber",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.DeleteOutline,
        bgStart = Color(0xFF302315),
        bgEnd = Color(0xFF1D150D),
        accentColor = Color(0xFFFFB454),
        iconTint = Color(0xFFFFF3E0),
      ),
      CategoryCoverStyle(
        key = "glass_vault",
        label = "Shield Cyan",
        family = CoverFamily.GLASS_DUOTONE,
        icon = Icons.Rounded.Shield,
        bgStart = Color(0xFF102A33),
        bgEnd = Color(0xFF0B1B22),
        accentColor = Color(0xFF2BD9E8),
        iconTint = Color(0xFFE2FCFF),
      ),
      // Emerald / Teal gradient set
      CategoryCoverStyle(
        key = "emerald_photos",
        label = "Emerald Photos",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.Image,
        bgStart = Color(0xFF63DC96),
        bgEnd = Color(0xFF0D7C5F),
        accentColor = Color(0xFF2AC48A),
      ),
      CategoryCoverStyle(
        key = "emerald_play",
        label = "Emerald Play",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.PlayArrow,
        bgStart = Color(0xFF56DA9A),
        bgEnd = Color(0xFF0C745D),
        accentColor = Color(0xFF22BC88),
      ),
      CategoryCoverStyle(
        key = "emerald_music",
        label = "Emerald Music",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.MusicNote,
        bgStart = Color(0xFF4FD6A8),
        bgEnd = Color(0xFF0B6F5F),
        accentColor = Color(0xFF1AB896),
      ),
      CategoryCoverStyle(
        key = "emerald_docs",
        label = "Emerald Files",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.Description,
        bgStart = Color(0xFF5CDFA0),
        bgEnd = Color(0xFF0D765A),
        accentColor = Color(0xFF2CC98F),
      ),
      CategoryCoverStyle(
        key = "emerald_person",
        label = "Emerald Contacts",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.Person,
        bgStart = Color(0xFF60D99E),
        bgEnd = Color(0xFF0C705C),
        accentColor = Color(0xFF28BF8D),
      ),
      CategoryCoverStyle(
        key = "emerald_cards",
        label = "Emerald Albums",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.Collections,
        bgStart = Color(0xFF58D9B0),
        bgEnd = Color(0xFF0A6A63),
        accentColor = Color(0xFF20BCA0),
      ),
      CategoryCoverStyle(
        key = "emerald_trash",
        label = "Emerald Trash",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.DeleteOutline,
        bgStart = Color(0xFF55DB92),
        bgEnd = Color(0xFF0B7256),
        accentColor = Color(0xFF25BE84),
      ),
      CategoryCoverStyle(
        key = "emerald_lock",
        label = "Emerald Lock",
        family = CoverFamily.EMERALD_SOFT,
        icon = Icons.Rounded.Lock,
        bgStart = Color(0xFF4FD0AE),
        bgEnd = Color(0xFF0B6761),
        accentColor = Color(0xFF1CB39A),
      ),
      // Royal Indigo ribbon set
      CategoryCoverStyle(
        key = "indigo_photos",
        label = "Blue Photos",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.Image,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_video",
        label = "Blue Video",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.Videocam,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_music",
        label = "Blue Music",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.MusicNote,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_files",
        label = "Blue Files",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.FileCopy,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_person",
        label = "Blue Contacts",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.Person,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_notes",
        label = "Blue Notes",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.Article,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_trash",
        label = "Blue Trash",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.DeleteOutline,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      CategoryCoverStyle(
        key = "indigo_star",
        label = "Blue Starred",
        family = CoverFamily.INDIGO_RIBBON,
        icon = Icons.Rounded.Star,
        bgStart = Color(0xFF5272F5),
        bgEnd = Color(0xFF3347C2),
        accentColor = Color(0xFF7B95FF),
      ),
      // Vivid modern glow accents
      CategoryCoverStyle(
        key = "vivid_favorites",
        label = "Favorites Rose",
        family = CoverFamily.VIVID_GLOW,
        icon = Icons.Rounded.Favorite,
        bgStart = Color(0xFFFF6B9E),
        bgEnd = Color(0xFFC92C6D),
        accentColor = Color(0xFFFFB0C9),
      ),
      CategoryCoverStyle(
        key = "vivid_gold",
        label = "Important Gold",
        family = CoverFamily.VIVID_GLOW,
        icon = Icons.Rounded.Star,
        bgStart = Color(0xFFFFB74D),
        bgEnd = Color(0xFFD97706),
        accentColor = Color(0xFFFFE1A8),
      ),
      CategoryCoverStyle(
        key = "vivid_travel",
        label = "Travel Sky",
        family = CoverFamily.VIVID_GLOW,
        icon = Icons.Rounded.Flight,
        bgStart = Color(0xFF38BDF8),
        bgEnd = Color(0xFF026AA2),
        accentColor = Color(0xFFBAE6FD),
      ),
      CategoryCoverStyle(
        key = "vivid_work",
        label = "Work Plum",
        family = CoverFamily.VIVID_GLOW,
        icon = Icons.Rounded.Work,
        bgStart = Color(0xFFA78BFA),
        bgEnd = Color(0xFF5B21B6),
        accentColor = Color(0xFFDDD6FE),
      ),
    )

  private val byKey: Map<String, CategoryCoverStyle> = all.associateBy { it.key }

  fun find(key: String?): CategoryCoverStyle? = if (key.isNullOrBlank()) null else byKey[key]
}

@Composable
fun CategoryCoverTile(
  style: CategoryCoverStyle,
  modifier: Modifier = Modifier,
  size: Dp = 64.dp,
) {
  val corner = size * 0.24f
  val innerShape = RoundedCornerShape(corner)

  Box(
    modifier =
      modifier
        .size(size)
        .clip(innerShape)
        .background(Brush.linearGradient(listOf(style.bgStart, style.bgEnd)))
        .border(
          width = 1.dp,
          brush =
            Brush.linearGradient(
              listOf(
                Color.White.copy(
                  alpha = if (style.family == CoverFamily.GLASS_DUOTONE) 0.14f else 0.26f
                ),
                Color.Transparent,
              )
            ),
          shape = innerShape,
        )
        .semantics { contentDescription = style.label },
    contentAlignment = Alignment.Center,
  ) {
    when (style.family) {
      CoverFamily.INDIGO_RIBBON -> {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = size * 0.14f)
              .background(Color.White.copy(alpha = 0.16f))
        )
        Icon(
          imageVector = style.icon,
          contentDescription = null,
          tint = style.iconTint,
          modifier = Modifier.size(size * 0.50f),
        )
      }
      CoverFamily.EMERALD_SOFT -> {
        Box(
          modifier =
            Modifier.size(size * 0.66f)
              .clip(RoundedCornerShape(size * 0.20f))
              .background(
                Brush.verticalGradient(
                  listOf(
                    Color.White.copy(alpha = 0.26f),
                    style.accentColor.copy(alpha = 0.28f),
                  )
                )
              )
        )
        Icon(
          imageVector = style.icon,
          contentDescription = null,
          tint = style.iconTint,
          modifier = Modifier.size(size * 0.42f),
        )
      }
      CoverFamily.GLASS_DUOTONE -> {
        // Ambient radial color halo
        Box(
          modifier =
            Modifier.size(size * 0.80f)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  listOf(style.accentColor.copy(alpha = 0.42f), Color.Transparent)
                )
              )
        )
        // Rotated translucent back card for layered glass depth
        Box(
          modifier =
            Modifier.size(size * 0.50f)
              .rotate(-12f)
              .clip(RoundedCornerShape(size * 0.14f))
              .background(style.accentColor.copy(alpha = 0.55f))
        )
        // Frosted front badge holding crisp icon
        Box(
          modifier =
            Modifier.size(size * 0.50f)
              .rotate(4f)
              .clip(RoundedCornerShape(size * 0.14f))
              .background(
                Brush.linearGradient(
                  listOf(
                    Color.White.copy(alpha = 0.34f),
                    style.accentColor.copy(alpha = 0.85f),
                  )
                )
              )
              .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = 0.45f),
                shape = RoundedCornerShape(size * 0.14f),
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.iconTint,
            modifier = Modifier.size(size * 0.30f).rotate(-4f),
          )
        }
      }
      CoverFamily.VIVID_GLOW -> {
        Box(
          modifier =
            Modifier.size(size * 0.74f)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  listOf(style.accentColor.copy(alpha = 0.45f), Color.Transparent)
                )
              )
        )
        Box(
          modifier =
            Modifier.size(size * 0.60f)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.18f))
              .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.30f),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.iconTint,
            modifier = Modifier.size(size * 0.34f),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeCategoryCoverSheet(
  categoryName: String,
  selectedCoverKey: String?,
  onDismiss: () -> Unit,
  onSelectCover: (String?) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SurfaceElevated,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)
    ) {
      Text(
        text = stringResource(R.string.change_cover_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = categoryName,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(14.dp))

      // Option to clear custom cover and fall back to latest media thumbnail
      val autoSelected = selectedCoverKey == null
      Surface(
        onClick = { onSelectCover(null) },
        shape = RoundedCornerShape(14.dp),
        color = if (autoSelected) TealAccent.copy(alpha = 0.16f) else SurfaceHigher,
        border =
          BorderStroke(
            width = 1.dp,
            color = if (autoSelected) TealAccent else OutlineSubtle.copy(alpha = 0.55f),
          ),
        modifier = Modifier.fillMaxWidth().testTag("cover_option_auto"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = if (autoSelected) TealAccent else TextSecondary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = stringResource(R.string.change_cover_auto),
            style = MaterialTheme.typography.titleSmall,
            color = if (autoSelected) TextPrimary else TextSecondary,
            modifier = Modifier.weight(1f),
          )
          if (autoSelected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Selected",
              tint = TealAccent,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        items(CategoryCoverCatalog.all, key = { it.key }) { style ->
          val isSelected = selectedCoverKey == style.key
          Box(
            modifier =
              Modifier.aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .border(
                  width = if (isSelected) 2.5.dp else 0.dp,
                  color = if (isSelected) TealAccent else Color.Transparent,
                  shape = RoundedCornerShape(18.dp),
                )
                .clickable { onSelectCover(style.key) }
                .padding(if (isSelected) 3.dp else 0.dp)
                .testTag("cover_tile_${style.key}"),
            contentAlignment = Alignment.Center,
          ) {
            CategoryCoverTile(
              style = style,
              size = 68.dp,
              modifier = Modifier.fillMaxSize(),
            )
            if (isSelected) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(TealAccent),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = "Selected",
                  tint = Color.Black,
                  modifier = Modifier.size(13.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}
