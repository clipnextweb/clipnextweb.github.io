package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DynamicAdResolver
import com.example.data.PostType
import com.example.data.PresetProfileMedia
import com.example.data.ResolvedAdSpec
import com.example.data.UserAdControlConfig
import com.example.data.VideoPost
import com.example.data.YourIdMonetizationConfig
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.ui.components.AttentiveWatchTracker
import com.example.ui.components.DynamicUserVideoAdSlot
import com.example.ui.components.YouTubeEmbedPlayer
import com.example.ui.components.rememberAttentiveWatchTracker
import com.example.ui.components.resolveUserAdSlotHeight
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText

private enum class WatchQueueFilter(val label: String) {
  ALL("All Clips"),
  CREATOR("By Creator"),
  VIDEOS("Videos"),
  REELS("Reels"),
}

@Composable
fun VideoWatchScreen(
  post: VideoPost,
  allPosts: List<VideoPost>,
  likedPostIds: Set<String>,
  currentUserId: String = "",
  followingIds: Set<String> = emptySet(),
  friendIds: Set<String> = emptySet(),
  userMonetization: YourIdMonetizationConfig = YourIdMonetizationConfig(),
  userAdControl: UserAdControlConfig = UserAdControlConfig(),
  autoPlayOnWatch: Boolean = true,
  externalPlayerContent: (@Composable () -> Unit)? = null,
  externalWatchTracker: AttentiveWatchTracker? = null,
  externalUnlockedAdScript: String? = null,
  onResolvePostAdScript: suspend (VideoPost) -> String? = {
    it.userAdScript.trim().takeIf { s -> s.isNotBlank() }
  },
  onOpenCreatorProfile: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit = { _, _, _ -> },
  onToggleFollow: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit = { _, _, _ -> },
  onClose: () -> Unit,
  onEnterFullscreen: () -> Unit = {},
  onSelectPost: (VideoPost) -> Unit,
  onVerifiedView: (postId: String, watchDurationMs: Long) -> Unit,
  onLike: (VideoPost) -> Unit,
  onComment: (VideoPost) -> Unit,
  onShare: (VideoPost) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val listState = rememberLazyListState()
  var selectedFilter by remember(post.id) { mutableStateOf(WatchQueueFilter.ALL) }
  val isLiked = likedPostIds.contains(post.id)

  val watchTracker =
    externalWatchTracker
      ?: rememberAttentiveWatchTracker(
        postId = post.id,
        requiredWatchMillis = userAdControl.longVideoRequiredMillis(),
        isActive = true,
      )
  var localUnlockedUserAdScript by remember(post.id) { mutableStateOf<String?>(null) }

  if (externalWatchTracker == null) {
    LaunchedEffect(post.id, watchTracker.isUnlocked) {
      localUnlockedUserAdScript =
        if (watchTracker.isUnlocked) {
          onResolvePostAdScript(post)?.trim()?.takeIf { it.isNotBlank() }
        } else {
          null
        }
    }
  }
  val unlockedUserAdScript =
    if (externalWatchTracker != null) externalUnlockedAdScript else localUnlockedUserAdScript

  LaunchedEffect(post.id) {
    listState.scrollToItem(0)
  }

  val relatedPosts =
    remember(post.id, post.authorId, allPosts, selectedFilter) {
      allPosts
        .filter { it.id != post.id }
        .filter { candidate ->
          when (selectedFilter) {
            WatchQueueFilter.ALL -> true
            WatchQueueFilter.CREATOR -> candidate.authorId == post.authorId
            WatchQueueFilter.VIDEOS -> candidate.resolvedType() != PostType.SHORT
            WatchQueueFilter.REELS -> candidate.resolvedType() == PostType.SHORT
          }
        }
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("video_watch_screen"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Full-bleed pinned official YouTube embed player (shared via movableContentOf when minimized).
    Box(
      modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().aspectRatio(16f / 10.5f),
    ) {
      if (externalPlayerContent != null) {
        externalPlayerContent()
      } else {
        key(post.id, post.youtubeVideoId) {
          YouTubeEmbedPlayer(
            videoId = post.youtubeVideoId,
            fillMaxSize = true,
            autoPlayOnStart = autoPlayOnWatch,
            enablePinchZoom = true,
            triggerFullscreenOnPinchOut = true,
            cornerRadius = 0.dp,
            onPlayerStateChange = watchTracker::onPlayerState,
            onVideoTimeUpdate = watchTracker::onVideoTime,
            onPinchOutToFullscreen = onEnterFullscreen,
            testTag = "watch_screen_player_${post.id}",
          )
        }
      }

      IconButton(
        onClick = onEnterFullscreen,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.48f))
            .testTag("watch_enter_fullscreen_btn"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Fullscreen,
          contentDescription = stringResource(R.string.cd_enter_fullscreen),
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)

    // Independently scrollable video details, actions, discussion teaser, and Up Next clips.
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(bottom = 28.dp),
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("watch_scroll_list"),
    ) {
      item(key = "watch_details_${post.id}") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = post.caption.ifBlank { "Shared YouTube Clip" },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = ClipNestText,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Visibility,
                  contentDescription = null,
                  tint = ClipNestMuted,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "${formatCompactCount(post.viewCount)} views",
                  style = MaterialTheme.typography.labelMedium,
                  color = ClipNestMuted,
                )
              }
              Text(
                text = "• ${formatRelativeTime(post.createdAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = ClipNestMuted,
              )
            }

            Surface(
              shape = RoundedCornerShape(999.dp),
              color = ClipNestPrimaryLight,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Verified,
                  contentDescription = null,
                  tint = ClipNestPrimary,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = stringResource(R.string.official_youtube_embed),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = ClipNestPrimary,
                )
              }
            }
          }

          // Creator spotlight card in ClipNest style.
          val isFollowingCreator = followingIds.contains(post.authorId)
          val isMutualFriend = friendIds.contains(post.authorId)
          val canFollowCreator = post.authorId.isNotBlank() && post.authorId != currentUserId
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = ClipNestSecondary,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                  Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onOpenCreatorProfile(post.authorId, post.authorName, post.authorPhotoUrl)
                    }
                    .padding(vertical = 2.dp, horizontal = 2.dp)
                    .testTag("watch_creator_profile_card"),
              ) {
                AsyncImage(
                  model = PresetProfileMedia.resolveAvatarModel(post.authorPhotoUrl),
                  placeholder = painterResource(R.drawable.img_default_avatar),
                  error = painterResource(R.drawable.img_default_avatar),
                  contentDescription = post.authorName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(40.dp).clip(CircleShape),
                )
                Column {
                  Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ClipNestText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      when {
                        isMutualFriend -> "Mutual Friend • View profile"
                        isFollowingCreator -> "Following • View profile"
                        else -> "ClipNest Creator • View profile"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFollowingCreator) ClipNestPrimary else ClipNestMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              if (canFollowCreator) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = if (isFollowingCreator) ClipNestPrimaryLight else ClipNestPrimary,
                  border = if (isFollowingCreator) BorderStroke(1.dp, ClipNestPrimary) else null,
                  modifier =
                    Modifier
                      .heightIn(min = 48.dp)
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        onToggleFollow(post.authorId, post.authorName, post.authorPhotoUrl)
                      }
                      .testTag("watch_follow_toggle_btn"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  ) {
                    Text(
                      text =
                        if (isFollowingCreator) stringResource(R.string.btn_following)
                        else stringResource(R.string.btn_follow),
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = if (isFollowingCreator) ClipNestPrimary else Color.White,
                    )
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(999.dp),
                color = ClipNestBackground,
                border = BorderStroke(1.dp, ClipNestDivider),
                modifier =
                  Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                      runCatching {
                        val targetUrl =
                          post.youtubeUrl.ifBlank {
                            "https://www.youtube.com/watch?v=${post.youtubeVideoId}"
                          }
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                      }
                    }
                    .testTag("watch_open_youtube_btn"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "YouTube",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ClipNestText,
                  )
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open on YouTube",
                    tint = ClipNestMuted,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
          }

          // Interactive Like / Comment / Share pill bar.
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            WatchActionPill(
              icon = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
              label = "${formatCompactCount(post.likeCount)} Likes",
              isActive = isLiked,
              onClick = { onLike(post) },
              testTag = "watch_like_btn",
              modifier = Modifier.weight(1f),
            )
            WatchActionPill(
              icon = Icons.Outlined.ChatBubbleOutline,
              label = "${formatCompactCount(post.commentCount)} Comments",
              isActive = false,
              onClick = { onComment(post) },
              testTag = "watch_comment_btn",
              modifier = Modifier.weight(1f),
            )
            WatchActionPill(
              icon = Icons.Outlined.Share,
              label = "${formatCompactCount(post.shareCount)} Shares",
              isActive = false,
              onClick = { onShare(post) },
              testTag = "watch_share_btn",
              modifier = Modifier.weight(1f),
            )
          }

          // Hidden until viewer attentively watches admin-configured long video delay without seeking, and only shown if author has an AdMob Native Unit ID or Ad Zone / Script.
          // Views count strictly when the user ad actually renders/shows so views align with ad impressions.
          val activeAdScript = unlockedUserAdScript.orEmpty()
          val resolvedUserAd =
            remember(userMonetization.enabled, activeAdScript) {
              DynamicAdResolver.resolveUserVideoAd(
                monetizationEnabled = userMonetization.enabled,
                rawUserAdInput = activeAdScript,
              )
            }
          var userAdFailed by remember(post.id, activeAdScript) { mutableStateOf(false) }
          AnimatedVisibility(visible = resolvedUserAd !is ResolvedAdSpec.None && !userAdFailed) {
            val watchAdHeight =
              if (resolvedUserAd is ResolvedAdSpec.AdMobNative) {
                78.dp
              } else {
                resolveUserAdSlotHeight(
                  postAdScript = activeAdScript,
                  compactDefault = 64.dp,
                  maxAllowedHeight = 280.dp,
                )
              }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF171D2E),
              modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
            ) {
              DynamicUserVideoAdSlot(
                monetizationConfig = userMonetization,
                postAdScript = activeAdScript,
                slotHeight = watchAdHeight,
                webviewTestTag = "watch_user_banner_ad_slot",
                nativeTestTag = "watch_user_native_ad_slot",
                onAdShown = {
                  onVerifiedView(post.id, watchTracker.accumulatedWatchMs)
                },
                onAdLoadFailed = { userAdFailed = true },
              )
            }
          }
        }
        HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
      }

      item(key = "watch_queue_header") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.more_on_clipnest),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = ClipNestText,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(WatchQueueFilter.entries) { filter ->
              val selected = selectedFilter == filter
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) ClipNestPrimaryLight else ClipNestSecondary,
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { selectedFilter = filter },
              ) {
                Text(
                  text = filter.label,
                  style =
                    MaterialTheme.typography.labelMedium.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                  color = if (selected) ClipNestPrimary else ClipNestMuted,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            }
          }
        }
      }

      if (relatedPosts.isEmpty()) {
        item(key = "watch_queue_empty") {
          Text(
            text = "No other clips in this filter right now.",
            style = MaterialTheme.typography.bodyMedium,
            color = ClipNestMuted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
          )
        }
      } else {
        items(relatedPosts, key = { "watch_next_${it.id}" }) { candidate ->
          UpNextClipRow(
            post = candidate,
            onClick = { onSelectPost(candidate) },
          )
          HorizontalDivider(
            thickness = 1.dp,
            color = ClipNestDivider,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun WatchActionPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  isActive: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (isActive) ClipNestPrimaryLight else ClipNestSecondary,
    modifier = modifier.height(42.dp).clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick).testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isActive) ClipNestPrimary else ClipNestText,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (isActive) ClipNestPrimary else ClipNestText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun UpNextClipRow(
  post: VideoPost,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag("watch_up_next_${post.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(width = 140.dp, height = 82.dp)
          .clip(RoundedCornerShape(12.dp))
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
        color = ClipNestPrimary.copy(alpha = 0.9f),
        modifier = Modifier.size(30.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      if (post.resolvedType() == PostType.SHORT) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = Color.Black.copy(alpha = 0.7f),
          modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        ) {
          Text(
            text = "Reel",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = post.caption.ifBlank { "Shared YouTube Clip" },
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = ClipNestText,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = post.authorName,
        style = MaterialTheme.typography.labelMedium,
        color = ClipNestMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${formatCompactCount(post.viewCount)} views • ${formatRelativeTime(post.createdAt)}",
        style = MaterialTheme.typography.labelSmall,
        color = ClipNestMuted,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun WatchFloatingMiniPlayer(
  post: VideoPost,
  isPaused: Boolean,
  playerContent: @Composable () -> Unit,
  onExpand: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color.Black,
    border = BorderStroke(1.dp, ClipNestDivider),
    shadowElevation = 12.dp,
    tonalElevation = 4.dp,
    modifier = modifier.width(184.dp).testTag("watch_mini_player"),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(14.dp)),
    ) {
      playerContent()

      // Transparent tap layer so tapping the corner video restores full watch mode reliably
      // without the underlying WebView consuming the click.
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .clickable(
              onClickLabel = stringResource(R.string.cd_mini_player_expand),
              onClick = onExpand,
            )
            .testTag("mini_player_expand_overlay"),
      )

      IconButton(
        onClick = onTogglePlayPause,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .testTag("mini_player_play_pause_btn"),
      ) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.62f),
          modifier = Modifier.size(30.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription =
                stringResource(
                  if (isPaused) R.string.cd_mini_player_play else R.string.cd_mini_player_pause
                ),
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      IconButton(
        onClick = onClose,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .testTag("mini_player_close_btn"),
      ) {
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.62f),
          modifier = Modifier.size(30.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_mini_player_close),
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}
