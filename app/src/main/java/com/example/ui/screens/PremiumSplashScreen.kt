package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestText

@Composable
fun PremiumSplashScreen(modifier: Modifier = Modifier) {
  var isRevealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { isRevealed = true }

  val iconScale by
    animateFloatAsState(
      targetValue = if (isRevealed) 1f else 0.72f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      label = "icon_scale",
    )
  val contentAlpha by
    animateFloatAsState(
      targetValue = if (isRevealed) 1f else 0f,
      animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
      label = "content_alpha",
    )
  val progressFill by
    animateFloatAsState(
      targetValue = if (isRevealed) 1f else 0.08f,
      animationSpec = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
      label = "progress_fill",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "splash_pulse")
  val haloScale by
    infiniteTransition.animateFloat(
      initialValue = 0.92f,
      targetValue = 1.18f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "halo_scale",
    )
  val shimmerOffset by
    infiniteTransition.animateFloat(
      initialValue = -0.5f,
      targetValue = 1.5f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1100, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "shimmer_offset",
    )

  val primaryLight = ClipNestPrimaryLight
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding(),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primaryLight.copy(alpha = 0.95f),
                primaryLight.copy(alpha = 0.35f),
                Color.Transparent,
              ),
            center = Offset(size.width * 0.5f, size.height * 0.42f),
            radius = size.minDimension * 0.75f,
          ),
        center = Offset(size.width * 0.5f, size.height * 0.42f),
        radius = size.minDimension * 0.75f,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(ClipNestPrimary.copy(alpha = 0.09f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.16f),
            radius = size.minDimension * 0.45f,
          ),
        center = Offset(size.width * 0.85f, size.height * 0.16f),
        radius = size.minDimension * 0.45f,
      )
    }

    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp).alpha(contentAlpha),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Box(
          modifier =
            Modifier.size(134.dp)
              .scale(haloScale)
              .clip(RoundedCornerShape(36.dp))
              .background(ClipNestPrimary.copy(alpha = 0.10f))
        )
        Surface(
          shape = RoundedCornerShape(28.dp),
          shadowElevation = 18.dp,
          color = ClipNestPrimary,
          modifier = Modifier.size(98.dp).scale(iconScale),
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_clipnest_icon),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      Spacer(modifier = Modifier.height(26.dp))

      Text(
        text = stringResource(R.string.app_name),
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 36.sp,
            letterSpacing = (-0.8).sp,
          ),
        color = ClipNestPrimary,
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = stringResource(R.string.tagline_splash),
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        color = ClipNestMuted,
      )

      Spacer(modifier = Modifier.height(42.dp))

      Box(
        modifier =
          Modifier.width(196.dp)
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(ClipNestPrimaryLight)
      ) {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(progressFill)
              .clip(RoundedCornerShape(999.dp))
              .background(
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      ClipNestPrimary,
                      Color(0xFF4599FF),
                      ClipNestPrimary,
                    ),
                  startX = shimmerOffset * 300f,
                  endX = (shimmerOffset + 0.6f) * 300f,
                )
              )
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = stringResource(R.string.loading_preparing),
        style = MaterialTheme.typography.labelMedium,
        color = ClipNestMuted,
      )
    }

    Row(
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).alpha(contentAlpha),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(ClipNestPrimary)
      )
      Text(
        text = "CLIPNEST STUDIO",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
        color = ClipNestText.copy(alpha = 0.55f),
      )
    }
  }
}
