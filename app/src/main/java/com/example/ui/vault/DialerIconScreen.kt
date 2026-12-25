package com.example.ui.vault

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.DialerIconManager
import com.example.security.DialerIconOption
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DialerIconScreen(onBack: () -> Unit) {
  BackHandler { onBack() }

  val context = LocalContext.current
  var activeIcon by remember { mutableStateOf(DialerIconManager.getActiveIcon(context)) }
  var selectedKey by remember { mutableStateOf(activeIcon.key) }
  val pendingOption = remember(selectedKey) { DialerIconManager.findByKey(selectedKey) }
  val hasChanges = pendingOption.key != activeIcon.key

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("dialer_icon_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.viewer_back_cd),
          tint = TextPrimary,
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.dialer_icon_screen_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier.weight(1f).fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      contentPadding = PaddingValues(bottom = 16.dp),
    ) {
      // Current Active Icon Hero Preview Card
      item(span = { GridItemSpan(maxLineSpan) }, key = "current_icon_card") {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("dialer_icon_current_card"),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              DialerIconArtwork(option = activeIcon, size = 76.dp)
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
              Surface(
                shape = CircleShape,
                color = TealAccent.copy(alpha = 0.16f),
              ) {
                Text(
                  text = stringResource(R.string.dialer_icon_current_label).uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = TealAccent,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = activeIcon.label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = activeIcon.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      }

      item(span = { GridItemSpan(maxLineSpan) }, key = "choose_header") {
        Text(
          text = stringResource(R.string.dialer_icon_choose_header).uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = TealAccent,
          modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
      }

      items(DialerIconManager.options, key = { it.key }) { option ->
        val isActive = option.key == activeIcon.key
        val isSelected = option.key == selectedKey
        Surface(
          onClick = { selectedKey = option.key },
          shape = RoundedCornerShape(20.dp),
          color = if (isSelected) SurfaceHigher else SurfaceElevated,
          border =
            BorderStroke(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) TealAccent else OutlineSubtle.copy(alpha = 0.55f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("dialer_icon_option_${option.key}"),
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            if (isSelected) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(TealAccent),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = "Selected",
                  tint = Color.Black,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              DialerIconArtwork(option = option, size = 68.dp)
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text =
                  if (isActive) stringResource(R.string.dialer_icon_applied)
                  else option.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) TealAccent else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      item(span = { GridItemSpan(maxLineSpan) }, key = "refresh_note") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = SurfaceElevated.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = TextMuted,
              modifier = Modifier.size(16.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.dialer_icon_refresh_note),
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
        }
      }
    }

    Button(
      onClick = {
        DialerIconManager.applyIcon(context, pendingOption)
        activeIcon = pendingOption
        Toast.makeText(
            context,
            context.getString(R.string.dialer_icon_updated_toast, pendingOption.label),
            Toast.LENGTH_LONG,
          )
          .show()
      },
      enabled = hasChanges,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = TealAccent,
          disabledContainerColor = SurfaceElevated,
        ),
      shape = RoundedCornerShape(16.dp),
      modifier =
        Modifier.fillMaxWidth()
          .padding(bottom = 16.dp, top = 6.dp)
          .height(52.dp)
          .testTag("dialer_icon_apply_button"),
    ) {
      Text(
        text =
          if (hasChanges) "${stringResource(R.string.dialer_icon_apply)}: ${pendingOption.label}"
          else stringResource(R.string.dialer_icon_applied),
        color = if (hasChanges) MaterialTheme.colorScheme.onPrimary else TextMuted,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

@Composable
fun DialerIconArtwork(
  option: DialerIconOption,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(size * 0.24f)
  Box(
    modifier =
      modifier
        .size(size)
        .clip(shape)
        .border(width = 0.75.dp, color = Color.White.copy(alpha = 0.14f), shape = shape),
    contentAlignment = Alignment.Center,
  ) {
    if (option.rasterPreviewRes != null) {
      Image(
        painter = painterResource(id = option.rasterPreviewRes),
        contentDescription = option.label,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Image(
        painter = painterResource(id = option.backgroundDrawableRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      option.foregroundDrawableRes?.let { fgRes ->
        // Adaptive icons are 108dp with a 72dp visible center; zoom gently to match launcher framing
        Image(
          painter = painterResource(id = fgRes),
          contentDescription = option.label,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(size * 1.48f),
        )
      }
    }
  }
}
