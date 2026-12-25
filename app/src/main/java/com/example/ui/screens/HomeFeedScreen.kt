package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AdSlotConfig
import com.example.data.AdSlotPlacement
import com.example.data.AdminAdScriptItem
import com.example.data.DynamicAdResolver
import com.example.data.PostType
import com.example.data.PresetProfileMedia
import com.example.data.ResolvedAdSpec
import com.example.data.UserProfile
import com.example.data.VideoPost
import com.example.data.formatCompactCount
import com.example.data.formatRelativeTime
import com.example.data.pickAdminAdScriptForSlot
import com.example.ui.UiState
import com.example.ui.components.DynamicAdminAdSlot
import com.example.ui.components.YouTubeEmbedPlayer
import com.example.ui.components.resolveAdminFeedAdHeight
import com.example.ui.theme.ClipNestBackground
import com.example.ui.theme.ClipNestBadge
import com.example.ui.theme.ClipNestDivider
import com.example.ui.theme.ClipNestMuted
import com.example.ui.theme.ClipNestPrimary
import com.example.ui.theme.ClipNestPrimaryLight
import com.example.ui.theme.ClipNestSecondary
import com.example.ui.theme.ClipNestText
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val REELS_BLOCK_INTERVAL = 5
private const val HOME_FEED_AD_INTERVAL = 6
private const val FEED_AD_INFLATE_SETTLE_DELAY_MS = 90L

private val ReelGridCardOverlayBrush =
  Brush.verticalGradient(
    colors =
      listOf(
        Color.Black.copy(alpha = 0.18f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.78f),
      )
  )

private val StoryCardOverlayBrush =
  Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))

@Immutable
private sealed interface HomeFeedItem {
  val key: String
  val contentType: String

  data class PostItem(
    val post: VideoPost,
    val isLiked: Boolean,
    val isFollowing: Boolean,
    val isMutualFriend: Boolean,
    val isHighlighted: Boolean,
  ) : HomeFeedItem {
    override val key: String = "post_${post.id}"
    override val contentType: String = "video_post"
  }

  data class ReelsGridItem(
    val blockIndex: Int,
    val overrideAdScript: String?,
  ) : HomeFeedItem {
    override val key: String = "reels_grid_block_$blockIndex"
    override val contentType: String = "reels_grid"
  }

  data class FeedAdItem(
    val sequence: Int,
    val overrideAdScript: String?,
  ) : HomeFeedItem {
    override val key: String = "home_feed_ad_$sequence"
    override val contentType: String = "feed_ad"
  }
}

@Composable
fun HomeFeedScreen(
  postsState: UiState<List<VideoPost>>,
  userProfile: UserProfile?,
  likedPostIds: Set<String>,
  followingIds: Set<String> = emptySet(),
  friendIds: Set<String> = emptySet(),
  adSlots: List<AdSlotConfig>,
  adminAdScripts: List<AdminAdScriptItem>,
  searchQuery: String,
  isSearchVisible: Boolean,
  highlightedPostId: String?,
  scrollToTopTrigger: Int,
  isRefreshing: Boolean = false,
  onRefresh: () -> Unit = {},
  onToggleSearch: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onOpenCreatePost: () -> Unit,
  onOpenWatchPost: (VideoPost) -> Unit,
  onOpenShortsPlayer: (shorts: List<VideoPost>, index: Int) -> Unit,
  onOpenCreatorProfile: (creatorId: String, creatorName: String, creatorPhotoUrl: String?) -> Unit = { _, _, _ -> },
  onLikePost: (VideoPost) -> Unit,
  onCommentPost: (VideoPost) -> Unit,
  onSharePost: (VideoPost) -> Unit,
  onClearHighlightedPost: () -> Unit,
  onOpenSettings: () -> Unit,
  areChromeBarsVisible: Boolean = true,
  onChromeBarsVisibilityChange: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val currentOnChromeBarsChange by rememberUpdatedState(onChromeBarsVisibilityChange)
  var scrollDeltaAccum by remember { mutableFloatStateOf(0f) }
  var lastReportedBarsVisible by remember { mutableStateOf(areChromeBarsVisible) }

  LaunchedEffect(areChromeBarsVisible) {
    lastReportedBarsVisible = areChromeBarsVisible
  }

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
                if (lastReportedBarsVisible) {
                  lastReportedBarsVisible = false
                  currentOnChromeBarsChange(false)
                }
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
              if (!lastReportedBarsVisible) {
                lastReportedBarsVisible = true
                currentOnChromeBarsChange(true)
              }
              scrollDeltaAccum = 0f
            }
          }
          return Offset.Zero
        }
      }
    }

  LaunchedEffect(scrollToTopTrigger, isSearchVisible) {
    if (scrollToTopTrigger > 0) {
      listState.scrollToItem(0)
      lastReportedBarsVisible = true
      currentOnChromeBarsChange(true)
    } else if (isSearchVisible) {
      lastReportedBarsVisible = true
      currentOnChromeBarsChange(true)
    }
  }

  val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
  val filteredPosts =
    remember(allPosts, searchQuery) {
      val q = searchQuery.trim()
      if (q.isEmpty()) allPosts
      else {
        allPosts.filter {
          it.caption.contains(q, ignoreCase = true) ||
            it.authorName.contains(q, ignoreCase = true)
        }
      }
    }

  val shortsPosts =
    remember(filteredPosts) {
      filteredPosts.filter { it.resolvedType() == PostType.SHORT }
    }

  val longPosts =
    remember(filteredPosts) {
      filteredPosts.filter { it.resolvedType() != PostType.SHORT }
    }

  val homeFeedAdConfig =
    remember(adSlots) {
      adSlots.firstOrNull { it.resolvedPlacement() == AdSlotPlacement.HOME_FEED }
    }
  val storyBarAdConfig =
    remember(adSlots) {
      adSlots.firstOrNull { it.resolvedPlacement() == AdSlotPlacement.STORY_BAR }
    }
  val reelsGridAdConfig =
    remember(adSlots) {
      adSlots.firstOrNull { it.resolvedPlacement() == AdSlotPlacement.REELS_FOUR_CARD_GRID }
    }

  val slot0AdOverride = remember(adminAdScripts) { pickAdminAdScriptForSlot(adminAdScripts, slotOrdinal = 0) }
  val slot1AdOverride = remember(adminAdScripts) { pickAdminAdScriptForSlot(adminAdScripts, slotOrdinal = 1) }
  val isHomeAdEnabled =
    remember(homeFeedAdConfig, slot0AdOverride) {
      DynamicAdResolver.resolveAdminSlotAd(homeFeedAdConfig, slot0AdOverride) !is ResolvedAdSpec.None
    }
  val isStoryAdEnabled =
    remember(storyBarAdConfig, slot0AdOverride) {
      DynamicAdResolver.resolveAdminSlotAd(storyBarAdConfig, slot0AdOverride) !is ResolvedAdSpec.None
    }
  val isStorySectionVisible = shortsPosts.isNotEmpty() || isStoryAdEnabled

  val feedItems =
    remember(
      longPosts,
      shortsPosts.isNotEmpty(),
      homeFeedAdConfig,
      adminAdScripts,
      likedPostIds,
      followingIds,
      friendIds,
      highlightedPostId,
    ) {
      buildList<HomeFeedItem> {
        val hasShorts = shortsPosts.isNotEmpty()
        longPosts.forEachIndexed { longIdx, post ->
          add(
            HomeFeedItem.PostItem(
              post = post,
              isLiked = likedPostIds.contains(post.id),
              isFollowing = followingIds.contains(post.authorId),
              isMutualFriend = friendIds.contains(post.authorId),
              isHighlighted = post.id == highlightedPostId,
            )
          )

          val shouldShowReelsBlock =
            hasShorts &&
              ((longIdx + 1) % REELS_BLOCK_INTERVAL == 0 ||
                (longPosts.size < REELS_BLOCK_INTERVAL && longIdx == longPosts.lastIndex))
          if (shouldShowReelsBlock) {
            val blockIdx = longIdx / REELS_BLOCK_INTERVAL
            add(
              HomeFeedItem.ReelsGridItem(
                blockIndex = blockIdx,
                overrideAdScript = pickAdminAdScriptForSlot(adminAdScripts, slotOrdinal = 1 + blockIdx),
              )
            )
          }

          val shouldShowHomeFeedAd =
            (longIdx + 1) % HOME_FEED_AD_INTERVAL == 0 ||
              (longPosts.size < HOME_FEED_AD_INTERVAL && longIdx == longPosts.lastIndex)
          if (shouldShowHomeFeedAd) {
            val adSeq =
              if (longPosts.size < HOME_FEED_AD_INTERVAL) 1
              else (longIdx + 1) / HOME_FEED_AD_INTERVAL
            val slotOverride = pickAdminAdScriptForSlot(adminAdScripts, slotOrdinal = 1 + adSeq)
            val hasConfiguredAd =
              DynamicAdResolver.resolveAdminSlotAd(homeFeedAdConfig, slotOverride) !is ResolvedAdSpec.None
            if (hasConfiguredAd) {
              add(HomeFeedItem.FeedAdItem(sequence = adSeq, overrideAdScript = slotOverride))
            }
          }
        }
      }
    }

  LaunchedEffect(highlightedPostId, longPosts, shortsPosts, isHomeAdEnabled, isStorySectionVisible) {
    if (!highlightedPostId.isNullOrBlank()) {
      val longIdx = longPosts.indexOfFirst { it.id == highlightedPostId }
      if (longIdx >= 0) {
        val headerCount = 1 + (if (isStorySectionVisible) 1 else 0)
        val reelsBefore = if (shortsPosts.isNotEmpty()) longIdx / REELS_BLOCK_INTERVAL else 0
        val adsBefore = if (isHomeAdEnabled) longIdx / HOME_FEED_AD_INTERVAL else 0
        listState.animateScrollToItem(headerCount + longIdx + reelsBefore + adsBefore)
      } else {
        val shortIdx = shortsPosts.indexOfFirst { it.id == highlightedPostId }
        if (shortIdx >= 0) {
          onOpenShortsPlayer(shortsPosts, shortIdx)
          onClearHighlightedPost()
        }
      }
    }
  }

  val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val topOverlayClearance = if (isSearchVisible) 131.dp else 59.dp

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ClipNestBackground)
        .statusBarsPadding()
        .nestedScroll(scrollBarsConnection),
  ) {
    Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().align(Alignment.TopCenter)) {
      when (postsState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            color = ClipNestPrimary,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        is UiState.Error -> {
          Text(
            text = postsState.message,
            color = ClipNestBadge,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }
        is UiState.Success -> {
          LazyColumn(
            state = listState,
            contentPadding =
              PaddingValues(
                top = topOverlayClearance,
                bottom = navBottomPadding + 88.dp,
              ),
            modifier = Modifier.fillMaxSize().testTag("home_feed_list"),
          ) {
            item(key = "creator_link_bar", contentType = "creator_bar") {
              CreatorPostPromptBar(
                avatarUrl = userProfile?.photoUrl,
                onClick = onOpenCreatePost,
              )
              HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
            }

            if (isStorySectionVisible) {
              item(key = "shorts_slider_section", contentType = "shorts_slider") {
                ShortsSliderSection(
                  shorts = shortsPosts,
                  storyBarAdConfig = storyBarAdConfig,
                  overrideAdScript = slot0AdOverride,
                  onShortClick = { idx -> onOpenShortsPlayer(shortsPosts, idx) },
                )
                HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
              }
            }

            if (filteredPosts.isEmpty()) {
              item(key = "empty_feed_state", contentType = "empty_state") {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = ClipNestPrimary,
                    modifier = Modifier.size(48.dp),
                  )
                  Text(
                    text = stringResource(R.string.empty_feed_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ClipNestText,
                  )
                  Text(
                    text = stringResource(R.string.empty_feed_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ClipNestMuted,
                  )
                }
              }
            } else if (longPosts.isEmpty() && shortsPosts.isNotEmpty()) {
              item(key = "reels_grid_block_only", contentType = "reels_grid") {
                ClipNestReelsGridBlock(
                  shorts = shortsPosts,
                  blockIndex = 0,
                  reelsGridAdConfig = reelsGridAdConfig,
                  overrideAdScript = slot1AdOverride,
                  onReelTap = { reelIndex -> onOpenShortsPlayer(shortsPosts, reelIndex) },
                  onWatchAllTap = { onOpenShortsPlayer(shortsPosts, 0) },
                )
                HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
              }
            } else {
              items(
                items = feedItems,
                key = { it.key },
                contentType = { it.contentType },
              ) { feedItem ->
                when (feedItem) {
                  is HomeFeedItem.PostItem -> {
                    val post = feedItem.post
                    VideoFeedCard(
                      post = post,
                      isLiked = feedItem.isLiked,
                      isFollowing = feedItem.isFollowing,
                      isMutualFriend = feedItem.isMutualFriend,
                      isHighlighted = feedItem.isHighlighted,
                      onOpenCreatorProfile = {
                        onOpenCreatorProfile(post.authorId, post.authorName, post.authorPhotoUrl)
                      },
                      onLike = { onLikePost(post) },
                      onComment = { onCommentPost(post) },
                      onShare = { onSharePost(post) },
                      onTapCard = {
                        if (feedItem.isHighlighted) onClearHighlightedPost()
                        onOpenWatchPost(post)
                      },
                    )
                    HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
                  }

                  is HomeFeedItem.ReelsGridItem -> {
                    ClipNestReelsGridBlock(
                      shorts = shortsPosts,
                      blockIndex = feedItem.blockIndex,
                      reelsGridAdConfig = reelsGridAdConfig,
                      overrideAdScript = feedItem.overrideAdScript,
                      onReelTap = { reelIndex -> onOpenShortsPlayer(shortsPosts, reelIndex) },
                      onWatchAllTap = { onOpenShortsPlayer(shortsPosts, 0) },
                    )
                    HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
                  }

                  is HomeFeedItem.FeedAdItem -> {
                    HomeFeedAdSlotCard(
                      adConfig = homeFeedAdConfig ?: AdSlotConfig(),
                      overrideAdScript = feedItem.overrideAdScript,
                      sequence = feedItem.sequence,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = areChromeBarsVisible || isSearchVisible,
      enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        HomeTopBar(
          isSearchVisible = isSearchVisible,
          searchQuery = searchQuery,
          isRefreshing = isRefreshing,
          onRefresh = onRefresh,
          onToggleSearch = onToggleSearch,
          onSearchQueryChange = onSearchQueryChange,
          onQuickShare = onOpenCreatePost,
          onOpenSettings = onOpenSettings,
        )
        if (isRefreshing) {
          LinearProgressIndicator(
            color = ClipNestPrimary,
            modifier = Modifier.fillMaxWidth().height(3.dp),
          )
        }
      }
    }
  }
}

private sealed interface ReelsGridSlotItem {
  data class Reel(val originalIndex: Int, val post: VideoPost) : ReelsGridSlotItem

  data class Ad(val config: AdSlotConfig) : ReelsGridSlotItem
}

@Composable
private fun HomeFeedAdSlotCard(
  adConfig: AdSlotConfig,
  overrideAdScript: String?,
  sequence: Int,
) {
  val resolved =
    remember(adConfig, overrideAdScript) {
      DynamicAdResolver.resolveAdminSlotAd(adConfig, overrideAdScript)
    }
  var adLoadFailed by remember(resolved) { mutableStateOf(false) }
  if (resolved is ResolvedAdSpec.None || adLoadFailed) return

  // Wait briefly before inflating heavy WebView/AdLoader so rapid scrolling stays fluid.
  var readyToAttachAd by remember(resolved) { mutableStateOf(false) }
  LaunchedEffect(resolved) {
    delay(FEED_AD_INFLATE_SETTLE_DELAY_MS)
    readyToAttachAd = true
  }

  val cardHeight =
    remember(resolved, overrideAdScript, adConfig) {
      if (resolved is ResolvedAdSpec.AdMobNative) {
        296.dp
      } else {
        resolveAdminFeedAdHeight(
          overrideAdScript = overrideAdScript,
          config = adConfig,
          defaultHeight = 148.dp,
          maxHeight = 268.dp,
        )
      }
    }
  Column(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(ClipNestBackground)
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .testTag("home_feed_ad_card_$sequence"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = ClipNestSecondary,
        border = BorderStroke(1.dp, ClipNestDivider),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (readyToAttachAd) {
          DynamicAdminAdSlot(
            config = adConfig,
            overrideAdScript = overrideAdScript,
            slotHeight = cardHeight,
            compactMode = false,
            webviewTestTag = "home_feed_ad_webview_$sequence",
            nativeTestTag = "home_feed_ad_native_$sequence",
            onAdLoadFailed = { adLoadFailed = true },
          )
        } else {
          Box(modifier = Modifier.fillMaxWidth().height(cardHeight))
        }
      }
    }
    HorizontalDivider(thickness = 6.dp, color = ClipNestSecondary)
  }
}

@Composable
private fun ClipNestReelsGridBlock(
  shorts: List<VideoPost>,
  blockIndex: Int,
  reelsGridAdConfig: AdSlotConfig?,
  overrideAdScript: String?,
  onReelTap: (Int) -> Unit,
  onWatchAllTap: () -> Unit,
) {
  val total = shorts.size
  if (total == 0) return

  val includeAdInGrid =
    remember(reelsGridAdConfig, overrideAdScript) {
      DynamicAdResolver.resolveAdminSlotAd(reelsGridAdConfig, overrideAdScript) !is ResolvedAdSpec.None
    }
  val reelCardsCount = if (includeAdInGrid) minOf(3, total) else minOf(4, total)
  val startOffset = (blockIndex * reelCardsCount) % total

  val gridItems =
    remember(shorts, blockIndex, includeAdInGrid, reelsGridAdConfig) {
      buildList<ReelsGridSlotItem> {
        for (offset in 0 until reelCardsCount) {
          val idx = (startOffset + offset) % total
          add(ReelsGridSlotItem.Reel(originalIndex = idx, post = shorts[idx]))
        }
        if (includeAdInGrid) {
          add(ReelsGridSlotItem.Ad(config = reelsGridAdConfig ?: AdSlotConfig()))
        }
      }
    }
  val rows = gridItems.chunked(2)

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = ClipNestSecondary.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, ClipNestDivider),
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp)
        .testTag("reels_grid_block_$blockIndex"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = ClipNestPrimary,
            modifier = Modifier.size(34.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
              )
            }
          }
          Column {
            Text(
              text = "ClipNest Reels",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ClipNestText,
            )
            Text(
              text = "Tap any reel to watch & scroll",
              style = MaterialTheme.typography.labelSmall,
              color = ClipNestMuted,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(999.dp),
          color = ClipNestPrimaryLight,
          modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onWatchAllTap),
        ) {
          Text(
            text = "Watch All",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = ClipNestPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { gridItem ->
              when (gridItem) {
                is ReelsGridSlotItem.Reel ->
                  ClipNestReelGridCard(
                    reel = gridItem.post,
                    onClick = { onReelTap(gridItem.originalIndex) },
                    modifier = Modifier.weight(1f),
                  )
                is ReelsGridSlotItem.Ad ->
                  ReelsGridAdCard(
                    adConfig = gridItem.config,
                    overrideAdScript = overrideAdScript,
                    blockIndex = blockIndex,
                    modifier = Modifier.weight(1f),
                  )
              }
            }
            if (rowItems.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReelsGridAdCard(
  adConfig: AdSlotConfig,
  overrideAdScript: String?,
  blockIndex: Int,
  modifier: Modifier = Modifier,
) {
  val resolved =
    remember(adConfig, overrideAdScript) {
      DynamicAdResolver.resolveAdminSlotAd(adConfig, overrideAdScript)
    }
  var adLoadFailed by remember(resolved) { mutableStateOf(false) }
  if (resolved is ResolvedAdSpec.None || adLoadFailed) {
    Spacer(modifier = modifier)
    return
  }

  var readyToAttachAd by remember(resolved) { mutableStateOf(false) }
  LaunchedEffect(resolved) {
    delay(FEED_AD_INFLATE_SETTLE_DELAY_MS)
    readyToAttachAd = true
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = ClipNestBackground,
    border = BorderStroke(1.dp, ClipNestDivider),
    modifier =
      modifier
        .aspectRatio(0.74f)
        .clip(RoundedCornerShape(16.dp))
        .testTag("reels_grid_ad_card_$blockIndex"),
  ) {
    if (readyToAttachAd) {
      DynamicAdminAdSlot(
        config = adConfig,
        overrideAdScript = overrideAdScript,
        slotHeight = null,
        compactMode = true,
        webviewTestTag = "reels_grid_ad_webview_$blockIndex",
        nativeTestTag = "reels_grid_ad_native_$blockIndex",
        onAdLoadFailed = { adLoadFailed = true },
      )
    } else {
      Box(modifier = Modifier.fillMaxSize())
    }
  }
}

@Composable
private fun ClipNestReelGridCard(
  reel: VideoPost,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val thumbModel =
    remember(context, reel.id) {
      ImageRequest.Builder(context)
        .data(reel.thumbnailUrl())
        .allowRgb565(true)
        .crossfade(false)
        .build()
    }
  val viewCountText = remember(reel.viewCount) { formatCompactCount(reel.viewCount) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = ClipNestBackground,
    border = BorderStroke(1.dp, ClipNestDivider),
    modifier =
      modifier
        .aspectRatio(0.74f)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("reel_grid_card_${reel.id}"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = thumbModel,
        contentDescription = reel.caption,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      Box(modifier = Modifier.fillMaxSize().background(ReelGridCardOverlayBrush))

      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.52f),
        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Visibility,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(11.dp),
          )
          Text(
            text = viewCountText,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }

      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(8.dp)
            .size(30.dp)
            .clip(CircleShape)
            .background(ClipNestPrimary),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = "Open Reel",
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }

      Column(
        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (reel.isPendingUpload()) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFF59E0B),
            modifier = Modifier.testTag("reel_pending_badge_${reel.id}"),
          ) {
            Text(
              text = "Pending",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = reel.caption.ifBlank { "ClipNest Reel" },
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = reel.authorName,
          style = MaterialTheme.typography.labelSmall,
          color = ClipNestPrimaryLight,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun HomeTopBar(
  isSearchVisible: Boolean,
  searchQuery: String,
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
  onToggleSearch: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onQuickShare: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().background(ClipNestBackground)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(58.dp)
          .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = ClipNestPrimary,
          modifier = Modifier.size(32.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = ClipNestPrimary,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        IconButton(
          onClick = onRefresh,
          enabled = !isRefreshing,
          modifier =
            Modifier.size(48.dp).clip(CircleShape).background(ClipNestSecondary).testTag("home_refresh_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Refresh feed",
            tint = ClipNestPrimary,
          )
        }
        IconButton(
          onClick = onToggleSearch,
          modifier =
            Modifier.size(48.dp).clip(CircleShape).background(ClipNestSecondary).testTag("home_search_btn"),
        ) {
          Icon(
            imageVector = if (isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
            contentDescription = "Search clips",
            tint = ClipNestText,
          )
        }
        IconButton(
          onClick = onQuickShare,
          modifier =
            Modifier.size(48.dp).clip(CircleShape).background(ClipNestSecondary).testTag("home_quick_share_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AddCircleOutline,
            contentDescription = "Share new video",
            tint = ClipNestPrimary,
          )
        }
        IconButton(
          onClick = onOpenSettings,
          modifier =
            Modifier.size(48.dp).clip(CircleShape).background(ClipNestSecondary).testTag("home_settings_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.settings_title),
            tint = ClipNestText,
          )
        }
      }
    }

    AnimatedVisibility(visible = isSearchVisible) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ClipNestMuted) },
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = ClipNestSecondary,
            unfocusedContainerColor = ClipNestSecondary,
            focusedBorderColor = ClipNestPrimary,
            unfocusedBorderColor = Color.Transparent,
          ),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("home_search_input"),
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ClipNestDivider)
  }
}

@Composable
private fun CreatorPostPromptBar(
  avatarUrl: String?,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag("creator_post_prompt_bar"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    AsyncImage(
      model = PresetProfileMedia.resolveAvatarModel(avatarUrl),
      placeholder = painterResource(R.drawable.img_default_avatar),
      error = painterResource(R.drawable.img_default_avatar),
      contentDescription = "Your avatar",
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(42.dp).clip(CircleShape),
    )
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = ClipNestSecondary,
      modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onClick),
    ) {
      Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.padding(horizontal = 16.dp),
      ) {
        Text(
          text = stringResource(R.string.share_prompt_bar),
          style = MaterialTheme.typography.bodyMedium,
          color = ClipNestMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private sealed interface StorySliderEntry {
  data class Story(val shortIndex: Int, val post: VideoPost) : StorySliderEntry

  data class Ad(val config: AdSlotConfig) : StorySliderEntry
}

@Composable
private fun ShortsSliderSection(
  shorts: List<VideoPost>,
  storyBarAdConfig: AdSlotConfig?,
  overrideAdScript: String?,
  onShortClick: (Int) -> Unit,
) {
  val resolvedStoryAd =
    remember(storyBarAdConfig, overrideAdScript) {
      DynamicAdResolver.resolveAdminSlotAd(storyBarAdConfig, overrideAdScript)
    }
  var storyAdLoadFailed by remember(resolvedStoryAd) { mutableStateOf(false) }
  val includeStoryAd = resolvedStoryAd !is ResolvedAdSpec.None && !storyAdLoadFailed
  val sliderEntries =
    remember(shorts, includeStoryAd, storyBarAdConfig) {
      buildList<StorySliderEntry> {
        val adInsertIndex = minOf(2, shorts.size)
        shorts.forEachIndexed { idx, post ->
          if (includeStoryAd && idx == adInsertIndex) {
            add(StorySliderEntry.Ad(storyBarAdConfig ?: AdSlotConfig()))
          }
          add(StorySliderEntry.Story(shortIndex = idx, post = post))
        }
        if (includeStoryAd && shorts.size <= adInsertIndex) {
          add(StorySliderEntry.Ad(storyBarAdConfig ?: AdSlotConfig()))
        }
      }
    }

  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.shorts_section_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = ClipNestText,
      )
      Text(
        text = "${shorts.size} reels",
        style = MaterialTheme.typography.labelMedium,
        color = ClipNestPrimary,
      )
    }
    Spacer(modifier = Modifier.height(10.dp))
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.testTag("shorts_horizontal_slider"),
    ) {
      items(
        items = sliderEntries,
        key = { entry ->
          when (entry) {
            is StorySliderEntry.Story -> "short_${entry.post.id}"
            is StorySliderEntry.Ad -> "story_bar_ad_slot"
          }
        },
        contentType = { entry ->
          when (entry) {
            is StorySliderEntry.Story -> "story_card"
            is StorySliderEntry.Ad -> "story_ad"
          }
        },
      ) { entry ->
        when (entry) {
          is StorySliderEntry.Ad -> {
            var attachStoryAd by remember(resolvedStoryAd) { mutableStateOf(false) }
            LaunchedEffect(resolvedStoryAd) {
              delay(FEED_AD_INFLATE_SETTLE_DELAY_MS)
              attachStoryAd = true
            }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = ClipNestSecondary,
              border = BorderStroke(1.dp, ClipNestDivider),
              modifier =
                Modifier.width(126.dp)
                  .height(210.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .testTag("story_bar_ad_card"),
            ) {
              if (attachStoryAd) {
                DynamicAdminAdSlot(
                  config = entry.config,
                  overrideAdScript = overrideAdScript,
                  slotHeight = null,
                  compactMode = true,
                  webviewTestTag = "story_bar_ad_webview",
                  nativeTestTag = "story_bar_ad_native",
                  onAdLoadFailed = { storyAdLoadFailed = true },
                )
              } else {
                Box(modifier = Modifier.fillMaxSize())
              }
            }
          }

          is StorySliderEntry.Story -> {
            val shortPost = entry.post
            val context = LocalContext.current
            val storyThumbModel =
              remember(context, shortPost.id) {
                ImageRequest.Builder(context)
                  .data(shortPost.thumbnailUrl())
                  .allowRgb565(true)
                  .crossfade(false)
                  .build()
              }
            val storyViewsLabel = remember(shortPost.viewCount) { "${formatCompactCount(shortPost.viewCount)} views" }
            Box(
              modifier =
                Modifier.width(126.dp)
                  .height(210.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onShortClick(entry.shortIndex) }
                  .testTag("short_card_${shortPost.id}"),
            ) {
              AsyncImage(
                model = storyThumbModel,
                contentDescription = shortPost.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              Box(modifier = Modifier.fillMaxSize().background(StoryCardOverlayBrush))
              Box(
                modifier =
                  Modifier.align(Alignment.Center)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ClipNestPrimary.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = "Watch Short",
                  tint = Color.White,
                  modifier = Modifier.size(22.dp),
                )
              }
              Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = shortPost.caption.ifBlank { shortPost.authorName },
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = storyViewsLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.85f),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VideoFeedCard(
  post: VideoPost,
  isLiked: Boolean,
  isFollowing: Boolean,
  isMutualFriend: Boolean,
  isHighlighted: Boolean,
  onOpenCreatorProfile: () -> Unit,
  onLike: () -> Unit,
  onComment: () -> Unit,
  onShare: () -> Unit,
  onTapCard: () -> Unit,
) {
  val context = LocalContext.current
  val avatarModel =
    remember(context, post.authorId, post.authorPhotoUrl) {
      ImageRequest.Builder(context)
        .data(PresetProfileMedia.resolveAvatarModel(post.authorPhotoUrl))
        .crossfade(false)
        .build()
    }
  val relativeTimeText = remember(post.id, post.createdAt) { formatRelativeTime(post.createdAt) }
  val viewsLabel = remember(post.viewCount) { "${formatCompactCount(post.viewCount)} views" }
  val statsLabel =
    remember(post.likeCount, post.commentCount, post.shareCount) {
      "${formatCompactCount(post.likeCount)} likes • ${formatCompactCount(post.commentCount)} comments • ${formatCompactCount(post.shareCount)} shares"
    }

  Surface(
    color = if (isHighlighted) ClipNestPrimaryLight.copy(alpha = 0.35f) else ClipNestBackground,
    border = if (isHighlighted) BorderStroke(1.5.dp, ClipNestPrimary) else null,
    modifier = Modifier.fillMaxWidth().clickable(onClick = onTapCard),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onOpenCreatorProfile)
              .padding(vertical = 2.dp, horizontal = 2.dp)
              .testTag("feed_creator_profile_${post.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AsyncImage(
            model = avatarModel,
            placeholder = painterResource(R.drawable.img_default_avatar),
            error = painterResource(R.drawable.img_default_avatar),
            contentDescription = post.authorName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(42.dp).clip(CircleShape),
          )
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = post.authorName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ClipNestText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (isMutualFriend || isFollowing) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = ClipNestPrimaryLight,
                ) {
                  Text(
                    text = if (isMutualFriend) "Friend" else "Following",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ClipNestPrimary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Text(
              text = relativeTimeText,
              style = MaterialTheme.typography.labelSmall,
              color = ClipNestMuted,
            )
          }
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (post.isPendingUpload()) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xFFFEF3C7),
              modifier = Modifier.testTag("feed_post_pending_badge_${post.id}"),
            ) {
              Text(
                text = "Pending",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFB45309),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = ClipNestSecondary,
          ) {
            Text(
              text =
                when (post.resolvedType()) {
                  PostType.SHORT -> "Short"
                  PostType.THUMBNAIL -> "Thumbnail"
                  PostType.VIDEO -> "Video"
                },
              style = MaterialTheme.typography.labelSmall,
              color = ClipNestMuted,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (post.caption.isNotBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = post.caption,
          style = MaterialTheme.typography.bodyLarge,
          color = ClipNestText,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        YouTubeEmbedPlayer(
          videoId = post.youtubeVideoId,
          aspectRatio = 16f / 9f,
          onThumbnailClick = onTapCard,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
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
            text = viewsLabel,
            style = MaterialTheme.typography.labelMedium,
            color = ClipNestMuted,
          )
        }
        Text(
          text = statsLabel,
          style = MaterialTheme.typography.labelMedium,
          color = ClipNestMuted,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))
      HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = ClipNestDivider,
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        FeedActionButton(
          icon = if (isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
          label = "Like",
          tint = if (isLiked) ClipNestPrimary else ClipNestMuted,
          onClick = onLike,
          testTag = "like_btn_${post.id}",
          modifier = Modifier.weight(1f),
        )
        FeedActionButton(
          icon = Icons.Outlined.ChatBubbleOutline,
          label = "Comment",
          tint = ClipNestMuted,
          onClick = onComment,
          testTag = "comment_btn_${post.id}",
          modifier = Modifier.weight(1f),
        )
        FeedActionButton(
          icon = Icons.Outlined.Share,
          label = "Share",
          tint = ClipNestMuted,
          onClick = onShare,
          testTag = "share_btn_${post.id}",
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun FeedActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .height(44.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = tint,
    )
  }
}
