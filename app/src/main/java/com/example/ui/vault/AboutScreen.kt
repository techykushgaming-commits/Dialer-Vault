package com.example.ui.vault

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.DialerIconManager
import com.example.security.VaultPreferences
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHigher
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private val GoldStarCore = Color(0xFFFFCA28)
private val GoldStarBright = Color(0xFFFFF176)
private val GoldStarGlow = Color(0xFFFFB300)

@Composable
fun AboutScreen(
  onExternalLaunch: () -> Unit,
  onBack: () -> Unit,
  showBackButton: Boolean = true,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val prefs = remember { VaultPreferences(context) }
  val activeIcon = remember { DialerIconManager.getActiveIcon(context) }
  var givenRating by remember { mutableIntStateOf(prefs.givenStarRating) }
  var buildClickCount by remember { mutableIntStateOf(0) }
  var architectBypassActive by remember { mutableStateOf(prefs.architectBypassActive) }
  var showFeedbackDialog by remember { mutableStateOf(false) }
  var showRateDialog by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showBackButton) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.viewer_back_cd),
            tint = TextPrimary,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
      } else {
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = stringResource(R.string.about_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
    }

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
    ) {
      // Hero circular dialer icon + App version : 4.6.1
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier.size(176.dp).clip(CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            DialerIconArtwork(option = activeIcon, size = 176.dp)
          }
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = stringResource(R.string.about_app_version),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "App made by Kush Ofc😝",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = TealAccent,
          )
        }
      }

      // "Love this application?" card
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("about_love_card"),
        ) {
          Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(
              text = stringResource(R.string.about_love_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.about_love_body),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(
                onClick = { showFeedbackDialog = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.testTag("about_feedback_button"),
              ) {
                Text(
                  text = stringResource(R.string.about_feedback_action),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = TealAccent,
                  maxLines = 1,
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
              TextButton(
                onClick = { showRateDialog = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.testTag("about_rate_button"),
              ) {
                Text(
                  text = stringResource(R.string.about_rate_action),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = TealAccent,
                  maxLines = 1,
                )
              }
              if (givenRating > 0) {
                Spacer(modifier = Modifier.weight(1f))
                GivenStarsBadge(rating = givenRating)
              }
            }
          }
        }
      }

      // "Recommend to friends" card
      item {
        Surface(
          onClick = {
            try {
              onExternalLaunch()
              val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(
                    Intent.EXTRA_TEXT,
                    context.getString(R.string.about_recommend_share_text),
                  )
                }
              context.startActivity(Intent.createChooser(shareIntent, "Share"))
            } catch (_: Exception) {
              // No share target available
            }
          },
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("about_recommend_card"),
        ) {
          Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(
              text = stringResource(R.string.about_recommend_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.about_recommend_body),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }
      }

      // Spacer pushing Build Version toward bottom feel
      item { Spacer(modifier = Modifier.height(16.dp)) }

      // Clickable Build Version card with 7-click Architect bypass trigger
      item {
        Surface(
          onClick = {
            buildClickCount++
            val needed = 7
            if (buildClickCount >= 5 && buildClickCount < needed) {
              val remaining = needed - buildClickCount
              Toast.makeText(context, "$remaining more steps to developer options", Toast.LENGTH_SHORT).show()
            } else if (buildClickCount >= needed) {
              val newActive = !architectBypassActive
              architectBypassActive = newActive
              prefs.architectBypassActive = newActive
              buildClickCount = 0
              if (newActive) {
                Toast.makeText(
                  context,
                  "The Architect has bypassed all of your system defences, welcome, Kush, the Architect",
                  Toast.LENGTH_LONG,
                ).show()
              } else {
                Toast.makeText(
                  context,
                  "Architect bypass deactivated",
                  Toast.LENGTH_SHORT,
                ).show()
              }
            }
          },
          shape = RoundedCornerShape(18.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().testTag("about_build_version_card"),
        ) {
          Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(
              text = stringResource(R.string.about_build_version_label),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.about_build_version_value) + if (architectBypassActive) " (Architect Mode Active)" else "",
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
              color = if (architectBypassActive) TealAccent else TextMuted,
            )
          }
        }
      }
    }
  }

  if (showFeedbackDialog) {
    FakeFeedbackDialog(
      onDismiss = { showFeedbackDialog = false },
      onSend = {
        showFeedbackDialog = false
        Toast.makeText(
            context,
            context.getString(R.string.about_feedback_sent_toast),
            Toast.LENGTH_SHORT,
          )
          .show()
      },
    )
  }

  if (showRateDialog) {
    FakeRateStarsDialog(
      initialRating = givenRating,
      onDismiss = { showRateDialog = false },
      onSubmit = { stars ->
        givenRating = stars
        prefs.givenStarRating = stars
        showRateDialog = false
        Toast.makeText(
            context,
            context.getString(R.string.about_rate_sent_toast, stars),
            Toast.LENGTH_SHORT,
          )
          .show()
      },
    )
  }
}

@Composable
private fun FakeFeedbackDialog(
  onDismiss: () -> Unit,
  onSend: () -> Unit,
) {
  var text by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = stringResource(R.string.about_feedback_dialog_title),
        color = TextPrimary,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.about_feedback_dialog_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          placeholder = { Text(stringResource(R.string.about_feedback_hint), color = TextMuted) },
          minLines = 4,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth().testTag("about_feedback_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onSend,
        enabled = text.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
        modifier = Modifier.testTag("about_feedback_send_button"),
      ) {
        Text(
          text = stringResource(R.string.about_feedback_send),
          color = MaterialTheme.colorScheme.onPrimary,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}

@Composable
private fun GivenStarsBadge(rating: Int) {
  val infiniteTransition = rememberInfiniteTransition(label = "inline_star_shine")
  val shimmerPhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "inline_shimmer_phase",
    )

  Row(
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.padding(start = 6.dp)
        .semantics { contentDescription = "$rating out of 5 stars" }
        .testTag("about_given_stars_row"),
  ) {
    for (starIndex in 1..rating) {
      val wave = abs(((shimmerPhase * 5f - (starIndex - 1)) % 2f) - 1f)
      val sparkleAlpha = 0.45f + 0.55f * (1f - wave)

      Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val center = Offset(size.width / 2f, size.height / 2f)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    GoldStarBright.copy(alpha = 0.35f * sparkleAlpha),
                    GoldStarGlow.copy(alpha = 0.14f * sparkleAlpha),
                    Color.Transparent,
                  ),
                center = center,
                radius = size.minDimension * 0.55f,
              ),
            center = center,
            radius = size.minDimension * 0.55f,
          )
        }
        Icon(
          imageVector = Icons.Rounded.Star,
          contentDescription = null,
          tint = if (wave < 0.28f) GoldStarBright else GoldStarCore,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun FakeRateStarsDialog(
  initialRating: Int,
  onDismiss: () -> Unit,
  onSubmit: (Int) -> Unit,
) {
  var rating by remember { mutableIntStateOf(initialRating) }
  var rowWidthPx by remember { mutableIntStateOf(0) }

  val infiniteTransition = rememberInfiniteTransition(label = "star_shine")
  val shimmerPhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "shimmer_phase",
    )

  fun ratingForX(x: Float): Int {
    if (rowWidthPx <= 0) return 0
    val ratio = (x / rowWidthPx.toFloat()).coerceIn(0f, 0.9999f)
    return (ratio * 5f).toInt() + 1
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceElevated,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = stringResource(R.string.about_rate_dialog_title),
        color = TextPrimary,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.about_rate_dialog_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))

        // Interactive 5-star row supporting both horizontal sliding and single taps
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfaceHigher,
          border = BorderStroke(1.dp, if (rating > 0) GoldStarCore.copy(alpha = 0.4f) else OutlineSubtle.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp)
                .onSizeChanged { rowWidthPx = it.width }
                .pointerInput(Unit) {
                  detectTapGestures { offset -> rating = ratingForX(offset.x) }
                }
                .pointerInput(Unit) {
                  detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    rating = ratingForX(change.position.x)
                  }
                }
                .testTag("about_rate_stars_row"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            for (starIndex in 1..5) {
              ShiningStarItem(
                filled = starIndex <= rating,
                starIndex = starIndex,
                shimmerPhase = shimmerPhase,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text =
            when (rating) {
              0 -> stringResource(R.string.about_rate_prompt_zero)
              5 -> stringResource(R.string.about_rate_prompt_five)
              else -> "$rating / 5 ★"
            },
          style = MaterialTheme.typography.labelLarge,
          color = if (rating > 0) GoldStarCore else TextMuted,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(rating) },
        enabled = rating > 0,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (rating > 0) GoldStarCore else TealAccent,
          ),
        modifier = Modifier.testTag("about_rate_submit_button"),
      ) {
        Text(
          text = stringResource(R.string.about_rate_submit),
          color = Color.Black,
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel), color = TextSecondary)
      }
    },
  )
}

@Composable
private fun ShiningStarItem(
  filled: Boolean,
  starIndex: Int,
  shimmerPhase: Float,
) {
  val scale by
    animateFloatAsState(
      targetValue = if (filled) 1.15f else 1.0f,
      animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
      label = "star_scale_$starIndex",
    )

  // Stagger twinkle intensity across the lit stars
  val wave = abs(((shimmerPhase * 5f - (starIndex - 1)) % 2f) - 1f)
  val sparkleAlpha = if (filled) 0.45f + 0.55f * (1f - wave) else 0f

  Box(
    modifier = Modifier.size(48.dp).scale(scale).testTag("about_star_$starIndex"),
    contentAlignment = Alignment.Center,
  ) {
    if (filled) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        // Soft golden radial aura behind each filled star
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  GoldStarBright.copy(alpha = 0.42f * sparkleAlpha),
                  GoldStarGlow.copy(alpha = 0.16f * sparkleAlpha),
                  Color.Transparent,
                ),
              center = center,
              radius = size.minDimension * 0.54f,
            ),
          center = center,
          radius = size.minDimension * 0.54f,
        )

        // Two tiny twinkling 4-point sparkles
        drawSparkle(
          center = Offset(size.width * 0.80f, size.height * 0.22f),
          radius = 4.5.dp.toPx() * (0.7f + 0.35f * sparkleAlpha),
          color = GoldStarBright.copy(alpha = sparkleAlpha),
        )
        drawSparkle(
          center = Offset(size.width * 0.18f, size.height * 0.78f),
          radius = 3.2.dp.toPx() * (0.6f + 0.4f * (1f - sparkleAlpha * 0.5f)),
          color = Color.White.copy(alpha = 0.75f * sparkleAlpha),
        )
      }
      Icon(
        imageVector = Icons.Rounded.Star,
        contentDescription = "$starIndex star",
        tint = if (wave < 0.28f) GoldStarBright else GoldStarCore,
        modifier = Modifier.size(38.dp),
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.StarOutline,
        contentDescription = "$starIndex star empty",
        tint = TextMuted.copy(alpha = 0.7f),
        modifier = Modifier.size(36.dp),
      )
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkle(
  center: Offset,
  radius: Float,
  color: Color,
) {
  val inner = radius * 0.24f
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      lineTo(center.x + inner, center.y - inner)
      lineTo(center.x + radius, center.y)
      lineTo(center.x + inner, center.y + inner)
      lineTo(center.x, center.y + radius)
      lineTo(center.x - inner, center.y + inner)
      lineTo(center.x - radius, center.y)
      lineTo(center.x - inner, center.y - inner)
      close()
    }
  drawPath(path = path, color = color)
}
