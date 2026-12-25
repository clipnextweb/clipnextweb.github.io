package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.PostType
import com.example.data.PresetProfileMedia
import com.example.data.VideoPost
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.ui.CreatorProfileUiState
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@Composable
fun CreatorProfileScreen(
  creator: CreatorProfileUiState,
  creatorPosts: List<VideoPost>,
  isFollowing: Boolean,
  followsYou: Boolean,
  isMutualFriend: Boolean,
  onClose: () -> Unit,
  onToggleFollow: () -> Unit,
  onPostClick: (VideoPost) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val totalViews = creatorPosts.sumOf { it.viewCount.coerceAtLeast(0L) }
  val isFriendConnected = isFollowing || isMutualFriend

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("creator_profile_screen"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier =
        Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .height(54.dp)
          .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.size(48.dp).testTag("creator_profile_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = ClipNestText,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = creator.displayName,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = ClipNestText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (creator.username.isNotBlank()) {
          Text(
            text = "@${creator.username}",
            style = MaterialTheme.typography.labelSmall,
            color = ClipNestPrimary,
          )
        }
      }
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    LazyColumn(
      contentPadding = PaddingValues(bottom = 28.dp),
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("creator_profile_list"),
    ) {
      item(key = "creator_header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_profile_cover),
              contentDescription = "Creator cover banner",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(132.dp).align(Alignment.TopCenter),
            )
            Box(
              modifier =
                Modifier
                  .align(Alignment.BottomStart)
                  .padding(start = 16.dp)
                  .size(92.dp)
                  .clip(CircleShape)
                  .background(ClipNestBackground)
                  .border(4.dp, ClipNestBackground, CircleShape),
            ) {
              AsyncImage(
                model = PresetProfileMedia.resolveAvatarModel(creator.photoUrl),
                placeholder = painterResource(R.drawable.img_default_avatar),
                error = painterResource(R.drawable.img_default_avatar),
                contentDescription = creator.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
              )
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = creator.displayName,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )

            if (creator.username.isNotBlank()) {
              Text(
                text = "@${creator.username}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = ClipNestPrimary,
              )
            }

            if (creator.isLoadingProfile) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  color = ClipNestPrimary,
                  strokeWidth = 2.dp,
                )
                Text(
                  text = "Loading channel details…",
                  style = MaterialTheme.typography.labelSmall,
                  color = ClipNestMuted,
                )
              }
            } else {
              Text(
                text = creator.bio.ifBlank { "Sharing videos & Shorts on ClipNest." },
                style = MaterialTheme.typography.bodyMedium,
                color = ClipNestMuted,
              )
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ClipNestSecondary,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
              ) {
                CreatorStatPill(value = creatorPosts.size.toString(), label = "Clips")
                CreatorStatPill(value = formatCompactCount(totalViews), label = "Total Views")
                CreatorStatPill(
                  value =
                    when {
                      isMutualFriend -> "Mutual"
                      isFriendConnected -> "Connected"
                      else -> "—"
                    },
                  label = "Friendship",
                  highlight = isFriendConnected,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (isFollowing) {
                OutlinedButton(
                  onClick = onToggleFollow,
                  enabled = !creator.isFollowUpdating,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.2.dp, ClipNestPrimary),
                  colors = ButtonDefaults.outlinedButtonColors(containerColor = ClipNestPrimaryLight),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("creator_follow_toggle_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = ClipNestPrimary,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = stringResource(R.string.btn_following),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ClipNestPrimary,
                  )
                }
              } else {
                Button(
                  onClick = onToggleFollow,
                  enabled = !creator.isFollowUpdating,
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("creator_follow_toggle_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (followsYou) "Follow Back" else stringResource(R.string.btn_follow),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (isFriendConnected) Color(0xFFE8F8EE)
                else ClipNestPrimaryLight.copy(alpha = 0.65f),
              modifier = Modifier.fillMaxWidth().testTag("creator_friendship_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Diversity3,
                  contentDescription = null,
                  tint = if (isFriendConnected) Color(0xFF15803D) else ClipNestPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text =
                    when {
                      isMutualFriend -> "Mutual Friends • You both follow each other. Tap Following anytime to unfollow."
                      isFollowing -> "Friend Connection Created • You are following ${creator.displayName}. Tap Following anytime to unfollow."
                      followsYou -> "${creator.displayName} follows you! Follow back to become Mutual Friends."
                      else -> "Follow ${creator.displayName} to build a Friend connection and see their new clips."
                    },
                  style = MaterialTheme.typography.labelMedium,
                  color = if (isFriendConnected) Color(0xFF166534) else ClipNestPrimary,
                )
              }
            }
          }

          HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
          Text(
            text = "Shared Clips (${creatorPosts.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = ClipNestText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          )
        }
      }

      if (creatorPosts.isEmpty()) {
        item(key = "creator_empty_posts") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.VideoLibrary,
              contentDescription = null,
              tint = ClipNestPrimary,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "No public clips from this creator yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = ClipNestMuted,
            )
          }
        }
      } else {
        items(creatorPosts, key = { "creator_post_${it.id}" }) { post ->
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable { onPostClick(post) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("creator_post_row_${post.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(width = 120.dp, height = 72.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(ClipNestSecondary),
              contentAlignment = Alignment.Center,
            ) {
              AsyncImage(
                model = post.thumbnailUrl(),
                contentDescription = post.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.size(28.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = post.caption.ifBlank { "Shared ${post.resolvedType().name.lowercase()}" },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Visibility,
                  contentDescription = null,
                  tint = ClipNestPrimary,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "${formatCompactCount(post.viewCount)} views • ${formatRelativeTime(post.createdAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = ClipNestMuted,
                )
              }
              if (post.resolvedType() == PostType.SHORT) {
                Text(
                  text = "Reel / Short",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = ClipNestPrimary,
                )
              }
            }
          }
          HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
        }
      }
    }
  }
}

@Composable
private fun CreatorStatPill(
  value: String,
  label: String,
  highlight: Boolean = false,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
      color = if (highlight) ClipNestPrimary else ClipNestText,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = ClipNestMuted,
    )
  }
}
