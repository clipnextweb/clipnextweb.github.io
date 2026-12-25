package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppNotification
import com.example.data.NotificationCategory
import com.example.data.NotificationFilter
import com.example.data.PresetProfileMedia
import com.example.data.formatRelativeTime
import com.example.ui.UiState
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@Composable
fun NotificationFeedScreen(
  notificationsState: UiState<List<AppNotification>>,
  activeFilter: NotificationFilter,
  scrollToTopTrigger: Int,
  isRefreshing: Boolean = false,
  onRefresh: () -> Unit = {},
  onSelectFilter: (NotificationFilter) -> Unit,
  onNotificationClick: (AppNotification) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(scrollToTopTrigger) {
    if (scrollToTopTrigger > 0) {
      listState.scrollToItem(0)
    }
  }

  Column(
    modifier = modifier.fillMaxSize().background(ClipNestBackground).statusBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxWidth().background(ClipNestBackground)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.notifications_title),
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = ClipNestText,
        )
        IconButton(
          onClick = onRefresh,
          enabled = !isRefreshing,
          modifier =
            Modifier.size(48.dp).clip(CircleShape).background(ClipNestSecondary).testTag("notif_refresh_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Refresh notifications",
            tint = ClipNestPrimary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        NotificationFilterPill(
          label = stringResource(R.string.filter_all),
          isSelected = activeFilter == NotificationFilter.ALL,
          testTag = "notif_filter_all",
          onClick = { onSelectFilter(NotificationFilter.ALL) },
        )
        NotificationFilterPill(
          label = stringResource(R.string.filter_comments),
          isSelected = activeFilter == NotificationFilter.COMMENTS,
          testTag = "notif_filter_comments",
          onClick = { onSelectFilter(NotificationFilter.COMMENTS) },
        )
        NotificationFilterPill(
          label = stringResource(R.string.filter_mentions),
          isSelected = activeFilter == NotificationFilter.MENTIONS,
          testTag = "notif_filter_mentions",
          onClick = { onSelectFilter(NotificationFilter.MENTIONS) },
        )
      }
      HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
      if (isRefreshing) {
        LinearProgressIndicator(
          color = ClipNestPrimary,
          modifier = Modifier.fillMaxWidth().height(3.dp),
        )
      }
    }

    Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
      when (notificationsState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            color = ClipNestPrimary,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        is UiState.Error -> {
          Text(
            text = notificationsState.message,
            color = ClipNestBadge,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }
        is UiState.Success -> {
          val items = notificationsState.data
          if (items.isEmpty()) {
            Column(
              modifier = Modifier.align(Alignment.Center).padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsNone,
                contentDescription = null,
                tint = ClipNestPrimary,
                modifier = Modifier.size(48.dp),
              )
              Text(
                text = stringResource(R.string.empty_notifications_title),
                style = MaterialTheme.typography.titleLarge,
                color = ClipNestText,
              )
              Text(
                text = stringResource(R.string.empty_notifications_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = ClipNestMuted,
              )
            }
          } else {
            val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(bottom = navBottomPadding + 84.dp),
              modifier = Modifier.fillMaxSize().testTag("notifications_list"),
            ) {
              items(items, key = { it.id }) { item ->
                NotificationRow(
                  notification = item,
                  onClick = { onNotificationClick(item) },
                )
                HorizontalDivider(thickness = 1.dp, color = ClipNestDivider.copy(alpha = 0.6f))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationFilterPill(
  label: String,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (isSelected) ClipNestPrimaryLight else ClipNestSecondary,
    modifier = Modifier.height(38.dp).clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick).testTag(testTag),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 16.dp),
    ) {
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
          ),
        color = if (isSelected) ClipNestPrimary else ClipNestText,
      )
    }
  }
}

@Composable
private fun NotificationRow(
  notification: AppNotification,
  onClick: () -> Unit,
) {
  val isUnread = !notification.hasBeenRead
  val rowBackground = if (isUnread) ClipNestPrimaryLight else ClipNestBackground

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(rowBackground)
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .testTag("notification_item_${notification.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(modifier = Modifier.size(52.dp)) {
      AsyncImage(
        model = PresetProfileMedia.resolveAvatarModel(notification.actorPhotoUrl),
        placeholder = painterResource(R.drawable.img_default_avatar),
        error = painterResource(R.drawable.img_default_avatar),
        contentDescription = notification.actorName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(48.dp).clip(CircleShape),
      )
      val badgeIcon =
        when (notification.resolvedCategory()) {
          NotificationCategory.COMMENT -> Icons.Rounded.ChatBubble
          NotificationCategory.MENTION -> Icons.Rounded.AlternateEmail
          NotificationCategory.LIKE -> Icons.Rounded.ThumbUp
          NotificationCategory.SHARE -> Icons.Rounded.Share
          NotificationCategory.FOLLOW -> Icons.Rounded.PersonAdd
        }
      val badgeBg =
        when (notification.resolvedCategory()) {
          NotificationCategory.LIKE -> ClipNestPrimary
          NotificationCategory.COMMENT -> Color(0xFF10B981)
          NotificationCategory.MENTION -> Color(0xFFF59E0B)
          NotificationCategory.SHARE -> Color(0xFF6366F1)
          NotificationCategory.FOLLOW -> Color(0xFF0EA5E9)
        }
      Surface(
        shape = CircleShape,
        color = badgeBg,
        shadowElevation = 2.dp,
        modifier = Modifier.size(22.dp).align(Alignment.BottomEnd),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = badgeIcon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = notification.message,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal
          ),
        color = ClipNestText,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (notification.postCaption.isNotBlank()) {
        Text(
          text = "\"${notification.postCaption}\"",
          style = MaterialTheme.typography.labelMedium,
          color = ClipNestMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = formatRelativeTime(notification.createdAt),
        style = MaterialTheme.typography.labelSmall,
        color = if (isUnread) ClipNestPrimary else ClipNestMuted,
      )
    }

    if (isUnread) {
      Box(
        modifier =
          Modifier.size(10.dp).clip(CircleShape).background(ClipNestPrimary)
      )
    }
  }
}
