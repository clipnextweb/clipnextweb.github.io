package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FollowRelation
import com.example.data.PresetProfileMedia
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

enum class SocialManagerTab {
  FOLLOWERS,
  FOLLOW_BACK,
  FRIENDS,
  FOLLOWING,
}

data class SocialConnectionUser(
  val userId: String,
  val displayName: String,
  val photoUrl: String?,
  val followsYou: Boolean,
  val youFollow: Boolean,
  val connectedAtMs: Long,
)

data class SocialConnectionsSnapshot(
  val followers: List<SocialConnectionUser>,
  val followBackCandidates: List<SocialConnectionUser>,
  val friends: List<SocialConnectionUser>,
  val following: List<SocialConnectionUser>,
)

fun buildSocialConnections(
  currentUserId: String,
  followRelations: List<FollowRelation>,
): SocialConnectionsSnapshot {
  if (currentUserId.isBlank()) {
    return SocialConnectionsSnapshot(emptyList(), emptyList(), emptyList(), emptyList())
  }

  val incomingByUser = linkedMapOf<String, FollowRelation>()
  val outgoingByUser = linkedMapOf<String, FollowRelation>()

  followRelations.forEach { rel ->
    if (rel.targetId == currentUserId && rel.followerId.isNotBlank() && rel.followerId != currentUserId) {
      val prev = incomingByUser[rel.followerId]
      val prevMs = prev?.createdAt?.toDate()?.time ?: 0L
      val curMs = rel.createdAt?.toDate()?.time ?: 0L
      if (prev == null || curMs >= prevMs) {
        incomingByUser[rel.followerId] = rel
      }
    }
    if (rel.followerId == currentUserId && rel.targetId.isNotBlank() && rel.targetId != currentUserId) {
      val prev = outgoingByUser[rel.targetId]
      val prevMs = prev?.createdAt?.toDate()?.time ?: 0L
      val curMs = rel.createdAt?.toDate()?.time ?: 0L
      if (prev == null || curMs >= prevMs) {
        outgoingByUser[rel.targetId] = rel
      }
    }
  }

  val followers =
    incomingByUser.values
      .map { rel ->
        val youFollow = outgoingByUser.containsKey(rel.followerId)
        SocialConnectionUser(
          userId = rel.followerId,
          displayName = rel.followerName.ifBlank { "ClipNest Creator" },
          photoUrl = rel.followerPhotoUrl,
          followsYou = true,
          youFollow = youFollow,
          connectedAtMs = rel.createdAt?.toDate()?.time ?: 0L,
        )
      }
      .sortedWith(
        compareBy<SocialConnectionUser> { it.youFollow } // Pending Follow Back first
          .thenByDescending { it.connectedAtMs }
          .thenBy { it.displayName.lowercase() }
      )

  val followBackCandidates = followers.filter { !it.youFollow }
  val friends = followers.filter { it.youFollow }

  val following =
    outgoingByUser.values
      .map { rel ->
        val followsYou = incomingByUser.containsKey(rel.targetId)
        SocialConnectionUser(
          userId = rel.targetId,
          displayName = rel.targetName.ifBlank { "ClipNest Creator" },
          photoUrl = rel.targetPhotoUrl,
          followsYou = followsYou,
          youFollow = true,
          connectedAtMs = rel.createdAt?.toDate()?.time ?: 0L,
        )
      }
      .sortedWith(
        compareByDescending<SocialConnectionUser> { it.connectedAtMs }
          .thenBy { it.displayName.lowercase() }
      )

  return SocialConnectionsSnapshot(
    followers = followers,
    followBackCandidates = followBackCandidates,
    friends = friends,
    following = following,
  )
}

@Composable
fun FollowersManagerScreen(
  currentUserId: String,
  followRelations: List<FollowRelation>,
  initialTab: SocialManagerTab = SocialManagerTab.FOLLOWERS,
  onOpenCreatorProfile: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit,
  onToggleFollow: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  var selectedTab by remember { mutableStateOf(initialTab) }
  LaunchedEffect(initialTab) {
    selectedTab = initialTab
  }

  val snapshot =
    remember(currentUserId, followRelations) {
      buildSocialConnections(currentUserId = currentUserId, followRelations = followRelations)
    }

  var pendingRemoveFriend by remember { mutableStateOf<SocialConnectionUser?>(null) }

  val activeList =
    when (selectedTab) {
      SocialManagerTab.FOLLOWERS -> snapshot.followers
      SocialManagerTab.FOLLOW_BACK -> snapshot.followBackCandidates
      SocialManagerTab.FRIENDS -> snapshot.friends
      SocialManagerTab.FOLLOWING -> snapshot.following
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("followers_manager_screen"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().height(56.dp).padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.minimumInteractiveComponentSize().size(48.dp).testTag("followers_manager_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = ClipNestText,
        )
      }
      Text(
        text = stringResource(R.string.followers_manager_title),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = ClipNestText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
    ) {
      item(key = "tab_followers") {
        SocialTabPill(
          label = "${stringResource(R.string.tab_followers)} (${snapshot.followers.size})",
          selected = selectedTab == SocialManagerTab.FOLLOWERS,
          testTag = "social_tab_followers",
          onClick = { selectedTab = SocialManagerTab.FOLLOWERS },
        )
      }
      item(key = "tab_follow_back") {
        SocialTabPill(
          label = "${stringResource(R.string.tab_follow_back)} (${snapshot.followBackCandidates.size})",
          selected = selectedTab == SocialManagerTab.FOLLOW_BACK,
          highlightBadge = snapshot.followBackCandidates.isNotEmpty() && selectedTab != SocialManagerTab.FOLLOW_BACK,
          testTag = "social_tab_follow_back",
          onClick = { selectedTab = SocialManagerTab.FOLLOW_BACK },
        )
      }
      item(key = "tab_friends") {
        SocialTabPill(
          label = "${stringResource(R.string.tab_friends)} (${snapshot.friends.size})",
          selected = selectedTab == SocialManagerTab.FRIENDS,
          testTag = "social_tab_friends",
          onClick = { selectedTab = SocialManagerTab.FRIENDS },
        )
      }
      item(key = "tab_following") {
        SocialTabPill(
          label = "${stringResource(R.string.tab_following)} (${snapshot.following.size})",
          selected = selectedTab == SocialManagerTab.FOLLOWING,
          testTag = "social_tab_following",
          onClick = { selectedTab = SocialManagerTab.FOLLOWING },
        )
      }
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    LazyColumn(
      contentPadding = PaddingValues(bottom = 28.dp),
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("followers_manager_list"),
    ) {
      if (activeList.isEmpty()) {
        item(key = "social_empty_${selectedTab.name}") {
          val (titleRes, subtitleRes) =
            when (selectedTab) {
              SocialManagerTab.FOLLOWERS -> R.string.empty_followers_title to R.string.empty_followers_subtitle
              SocialManagerTab.FOLLOW_BACK -> R.string.empty_follow_back_title to R.string.empty_follow_back_subtitle
              SocialManagerTab.FRIENDS -> R.string.empty_friends_title to R.string.empty_friends_subtitle
              SocialManagerTab.FOLLOWING -> R.string.empty_following_title to R.string.empty_following_subtitle
            }
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = ClipNestPrimaryLight,
              modifier = Modifier.size(60.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector =
                    if (selectedTab == SocialManagerTab.FRIENDS) Icons.Rounded.Group
                    else Icons.Rounded.PeopleOutline,
                  contentDescription = null,
                  tint = ClipNestPrimary,
                  modifier = Modifier.size(30.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(titleRes),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = ClipNestText,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(subtitleRes),
              style = MaterialTheme.typography.bodyMedium,
              color = ClipNestMuted,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        items(activeList, key = { "${selectedTab.name}_${it.userId}" }) { user ->
          SocialUserRow(
            user = user,
            tab = selectedTab,
            onOpenProfile = { onOpenCreatorProfile(user.userId, user.displayName, user.photoUrl) },
            onFollowBackOrToggle = {
              onToggleFollow(user.userId, user.displayName, user.photoUrl)
            },
            onRequestRemoveFriend = { pendingRemoveFriend = user },
          )
          HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
        }
      }
    }
  }

  pendingRemoveFriend?.let { friend ->
    AlertDialog(
      onDismissRequest = { pendingRemoveFriend = null },
      containerColor = ClipNestBackground,
      title = {
        Text(
          text = "Remove from Friends?",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
        )
      },
      text = {
        Text(
          text = "This will unfollow ${friend.displayName} and remove them from your Friends list.",
          style = MaterialTheme.typography.bodyMedium,
          color = ClipNestMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onToggleFollow(friend.userId, friend.displayName, friend.photoUrl)
            pendingRemoveFriend = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ClipNestBadge),
          modifier = Modifier.testTag("confirm_remove_friend_btn"),
        ) {
          Text(stringResource(R.string.btn_remove_friend), color = Color.White)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingRemoveFriend = null },
          colors = ButtonDefaults.textButtonColors(contentColor = ClipNestMuted),
        ) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun SocialTabPill(
  label: String,
  selected: Boolean,
  testTag: String,
  highlightBadge: Boolean = false,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color =
      when {
        selected -> ClipNestPrimary
        highlightBadge -> ClipNestPrimaryLight
        else -> ClipNestSecondary
      },
    border =
      when {
        selected -> null
        highlightBadge -> BorderStroke(1.dp, ClipNestPrimary.copy(alpha = 0.45f))
        else -> BorderStroke(1.dp, ClipNestDivider)
      },
    modifier =
      Modifier
        .heightIn(min = 42.dp)
        .clip(RoundedCornerShape(999.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color =
          when {
            selected -> Color.White
            highlightBadge -> ClipNestPrimary
            else -> ClipNestText
          },
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SocialUserRow(
  user: SocialConnectionUser,
  tab: SocialManagerTab,
  onOpenProfile: () -> Unit,
  onFollowBackOrToggle: () -> Unit,
  onRequestRemoveFriend: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier =
        Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onOpenProfile)
          .padding(vertical = 2.dp)
          .testTag("social_user_profile_${user.userId}"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AsyncImage(
        model = PresetProfileMedia.resolveAvatarModel(user.photoUrl),
        placeholder = painterResource(R.drawable.img_default_avatar),
        error = painterResource(R.drawable.img_default_avatar),
        contentDescription = user.displayName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(44.dp).clip(CircleShape),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = user.displayName,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = ClipNestText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            when {
              user.followsYou && user.youFollow -> stringResource(R.string.label_mutual_friend)
              user.followsYou -> "Follows you"
              else -> stringResource(R.string.btn_following)
            },
          style = MaterialTheme.typography.labelSmall,
          color = if (user.followsYou && user.youFollow) ClipNestPrimary else ClipNestMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    when (tab) {
      SocialManagerTab.FRIENDS -> {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = ClipNestBadge.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, ClipNestBadge.copy(alpha = 0.35f)),
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .heightIn(min = 42.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onRequestRemoveFriend)
              .testTag("delete_friend_btn_${user.userId}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = stringResource(R.string.btn_remove_friend),
              tint = ClipNestBadge,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.btn_remove_friend),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = ClipNestBadge,
            )
          }
        }
      }

      SocialManagerTab.FOLLOWERS,
      SocialManagerTab.FOLLOW_BACK,
      -> {
        if (!user.youFollow) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = ClipNestPrimary,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onFollowBackOrToggle)
                .testTag("follow_back_btn_${user.userId}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PersonAddAlt1,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = stringResource(R.string.btn_follow_back),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = ClipNestPrimaryLight,
            border = BorderStroke(1.dp, ClipNestPrimary.copy(alpha = 0.4f)),
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onRequestRemoveFriend)
                .testTag("follower_friend_btn_${user.userId}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
              Text(
                text = stringResource(R.string.btn_following),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = ClipNestPrimary,
              )
            }
          }
        }
      }

      SocialManagerTab.FOLLOWING -> {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = ClipNestSecondary,
          border = BorderStroke(1.dp, ClipNestDivider),
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .heightIn(min = 42.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(onClick = onFollowBackOrToggle)
              .testTag("unfollow_btn_${user.userId}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
          ) {
            Text(
              text = stringResource(R.string.btn_unfollow),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = ClipNestText,
            )
          }
        }
      }
    }
  }
}
