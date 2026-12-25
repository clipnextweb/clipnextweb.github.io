package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas

@Composable
fun PremiumGoldCoinIcon(
  size: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val r = minOf(w, h) / 2f
    val center = Offset(w / 2f, h / 2f)

    // Outer metallic gold bevel
    drawCircle(
      brush =
        Brush.linearGradient(
          colors = listOf(Color(0xFFFFF3B0), Color(0xFFF59E0B), Color(0xFFB45309)),
          start = Offset(0f, 0f),
          end = Offset(w, h),
        ),
      radius = r,
      center = center,
    )
    // Inner embossed face
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color(0xFFFEF08A), Color(0xFFFBBF24), Color(0xFFD97706)),
          center = Offset(w * 0.35f, h * 0.3f),
          radius = r * 0.9f,
        ),
      radius = r * 0.78f,
      center = center,
    )
    // Subtle inner rim stroke
    drawCircle(
      color = Color(0xFF92400E).copy(alpha = 0.45f),
      radius = r * 0.78f,
      center = center,
      style = Stroke(width = maxOf(1f, w * 0.055f)),
    )
    // Crisp 4-point star emblem in center
    val sr = r * 0.42f
    val ir = r * 0.16f
    val star =
      Path().apply {
        moveTo(center.x, center.y - sr)
        lineTo(center.x + ir, center.y - ir)
        lineTo(center.x + sr, center.y)
        lineTo(center.x + ir, center.y + ir)
        lineTo(center.x, center.y + sr)
        lineTo(center.x - ir, center.y + ir)
        lineTo(center.x - sr, center.y)
        lineTo(center.x - ir, center.y - ir)
        close()
      }
    drawPath(star, color = Color(0xFF78350F).copy(alpha = 0.85f))
    // Specular highlight dot
    drawCircle(
      color = Color.White.copy(alpha = 0.65f),
      radius = r * 0.14f,
      center = Offset(w * 0.32f, h * 0.28f),
    )
  }
}

@Composable
fun PremiumCoinPill(
  coinBalance: Long,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = Color.Transparent,
    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
    modifier = modifier.clip(RoundedCornerShape(999.dp)),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier =
        Modifier
          .background(
            Brush.horizontalGradient(
              colors = listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7), Color(0xFFFDE68A)),
            )
          )
          .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
      PremiumGoldCoinIcon(size = 17.dp)
      Text(
        text = "$coinBalance ${if (coinBalance == 1L) "Coin" else "Coins"}",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = Color(0xFF78350F),
      )
    }
  }
}

@Composable
fun PremiumRocketBadge(
  badgeSize: Dp = 32.dp,
  iconSize: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(badgeSize)
        .shadow(elevation = 3.dp, shape = CircleShape, ambientColor = Color(0xFFEA580C), spotColor = Color(0xFFEA580C))
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            colors = listOf(Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFFDB2777)),
          )
        ),
  ) {
    Icon(
      imageVector = Icons.Rounded.RocketLaunch,
      contentDescription = "Boost",
      tint = Color.White,
      modifier = Modifier.size(iconSize),
    )
  }
}
