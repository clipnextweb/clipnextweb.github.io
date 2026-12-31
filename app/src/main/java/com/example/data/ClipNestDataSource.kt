package com.example.data

import kotlinx.coroutines.flow.Flow

interface ClipNestDataSource {
  suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    photoUrl: String?,
  ): Result<Unit>

  fun observeUserProfile(userId: String): Flow<UserProfile?>

  suspend fun updateUserProfile(
    userId: String,
    displayName: String,
    bio: String,
    photoUrl: String? = null,
    coverUrl: String? = null,
  ): Result<Unit>

  suspend fun updateMetaVerification(
    userId: String,
    monetagMeta: String,
    adsterraMeta: String,
  ): Result<Unit>

  fun observePublicPosts(): Flow<List<VideoPost>>

  fun observeUserPosts(userId: String): Flow<List<VideoPost>>

  fun observeLikedPostIds(userId: String): Flow<Set<String>>

  fun observeNotifications(userId: String): Flow<List<AppNotification>>

  fun observeComments(postId: String): Flow<List<PostComment>>

  suspend fun createPost(
    youtubeUrl: String,
    caption: String,
    postType: PostType,
    authorName: String,
    authorPhotoUrl: String?,
    userAdScript: String = "",
    coinBoostSteps: Int = 0,
    usedDirectLinkBoost: Boolean = false,
  ): Result<String>

  suspend fun incrementViewCount(postId: String, watchDurationMs: Long = 5_000L): Result<Unit>

  suspend fun toggleLike(
    post: VideoPost,
    currentlyLiked: Boolean,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit>

  suspend fun addComment(
    post: VideoPost,
    text: String,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit>

  suspend fun recordShare(
    post: VideoPost,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit>

  suspend fun markNotificationAsRead(userId: String, notificationId: String): Result<Unit>

  suspend fun deletePost(postId: String): Result<Unit>

  suspend fun submitContentReport(
    post: VideoPost,
    issueType: ContentIssueType,
    reason: String,
    reporterName: String,
  ): Result<Unit>

  fun observeFollowRelations(userId: String): Flow<List<FollowRelation>>

  suspend fun toggleFollow(
    targetUserId: String,
    targetName: String,
    targetPhotoUrl: String?,
    actorName: String,
    actorPhotoUrl: String?,
    currentlyFollowing: Boolean,
  ): Result<Unit>

  suspend fun getPublicCreatorProfile(creatorId: String): Result<UserProfile?>

  fun observeAdSlots(): Flow<List<AdSlotConfig>>

  fun observeAdminAdScripts(): Flow<List<AdminAdScriptItem>>

  fun observeVideoControlConfig(): Flow<VideoControlConfig>

  fun observeUserAdControlConfig(): Flow<UserAdControlConfig>

  fun observeCacheControlConfig(): Flow<CacheControlConfig> =
    kotlinx.coroutines.flow.flowOf(CacheControlConfig())

  fun observePromotedVideos(): Flow<List<PromotedVideoItem>> =
    kotlinx.coroutines.flow.flowOf(emptyList())

  fun observeMetaTagControlConfig(): Flow<MetaTagControlConfig> =
    kotlinx.coroutines.flow.flowOf(MetaTagControlConfig())

  fun observeCoinBoostControlConfig(): Flow<CoinBoostControlConfig> =
    kotlinx.coroutines.flow.flowOf(CoinBoostControlConfig())

  fun observeRewardClaimControlConfig(): Flow<RewardClaimControlConfig> =
    kotlinx.coroutines.flow.flowOf(RewardClaimControlConfig())

  fun observeRewardSchedules(): Flow<Map<String, RewardGroupSchedule>> =
    kotlinx.coroutines.flow.flowOf(emptyMap())

  fun observeDirectLinks(): Flow<List<DirectLinkAdItem>> =
    kotlinx.coroutines.flow.flowOf(emptyList())

  fun observeBoostedVideos(): Flow<List<BoostedVideoRecord>> =
    kotlinx.coroutines.flow.flowOf(emptyList())

  fun observeCoinWallet(userId: String): Flow<UserCoinWallet> =
    kotlinx.coroutines.flow.flowOf(UserCoinWallet())

  suspend fun claimEarnedCoin(userId: String): Result<Long> = Result.success(0L)

  suspend fun claimPromoCodeBonusIfEligible(
    userId: String,
    referredPromoCode: String,
    myPromoCode: String,
  ): Long = 0L

  fun observeModerationState(): Flow<AdminModerationState>

  suspend fun purgeModeratedAccountData(userId: String, username: String): Result<Unit>

  suspend fun purgeModeratedUserAds(userId: String, username: String, postIds: Set<String>): Result<Unit>

  fun getTodayRecordedEmbedShares(userId: String): Int

  fun recordTodayEmbedShare(userId: String)

  fun getTodayRecordedMetaSaves(userId: String): Int = 0

  fun recordTodayMetaSave(userId: String) {}

  suspend fun resolvePostAdScript(post: VideoPost): String?

  suspend fun updateAdSlot(slot: AdSlotConfig): Result<Unit>

  suspend fun refreshAllCaches(userId: String): RefreshOutcome = RefreshOutcome.ServedFromCache(300L)

  suspend fun refreshCommentsIfExpired(postId: String): RefreshOutcome = RefreshOutcome.ServedFromCache(300L)
}
