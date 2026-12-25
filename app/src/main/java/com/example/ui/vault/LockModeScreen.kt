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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.security.AppLockMode
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LockModeScreen(
  selectedMode: AppLockMode,
  onSelectMode: (AppLockMode) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("lock_mode_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = stringResource(R.string.lock_mode_screen_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
      }
    }

    item {
      LockModeOptionCard(
        title = stringResource(R.string.lock_mode_basic_title),
        description = stringResource(R.string.lock_mode_basic_desc),
        selected = selectedMode == AppLockMode.BASIC,
        onClick = { onSelectMode(AppLockMode.BASIC) },
        preview = { BasicLockPreview() },
        testTag = "lock_mode_basic_card",
      )
    }

    item {
      LockModeOptionCard(
        title = stringResource(R.string.lock_mode_camouflage_title),
        description = stringResource(R.string.lock_mode_camouflage_desc),
        selected = selectedMode == AppLockMode.CAMOUFLAGE,
        onClick = { onSelectMode(AppLockMode.CAMOUFLAGE) },
        preview = { CamouflageLockPreview() },
        testTag = "lock_mode_camouflage_card",
      )
    }

    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = TealAccent,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.lock_mode_camouflage_hint),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun LockModeOptionCard(
  title: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  preview: @Composable () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(22.dp),
    color = if (selected) TealAccent.copy(alpha = 0.10f) else SurfaceElevated,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) TealAccent else OutlineSubtle.copy(alpha = 0.6f),
      ),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      preview()
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
        )
      }
      Checkbox(
        checked = selected,
        onCheckedChange = { onClick() },
        colors =
          CheckboxDefaults.colors(
            checkedColor = TealAccent,
            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
            uncheckedColor = TextMuted,
          ),
      )
    }
  }
}

@Composable
private fun BasicLockPreview() {
  Box(
    modifier =
      Modifier.size(86.dp)
        .clip(CircleShape)
        .background(SurfaceHigher)
        .border(1.dp, OutlineSubtle.copy(alpha = 0.7f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Box(
        modifier = Modifier.size(26.dp).clip(CircleShape).background(TealAccent.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Dialpad,
          contentDescription = null,
          tint = TealAccent,
          modifier = Modifier.size(16.dp),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("1", "2", "3").forEach { d ->
          Text(
            text = d,
            fontSize = 9.sp,
            fontFamily = JetBrainsMono,
            color = TextSecondary,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("4", "5", "6").forEach { d ->
          Text(
            text = d,
            fontSize = 9.sp,
            fontFamily = JetBrainsMono,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun CamouflageLockPreview() {
  Box(
    modifier =
      Modifier.size(86.dp)
        .clip(CircleShape)
        .background(Color(0xFF1F2630))
        .border(1.dp, OutlineSubtle.copy(alpha = 0.7f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.padding(horizontal = 7.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFF6F7FB))
          .padding(horizontal = 7.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "keeps stopping",
        fontSize = 6.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF1F2329),
        maxLines = 1,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.Info,
          contentDescription = null,
          tint = Color(0xFF475569),
          modifier = Modifier.size(7.dp),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(text = "App info", fontSize = 6.sp, color = Color(0xFF282C34))
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = null,
          tint = Color(0xFF475569),
          modifier = Modifier.size(7.dp),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(text = "Close app", fontSize = 6.sp, color = Color(0xFF282C34))
      }
    }
  }
}
