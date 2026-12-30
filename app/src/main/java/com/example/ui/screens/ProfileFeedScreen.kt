package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import kotlin.math.abs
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
import com.example.data.ProfileSubTab
import com.example.data.UserProfile
import com.example.data.VideoPost
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.ui.UiState
import com.example.ui.components.PremiumCoinPill
import com.example.ui.components.PremiumRocketBadge
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestButtonGray
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

@Composable
fun ProfileFeedScreen(
  userProfileState: UiState<UserProfile?>,
  filteredPostsState: UiState<List<VideoPost>>,
  activeSubTab: ProfileSubTab,
  fallbackDisplayName: String,
  fallbackPhotoUrl: String?,
  followersCount: Int = 0,
  followingCount: Int = 0,
  friendsCount: Int = 0,
  pendingFollowBackCount: Int = 0,
  coinBalance: Long = 0L,
  minFollowersToJoin: Long = com.example.data.RewardClaimControlConfig.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
  assignedRewardSchedule: com.example.data.RewardGroupSchedule? = null,
  rewardGroupJoinedAtMs: Long = 0L,
  secretReward: com.example.data.UserSecretReward? = null,
  onSecretRewardCopied: (String) -> Unit = {},
  scrollToTopTrigger: Int,
  showSignOut: Boolean = false,
  isRefreshing: Boolean = false,
  onRefresh: () -> Unit = {},
  onSelectSubTab: (ProfileSubTab) -> Unit,
  onOpenCreatePost: () -> Unit,
  onOpenEditProfile: (name: String, bio: String, photoUrl: String?, coverUrl: String?) -> Unit,
  onOpenFollowersManager: (SocialManagerTab) -> Unit = {},
  onOpenSettings: () -> Unit,
  onOpenRewardClaim: () -> Unit = onOpenSettings,
  onPostClick: (VideoPost) -> Unit,
  onDeletePost: (String) -> Unit,
  onSignOut: () -> Unit,
  onChromeBarsVisibilityChange: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  var pendingDeletePost by remember { mutableStateOf<VideoPost?>(null) }
  var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      kotlinx.coroutines.delay(30_000L)
      nowMillis = System.currentTimeMillis()
    }
  }
  val currentOnChromeBarsChange by rememberUpdatedState(onChromeBarsVisibilityChange)
  var scrollDeltaAccum by remember { mutableFloatStateOf(0f) }

  val scrollBarsConnection =
    remember(listState) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          val dy = available.y
          if (abs(dy) < 0.5f) return Offset.Zero
          if (dy < 0f) {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36) {
              if (scrollDeltaAccum > 0f) scrollDeltaAccum = 0f
              scrollDeltaAccum += dy
              if (scrollDeltaAccum < -28f) {
                currentOnChromeBarsChange(false)
                scrollDeltaAccum = 0f
              }
            }
          } else {
            if (scrollDeltaAccum < 0f) scrollDeltaAccum = 0f
            scrollDeltaAccum += dy
            if (
              scrollDeltaAccum > 18f ||
                (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24)
            ) {
              currentOnChromeBarsChange(true)
              scrollDeltaAccum = 0f
            }
          }
          return Offset.Zero
        }
      }
    }

  LaunchedEffect(scrollToTopTrigger) {
    if (scrollToTopTrigger > 0) {
      listState.scrollToItem(0)
      currentOnChromeBarsChange(true)
    }
  }

  val profile = (userProfileState as? UiState.Success)?.data
  val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackDisplayName
  val publicUsername = profile?.resolvedUsername().orEmpty()
  val bio = profile?.bio ?: "Sharing favorite YouTube clips & Shorts on ClipNest."
  val photoUrl = profile?.photoUrl ?: fallbackPhotoUrl

  val coverUrl = profile?.coverUrl
  val resolvedCoverModel = PresetProfileMedia.resolveCoverModel(coverUrl)

  val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .nestedScroll(scrollBarsConnection),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(bottom = navBottomPadding + 84.dp),
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("profile_feed_list"),
    ) {
      item(key = "profile_header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
            AsyncImage(
              model = resolvedCoverModel,
              placeholder = painterResource(id = R.drawable.img_profile_cover),
              error = painterResource(id = R.drawable.img_profile_cover),
              contentDescription = stringResource(R.string.cd_edit_avatar_cover),
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.fillMaxWidth()
                  .height(145.dp)
                  .align(Alignment.TopCenter)
                  .clickable { onOpenEditProfile(displayName, bio, photoUrl, coverUrl) }
                  .testTag("profile_cover_banner"),
            )

            Row(
              modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = ClipNestBackground.copy(alpha = 0.92f),
                shadowElevation = 4.dp,
                modifier = Modifier.size(48.dp),
              ) {
                IconButton(
                  onClick = onRefresh,
                  enabled = !isRefreshing,
                  modifier = Modifier.testTag("profile_refresh_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh profile",
                    tint = ClipNestPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }

              Surface(
                shape = CircleShape,
                color = ClipNestBackground.copy(alpha = 0.92f),
                shadowElevation = 4.dp,
                modifier = Modifier.size(48.dp),
              ) {
                IconButton(
                  onClick = onOpenSettings,
                  modifier = Modifier.testTag("profile_cover_settings_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = ClipNestText,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }

              if (showSignOut) {
                Surface(
                  shape = CircleShape,
                  color = ClipNestBackground.copy(alpha = 0.92f),
                  shadowElevation = 4.dp,
                  modifier = Modifier.size(48.dp),
                ) {
                  IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.Logout,
                      contentDescription = stringResource(R.string.btn_sign_out),
                      tint = ClipNestText,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }

            Box(
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .padding(start = 16.dp)
                  .size(96.dp)
                  .clickable { onOpenEditProfile(displayName, bio, photoUrl, coverUrl) }
                  .testTag("profile_avatar_button"),
            ) {
              AsyncImage(
                model = PresetProfileMedia.resolveAvatarModel(photoUrl),
                placeholder = painterResource(R.drawable.img_default_avatar),
                error = painterResource(R.drawable.img_default_avatar),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.fillMaxSize()
                    .clip(CircleShape)
                    .background(ClipNestBackground)
                    .border(4.dp, ClipNestBackground, CircleShape),
              )
              Surface(
                shape = CircleShape,
                color = ClipNestPrimary,
                border = BorderStroke(2.dp, ClipNestBackground),
                modifier = Modifier.align(Alignment.BottomEnd).size(28.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.cd_edit_avatar_cover),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = displayName,
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )
            if (publicUsername.isNotBlank()) {
              Text(
                text = "@$publicUsername",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = ClipNestPrimary,
                modifier = Modifier.testTag("profile_username_handle"),
              )
            }
            Text(
              text = bio,
              style = MaterialTheme.typography.bodyMedium,
              color = ClipNestMuted,
            )

            PremiumCoinPill(
              coinBalance = coinBalance,
              modifier = Modifier.testTag("profile_coin_balance_chip"),
            )

            com.example.ui.components.ProfileRewardCountdownCard(
              followerCount = followersCount.toLong(),
              minFollowersToJoin = minFollowersToJoin,
              assignedSchedule = assignedRewardSchedule,
              joinedAtMs = rewardGroupJoinedAtMs,
              onOpenRewardClaim = onOpenRewardClaim,
            )

            secretReward?.let { sr ->
              com.example.ui.components.SecretRewardPrivateCard(
                reward = sr,
                onCopied = onSecretRewardCopied,
              )
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = ClipNestSecondary,
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("profile_social_stats"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
              ) {
                ProfileSocialStatItem(
                  value = followersCount,
                  label = "Followers",
                  testTag = "profile_stat_followers",
                  onClick = { onOpenFollowersManager(SocialManagerTab.FOLLOWERS) },
                  modifier = Modifier.weight(1f),
                )
                ProfileSocialStatItem(
                  value = followingCount,
                  label = "Following",
                  testTag = "profile_stat_following",
                  onClick = { onOpenFollowersManager(SocialManagerTab.FOLLOWING) },
                  modifier = Modifier.weight(1f),
                )
                ProfileSocialStatItem(
                  value = friendsCount,
                  label = "Friends",
                  highlight = friendsCount > 0,
                  testTag = "profile_stat_friends",
                  onClick = { onOpenFollowersManager(SocialManagerTab.FRIENDS) },
                  modifier = Modifier.weight(1f),
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onOpenCreatePost,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ClipNestPrimary),
                modifier = Modifier.weight(1f).height(44.dp).testTag("profile_add_clip_btn"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.btn_add_clip),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
              }

              Button(
                onClick = { onOpenEditProfile(displayName, bio, photoUrl, coverUrl) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ClipNestButtonGray),
                modifier = Modifier.weight(1f).height(44.dp).testTag("profile_edit_btn"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = null,
                  tint = ClipNestText,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.btn_edit_profile),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = ClipNestText,
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
              onClick = { onOpenFollowersManager(SocialManagerTab.FOLLOWERS) },
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, ClipNestDivider),
              colors = ButtonDefaults.outlinedButtonColors(containerColor = ClipNestSecondary),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_followers_btn"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                tint = ClipNestPrimary,
                modifier = Modifier.size(19.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.btn_followers),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
              )
              if (pendingFollowBackCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = ClipNestPrimary,
                ) {
                  Text(
                    text = "$pendingFollowBackCount Follow Back",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }
          }

          HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

          Row(modifier = Modifier.fillMaxWidth()) {
            ProfileSubTabItem(
              label = stringResource(R.string.profile_tab_all),
              isSelected = activeSubTab == ProfileSubTab.ALL,
              testTag = "profile_tab_all",
              onClick = { onSelectSubTab(ProfileSubTab.ALL) },
              modifier = Modifier.weight(1f),
            )
            ProfileSubTabItem(
              label = stringResource(R.string.profile_tab_thumbnails),
              isSelected = activeSubTab == ProfileSubTab.THUMBNAILS,
              testTag = "profile_tab_thumbnails",
              onClick = { onSelectSubTab(ProfileSubTab.THUMBNAILS) },
              modifier = Modifier.weight(1f),
            )
            ProfileSubTabItem(
              label = stringResource(R.string.profile_tab_reels),
              isSelected = activeSubTab == ProfileSubTab.REELS,
              testTag = "profile_tab_reels",
              onClick = { onSelectSubTab(ProfileSubTab.REELS) },
              modifier = Modifier.weight(1f),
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
      }

      when (filteredPostsState) {
        is UiState.Loading -> {
          item(key = "profile_loading") {
            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = ClipNestPrimary)
            }
          }
        }
        is UiState.Error -> {
          item(key = "profile_error") {
            Text(
              text = filteredPostsState.message,
              color = ClipNestBadge,
              modifier = Modifier.padding(24.dp),
            )
          }
        }
        is UiState.Success -> {
          val posts = filteredPostsState.data
          if (posts.isEmpty()) {
            item(key = "profile_empty") {
              Column(
                modifier = Modifier.fillMaxWidth().padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.VideoLibrary,
                  contentDescription = null,
                  tint = ClipNestPrimary,
                  modifier = Modifier.size(44.dp),
                )
                Text(
                  text = stringResource(R.string.empty_profile_posts),
                  style = MaterialTheme.typography.bodyMedium,
                  color = ClipNestMuted,
                )
              }
            }
          } else {
            items(posts, key = { "my_post_${it.id}" }) { post ->
              ProfilePostRow(
                post = post,
                nowMillis = nowMillis,
                onClick = { onPostClick(post) },
                onRequestDelete = { pendingDeletePost = post },
              )
              HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
            }
          }
        }
      }
    }
  }

  pendingDeletePost?.let { post ->
    AlertDialog(
      onDismissRequest = { pendingDeletePost = null },
      containerColor = ClipNestBackground,
      title = { Text("Delete Clip?", style = MaterialTheme.typography.titleLarge, color = ClipNestText) },
      text = {
        Text(
          text = "This will permanently remove the clip from your Profile and Home Feed.",
          style = MaterialTheme.typography.bodyMedium,
          color = ClipNestMuted,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeletePost(post.id)
            pendingDeletePost = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ClipNestBadge),
        ) {
          Text("Delete", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeletePost = null },
          colors = ButtonDefaults.textButtonColors(contentColor = ClipNestMuted),
        ) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ProfileSubTabItem(
  label: String,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.height(48.dp).clickable(onClick = onClick).testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelLarge.copy(
          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        ),
      color = if (isSelected) ClipNestPrimary else ClipNestMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (isSelected) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp)
            .background(ClipNestPrimary)
      )
    }
  }
}

@Composable
private fun ProfilePostRow(
  post: VideoPost,
  nowMillis: Long,
  onClick: () -> Unit,
  onRequestDelete: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(width = 112.dp, height = 68.dp)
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
        color = Color.Black.copy(alpha = 0.6f),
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
        text = post.caption.ifBlank { "Shared YouTube ${post.resolvedType().name.lowercase()}" },
        style = MaterialTheme.typography.titleMedium,
        color = ClipNestText,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Visibility,
            contentDescription = "Views",
            tint = ClipNestPrimary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "${formatCompactCount(post.viewCount)} views",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = ClipNestPrimary,
          )
        }
        Text(
          text = "• ${formatRelativeTime(post.createdAt)}",
          style = MaterialTheme.typography.labelSmall,
          color = ClipNestMuted,
        )
      }
      if (post.isActivelyBoosted(nowMillis)) {
        val minsLeft = post.remainingBoostMinutes(nowMillis)
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xFFCCFBF1),
          border = BorderStroke(1.dp, Color(0xFF5EEAD4)),
          modifier = Modifier.testTag("profile_post_boost_badge_${post.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            PremiumRocketBadge(badgeSize = 18.dp, iconSize = 11.dp)
            Text(
              text = "Boosting • $minsLeft min left",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = Color(0xFF0F766E),
            )
          }
        }
      }
      if (post.isPendingUpload()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xFFFEF3C7),
          modifier = Modifier.testTag("profile_post_pending_badge_${post.id}"),
        ) {
          Text(
            text = "pending your video upload",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFFB45309),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
      if (post.isHiddenByModeration()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = ClipNestBadge.copy(alpha = 0.14f),
          modifier = Modifier.testTag("profile_post_hidden_badge_${post.id}"),
        ) {
          Text(
            text = "Hidden (${post.hiddenReason.ifBlank { "REPORTED" }}) — removed from public feeds",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = ClipNestBadge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }

    IconButton(
      onClick = onRequestDelete,
      modifier = Modifier.size(48.dp).testTag("delete_post_btn_${post.id}"),
    ) {
      Icon(
        imageVector = Icons.Rounded.DeleteOutline,
        contentDescription = "Delete clip",
        tint = ClipNestBadge,
      )
    }
  }
}

@Composable
private fun ProfileSocialStatItem(
  value: Int,
  label: String,
  highlight: Boolean = false,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
        .testTag(testTag),
  ) {
    Text(
      text = value.toString(),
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
