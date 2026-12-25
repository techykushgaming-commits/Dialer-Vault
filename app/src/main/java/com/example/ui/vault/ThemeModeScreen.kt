package com.example.ui.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.AppThemeMode
import com.example.ui.theme.DarkVaultPalette
import com.example.ui.theme.LightVaultPalette
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ThemeModeScreen(
  selectedMode: AppThemeMode,
  onSelectMode: (AppThemeMode) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("theme_mode_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(R.string.settings_theme_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }
    }

    item {
      ThemeModeOptionCard(
        icon = Icons.Outlined.DarkMode,
        title = stringResource(R.string.theme_mode_dark),
        subtitle = stringResource(R.string.theme_mode_dark_desc),
        selected = selectedMode == AppThemeMode.DARK,
        previewBg = DarkVaultPalette.obsidianBg,
        previewCard = DarkVaultPalette.surfaceElevated,
        previewAccent = DarkVaultPalette.tealAccent,
        onClick = { onSelectMode(AppThemeMode.DARK) },
        testTag = "theme_option_dark",
      )
    }

    item {
      ThemeModeOptionCard(
        icon = Icons.Outlined.LightMode,
        title = stringResource(R.string.theme_mode_light),
        subtitle = stringResource(R.string.theme_mode_light_desc),
        selected = selectedMode == AppThemeMode.LIGHT,
        previewBg = LightVaultPalette.obsidianBg,
        previewCard = LightVaultPalette.surfaceElevated,
        previewAccent = LightVaultPalette.tealAccent,
        onClick = { onSelectMode(AppThemeMode.LIGHT) },
        testTag = "theme_option_light",
      )
    }

    item {
      ThemeModeOptionCard(
        icon = Icons.Outlined.BrightnessAuto,
        title = stringResource(R.string.theme_mode_system),
        subtitle = stringResource(R.string.theme_mode_system_desc),
        selected = selectedMode == AppThemeMode.SYSTEM,
        previewBg = DarkVaultPalette.obsidianBg,
        previewCard = LightVaultPalette.surfaceElevated,
        previewAccent = TealAccent,
        isSplitPreview = true,
        onClick = { onSelectMode(AppThemeMode.SYSTEM) },
        testTag = "theme_option_system",
      )
    }
  }
}

@Composable
private fun ThemeModeOptionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  selected: Boolean,
  previewBg: Color,
  previewCard: Color,
  previewAccent: Color,
  isSplitPreview: Boolean = false,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = if (selected) TealAccent.copy(alpha = 0.10f) else SurfaceElevated,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.6f),
      ),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Mini swatch preview
      Box(
        modifier =
          Modifier.size(width = 52.dp, height = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(previewBg)
            .border(1.dp, OutlineSubtle.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
      ) {
        if (isSplitPreview) {
          Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxSize().background(DarkVaultPalette.obsidianBg))
            Box(modifier = Modifier.weight(1f).fillMaxSize().background(LightVaultPalette.obsidianBg))
          }
          Box(
            modifier =
              Modifier.align(Alignment.Center)
                .size(16.dp)
                .clip(CircleShape)
                .background(previewAccent),
          )
        } else {
          Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(previewCard),
            )
            Box(
              modifier =
                Modifier.width(24.dp)
                  .height(6.dp)
                  .clip(CircleShape)
                  .background(previewAccent),
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) TealAccent else TextSecondary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
        )
      }

      RadioButton(
        selected = selected,
        onClick = onClick,
        colors =
          RadioButtonDefaults.colors(
            selectedColor = TealAccent,
            unselectedColor = TextMuted,
          ),
      )
    }
  }
}
