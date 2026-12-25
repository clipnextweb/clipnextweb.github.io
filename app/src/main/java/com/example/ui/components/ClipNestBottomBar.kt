package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MainTab
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary

@Composable
fun ClipNestBottomBar(
  selectedTab: MainTab,
  unreadNotificationCount: Int,
  onTabSelected: (MainTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = ClipNestBackground,
    tonalElevation = 0.dp,
    shadowElevation = 6.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
      HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
      Row(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomTabItem(
          label = stringResource(R.string.nav_home),
          selectedIcon = Icons.Filled.Home,
          unselectedIcon = Icons.Outlined.Home,
          isSelected = selectedTab == MainTab.HOME,
          badgeCount = 0,
          testTag = "nav_home_tab",
          onClick = { onTabSelected(MainTab.HOME) },
          modifier = Modifier.weight(1f),
        )
        BottomTabItem(
          label = stringResource(R.string.nav_notifications),
          selectedIcon = Icons.Filled.Notifications,
          unselectedIcon = Icons.Outlined.Notifications,
          isSelected = selectedTab == MainTab.NOTIFICATIONS,
          badgeCount = unreadNotificationCount,
          testTag = "nav_notifications_tab",
          onClick = { onTabSelected(MainTab.NOTIFICATIONS) },
          modifier = Modifier.weight(1f),
        )
        BottomTabItem(
          label = stringResource(R.string.nav_profile),
          selectedIcon = Icons.Filled.Person,
          unselectedIcon = Icons.Outlined.Person,
          isSelected = selectedTab == MainTab.PROFILE,
          badgeCount = 0,
          testTag = "nav_profile_tab",
          onClick = { onTabSelected(MainTab.PROFILE) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun BottomTabItem(
  label: String,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  isSelected: Boolean,
  badgeCount: Int,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tint = if (isSelected) ClipNestPrimary else ClipNestMuted
  val interactionSource = remember { MutableInteractionSource() }

  Box(
    modifier =
      modifier
        .height(64.dp)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true),
          onClick = onClick,
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
    ) {
      Box(contentAlignment = Alignment.TopEnd) {
        Icon(
          imageVector = if (isSelected) selectedIcon else unselectedIcon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.size(25.dp),
        )
        if (badgeCount > 0) {
          Box(
            modifier =
              Modifier.offset(x = 8.dp, y = (-4).dp)
                .clip(CircleShape)
                .background(ClipNestBadge)
                .padding(horizontal = 5.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (badgeCount > 99) "99+" else badgeCount.toString(),
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              lineHeight = 12.sp,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(3.dp))

      Text(
        text = label,
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
          ),
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (isSelected) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .width(44.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
            .background(ClipNestPrimary)
      )
    }
  }
}
