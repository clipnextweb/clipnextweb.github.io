package com.example.ui.screens

import android.content.Intent
import android.view.View
import android.webkit.WebChromeClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AdSlotPlacement
import com.example.data.AntiFarmGuard
import com.example.data.AppSettings
import com.example.data.AppSettingsStore
import com.example.data.ClipNestRepository
import com.example.data.LocalPreviewClipNestRepository
import com.example.data.MainTab
import com.example.data.MetaTagValidator
import com.example.data.PostType
import com.example.data.SharedFirebaseSync
import com.example.data.UserAppCacheManager
import com.example.data.VideoPost
import com.example.ui.ClipNestViewModel
import com.example.ui.UiState
import com.example.ui.components.ClipNestBottomBar
import com.example.ui.components.CommentsModalSheet
import com.example.ui.components.CreatePostModalSheet
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.ShortsFullScreenViewer
import com.example.ui.components.VideoShareOptionsSheet
import com.example.ui.components.WatchFullscreenPlayerOverlay
import com.example.ui.components.YouTubeEmbedPlayer
import com.example.ui.components.ZoomOverlayState
import com.example.ui.components.rememberAttentiveWatchTracker
import com.example.ui.theme.ClipNestBackground
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class EditProfileDraft(
  val name: String,
  val bio: String,
  val photoUrl: String?,
  val coverUrl: String?,
)

@Composable
fun ClipNestAppShell(
  currentUserId: String,
  initialDisplayName: String,
  initialPhotoUrl: String?,
  appSettings: AppSettings,
  settingsStore: AppSettingsStore,
  isLoginEnabled: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: ClipNestViewModel =
    viewModel(
      key = "${currentUserId}_$isLoginEnabled",
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val sharedSync = SharedFirebaseSync(app)
            val dataSource =
              if (isLoginEnabled) {
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClipNestRepository(
                  db = db,
                  sharedSync = sharedSync,
                  antiFarmGuard = AntiFarmGuard(app),
                  cacheManager = UserAppCacheManager(app),
                )
              } else {
                LocalPreviewClipNestRepository(
                  previewUserId = currentUserId,
                  sharedSync = sharedSync,
                  settingsStore = settingsStore,
                )
              }
            ClipNestViewModel(
              repository = dataSource,
              currentUserId = currentUserId,
              initialDisplayName = initialDisplayName,
              initialPhotoUrl = initialPhotoUrl,
            )
          }
        },
    )

  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
  val publicPostsState by viewModel.publicPostsState.collectAsStateWithLifecycle()
  val filteredProfilePosts by viewModel.filteredProfilePosts.collectAsStateWithLifecycle()
  val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
  val filteredNotifications by viewModel.filteredNotifications.collectAsStateWithLifecycle()
  val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
  val notificationFilter by viewModel.notificationFilter.collectAsStateWithLifecycle()
  val profileSubTab by viewModel.profileSubTab.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val isSearchVisible by viewModel.isSearchVisible.collectAsStateWithLifecycle()
  val highlightedPostId by viewModel.highlightedPostId.collectAsStateWithLifecycle()
  val scrollToTopTrigger by viewModel.scrollToTopTrigger.collectAsStateWithLifecycle()
  val activeCommentPostId by viewModel.activeCommentPostId.collectAsStateWithLifecycle()
  val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
  val adSlots by viewModel.adSlots.collectAsStateWithLifecycle()
  val adminAdScripts by viewModel.adminAdScripts.collectAsStateWithLifecycle()
  val followRelations by viewModel.followRelations.collectAsStateWithLifecycle()
  val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
  val followerIds by viewModel.followerIds.collectAsStateWithLifecycle()
  val mutualFriendIds by viewModel.mutualFriendIds.collectAsStateWithLifecycle()
  val videoControlConfig by viewModel.videoControlConfig.collectAsStateWithLifecycle()
  val userAdControlConfig by viewModel.userAdControlConfig.collectAsStateWithLifecycle()
  val todayEmbedSharesUsed by viewModel.todayEmbedSharesUsed.collectAsStateWithLifecycle()
  val metaTagControlConfig by viewModel.metaTagControlConfig.collectAsStateWithLifecycle()
  val todayMetaSavesUsed by viewModel.todayMetaSavesUsed.collectAsStateWithLifecycle()
  val coinBoostControlConfig by viewModel.coinBoostControlConfig.collectAsStateWithLifecycle()
  val rewardClaimControlConfig by viewModel.rewardClaimControlConfig.collectAsStateWithLifecycle()
  val rewardSchedules by viewModel.rewardSchedules.collectAsStateWithLifecycle()
  val directLinks by viewModel.directLinks.collectAsStateWithLifecycle()
  val coinWallet by viewModel.coinWallet.collectAsStateWithLifecycle()
  val viewingCreator by viewModel.viewingCreator.collectAsStateWithLifecycle()
  val activeUserDeletion by viewModel.activeUserDeletion.collectAsStateWithLifecycle()
  val activeUserAdDeletion by viewModel.activeUserAdDeletion.collectAsStateWithLifecycle()
  val deletedOwnVideoNotice by viewModel.deletedOwnVideoNotice.collectAsStateWithLifecycle()
  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(viewModel) {
    viewModel.snackbarMessage.collect { message -> snackbarHostState.showSnackbar(message) }
  }

  LaunchedEffect(viewModel, coinBoostControlConfig.enabled, coinBoostControlConfig.secondsPerCoin) {
    if (!coinBoostControlConfig.enabled) return@LaunchedEffect
    while (true) {
      kotlinx.coroutines.delay(5_000L)
      viewModel.onCoinSessionTick(5)
    }
  }

  var showCreatePostSheet by remember { mutableStateOf(false) }
  var showSettingsScreen by remember { mutableStateOf(false) }
  var openRewardClaimDirect by remember { mutableStateOf(false) }
  var followersManagerInitialTab by remember { mutableStateOf<SocialManagerTab?>(null) }
  var editProfileDraft by remember { mutableStateOf<EditProfileDraft?>(null) }
  var shortsViewerState by remember { mutableStateOf<Pair<List<VideoPost>, Int>?>(null) }
  var watchPostId by remember { mutableStateOf<String?>(null) }
  var isWatchMiniPlayer by remember { mutableStateOf(false) }
  var isWatchFullscreen by remember(watchPostId) { mutableStateOf(false) }
  var isMiniPlayerPaused by remember(watchPostId) { mutableStateOf(false) }
  var latestWatchPlayerState by remember(watchPostId) { mutableIntStateOf(-1) }
  var watchZoomState by remember(watchPostId) { mutableStateOf(ZoomOverlayState()) }
  var zoomToggleSeq by remember(watchPostId) { mutableIntStateOf(0) }
  var fullscreenTapSeq by remember(watchPostId) { mutableIntStateOf(0) }
  var nativeFullscreenCustomView by remember(watchPostId) {
    mutableStateOf<Pair<View, WebChromeClient.CustomViewCallback>?>(null)
  }
  var shareTargetPost by remember { mutableStateOf<VideoPost?>(null) }
  var areChromeBarsVisible by remember { mutableStateOf(true) }

  LaunchedEffect(selectedTab, scrollToTopTrigger, isSearchVisible) {
    areChromeBarsVisible = true
  }

  val isBottomBarVisible = areChromeBarsVisible || isSearchVisible || selectedTab == MainTab.NOTIFICATIONS

  val allPosts = (publicPostsState as? UiState.Success)?.data.orEmpty()
  val activeWatchPost = allPosts.firstOrNull { it.id == watchPostId }
  val activeUserProfile = (userProfileState as? UiState.Success)?.data
  val publicUsername =
    activeUserProfile?.resolvedUsername()
      ?: appSettings.yourIdMonetization.username.takeIf { MetaTagValidator.isValidUsername(it) }
      ?: settingsStore.ensurePublicUsername(currentUserId, initialDisplayName)
  val sessionStartMs = remember { System.currentTimeMillis() }
  var mySecretReward by remember(currentUserId, publicUsername) {
    mutableStateOf<com.example.data.UserSecretReward?>(null)
  }
  LaunchedEffect(currentUserId, publicUsername, isRefreshing) {
    mySecretReward =
      com.example.data.RewardPromoRtdbSync.fetchMySecretReward(
        context = context,
        userId = currentUserId,
        username = publicUsername,
      )
  }
  LaunchedEffect(currentUserId, followerIds.size, allPosts.size, rewardClaimControlConfig.minFollowersToJoin) {
    val assignment =
      com.example.ui.components.RewardClaimGroupResolver.resolve(
        followerIds.size.toLong(),
        rewardClaimControlConfig.minFollowersToJoin,
      )
    val groupCode = assignment.group?.code ?: return@LaunchedEffect
    val myPosts = allPosts.filter { it.authorId == currentUserId && !it.isHiddenByModeration() }
    val dayStartMs = System.currentTimeMillis() - (24L * 60L * 60L * 1000L)
    val dailyCount = myPosts.count { (it.createdAt?.toDate()?.time ?: 0L) >= dayStartMs }.toLong()
    val totalViews = myPosts.sumOf { it.viewCount.coerceAtLeast(0L) }
    val boostCount = myPosts.count { it.boostExpiresAtMillis > 0L }.toLong()
    val mins = ((System.currentTimeMillis() - sessionStartMs) / 60_000L).coerceAtLeast(1L)
    com.example.data.RewardPromoRtdbSync.syncGroupActivity(
      context = context,
      userId = currentUserId,
      displayName = activeUserProfile?.displayName?.ifBlank { null } ?: initialDisplayName,
      username = publicUsername,
      followerCount = followerIds.size.toLong(),
      groupCode = groupCode,
      uploadsCount = myPosts.size.toLong(),
      dailyUploads = dailyCount,
      totalViews = totalViews,
      boostCount = boostCount,
      timeSpentMinutes = mins,
    )
  }
  val hostingBaseUrl = stringResource(R.string.public_hosting_base_url)
  val personalChannelUrl =
    remember(hostingBaseUrl, publicUsername) {
      MetaTagValidator.buildPublicProfileUrl(hostingBaseUrl, publicUsername)
    }
  val savedMonetagMeta =
    activeUserProfile?.monetag_meta?.takeIf { it.isNotBlank() }
      ?: appSettings.yourIdMonetization.monetagMeta
  val savedAdsterraMeta =
    activeUserProfile?.adsterra_meta?.takeIf { it.isNotBlank() }
      ?: appSettings.yourIdMonetization.adsterraMeta

  var acknowledgedAdDeletionId by remember { mutableStateOf<String?>(null) }
  var dismissedVideoDeletionId by remember { mutableStateOf<String?>(null) }
  var isPurgingDeletedUser by remember { mutableStateOf(false) }

  LaunchedEffect(activeUserAdDeletion?.id) {
    if (activeUserAdDeletion != null) {
      settingsStore.deleteMetaVerification()
    }
  }

  LaunchedEffect(activeUserDeletion?.id) {
    if (activeUserDeletion != null) {
      watchPostId = null
      isWatchMiniPlayer = false
      shortsViewerState = null
      showCreatePostSheet = false
      showSettingsScreen = false
      followersManagerInitialTab = null
      shareTargetPost = null
      editProfileDraft = null
      settingsStore.deleteMetaVerification()
      viewModel.purgeCurrentAccountForModeration(publicUsername)
    }
  }

  LaunchedEffect(deletedOwnVideoNotice?.id) {
    val videoRule = deletedOwnVideoNotice ?: return@LaunchedEffect
    if (activeWatchPost != null && videoRule.matchesPost(activeWatchPost)) {
      watchPostId = null
      isWatchMiniPlayer = false
    }
    shortsViewerState?.let { (curShorts, curIdx) ->
      val remaining = curShorts.filterNot { videoRule.matchesPost(it) }
      shortsViewerState =
        if (remaining.isEmpty()) null else remaining to curIdx.coerceIn(0, remaining.lastIndex)
    }
  }

  val openPostAction: (VideoPost) -> Unit = { post ->
    if (post.resolvedType() == PostType.SHORT) {
      val shorts = allPosts.filter { it.resolvedType() == PostType.SHORT }.ifEmpty { listOf(post) }
      val idx = shorts.indexOfFirst { it.id == post.id }.coerceAtLeast(0)
      watchPostId = null
      isWatchMiniPlayer = false
      shortsViewerState = shorts to idx
    } else {
      watchPostId = post.id
      isWatchMiniPlayer = false
      isWatchFullscreen = false
      nativeFullscreenCustomView = null
      isMiniPlayerPaused = false
    }
  }

  val systemSharePostAction: (VideoPost) -> Unit = { post ->
    viewModel.recordShare(post)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "ClipNest Video")
        putExtra(
          Intent.EXTRA_TEXT,
          "${post.caption.ifBlank { "Watch this clip on ClipNest!" }}\n${post.youtubeUrl}",
        )
      }
    context.startActivity(Intent.createChooser(shareIntent, "Share clip via"))
  }

  val sharePostAction: (VideoPost) -> Unit = { post ->
    shareTargetPost = post
  }

  Box(modifier = modifier.fillMaxSize().background(ClipNestBackground)) {
    Box(modifier = Modifier.fillMaxSize()) {
      when (selectedTab) {
        MainTab.HOME ->
          HomeFeedScreen(
            postsState = publicPostsState,
            userProfile = (userProfileState as? UiState.Success)?.data,
            likedPostIds = likedPostIds,
            followingIds = followingIds,
            friendIds = mutualFriendIds,
            adSlots = adSlots,
            adminAdScripts = adminAdScripts,
            searchQuery = searchQuery,
            isSearchVisible = isSearchVisible,
            highlightedPostId = highlightedPostId,
            scrollToTopTrigger = scrollToTopTrigger,
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refreshFeeds,
            onToggleSearch = viewModel::toggleSearchVisibility,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onOpenCreatePost = { showCreatePostSheet = true },
            onOpenWatchPost = openPostAction,
            onOpenShortsPlayer = { shorts, index ->
              watchPostId = null
              isWatchMiniPlayer = false
              shortsViewerState = shorts to index
            },
            onOpenCreatorProfile = viewModel::openCreatorProfile,
            onLikePost = viewModel::toggleLike,
            onCommentPost = { post -> viewModel.openComments(post.id) },
            onSharePost = sharePostAction,
            onClearHighlightedPost = viewModel::clearHighlightedPost,
            onOpenSettings = { showSettingsScreen = true },
            areChromeBarsVisible = areChromeBarsVisible,
            onChromeBarsVisibilityChange = { visible -> areChromeBarsVisible = visible },
          )
        MainTab.NOTIFICATIONS ->
          NotificationFeedScreen(
            notificationsState = filteredNotifications,
            activeFilter = notificationFilter,
            scrollToTopTrigger = scrollToTopTrigger,
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refreshFeeds,
            onSelectFilter = viewModel::setNotificationFilter,
            onNotificationClick = viewModel::openNotification,
          )
        MainTab.PROFILE -> {
          val profileAssignment =
            remember(followerIds.size, rewardClaimControlConfig.minFollowersToJoin) {
              com.example.ui.components.RewardClaimGroupResolver.resolve(
                followerIds.size.toLong(),
                rewardClaimControlConfig.minFollowersToJoin,
              )
            }
          val profileAssignedSchedule =
            profileAssignment.group?.let { rewardSchedules[it.code] }
          val profileJoinedAtMs =
            remember(currentUserId, profileAssignment.group?.code, profileAssignedSchedule?.updatedAt) {
              com.example.ui.components.RewardClaimMembershipStore.ensureMembershipIfAllowed(
                context = context,
                userId = currentUserId,
                assignment = profileAssignment,
                schedule = profileAssignedSchedule,
              )
            }
          ProfileFeedScreen(
            userProfileState = userProfileState,
            filteredPostsState = filteredProfilePosts,
            activeSubTab = profileSubTab,
            fallbackDisplayName = initialDisplayName,
            fallbackPhotoUrl = initialPhotoUrl,
            followersCount = followerIds.size,
            followingCount = followingIds.size,
            friendsCount = mutualFriendIds.size,
            pendingFollowBackCount = (followerIds - followingIds).size,
            coinBalance = coinWallet.coins,
            minFollowersToJoin = rewardClaimControlConfig.minFollowersToJoin,
            assignedRewardSchedule = profileAssignedSchedule,
            rewardGroupJoinedAtMs = profileJoinedAtMs,
            secretReward = mySecretReward,
            onSecretRewardCopied = { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            scrollToTopTrigger = scrollToTopTrigger,
            showSignOut = isLoginEnabled,
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refreshFeeds,
            onSelectSubTab = viewModel::setProfileSubTab,
            onOpenCreatePost = { showCreatePostSheet = true },
            onOpenEditProfile = { name, bio, photoUrl, coverUrl ->
              editProfileDraft = EditProfileDraft(name, bio, photoUrl, coverUrl)
            },
            onOpenFollowersManager = { tab -> followersManagerInitialTab = tab },
            onOpenSettings = {
              openRewardClaimDirect = false
              showSettingsScreen = true
            },
            onOpenRewardClaim = {
              openRewardClaimDirect = true
              showSettingsScreen = true
            },
            onPostClick = openPostAction,
            onDeletePost = viewModel::deletePost,
            onSignOut = { signOutUser(credentialManager, scope) },
            onChromeBarsVisibilityChange = { visible -> areChromeBarsVisible = visible },
          )
        }
      }
    }

    AnimatedVisibility(
      visible = isBottomBarVisible,
      enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      ClipNestBottomBar(
        selectedTab = selectedTab,
        unreadNotificationCount = if (appSettings.notificationsEnabled) unreadCount else 0,
        onTabSelected = viewModel::selectTab,
      )
    }

    AnimatedVisibility(
      visible = followersManagerInitialTab != null,
      enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
    ) {
      followersManagerInitialTab?.let { initialTab ->
        FollowersManagerScreen(
          currentUserId = currentUserId,
          followRelations = followRelations,
          initialTab = initialTab,
          onOpenCreatorProfile = { creatorId, creatorName, creatorPhotoUrl ->
            viewModel.openCreatorProfile(creatorId, creatorName, creatorPhotoUrl)
          },
          onToggleFollow = viewModel::toggleFollowCreator,
          onClose = { followersManagerInitialTab = null },
        )
      }
    }

    AnimatedVisibility(
      visible = viewingCreator != null,
      enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
    ) {
      viewingCreator?.let { creator ->
        val creatorPosts =
          remember(allPosts, creator.creatorId) {
            allPosts.filter { it.authorId == creator.creatorId && !it.isHiddenByModeration() }
          }
        CreatorProfileScreen(
          creator = creator,
          creatorPosts = creatorPosts,
          isFollowing = followingIds.contains(creator.creatorId),
          followsYou = followerIds.contains(creator.creatorId),
          isMutualFriend = mutualFriendIds.contains(creator.creatorId),
          onClose = viewModel::closeCreatorProfile,
          onToggleFollow = {
            viewModel.toggleFollowCreator(
              creatorId = creator.creatorId,
              creatorName = creator.displayName,
              creatorPhotoUrl = creator.photoUrl,
            )
          },
          onPostClick = { post ->
            viewModel.closeCreatorProfile()
            openPostAction(post)
          },
        )
      }
    }

    AnimatedVisibility(
      visible = showSettingsScreen,
      enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
    ) {
      val settingsAssignment =
        remember(followerIds.size, rewardClaimControlConfig.minFollowersToJoin) {
          com.example.ui.components.RewardClaimGroupResolver.resolve(
            followerIds.size.toLong(),
            rewardClaimControlConfig.minFollowersToJoin,
          )
        }
      val settingsAssignedSchedule =
        settingsAssignment.group?.let { rewardSchedules[it.code] }
      val settingsJoinedAtMs =
        remember(currentUserId, settingsAssignment.group?.code, settingsAssignedSchedule?.updatedAt) {
          com.example.ui.components.RewardClaimMembershipStore.ensureMembershipIfAllowed(
            context = context,
            userId = currentUserId,
            assignment = settingsAssignment,
            schedule = settingsAssignedSchedule,
          )
        }
      val onboardingStoreForSettings = remember(context) { com.example.data.ProfileOnboardingStore(context) }
      val currentOnboardingData = remember(onboardingStoreForSettings, currentUserId, editProfileDraft) {
        onboardingStoreForSettings.load(currentUserId)
      }
      SettingsScreen(
        settings = appSettings,
        publicUsername = publicUsername,
        personalChannelUrl = personalChannelUrl,
        savedMonetagMeta = savedMonetagMeta,
        savedAdsterraMeta = savedAdsterraMeta,
        metaTagControl = metaTagControlConfig,
        todayMetaSavesUsed = todayMetaSavesUsed,
        followerCount = followerIds.size.toLong(),
        minFollowersToJoin = rewardClaimControlConfig.minFollowersToJoin,
        userId = currentUserId,
        assignedRewardSchedule = settingsAssignedSchedule,
        rewardGroupJoinedAtMs = settingsJoinedAtMs,
        initialOpenRewardClaim = openRewardClaimDirect,
        profileOnboarding = currentOnboardingData,
        onCopyPromoCode = { code ->
          clipboardManager.setText(AnnotatedString(code))
          scope.launch {
            snackbarHostState.showSnackbar("Promo code copied: $code")
          }
        },
        onClose = {
          showSettingsScreen = false
          openRewardClaimDirect = false
        },
        onToggleDarkMode = settingsStore::setDarkMode,
        onToggleAutoPlay = settingsStore::setAutoPlayOnWatch,
        onToggleDataSaver = settingsStore::setDataSaverMode,
        onToggleNotifications = settingsStore::setNotificationsEnabled,
        onCopyPersonalUrl = {
          clipboardManager.setText(AnnotatedString(personalChannelUrl))
          scope.launch {
            snackbarHostState.showSnackbar("Personal link copied: $personalChannelUrl")
          }
        },
        onSaveMetaVerification = { monetagCode, adsterraCode, onDone, onError ->
          viewModel.updateMetaVerification(
            monetagMeta = monetagCode,
            adsterraMeta = adsterraCode,
            onSuccess = {
              settingsStore.saveMetaVerification(publicUsername, monetagCode, adsterraCode)
              onDone()
            },
            onError = onError,
          )
        },
        onDeleteMetaVerification = { onDone, onError ->
          viewModel.updateMetaVerification(
            monetagMeta = "",
            adsterraMeta = "",
            onSuccess = {
              settingsStore.deleteMetaVerification()
              onDone()
            },
            onError = onError,
          )
        },
        onClearSessionViews = viewModel::clearSessionViews,
      )
    }

    // Active long-video watch session: full-screen when expanded, or YouTube-style corner
    // mini-player when Back is pressed, sharing the live WebView via movableContentOf.
    activeWatchPost?.let { watchPost ->
      val watchTracker =
        rememberAttentiveWatchTracker(
          postId = watchPost.id,
          requiredWatchMillis = userAdControlConfig.longVideoRequiredMillis(),
          isActive = true,
        )
      var unlockedUserAdScript by remember(watchPost.id) { mutableStateOf<String?>(null) }

      LaunchedEffect(watchPost.id, watchTracker.isUnlocked) {
        unlockedUserAdScript =
          if (watchTracker.isUnlocked) {
            viewModel.resolvePostAdScript(watchPost)?.trim()?.takeIf { it.isNotBlank() }
          } else {
            null
          }
      }

      val sharedWatchPlayer =
        remember(watchPost.id, watchPost.youtubeVideoId) {
          movableContentOf {
            YouTubeEmbedPlayer(
              videoId = watchPost.youtubeVideoId,
              fillMaxSize = true,
              autoPlayOnStart = appSettings.autoPlayOnWatch,
              isExternallyPaused = isMiniPlayerPaused,
              enablePinchZoom = !isWatchMiniPlayer,
              triggerFullscreenOnPinchOut = !isWatchMiniPlayer && !isWatchFullscreen,
              zoomToggleTrigger = zoomToggleSeq,
              zoomResetKey = isWatchFullscreen to isWatchMiniPlayer,
              cornerRadius = 0.dp,
              onPlayerStateChange = { state ->
                watchTracker.onPlayerState(state)
                latestWatchPlayerState = state
                if (state == 1) {
                  isMiniPlayerPaused = false
                } else if (state == 2) {
                  isMiniPlayerPaused = true
                }
              },
              onVideoTimeUpdate = watchTracker::onVideoTime,
              onZoomStateChanged = { watchZoomState = it },
              onPinchOutToFullscreen = {
                isWatchMiniPlayer = false
                isWatchFullscreen = true
              },
              onVideoSingleTap = {
                if (isWatchFullscreen) {
                  fullscreenTapSeq++
                }
              },
              onEnterNativeFullscreen = { customView, callback ->
                nativeFullscreenCustomView = customView to callback
                isWatchMiniPlayer = false
                isWatchFullscreen = true
              },
              onExitNativeFullscreen = {
                nativeFullscreenCustomView = null
                isWatchFullscreen = false
                fullscreenTapSeq = 0
              },
              testTag = "watch_screen_player_${watchPost.id}",
            )
          }
        }

      val exitFullscreenAction: () -> Unit = {
        nativeFullscreenCustomView?.second?.let { cb ->
          runCatching { cb.onCustomViewHidden() }
        }
        nativeFullscreenCustomView = null
        isWatchFullscreen = false
        fullscreenTapSeq = 0
        watchZoomState = ZoomOverlayState()
      }

      if (isWatchFullscreen || nativeFullscreenCustomView != null) {
        WatchFullscreenPlayerOverlay(
          zoomState = watchZoomState,
          onToggleZoomFill = { zoomToggleSeq++ },
          onExitFullscreen = exitFullscreenAction,
          controlsTapSeq = fullscreenTapSeq,
          nativeCustomView = nativeFullscreenCustomView?.first,
          onNativeZoomStateChanged = { watchZoomState = it },
          inlinePlayerContent =
            if (nativeFullscreenCustomView == null) {
              { sharedWatchPlayer() }
            } else {
              null
            },
        )
      } else if (!isWatchMiniPlayer) {
        VideoWatchScreen(
          post = watchPost,
          allPosts = allPosts,
          likedPostIds = likedPostIds,
          currentUserId = currentUserId,
          followingIds = followingIds,
          friendIds = mutualFriendIds,
          userMonetization = appSettings.yourIdMonetization,
          userAdControl = userAdControlConfig,
          autoPlayOnWatch = appSettings.autoPlayOnWatch,
          externalPlayerContent = sharedWatchPlayer,
          externalWatchTracker = watchTracker,
          externalUnlockedAdScript = unlockedUserAdScript,
          onResolvePostAdScript = viewModel::resolvePostAdScript,
          onOpenCreatorProfile = { creatorId, creatorName, creatorPhotoUrl ->
            isWatchMiniPlayer = true
            viewModel.openCreatorProfile(creatorId, creatorName, creatorPhotoUrl)
          },
          onToggleFollow = viewModel::toggleFollowCreator,
          onClose = { isWatchMiniPlayer = true },
          onEnterFullscreen = { isWatchFullscreen = true },
          onSelectPost = openPostAction,
          onVerifiedView = viewModel::onVerifiedVideoWatch,
          onLike = viewModel::toggleLike,
          onComment = { post -> viewModel.openComments(post.id) },
          onShare = sharePostAction,
        )
      } else {
        val targetMiniClearance =
          if (viewingCreator == null && !showSettingsScreen && isBottomBarVisible) 76.dp else 16.dp
        val animatedMiniClearance by animateDpAsState(
          targetValue = targetMiniClearance,
          label = "mini_player_clearance",
        )
        WatchFloatingMiniPlayer(
          post = watchPost,
          isPaused = isMiniPlayerPaused || latestWatchPlayerState == 2,
          playerContent = sharedWatchPlayer,
          onExpand = { isWatchMiniPlayer = false },
          onTogglePlayPause = {
            val currentlyPaused = isMiniPlayerPaused || latestWatchPlayerState == 2
            isMiniPlayerPaused = !currentlyPaused
          },
          onClose = {
            nativeFullscreenCustomView?.second?.let { cb ->
              runCatching { cb.onCustomViewHidden() }
            }
            nativeFullscreenCustomView = null
            watchPostId = null
            isWatchFullscreen = false
            isWatchMiniPlayer = false
          },
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .navigationBarsPadding()
              .padding(end = 12.dp, bottom = animatedMiniClearance),
        )
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = if (isBottomBarVisible) 70.dp else 8.dp),
    )
  }

  if (showCreatePostSheet) {
    CreatePostModalSheet(
      videoControl = videoControlConfig,
      userAdControl = userAdControlConfig,
      coinBoostControl = coinBoostControlConfig,
      coinBalance = coinWallet.coins,
      availableDirectLinksCount = directLinks.count { it.enabled },
      onPickDirectLink = viewModel::pickNextDirectLink,
      todaySharesUsed = todayEmbedSharesUsed,
      onDismiss = { showCreatePostSheet = false },
      onSubmit = { url, caption, type, userAdScript, coinSteps, usedAdBoost, onDone, onError ->
        viewModel.createPost(url, caption, type, userAdScript, coinSteps, usedAdBoost, onDone, onError)
      },
    )
  }

  val activeCommentPost = allPosts.firstOrNull { it.id == activeCommentPostId }
  if (activeCommentPost != null) {
    CommentsModalSheet(
      post = activeCommentPost,
      commentsState = activeCommentsState,
      onDismiss = viewModel::closeComments,
      onSubmitComment = { text, onDone -> viewModel.submitComment(activeCommentPost, text, onDone) },
    )
  }

  shortsViewerState?.let { (shorts, initialIdx) ->
    val latestShorts =
      allPosts.filter { post -> shorts.any { it.id == post.id } && !post.isHiddenByModeration() }
    if (latestShorts.isEmpty()) {
      LaunchedEffect(shorts) { shortsViewerState = null }
    } else {
      val reelsPlayerAdConfig =
        adSlots.firstOrNull { it.resolvedPlacement() == AdSlotPlacement.REELS_PLAYER }
      ShortsFullScreenViewer(
        shorts = latestShorts,
        initialIndex = initialIdx.coerceIn(0, latestShorts.lastIndex),
        likedPostIds = likedPostIds,
        reelsAdConfig = reelsPlayerAdConfig,
        adminAdScripts = adminAdScripts,
        userMonetization = appSettings.yourIdMonetization,
        userAdControl = userAdControlConfig,
        onResolvePostAdScript = viewModel::resolvePostAdScript,
        onOpenCreatorProfile = { creatorId, creatorName, creatorPhotoUrl ->
          shortsViewerState = null
          viewModel.openCreatorProfile(creatorId, creatorName, creatorPhotoUrl)
        },
        onClose = { shortsViewerState = null },
        onVerifiedView = viewModel::onVerifiedVideoWatch,
        onLike = viewModel::toggleLike,
        onComment = { post -> viewModel.openComments(post.id) },
        onShare = sharePostAction,
      )
    }
  }

  editProfileDraft?.let { draft ->
    EditProfileDialog(
      userId = currentUserId,
      initialName = draft.name,
      initialBio = draft.bio,
      initialPhotoUrl = draft.photoUrl,
      initialCoverUrl = draft.coverUrl,
      termsText = rewardClaimControlConfig.effectiveTermsText(),
      promoCodeBonusCoins = coinBoostControlConfig.promoCodeBonusCoins,
      onOnboardingSaved = { saved ->
        com.example.data.RewardPromoRtdbSync.syncPromoterOnboarding(
          context = context,
          userId = currentUserId,
          displayName = draft.name,
          username = publicUsername,
          email = "",
          data = saved,
        )
        viewModel.claimPromoCodeBonusIfEligible(saved) { awarded ->
          val baseMsg =
            if (saved.approvalStatus == "APPROVED") {
              if (saved.myPromoCode.isNotBlank()) {
                "Approved! Your Promo Code: ${saved.myPromoCode}"
              } else {
                "Profile saved & Approved!"
              }
            } else {
              "Saved (Not Approved)"
            }
          val msg =
            if (awarded > 0L) "$baseMsg • +$awarded bonus coins for video boost!"
            else baseMsg
          scope.launch { snackbarHostState.showSnackbar(msg) }
        }
      },
      onDismiss = { editProfileDraft = null },
      onSave = { name, bio, photoUrl, coverUrl, onDone, onError ->
        viewModel.updateProfile(
          displayName = name,
          bio = bio,
          photoUrl = photoUrl,
          coverUrl = coverUrl,
          onSuccess = onDone,
          onError = onError,
        )
      },
    )
  }

  shareTargetPost?.let { targetPost ->
    VideoShareOptionsSheet(
      post = targetPost,
      onDismiss = { shareTargetPost = null },
      onShareViaSystem = systemSharePostAction,
      onCopyLink = { post ->
        val link = post.youtubeUrl.ifBlank { post.safeEmbedUrl() }
        clipboardManager.setText(AnnotatedString(link))
        viewModel.recordShare(post)
        scope.launch {
          snackbarHostState.showSnackbar("Clip link copied")
        }
      },
      onSubmitIssue = { post, issueType, reason, onDone, onError ->
        viewModel.submitContentReport(
          post = post,
          issueType = issueType,
          reason = reason,
          onSuccess = {
            if (watchPostId == post.id) {
              watchPostId = null
              isWatchMiniPlayer = false
            }
            shortsViewerState?.let { (curShorts, curIdx) ->
              val remaining = curShorts.filter { it.id != post.id }
              shortsViewerState = if (remaining.isEmpty()) null else remaining to curIdx.coerceIn(0, remaining.lastIndex)
            }
            onDone()
          },
          onError = onError,
        )
      },
    )
  }

  val blockedUserRule = activeUserDeletion
  val blockedUserAdRule = activeUserAdDeletion
  val deletedVideoRule = deletedOwnVideoNotice

  if (blockedUserRule != null) {
    AlertDialog(
      onDismissRequest = {},
      title = {
        Text(
          text = "ইউজার আইডি ডিলিট করা হয়েছে",
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.error,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "অ্যাডমিন প্যানেল থেকে আপনার ইউজার আইডি ও সব ভিডিও ডিলিট করা হয়েছে।",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (blockedUserRule.youtubeUrl.isNotBlank()) {
            Text(
              text = "লিংক: ${blockedUserRule.youtubeUrl}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "কারণ: ${blockedUserRule.reason.ifBlank { "অ্যাডমিন রিপোর্ট ও নীতিমালা ভঙ্গ" }}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (!isPurgingDeletedUser) {
              isPurgingDeletedUser = true
              scope.launch {
                viewModel.purgeCurrentAccountForModeration(publicUsername)
                settingsStore.deleteMetaVerification()
                if (isLoginEnabled) {
                  signOutUser(credentialManager, scope)
                }
                isPurgingDeletedUser = false
              }
            }
          },
          enabled = !isPurgingDeletedUser,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("user_deleted_logout_button"),
        ) {
          Text(if (isPurgingDeletedUser) "মুছে ফেলা হচ্ছে..." else "ঠিক আছে / লগআউট")
        }
      },
    )
  } else if (blockedUserAdRule != null && acknowledgedAdDeletionId != blockedUserAdRule.id) {
    AlertDialog(
      onDismissRequest = { acknowledgedAdDeletionId = blockedUserAdRule.id },
      title = {
        Text(
          text = "ইউজার এড ডিলিট করা হয়েছে",
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.error,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "অ্যাডমিন প্যানেল থেকে আপনার ইউজার এড স্ক্রিপ্ট ও মনিটাইজেশন ট্যাগ ডিলিট করা হয়েছে।",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (blockedUserAdRule.youtubeUrl.isNotBlank()) {
            Text(
              text = "ভিডিও লিংক: ${blockedUserAdRule.youtubeUrl}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "কারণ: ${blockedUserAdRule.reason.ifBlank { "অ্যাডমিন নীতিমালা ভঙ্গ" }}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = { acknowledgedAdDeletionId = blockedUserAdRule.id },
          modifier = Modifier.testTag("ad_deleted_notice_ok_button"),
        ) {
          Text("বুঝেছি")
        }
      },
    )
  } else if (deletedVideoRule != null && dismissedVideoDeletionId != deletedVideoRule.id) {
    AlertDialog(
      onDismissRequest = { dismissedVideoDeletionId = deletedVideoRule.id },
      title = {
        Text(
          text = "আপনার ভিডিও ডিলিট করা হয়েছে",
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.error,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "অ্যাডমিন প্যানেল থেকে আপনার শেয়ার করা একটি ভিডিও ডিলিট করা হয়েছে।",
            style = MaterialTheme.typography.bodyMedium,
          )
          if (deletedVideoRule.youtubeUrl.isNotBlank()) {
            Text(
              text = "ভিডিও লিংক: ${deletedVideoRule.youtubeUrl}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "কারণ: ${deletedVideoRule.reason.ifBlank { "অ্যাডমিন রিপোর্ট ভেরিফিকেশন" }}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = { dismissedVideoDeletionId = deletedVideoRule.id },
          modifier = Modifier.testTag("video_deleted_notice_ok_button"),
        ) {
          Text("ঠিক আছে")
        }
      },
    )
  }
}
