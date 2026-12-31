package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdSlotConfig
import com.example.data.AdminAdScriptItem
import com.example.data.AdminDeletedUserAdRule
import com.example.data.AdminDeletedUserRule
import com.example.data.AdminDeletedVideoRule
import com.example.data.AdminModerationState
import com.example.data.AntiFarmPolicy
import com.example.data.AppNotification
import com.example.data.BoostedVideoRecord
import com.example.data.CacheControlConfig
import com.example.data.ClipNestDataSource
import com.example.data.CoinBoostControlConfig
import com.example.data.ContentIssueType
import com.example.data.DirectLinkAdItem
import com.example.data.DirectLinkValidator
import com.example.data.FeedDiscoveryRanker
import com.example.data.FollowRelation
import com.example.data.MainTab
import com.example.data.MetaTagControlConfig
import com.example.data.NotificationCategory
import com.example.data.NotificationFilter
import com.example.data.PostComment
import com.example.data.PostType
import com.example.data.ProfileSubTab
import com.example.data.PromotedVideoItem
import com.example.data.PromotedVideoMatcher
import com.example.data.RefreshOutcome
import com.example.data.SeedVideoCatalog
import com.example.data.UserAdControlConfig
import com.example.data.UserCoinWallet
import com.example.data.UserProfile
import com.example.data.VideoControlConfig
import com.example.data.VideoPost
import com.example.data.defaultAdSlots
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

data class CreatorProfileUiState(
  val creatorId: String,
  val displayName: String,
  val username: String = "",
  val bio: String = "",
  val photoUrl: String? = null,
  val isLoadingProfile: Boolean = false,
  val isFollowUpdating: Boolean = false,
)

class ClipNestViewModel(
  private val repository: ClipNestDataSource,
  val currentUserId: String,
  private val initialDisplayName: String,
  private val initialPhotoUrl: String?,
) : ViewModel() {

  private val viewedPostIdsInSession = mutableSetOf<String>()
  private val autoDeletedModeratedPostIds = mutableSetOf<String>()
  private val autoPurgedAdKeys = mutableSetOf<String>()

  private val _selectedTab = MutableStateFlow(MainTab.HOME)
  val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _isSearchVisible = MutableStateFlow(false)
  val isSearchVisible: StateFlow<Boolean> = _isSearchVisible.asStateFlow()

  private val _notificationFilter = MutableStateFlow(NotificationFilter.ALL)
  val notificationFilter: StateFlow<NotificationFilter> = _notificationFilter.asStateFlow()

  private val _profileSubTab = MutableStateFlow(ProfileSubTab.ALL)
  val profileSubTab: StateFlow<ProfileSubTab> = _profileSubTab.asStateFlow()

  private val _activeCommentPostId = MutableStateFlow<String?>(null)
  val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

  private val _highlightedPostId = MutableStateFlow<String?>(null)
  val highlightedPostId: StateFlow<String?> = _highlightedPostId.asStateFlow()

  private val _scrollToTopTrigger = MutableStateFlow(0)
  val scrollToTopTrigger: StateFlow<Int> = _scrollToTopTrigger.asStateFlow()

  private val _quotaRefreshTrigger = MutableStateFlow(0)
  private val _metaSaveQuotaRefreshTrigger = MutableStateFlow(0)

  private val _viewingCreator = MutableStateFlow<CreatorProfileUiState?>(null)
  val viewingCreator: StateFlow<CreatorProfileUiState?> = _viewingCreator.asStateFlow()

  private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarMessage = _snackbarMessage.asSharedFlow()

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  init {
    viewModelScope.launch {
      repository.ensureUserProfile(currentUserId, initialDisplayName, initialPhotoUrl)
    }
  }

  private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(tag, fallbackError, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val userProfileState: StateFlow<UiState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .toUiState("ProfileVM", "Failed to load user profile")

  val followRelations: StateFlow<List<FollowRelation>> =
    repository
      .observeFollowRelations(currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("FollowVM", "Failed to observe follow relations", firestoreError ?: error)
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  private data class SeedInteractionState(
    val hiddenIds: Set<String> = emptySet(),
    val likedIds: Set<String> = emptySet(),
    val followedCreatorIds: Set<String> = emptySet(),
  )

  private val localSeedState = MutableStateFlow(SeedInteractionState())

  val followingIds: StateFlow<Set<String>> =
    combine(followRelations, localSeedState) { relations, seedState ->
        relations.filter { it.followerId == currentUserId }.map { it.targetId }.toSet() +
          seedState.followedCreatorIds
      }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val followerIds: StateFlow<Set<String>> =
    followRelations
      .map { relations ->
        relations.filter { it.targetId == currentUserId }.map { it.followerId }.toSet()
      }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val mutualFriendIds: StateFlow<Set<String>> =
    combine(followingIds, followerIds) { following, followers -> following intersect followers }
      .distinctUntilChanged()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val moderationState: StateFlow<AdminModerationState> =
    repository
      .observeModerationState()
      .catch { emit(AdminModerationState()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AdminModerationState(),
      )

  val activeUserDeletion: StateFlow<AdminDeletedUserRule?> =
    combine(moderationState, userProfileState) { mod, profileState ->
        val username = (profileState as? UiState.Success)?.data?.username.orEmpty()
        mod.findUserDeletion(currentUserId, username)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val activeUserAdDeletion: StateFlow<AdminDeletedUserAdRule?> =
    combine(moderationState, userProfileState) { mod, profileState ->
        val username = (profileState as? UiState.Success)?.data?.username.orEmpty()
        mod.findUserAdDeletionForUser(currentUserId, username)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  private val rawUserPostsFlow: Flow<List<VideoPost>> = repository.observeUserPosts(currentUserId)

  val deletedOwnVideoNotice: StateFlow<AdminDeletedVideoRule?> =
    combine(rawUserPostsFlow, moderationState, userProfileState) { rawPosts, mod, profileState ->
        val username = (profileState as? UiState.Success)?.data?.username.orEmpty()
        val matchedFromPosts = rawPosts.firstNotNullOfOrNull { post -> mod.findVideoDeletion(post) }
        matchedFromPosts
          ?: mod.deletedVideos.firstOrNull { rule ->
            (rule.targetUserId.isNotBlank() && rule.targetUserId == currentUserId) ||
              (username.isNotBlank() && rule.targetUsername.equals(username, ignoreCase = true))
          }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val promotedVideos: StateFlow<List<PromotedVideoItem>> =
    repository
      .observePromotedVideos()
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val coinBoostControlConfig: StateFlow<CoinBoostControlConfig> =
    repository
      .observeCoinBoostControlConfig()
      .catch { emit(CoinBoostControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CoinBoostControlConfig(),
      )

  val rewardClaimControlConfig: StateFlow<com.example.data.RewardClaimControlConfig> =
    repository
      .observeRewardClaimControlConfig()
      .catch { emit(com.example.data.RewardClaimControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = com.example.data.RewardClaimControlConfig(),
      )

  val rewardSchedules: StateFlow<Map<String, com.example.data.RewardGroupSchedule>> =
    repository
      .observeRewardSchedules()
      .catch { emit(emptyMap()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyMap(),
      )

  val directLinks: StateFlow<List<DirectLinkAdItem>> =
    repository
      .observeDirectLinks()
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val boostedVideos: StateFlow<List<BoostedVideoRecord>> =
    repository
      .observeBoostedVideos()
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val coinWallet: StateFlow<UserCoinWallet> =
    repository
      .observeCoinWallet(currentUserId)
      .catch { emit(UserCoinWallet()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UserCoinWallet(),
      )

  private var directLinkCursor = 0
  private var activeCoinSecondsAccum = 0
  private var coinClaimInFlight = false

  fun pickNextDirectLink(): DirectLinkAdItem? {
    val active =
      directLinks.value.filter { it.enabled && DirectLinkValidator.isSafeHttpUrl(it.url) }
    if (active.isEmpty()) return null
    val chosen = active[directLinkCursor % active.size]
    directLinkCursor = (directLinkCursor + 1) % active.size
    return chosen
  }

  fun claimPromoCodeBonusIfEligible(
    data: com.example.data.ProfileOnboardingData,
    onResult: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val awarded =
        repository.claimPromoCodeBonusIfEligible(
          userId = currentUserId,
          referredPromoCode = data.referredPromoCode,
          myPromoCode = data.myPromoCode,
        )
      onResult(awarded)
    }
  }

  fun onCoinSessionTick(elapsedSeconds: Int = 5) {
    val cfg = coinBoostControlConfig.value.sanitized()
    if (!cfg.enabled || currentUserId.isBlank() || coinClaimInFlight) return
    activeCoinSecondsAccum += elapsedSeconds.coerceIn(1, 15)
    if (activeCoinSecondsAccum < cfg.secondsPerCoin) return
    activeCoinSecondsAccum = 0
    coinClaimInFlight = true
    viewModelScope.launch {
      try {
        repository.claimEarnedCoin(currentUserId)
      } finally {
        coinClaimInFlight = false
      }
    }
  }

  val publicPostsState: StateFlow<UiState<List<VideoPost>>> =
    combine(
        combine(
          repository.observePublicPosts(),
          followingIds,
          mutualFriendIds,
          moderationState,
          promotedVideos,
        ) { rawPosts, following, friends, mod, promoted ->
          val withPromotions =
            PromotedVideoMatcher.resolveFeedPostsWithPromotions(
              posts = rawPosts,
              promotedVideos = promoted,
              moderationState = mod,
            )
          val sanitized =
            withPromotions
              .filterNot { post ->
                mod.findVideoDeletion(post) != null ||
                  mod.findUserDeletion(post.authorId, post.authorUsername) != null
              }
              .map { post ->
                if (mod.findUserAdDeletionForPost(post) != null && post.userAdScript.isNotBlank()) {
                  post.copy(userAdScript = "")
                } else {
                  post
                }
              }
          Triple(sanitized, Triple(following, friends, promoted), mod)
        },
        boostedVideos,
        localSeedState,
      ) { (sanitized, socialTuple, mod), boosted, seedState ->
        val (following, friends, promoted) = socialTuple
        val nowMs = System.currentTimeMillis()
        val activeBoostByPostId =
          boosted.filter { it.boostExpiresAtMs > nowMs && it.postId.isNotBlank() }
            .associateBy { it.postId }
        val activeBoostByYtId =
          boosted.filter { it.boostExpiresAtMs > nowMs && it.youtubeVideoId.isNotBlank() }
            .groupBy { it.youtubeVideoId.lowercase() }
            .mapValues { (_, list) -> list.maxOf { it.boostExpiresAtMs } }

        val enrichedPosts =
          sanitized.map { post ->
            val rtdbExpiry =
              maxOf(
                activeBoostByPostId[post.id]?.boostExpiresAtMs ?: 0L,
                activeBoostByYtId[post.youtubeVideoId.lowercase()] ?: 0L,
              )
            if (rtdbExpiry > post.boostExpiresAtMillis) {
              post.copy(boostExpiresAtMillis = rtdbExpiry)
            } else {
              post
            }
          }

        val rankedRealPosts =
          FeedDiscoveryRanker.rankDiscoveryFeed(
            posts = enrichedPosts,
            followingIds = following,
            friendIds = friends,
            nowMillis = nowMs,
            promotedVideos = promoted,
          )
        SeedVideoCatalog.mergeWithSeedPosts(
          rankedRealPosts = rankedRealPosts,
          moderationState = mod,
          hiddenSeedIds = seedState.hiddenIds,
        ).map { post ->
          if (SeedVideoCatalog.isSeedPost(post) && post.id in seedState.likedIds) {
            post.copy(likeCount = post.likeCount + 1L)
          } else {
            post
          }
        }
      }
      .toUiState("HomePostsVM", "Failed to load home feed")

  val userPostsState: StateFlow<UiState<List<VideoPost>>> =
    combine(rawUserPostsFlow, moderationState, userProfileState) { rawPosts, mod, profileState ->
        val username = (profileState as? UiState.Success)?.data?.username.orEmpty()
        rawPosts.forEach { post ->
          if (mod.findVideoDeletion(post) != null && autoDeletedModeratedPostIds.add(post.id)) {
            viewModelScope.launch { repository.deletePost(post.id) }
          }
        }
        val adAffectedPostIds =
          rawPosts.filter { post -> mod.findUserAdDeletionForPost(post) != null }.map { it.id }.toSet()
        val userAdBlocked = mod.findUserAdDeletionForUser(currentUserId, username) != null
        if (userAdBlocked || adAffectedPostIds.isNotEmpty()) {
          val purgeKey = "${userAdBlocked}_${adAffectedPostIds.sorted().joinToString(",")}_${mod.deletedUserAds.size}"
          if (autoPurgedAdKeys.add(purgeKey)) {
            viewModelScope.launch {
              repository.purgeModeratedUserAds(
                userId = currentUserId,
                username = username,
                postIds = if (userAdBlocked) emptySet() else adAffectedPostIds,
              )
            }
          }
        }
        rawPosts
          .filterNot { post ->
            mod.findVideoDeletion(post) != null ||
              mod.findUserDeletion(post.authorId, post.authorUsername) != null
          }
          .map { post ->
            if (mod.findUserAdDeletionForPost(post) != null && post.userAdScript.isNotBlank()) {
              post.copy(userAdScript = "")
            } else {
              post
            }
          }
      }
      .toUiState("UserPostsVM", "Failed to load your posts")

  val videoControlConfig: StateFlow<VideoControlConfig> =
    repository
      .observeVideoControlConfig()
      .catch { emit(VideoControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = VideoControlConfig(),
      )

  val userAdControlConfig: StateFlow<UserAdControlConfig> =
    repository
      .observeUserAdControlConfig()
      .catch { emit(UserAdControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UserAdControlConfig(),
      )

  val cacheControlConfig: StateFlow<CacheControlConfig> =
    repository
      .observeCacheControlConfig()
      .catch { emit(CacheControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CacheControlConfig(),
      )

  val todayEmbedSharesUsed: StateFlow<Int> =
    combine(userPostsState, _quotaRefreshTrigger) { state, _ ->
        val dbTodayCount =
          when (state) {
            is UiState.Success -> {
              val startOfDayMs = startOfTodayMillis()
              state.data.count { post ->
                val ts = post.createdAt?.toDate()?.time ?: 0L
                ts >= startOfDayMs
              }
            }
            else -> 0
          }
        val localCount = repository.getTodayRecordedEmbedShares(currentUserId)
        maxOf(dbTodayCount, localCount)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = repository.getTodayRecordedEmbedShares(currentUserId),
      )

  val metaTagControlConfig: StateFlow<MetaTagControlConfig> =
    repository
      .observeMetaTagControlConfig()
      .catch { emit(MetaTagControlConfig()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = MetaTagControlConfig(),
      )

  val todayMetaSavesUsed: StateFlow<Int> =
    _metaSaveQuotaRefreshTrigger
      .map { repository.getTodayRecordedMetaSaves(currentUserId) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = repository.getTodayRecordedMetaSaves(currentUserId),
      )

  val likedPostIds: StateFlow<Set<String>> =
    combine(
        repository
          .observeLikedPostIds(currentUserId)
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w("LikesVM", "Failed to observe likes", firestoreError ?: error)
            emit(emptySet())
          },
        localSeedState,
      ) { remoteLiked, seedState ->
        remoteLiked + seedState.likedIds
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val notificationsState: StateFlow<UiState<List<AppNotification>>> =
    repository
      .observeNotifications(currentUserId)
      .toUiState("NotifVM", "Failed to load notifications")

  val adSlots: StateFlow<List<AdSlotConfig>> =
    repository
      .observeAdSlots()
      .catch { emit(defaultAdSlots()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = defaultAdSlots(),
      )

  val adminAdScripts: StateFlow<List<AdminAdScriptItem>> =
    repository
      .observeAdminAdScripts()
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val unreadNotificationCount: StateFlow<Int> =
    notificationsState
      .map { state ->
        when (state) {
          is UiState.Success -> state.data.count { !it.hasBeenRead }
          else -> 0
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = 0,
      )

  val filteredNotifications: StateFlow<UiState<List<AppNotification>>> =
    combine(notificationsState, _notificationFilter) { state, filter ->
        when (state) {
          is UiState.Loading -> UiState.Loading
          is UiState.Error -> state
          is UiState.Success -> {
            val items =
              when (filter) {
                NotificationFilter.ALL -> state.data
                NotificationFilter.COMMENTS ->
                  state.data.filter { it.resolvedCategory() == NotificationCategory.COMMENT }
                NotificationFilter.MENTIONS ->
                  state.data.filter { it.resolvedCategory() == NotificationCategory.MENTION }
              }
            UiState.Success(items)
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val filteredProfilePosts: StateFlow<UiState<List<VideoPost>>> =
    combine(userPostsState, _profileSubTab) { state, tab ->
        when (state) {
          is UiState.Loading -> UiState.Loading
          is UiState.Error -> state
          is UiState.Success -> {
            val items =
              when (tab) {
                ProfileSubTab.ALL -> state.data
                ProfileSubTab.THUMBNAILS ->
                  state.data.filter { it.resolvedType() == PostType.THUMBNAIL }
                ProfileSubTab.REELS ->
                  state.data.filter {
                    val type = it.resolvedType()
                    type == PostType.SHORT || type == PostType.VIDEO
                  }
              }
            UiState.Success(items)
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  @OptIn(ExperimentalCoroutinesApi::class)
  val activeCommentsState: StateFlow<UiState<List<PostComment>>> =
    _activeCommentPostId
      .flatMapLatest { postId ->
        if (postId.isNullOrBlank()) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository
            .observeComments(postId)
            .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Comments error"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Success(emptyList()),
      )

  fun selectTab(tab: MainTab) {
    _selectedTab.value = tab
    _scrollToTopTrigger.value += 1
  }

  fun toggleSearchVisibility() {
    val next = !_isSearchVisible.value
    _isSearchVisible.value = next
    if (!next) _searchQuery.value = ""
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun setNotificationFilter(filter: NotificationFilter) {
    _notificationFilter.value = filter
  }

  fun setProfileSubTab(tab: ProfileSubTab) {
    _profileSubTab.value = tab
  }

  fun openComments(postId: String) {
    _activeCommentPostId.value = postId
    viewModelScope.launch { repository.refreshCommentsIfExpired(postId) }
  }

  fun closeComments() {
    _activeCommentPostId.value = null
  }

  fun refreshFeeds() {
    if (_isRefreshing.value) return
    viewModelScope.launch {
      _isRefreshing.value = true
      try {
        when (repository.refreshAllCaches(currentUserId)) {
          is RefreshOutcome.ServedFromCache,
          RefreshOutcome.RefreshedFromServer,
          is RefreshOutcome.OfflineFallback -> {
            _snackbarMessage.tryEmit("refresh your device")
          }
        }
      } finally {
        _isRefreshing.value = false
      }
    }
  }

  fun clearHighlightedPost() {
    _highlightedPostId.value = null
  }

  fun onVerifiedVideoWatch(postId: String, watchDurationMs: Long) {
    if (postId.isBlank() || watchDurationMs < AntiFarmPolicy.MIN_WATCH_DURATION_MS) return
    if (viewedPostIdsInSession.add(postId)) {
      viewModelScope.launch { repository.incrementViewCount(postId, watchDurationMs) }
    }
  }

  fun clearSessionViews() {
    viewedPostIdsInSession.clear()
    _snackbarMessage.tryEmit("Session view cache cleared")
  }

  private fun currentActorName(): String {
    val profile = (userProfileState.value as? UiState.Success)?.data
    return profile?.displayName?.takeIf { it.isNotBlank() }
      ?: initialDisplayName.takeIf { it.isNotBlank() }
      ?: "ClipNest Creator"
  }

  private fun currentActorPhoto(): String? {
    val profile = (userProfileState.value as? UiState.Success)?.data
    return profile?.photoUrl ?: initialPhotoUrl
  }

  fun openCreatorProfile(
    creatorId: String,
    fallbackName: String,
    fallbackPhotoUrl: String?,
  ) {
    if (creatorId.isBlank()) return
    if (creatorId == currentUserId) {
      _viewingCreator.value = null
      _selectedTab.value = MainTab.PROFILE
      return
    }
    _viewingCreator.value =
      CreatorProfileUiState(
        creatorId = creatorId,
        displayName = fallbackName.ifBlank { "ClipNest Creator" },
        photoUrl = fallbackPhotoUrl,
        isLoadingProfile = true,
      )
    viewModelScope.launch {
      repository
        .getPublicCreatorProfile(creatorId)
        .onSuccess { remote ->
          _viewingCreator.update { current ->
            if (current == null || current.creatorId != creatorId) current
            else
              current.copy(
                displayName = remote?.displayName?.ifBlank { current.displayName } ?: current.displayName,
                username = remote?.username.orEmpty(),
                bio = remote?.bio.orEmpty(),
                photoUrl = remote?.photoUrl ?: current.photoUrl,
                isLoadingProfile = false,
              )
          }
        }
        .onFailure {
          _viewingCreator.update { current ->
            if (current == null || current.creatorId != creatorId) current
            else current.copy(isLoadingProfile = false)
          }
        }
    }
  }

  fun closeCreatorProfile() {
    _viewingCreator.value = null
  }

  fun toggleFollowCreator(
    creatorId: String,
    creatorName: String,
    creatorPhotoUrl: String?,
  ) {
    if (creatorId.isBlank() || creatorId == currentUserId) return
    val currentlyFollowing = followingIds.value.contains(creatorId)
    if (SeedVideoCatalog.isSeedCreatorId(creatorId)) {
      localSeedState.update { state ->
        val nextFollowed =
          if (currentlyFollowing) state.followedCreatorIds - creatorId
          else state.followedCreatorIds + creatorId
        state.copy(followedCreatorIds = nextFollowed)
      }
      _snackbarMessage.tryEmit(
        if (currentlyFollowing) "Unfollowed $creatorName"
        else "Following $creatorName"
      )
      return
    }
    val creatorFollowsYou = followerIds.value.contains(creatorId)
    _viewingCreator.update { state ->
      if (state?.creatorId == creatorId) state.copy(isFollowUpdating = true) else state
    }
    viewModelScope.launch {
      repository
        .toggleFollow(
          targetUserId = creatorId,
          targetName = creatorName,
          targetPhotoUrl = creatorPhotoUrl,
          actorName = currentActorName(),
          actorPhotoUrl = currentActorPhoto(),
          currentlyFollowing = currentlyFollowing,
        )
        .onSuccess {
          val msg =
            when {
              currentlyFollowing -> "Unfollowed $creatorName"
              creatorFollowsYou -> "You and $creatorName are now Mutual Friends!"
              else -> "Following $creatorName — Friend connection added!"
            }
          _snackbarMessage.tryEmit(msg)
        }
        .onFailure { err ->
          _snackbarMessage.tryEmit(err.localizedMessage ?: "Could not update follow status")
        }
      _viewingCreator.update { state ->
        if (state?.creatorId == creatorId) state.copy(isFollowUpdating = false) else state
      }
    }
  }

  suspend fun resolvePostAdScript(post: VideoPost): String? =
    repository.resolvePostAdScript(post)

  suspend fun purgeCurrentAccountForModeration(username: String) {
    repository.purgeModeratedAccountData(currentUserId, username)
  }

  fun createPost(
    youtubeUrl: String,
    caption: String,
    postType: PostType,
    userAdScript: String = "",
    coinBoostSteps: Int = 0,
    usedDirectLinkBoost: Boolean = false,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val userDel = activeUserDeletion.value
    if (userDel != null) {
      onError("আপনার আইডি অ্যাডমিন দ্বারা ডিলিট করা হয়েছে। কারণ: ${userDel.reason}")
      return
    }
    val adDel = activeUserAdDeletion.value
    if (adDel != null && userAdScript.isNotBlank()) {
      onError("আপনার ইউজার এড ডিলিট করা হয়েছে — কারণ: ${adDel.reason}")
      return
    }
    val control = videoControlConfig.value
    val usedToday = todayEmbedSharesUsed.value
    if (control.limitEnabled && usedToday >= control.dailyLimit) {
      onError(
        "Daily limit reached (${control.dailyLimit} embed link(s)/day). Try again tomorrow."
      )
      return
    }
    val boostCfg = coinBoostControlConfig.value.sanitized()
    val requiredCoins = if (boostCfg.enabled) boostCfg.computeCoinCost(coinBoostSteps) else 0L
    val currentCoins = coinWallet.value.coins
    if (requiredCoins > 0L && currentCoins < requiredCoins) {
      onError("Not enough coins ($currentCoins / $requiredCoins coins needed).")
      return
    }
    viewModelScope.launch {
      val result =
        repository.createPost(
          youtubeUrl = youtubeUrl,
          caption = caption,
          postType = postType,
          authorName = currentActorName(),
          authorPhotoUrl = currentActorPhoto(),
          userAdScript = if (adDel != null) "" else userAdScript,
          coinBoostSteps = coinBoostSteps,
          usedDirectLinkBoost = usedDirectLinkBoost,
        )
      result
        .onSuccess {
          repository.recordTodayEmbedShare(currentUserId)
          _quotaRefreshTrigger.value += 1
          val boostMin = boostCfg.computeTotalBoostMinutes(coinBoostSteps, usedDirectLinkBoost)
          val msg =
            if (boostMin > 0) {
              "Video uploaded • Boosting for ${boostCfg.formatBoostDuration(boostMin)}"
            } else {
              "pending your video upload"
            }
          _snackbarMessage.tryEmit(msg)
          onSuccess()
        }
        .onFailure { error ->
          onError(error.localizedMessage ?: "Failed to share clip")
        }
    }
  }

  fun toggleLike(post: VideoPost) {
    val currentlyLiked = likedPostIds.value.contains(post.id)
    if (SeedVideoCatalog.isSeedPost(post)) {
      localSeedState.update { state ->
        val nextLiked =
          if (currentlyLiked) state.likedIds - post.id else state.likedIds + post.id
        state.copy(likedIds = nextLiked)
      }
      return
    }
    viewModelScope.launch {
      repository
        .toggleLike(
          post = post,
          currentlyLiked = currentlyLiked,
          actorName = currentActorName(),
          actorPhotoUrl = currentActorPhoto(),
        )
        .onFailure { err ->
          _snackbarMessage.tryEmit(err.localizedMessage ?: "Could not update like right now.")
        }
    }
  }

  fun submitComment(post: VideoPost, text: String, onDone: () -> Unit) {
    viewModelScope.launch {
      repository
        .addComment(
          post = post,
          text = text,
          actorName = currentActorName(),
          actorPhotoUrl = currentActorPhoto(),
        )
        .onSuccess { onDone() }
        .onFailure {
          _snackbarMessage.tryEmit(it.localizedMessage ?: "Could not post comment.")
        }
    }
  }

  fun recordShare(post: VideoPost) {
    viewModelScope.launch {
      repository
        .recordShare(
          post = post,
          actorName = currentActorName(),
          actorPhotoUrl = currentActorPhoto(),
        )
        .onFailure { err ->
          err.localizedMessage?.takeIf { it.isNotBlank() }?.let { _snackbarMessage.tryEmit(it) }
        }
    }
  }

  fun openNotification(notification: AppNotification) {
    viewModelScope.launch {
      if (!notification.hasBeenRead) {
        repository.markNotificationAsRead(currentUserId, notification.id)
      }
      if (notification.resolvedCategory() == NotificationCategory.FOLLOW || notification.postId.isBlank()) {
        openCreatorProfile(
          creatorId = notification.actorId,
          fallbackName = notification.actorName,
          fallbackPhotoUrl = notification.actorPhotoUrl,
        )
      } else {
        _highlightedPostId.value = notification.postId
        _selectedTab.value = MainTab.HOME
      }
    }
  }

  fun updateProfile(
    displayName: String,
    bio: String,
    photoUrl: String? = null,
    coverUrl: String? = null,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    viewModelScope.launch {
      repository
        .updateUserProfile(
          userId = currentUserId,
          displayName = displayName,
          bio = bio,
          photoUrl = photoUrl,
          coverUrl = coverUrl,
        )
        .onSuccess {
          _snackbarMessage.tryEmit("Profile updated")
          onSuccess()
        }
        .onFailure { error ->
          onError(error.localizedMessage ?: "Could not update profile")
        }
    }
  }

  fun updateMetaVerification(
    monetagMeta: String,
    adsterraMeta: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val isClearing = monetagMeta.isBlank() && adsterraMeta.isBlank()
    val control = metaTagControlConfig.value
    if (!isClearing) {
      val adDel = activeUserAdDeletion.value
      if (adDel != null) {
        onError("আপনার ইউজার এড ডিলিট করা হয়েছে — কারণ: ${adDel.reason}")
        return
      }
      if (!control.areAnyBoxesEnabled()) {
        onError("অ্যাডমিন প্যানেল থেকে মেটা ট্যাগ বক্সগুলো বর্তমানে বন্ধ রাখা হয়েছে।")
        return
      }
      val usedToday = todayMetaSavesUsed.value
      if (!control.canSaveToday(usedToday)) {
        onError(
          "আজকের মেটা ট্যাগ সেভ করার সীমা শেষ ($usedToday/${control.dailySaveLimit}বার)। আগামীকাল আবার চেষ্টা করুন।"
        )
        return
      }
    }
    val existingProfile = (userProfileState.value as? UiState.Success)?.data
    val effectiveMonetag =
      if (isClearing || control.monetagBoxEnabled) {
        monetagMeta
      } else {
        existingProfile?.monetag_meta.orEmpty()
      }
    val effectiveAdsterra =
      if (isClearing || control.adsterraBoxEnabled) {
        adsterraMeta
      } else {
        existingProfile?.adsterra_meta.orEmpty()
      }
    if (!isClearing && effectiveMonetag.isBlank() && effectiveAdsterra.isBlank()) {
      onError("দয়া করে অন্তত একটি চালু মেটা ট্যাগ বক্সে কোড দিন।")
      return
    }
    viewModelScope.launch {
      repository
        .updateMetaVerification(currentUserId, effectiveMonetag, effectiveAdsterra)
        .onSuccess {
          if (!isClearing) {
            repository.recordTodayMetaSave(currentUserId)
            _metaSaveQuotaRefreshTrigger.value += 1
          }
          val msg =
            if (isClearing) {
              "Meta verification tags cleared"
            } else {
              "Meta verification tags saved"
            }
          _snackbarMessage.tryEmit(msg)
          onSuccess()
        }
        .onFailure { error ->
          onError(error.localizedMessage ?: "Invalid meta tag")
        }
    }
  }

  fun deletePost(postId: String) {
    viewModelScope.launch {
      repository
        .deletePost(postId)
        .onSuccess { _snackbarMessage.tryEmit("Clip removed from feed & profile") }
        .onFailure { _snackbarMessage.tryEmit("Could not delete clip") }
    }
  }

  fun submitContentReport(
    post: VideoPost,
    issueType: ContentIssueType,
    reason: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    if (SeedVideoCatalog.isSeedPost(post)) {
      if (reason.trim().length < 3) {
        onError("Please describe the reason (at least 3 characters).")
        return
      }
      localSeedState.update { state -> state.copy(hiddenIds = state.hiddenIds + post.id) }
      val label =
        if (issueType == ContentIssueType.COPYRIGHT) {
          "Copyright claim submitted — video automatically hidden"
        } else {
          "Report submitted — video automatically hidden"
        }
      _snackbarMessage.tryEmit(label)
      onSuccess()
      return
    }
    viewModelScope.launch {
      repository
        .submitContentReport(
          post = post,
          issueType = issueType,
          reason = reason,
          reporterName = currentActorName(),
        )
        .onSuccess {
          val label =
            if (issueType == ContentIssueType.COPYRIGHT) {
              "Copyright claim submitted — video automatically hidden"
            } else {
              "Report submitted — video automatically hidden"
            }
          _snackbarMessage.tryEmit(label)
          onSuccess()
        }
        .onFailure { error ->
          onError(error.localizedMessage ?: "Could not submit request")
        }
    }
  }

  private fun startOfTodayMillis(): Long =
    Calendar.getInstance()
      .apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      .timeInMillis

  private companion object {
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
