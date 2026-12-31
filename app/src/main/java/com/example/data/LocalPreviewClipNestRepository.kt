package com.example.data

import com.google.firebase.Timestamp
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class LocalPreviewClipNestRepository(
  private val previewUserId: String = "preview_user",
  private val sharedSync: SharedFirebaseSync? = null,
  private val settingsStore: AppSettingsStore? = null,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : ClipNestDataSource {

  @Volatile private var previewCacheTimestampMs: Long = nowProvider()
  private val commentCacheTimestamps = mutableMapOf<String, Long>()

  private fun minutesAgo(minutes: Long): Timestamp =
    Timestamp(Date(System.currentTimeMillis() - minutes * 60_000L))

  private val initialHandle =
    settingsStore?.ensurePublicUsername(previewUserId, "ClipNest Studio")
      ?: MetaTagValidator.buildUsernameCandidate("ClipNest Studio", previewUserId)

  private val initialMonetag =
    settingsStore?.settings?.value?.yourIdMonetization?.monetagMeta.orEmpty()

  private val initialAdsterra =
    settingsStore?.settings?.value?.yourIdMonetization?.adsterraMeta.orEmpty()

  private val profileFlow =
    MutableStateFlow(
      UserProfile(
        id = previewUserId,
        userId = previewUserId,
        username = initialHandle,
        displayName = "ClipNest Studio",
        bio = "Sharing favorite YouTube clips & Shorts on ClipNest.",
        monetag_meta = initialMonetag,
        adsterra_meta = initialAdsterra,
        createdAt = minutesAgo(1440),
        updatedAt = minutesAgo(60),
      )
    )

  private val postsFlow =
    MutableStateFlow(
      listOf(
        VideoPost(
          id = "post_demo_1",
          authorId = previewUserId,
          authorName = "ClipNest Studio",
          caption = "Big Buck Bunny — Featured Clip on ClipNest",
          youtubeUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
          youtubeVideoId = "aqz-KE-bpKQ",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 142L,
          likeCount = 24L,
          commentCount = 2L,
          shareCount = 5L,
          createdAt = minutesAgo(12),
          updatedAt = minutesAgo(12),
        ),
        VideoPost(
          id = "post_demo_2",
          authorId = "creator_rahim",
          authorName = "Rahim Studio",
          caption = "YouTube IFrame Player API Showcase",
          youtubeUrl = "https://www.youtube.com/watch?v=M7lc1UVf-VE",
          youtubeVideoId = "M7lc1UVf-VE",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 285L,
          likeCount = 39L,
          commentCount = 1L,
          shareCount = 4L,
          createdAt = minutesAgo(24),
          updatedAt = minutesAgo(24),
        ),
        VideoPost(
          id = "post_demo_3",
          authorId = "creator_sara",
          authorName = "Sara Clips",
          caption = "4K Nature Aerials & Scenic Landscapes",
          youtubeUrl = "https://www.youtube.com/watch?v=LXb3EKWsInQ",
          youtubeVideoId = "LXb3EKWsInQ",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 412L,
          likeCount = 57L,
          commentCount = 0L,
          shareCount = 8L,
          createdAt = minutesAgo(38),
          updatedAt = minutesAgo(38),
        ),
        VideoPost(
          id = "post_demo_4",
          authorId = previewUserId,
          authorName = "ClipNest Studio",
          caption = "Classic First YouTube Clip Thumbnail",
          youtubeUrl = "https://youtu.be/jNQXAC9IVRw",
          youtubeVideoId = "jNQXAC9IVRw",
          postType = PostType.THUMBNAIL.name,
          visibility = "public",
          viewCount = 89L,
          likeCount = 15L,
          commentCount = 0L,
          shareCount = 2L,
          createdAt = minutesAgo(52),
          updatedAt = minutesAgo(52),
        ),
        VideoPost(
          id = "post_demo_5",
          authorId = "creator_tech",
          authorName = "Tech Pulse",
          caption = "Relaxing Ambient Motion Background",
          youtubeUrl = "https://www.youtube.com/watch?v=ScMzIvxBSi4",
          youtubeVideoId = "ScMzIvxBSi4",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 198L,
          likeCount = 31L,
          commentCount = 0L,
          shareCount = 3L,
          createdAt = minutesAgo(75),
          updatedAt = minutesAgo(75),
        ),
        VideoPost(
          id = "post_demo_6",
          authorId = previewUserId,
          authorName = "ClipNest Studio",
          caption = "6th Long Video — Home Feed Ad Slot Appears Next!",
          youtubeUrl = "https://www.youtube.com/watch?v=YE7VzlLtp-4",
          youtubeVideoId = "YE7VzlLtp-4",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 164L,
          likeCount = 27L,
          commentCount = 0L,
          shareCount = 2L,
          createdAt = minutesAgo(110),
          updatedAt = minutesAgo(110),
        ),
        VideoPost(
          id = "post_demo_7",
          authorId = "creator_rahim",
          authorName = "Rahim Studio",
          caption = "7th Long Video — Continuing Feed After Ad Slot",
          youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
          youtubeVideoId = "dQw4w9WgXcQ",
          postType = PostType.VIDEO.name,
          visibility = "public",
          viewCount = 520L,
          likeCount = 84L,
          commentCount = 0L,
          shareCount = 7L,
          createdAt = minutesAgo(128),
          updatedAt = minutesAgo(128),
        ),
        VideoPost(
          id = "post_demo_short_1",
          authorId = previewUserId,
          authorName = "ClipNest Studio",
          caption = "Costa Rica 4K Nature Reel",
          youtubeUrl = "https://youtube.com/shorts/LXb3EKWsInQ",
          youtubeVideoId = "LXb3EKWsInQ",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 510L,
          likeCount = 68L,
          commentCount = 1L,
          shareCount = 9L,
          createdAt = minutesAgo(15),
          updatedAt = minutesAgo(15),
        ),
        VideoPost(
          id = "post_demo_short_2",
          authorId = "creator_rahim",
          authorName = "Rahim Studio",
          caption = "Cinematic Drone Highlights #Shorts",
          youtubeUrl = "https://youtube.com/shorts/YE7VzlLtp-4",
          youtubeVideoId = "YE7VzlLtp-4",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 319L,
          likeCount = 41L,
          commentCount = 0L,
          shareCount = 3L,
          createdAt = minutesAgo(30),
          updatedAt = minutesAgo(30),
        ),
        VideoPost(
          id = "post_demo_short_3",
          authorId = "creator_sara",
          authorName = "Sara Clips",
          caption = "Vibrant Abstract Motion Reel",
          youtubeUrl = "https://youtube.com/shorts/aqz-KE-bpKQ",
          youtubeVideoId = "aqz-KE-bpKQ",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 640L,
          likeCount = 92L,
          commentCount = 0L,
          shareCount = 11L,
          createdAt = minutesAgo(45),
          updatedAt = minutesAgo(45),
        ),
        VideoPost(
          id = "post_demo_short_4",
          authorId = "creator_tech",
          authorName = "Tech Pulse",
          caption = "Quick Studio Setup Loop",
          youtubeUrl = "https://youtube.com/shorts/M7lc1UVf-VE",
          youtubeVideoId = "M7lc1UVf-VE",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 278L,
          likeCount = 34L,
          commentCount = 0L,
          shareCount = 5L,
          createdAt = minutesAgo(62),
          updatedAt = minutesAgo(62),
        ),
        VideoPost(
          id = "post_demo_short_5",
          authorId = previewUserId,
          authorName = "ClipNest Studio",
          caption = "Morning Coffee & Code Reel",
          youtubeUrl = "https://youtube.com/shorts/ScMzIvxBSi4",
          youtubeVideoId = "ScMzIvxBSi4",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 385L,
          likeCount = 47L,
          commentCount = 0L,
          shareCount = 4L,
          createdAt = minutesAgo(80),
          updatedAt = minutesAgo(80),
        ),
        VideoPost(
          id = "post_demo_short_6",
          authorId = "creator_sara",
          authorName = "Sara Clips",
          caption = "6th Reel — Swipe Next for Ad Slot!",
          youtubeUrl = "https://youtube.com/shorts/jNQXAC9IVRw",
          youtubeVideoId = "jNQXAC9IVRw",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 445L,
          likeCount = 53L,
          commentCount = 0L,
          shareCount = 6L,
          createdAt = minutesAgo(95),
          updatedAt = minutesAgo(95),
        ),
        VideoPost(
          id = "post_demo_short_7",
          authorId = "creator_tech",
          authorName = "Tech Pulse",
          caption = "7th Reel — Continues After Ad Slot",
          youtubeUrl = "https://youtube.com/shorts/LXb3EKWsInQ",
          youtubeVideoId = "LXb3EKWsInQ",
          postType = PostType.SHORT.name,
          visibility = "public",
          viewCount = 290L,
          likeCount = 38L,
          commentCount = 0L,
          shareCount = 2L,
          createdAt = minutesAgo(105),
          updatedAt = minutesAgo(105),
        ),
      )
    )

  private val adSlotsFlow = MutableStateFlow(defaultAdSlots())

  private val contentReportsFlow = MutableStateFlow<List<ContentReport>>(emptyList())

  private val followsFlow =
    MutableStateFlow(
      listOf(
        FollowRelation(
          id = "creator_sara_${previewUserId}",
          followerId = "creator_sara",
          targetId = previewUserId,
          followerName = "Sara Clips",
          targetName = "ClipNest Studio",
          createdAt = minutesAgo(120),
        )
      )
    )

  private val likedIdsFlow = MutableStateFlow<Set<String>>(emptySet())

  private val commentsMapFlow =
    MutableStateFlow(
      mapOf(
        "post_demo_1" to
          listOf(
            PostComment(
              id = "c_1",
              postId = "post_demo_1",
              authorId = "creator_rahim",
              authorName = "Rahim Studio",
              text = "Smooth playback and crisp UI!",
              createdAt = minutesAgo(12),
            ),
            PostComment(
              id = "c_2",
              postId = "post_demo_1",
              authorId = "creator_sara",
              authorName = "Sara Clips",
              text = "@ClipNestStudio love this player layout.",
              createdAt = minutesAgo(6),
            ),
          ),
        "post_demo_short_1" to
          listOf(
            PostComment(
              id = "c_3",
              postId = "post_demo_short_1",
              authorId = "creator_sara",
              authorName = "Sara Clips",
              text = "Awesome 4K colors!",
              createdAt = minutesAgo(25),
            ),
          ),
      )
    )

  private val notificationsFlow =
    MutableStateFlow(
      listOf(
        AppNotification(
          id = "notif_1",
          recipientId = previewUserId,
          actorId = "creator_sara",
          actorName = "Sara Clips",
          postId = "post_demo_1",
          postCaption = "Big Buck Bunny — Featured Clip on ClipNest",
          category = NotificationCategory.MENTION.name,
          message = "Sara Clips mentioned you: @ClipNestStudio love this player layout.",
          hasBeenRead = false,
          createdAt = minutesAgo(6),
        ),
        AppNotification(
          id = "notif_2",
          recipientId = previewUserId,
          actorId = "creator_rahim",
          actorName = "Rahim Studio",
          postId = "post_demo_1",
          postCaption = "Big Buck Bunny — Featured Clip on ClipNest",
          category = NotificationCategory.COMMENT.name,
          message = "Rahim Studio commented: Smooth playback and crisp UI!",
          hasBeenRead = false,
          createdAt = minutesAgo(12),
        ),
        AppNotification(
          id = "notif_3",
          recipientId = previewUserId,
          actorId = "creator_sara",
          actorName = "Sara Clips",
          postId = "post_demo_short_1",
          postCaption = "Costa Rica 4K Nature Reel",
          category = NotificationCategory.COMMENT.name,
          message = "Sara Clips commented: Awesome 4K colors!",
          hasBeenRead = true,
          createdAt = minutesAgo(25),
        ),
      )
    )

  override suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    photoUrl: String?,
  ): Result<Unit> {
    val handle =
      settingsStore?.ensurePublicUsername(userId, displayName)
        ?: profileFlow.value.username.takeIf { MetaTagValidator.isValidUsername(it) }
        ?: MetaTagValidator.buildUsernameCandidate(displayName, userId)
    val current = profileFlow.value
    val resolvedName = current.displayName.ifBlank { displayName.trim().ifEmpty { "ClipNest Studio" } }
    val resolvedPhoto = current.photoUrl ?: photoUrl
    profileFlow.update {
      it.copy(username = handle, displayName = resolvedName, photoUrl = resolvedPhoto)
    }
    sharedSync?.syncUserLogin(
      userId = userId,
      username = handle,
      displayName = resolvedName,
      email = null,
      bio = current.bio,
      photoUrl = resolvedPhoto,
      coverUrl = current.coverUrl,
      monetagMeta = current.monetag_meta,
      adsterraMeta = current.adsterra_meta,
    )
    return Result.success(Unit)
  }

  override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

  override suspend fun updateUserProfile(
    userId: String,
    displayName: String,
    bio: String,
    photoUrl: String?,
    coverUrl: String?,
  ): Result<Unit> {
    val cleanName = displayName.trim().take(60)
    if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty."))
    val cleanBio = bio.trim().take(240)
    var updatedProfile = profileFlow.value
    profileFlow.update { current ->
      val nextPhoto =
        if (photoUrl != null) {
          PresetProfileMedia.sanitizePresetPhotoUrl(photoUrl, fallback = current.photoUrl)
        } else {
          current.photoUrl
        }
      val nextCover =
        if (coverUrl != null) {
          PresetProfileMedia.sanitizePresetCoverUrl(coverUrl, fallback = current.coverUrl)
        } else {
          current.coverUrl
        }
      updatedProfile =
        current.copy(
          displayName = cleanName,
          bio = cleanBio,
          photoUrl = nextPhoto,
          coverUrl = nextCover,
          updatedAt = Timestamp.now(),
        )
      updatedProfile
    }
    postsFlow.update { list ->
      list.map { post ->
        if (post.authorId == previewUserId) {
          post.copy(authorName = cleanName, authorPhotoUrl = updatedProfile.photoUrl)
        } else {
          post
        }
      }
    }
    sharedSync?.pushPublicProfile(
      ownerId = userId,
      username = updatedProfile.resolvedUsername(),
      displayName = cleanName,
      bio = cleanBio,
      photoUrl = updatedProfile.photoUrl,
      monetagMeta = updatedProfile.monetag_meta,
      adsterraMeta = updatedProfile.adsterra_meta,
      coverUrl = updatedProfile.coverUrl,
    )
    return Result.success(Unit)
  }

  override suspend fun updateMetaVerification(
    userId: String,
    monetagMeta: String,
    adsterraMeta: String,
  ): Result<Unit> {
    val validMonetag =
      MetaTagValidator.validateMetaTag(monetagMeta, "Monetag").getOrElse { return Result.failure(it) }
    val validAdsterra =
      MetaTagValidator.validateMetaTag(adsterraMeta, "Adsterra").getOrElse { return Result.failure(it) }
    var updated = profileFlow.value
    val handle =
      updated.resolvedUsername().also {
        settingsStore?.saveMetaVerification(it, validMonetag, validAdsterra)
      }
    profileFlow.update {
      updated =
        it.copy(
          username = handle,
          monetag_meta = validMonetag,
          adsterra_meta = validAdsterra,
          updatedAt = Timestamp.now(),
        )
      updated
    }
    sharedSync?.pushPublicProfile(
      ownerId = userId,
      username = handle,
      displayName = updated.displayName,
      bio = updated.bio,
      photoUrl = updated.photoUrl,
      monetagMeta = validMonetag,
      adsterraMeta = validAdsterra,
    )
    return Result.success(Unit)
  }

  private fun observeAllMergedPosts(): Flow<List<VideoPost>> {
    val remoteFlow = sharedSync?.observeRemotePosts()
    return if (remoteFlow == null) {
      postsFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
    } else {
      combine(postsFlow, remoteFlow) { local, remote ->
        val mergedById = LinkedHashMap<String, VideoPost>()
        remote.forEach { mergedById[it.id] = it }
        local.forEach { item ->
          if (!mergedById.containsKey(item.id)) {
            mergedById[item.id] = item
          }
        }
        mergedById.values.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
      }
    }
  }

  override fun observePublicPosts(): Flow<List<VideoPost>> =
    observeAllMergedPosts().map { list ->
      val visible = list.filterNot { it.isHiddenByModeration() }
      val limit = sharedSync?.currentMaxReadPerCacheFetch()
      if (limit != null) visible.take(limit) else visible
    }

  override fun observeUserPosts(userId: String): Flow<List<VideoPost>> =
    observeAllMergedPosts().map { list ->
      list.filter { it.authorId == userId }
    }

  override fun observeLikedPostIds(userId: String): Flow<Set<String>> = likedIdsFlow

  override fun observeNotifications(userId: String): Flow<List<AppNotification>> =
    notificationsFlow.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

  override fun observeComments(postId: String): Flow<List<PostComment>> =
    commentsMapFlow.map { it[postId].orEmpty() }

  private val previewWalletFlow = MutableStateFlow(UserCoinWallet(coins = 60L, totalEarned = 60L))

  override suspend fun createPost(
    youtubeUrl: String,
    caption: String,
    postType: PostType,
    authorName: String,
    authorPhotoUrl: String?,
    userAdScript: String,
    coinBoostSteps: Int,
    usedDirectLinkBoost: Boolean,
  ): Result<String> {
    val videoId =
      extractYouTubeVideoId(youtubeUrl)
        ?: return Result.failure(
          IllegalArgumentException("Please enter a valid YouTube video or Shorts link.")
        )
    val cfg = sharedSync?.currentCoinBoostControl()?.sanitized() ?: CoinBoostControlConfig()
    val safeSteps = if (cfg.enabled) coinBoostSteps.coerceIn(0, cfg.maxBoostStepsPerPost) else 0
    val cost = cfg.computeCoinCost(safeSteps)
    val promoAvail = sharedSync?.currentPromoBonusCoins(previewUserId) ?: 0L
    val totalAvail = previewWalletFlow.value.coins + promoAvail
    if (cost > totalAvail) {
      return Result.failure(IllegalStateException("Not enough coins."))
    }
    if (cost > 0L) {
      val fromPromo = sharedSync?.spendPromoBonusCoins(previewUserId, cost) ?: 0L
      val fromWallet = (cost - fromPromo).coerceAtLeast(0L)
      if (fromWallet > 0L) {
        previewWalletFlow.update { w ->
          w.copy(coins = (w.coins - fromWallet).coerceAtLeast(0L), totalSpent = w.totalSpent + fromWallet)
        }
      }
    }
    val totalMin = cfg.computeTotalBoostMinutes(safeSteps, cfg.enabled && usedDirectLinkBoost)
    val nowMs = System.currentTimeMillis()
    val boostExpiresAtMillis = if (totalMin > 0) nowMs + (totalMin * 60_000L) else 0L
    val id = "post_${UUID.randomUUID().toString().take(8)}"
    val now = Timestamp.now()
    val newPost =
      VideoPost(
        id = id,
        authorId = previewUserId,
        authorName = profileFlow.value.displayName.ifBlank { authorName },
        authorPhotoUrl = authorPhotoUrl,
        caption = caption.trim().take(500),
        youtubeUrl = youtubeUrl.trim().take(300),
        youtubeVideoId = videoId,
        postType = postType.name,
        userAdScript = userAdScript.trim().take(4000),
        visibility = "public",
        status = "pending",
        viewCount = 0L,
        likeCount = 0L,
        commentCount = 0L,
        shareCount = 0L,
        boostExpiresAtMillis = boostExpiresAtMillis,
        createdAt = now,
        updatedAt = now,
      )
    postsFlow.update { listOf(newPost) + it }
    sharedSync?.syncUploadedPost(
      post = newPost.copy(status = "published"),
      username = profileFlow.value.resolvedUsername(),
    )
    if (boostExpiresAtMillis > nowMs) {
      sharedSync?.syncBoostedVideo(newPost)
    }
    return Result.success(id)
  }

  private val previewAntiFarmPolicy = AntiFarmPolicy(InMemoryAntiFarmPersistence())

  override suspend fun incrementViewCount(postId: String, watchDurationMs: Long): Result<Unit> {
    val target = postsFlow.value.firstOrNull { it.id == postId } ?: return Result.success(Unit)
    if (target.authorId == previewUserId) return Result.success(Unit)
    if (previewAntiFarmPolicy.checkAndRecordView(previewUserId, postId, watchDurationMs) is AntiFarmCheckResult.Blocked) {
      return Result.success(Unit)
    }
    postsFlow.update { list ->
      list.map { post ->
        if (post.id == postId) post.copy(viewCount = post.viewCount + 1) else post
      }
    }
    previewAntiFarmPolicy.markViewRecorded(previewUserId, postId)
    return Result.success(Unit)
  }

  override suspend fun toggleLike(
    post: VideoPost,
    currentlyLiked: Boolean,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    val check = previewAntiFarmPolicy.checkLike(previewUserId, post.id, currentlyLiked)
    if (check is AntiFarmCheckResult.Blocked) {
      return Result.failure(IllegalStateException(check.userMessage))
    }
    if (currentlyLiked) {
      likedIdsFlow.update { it - post.id }
      postsFlow.update { list ->
        list.map { item ->
          if (item.id == post.id) item.copy(likeCount = (item.likeCount - 1).coerceAtLeast(0L))
          else item
        }
      }
    } else {
      likedIdsFlow.update { it + post.id }
      postsFlow.update { list ->
        list.map { item ->
          if (item.id == post.id) item.copy(likeCount = item.likeCount + 1) else item
        }
      }
      previewAntiFarmPolicy.markLikeRecorded(previewUserId)
      if (post.authorId != previewUserId && previewAntiFarmPolicy.shouldNotifyLike(previewUserId, post.id)) {
        val notif =
          AppNotification(
            id = "notif_${UUID.randomUUID().toString().take(8)}",
            recipientId = previewUserId,
            actorId = previewUserId,
            actorName = actorName,
            postId = post.id,
            postCaption = post.caption.take(200),
            category = NotificationCategory.LIKE.name,
            message = "$actorName liked your clip",
            hasBeenRead = false,
            createdAt = Timestamp.now(),
          )
        notificationsFlow.update { listOf(notif) + it }
      }
    }
    return Result.success(Unit)
  }

  override suspend fun addComment(
    post: VideoPost,
    text: String,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    val cleanText = previewAntiFarmPolicy.normalizeComment(text).take(500)
    val check = previewAntiFarmPolicy.checkComment(previewUserId, post.id, cleanText)
    if (check is AntiFarmCheckResult.Blocked) {
      return Result.failure(IllegalStateException(check.userMessage))
    }
    val comment =
      PostComment(
        id = "c_${UUID.randomUUID().toString().take(8)}",
        postId = post.id,
        authorId = previewUserId,
        authorName = actorName,
        text = cleanText,
        createdAt = Timestamp.now(),
      )
    commentsMapFlow.update { map ->
      map + (post.id to (map[post.id].orEmpty() + comment))
    }
    postsFlow.update { list ->
      list.map { item ->
        if (item.id == post.id) item.copy(commentCount = item.commentCount + 1) else item
      }
    }
    previewAntiFarmPolicy.markCommentRecorded(previewUserId, post.id, cleanText)
    val category =
      if (cleanText.contains("@")) NotificationCategory.MENTION else NotificationCategory.COMMENT
    val msg =
      if (category == NotificationCategory.MENTION) "$actorName mentioned you: $cleanText"
      else "$actorName commented: $cleanText"
    val notif =
      AppNotification(
        id = "notif_${UUID.randomUUID().toString().take(8)}",
        recipientId = previewUserId,
        actorId = previewUserId,
        actorName = actorName,
        postId = post.id,
        postCaption = post.caption.take(200),
        category = category.name,
        message = msg.take(200),
        hasBeenRead = false,
        createdAt = Timestamp.now(),
      )
    notificationsFlow.update { listOf(notif) + it }
    return Result.success(Unit)
  }

  override suspend fun recordShare(
    post: VideoPost,
    actorName: String,
    actorPhotoUrl: String?,
  ): Result<Unit> {
    if (post.authorId == previewUserId) return Result.success(Unit)
    val check = previewAntiFarmPolicy.checkShare(previewUserId, post.id)
    if (check is AntiFarmCheckResult.Blocked) {
      return Result.success(Unit)
    }
    postsFlow.update { list ->
      list.map { item ->
        if (item.id == post.id) item.copy(shareCount = item.shareCount + 1) else item
      }
    }
    previewAntiFarmPolicy.markShareRecorded(previewUserId, post.id)
    val notif =
      AppNotification(
        id = "notif_${UUID.randomUUID().toString().take(8)}",
        recipientId = previewUserId,
        actorId = previewUserId,
        actorName = actorName,
        postId = post.id,
        postCaption = post.caption.take(200),
        category = NotificationCategory.SHARE.name,
        message = "$actorName shared your clip",
        hasBeenRead = false,
        createdAt = Timestamp.now(),
      )
    notificationsFlow.update { listOf(notif) + it }
    return Result.success(Unit)
  }

  override suspend fun markNotificationAsRead(
    userId: String,
    notificationId: String,
  ): Result<Unit> {
    notificationsFlow.update { list ->
      list.map { item ->
        if (item.id == notificationId) item.copy(hasBeenRead = true) else item
      }
    }
    return Result.success(Unit)
  }

  override suspend fun deletePost(postId: String): Result<Unit> {
    postsFlow.update { list -> list.filterNot { it.id == postId } }
    sharedSync?.deletePost(postId)
    sharedSync?.deletePublicChannelVideo(profileFlow.value.resolvedUsername(), postId)
    return Result.success(Unit)
  }

  override suspend fun submitContentReport(
    post: VideoPost,
    issueType: ContentIssueType,
    reason: String,
    reporterName: String,
  ): Result<Unit> {
    val cleanReason = reason.trim().take(1000)
    if (cleanReason.length < 3) {
      return Result.failure(IllegalArgumentException("Please describe the reason (at least 3 characters)."))
    }
    val report =
      ContentReport(
        id = "rep_${UUID.randomUUID().toString().take(8)}",
        postId = post.id,
        postAuthorId = post.authorId,
        reporterId = previewUserId,
        reporterName = reporterName.ifBlank { profileFlow.value.displayName },
        issueType = issueType.name,
        reason = cleanReason,
        createdAt = Timestamp.now(),
      )
    contentReportsFlow.update { listOf(report) + it }
    postsFlow.update { list ->
      list.map { item ->
        if (item.id == post.id) {
          item.copy(
            visibility = "hidden",
            hiddenReason = issueType.name,
            reportCount = item.reportCount + 1L,
            updatedAt = Timestamp.now(),
          )
        } else {
          item
        }
      }
    }
    sharedSync?.pushContentReport(report, post.authorUsername)
    return Result.success(Unit)
  }

  override fun observeFollowRelations(userId: String): Flow<List<FollowRelation>> =
    followsFlow.map { list -> list.filter { it.followerId == userId || it.targetId == userId } }

  override suspend fun toggleFollow(
    targetUserId: String,
    targetName: String,
    targetPhotoUrl: String?,
    actorName: String,
    actorPhotoUrl: String?,
    currentlyFollowing: Boolean,
  ): Result<Unit> {
    if (targetUserId.isBlank() || targetUserId == previewUserId) {
      return Result.failure(IllegalArgumentException("Invalid creator profile."))
    }
    val edgeId = "${previewUserId}_${targetUserId}"
    if (currentlyFollowing) {
      followsFlow.update { list -> list.filterNot { it.id == edgeId } }
    } else {
      val cleanActor = actorName.ifBlank { profileFlow.value.displayName }
      val relation =
        FollowRelation(
          id = edgeId,
          followerId = previewUserId,
          targetId = targetUserId,
          followerName = cleanActor,
          followerPhotoUrl = actorPhotoUrl,
          targetName = targetName,
          targetPhotoUrl = targetPhotoUrl,
          createdAt = Timestamp.now(),
        )
      followsFlow.update { list ->
        if (list.any { it.id == edgeId }) list else listOf(relation) + list
      }
      val notif =
        AppNotification(
          id = "notif_${UUID.randomUUID().toString().take(8)}",
          recipientId = targetUserId,
          actorId = previewUserId,
          actorName = cleanActor,
          actorPhotoUrl = actorPhotoUrl,
          postId = "",
          postCaption = "",
          category = NotificationCategory.FOLLOW.name,
          message = "$cleanActor followed you",
          hasBeenRead = false,
          createdAt = Timestamp.now(),
        )
      notificationsFlow.update { listOf(notif) + it }
    }
    return Result.success(Unit)
  }

  override suspend fun getPublicCreatorProfile(creatorId: String): Result<UserProfile?> {
    if (creatorId == previewUserId) return Result.success(profileFlow.value)
    val demo =
      when (creatorId) {
        "creator_rahim" ->
          UserProfile(
            id = "creator_rahim",
            userId = "creator_rahim",
            username = "rahim_studio",
            displayName = "Rahim Studio",
            bio = "Tech & Shorts creator sharing Android and player showcases.",
          )
        "creator_sara" ->
          UserProfile(
            id = "creator_sara",
            userId = "creator_sara",
            username = "sara_clips",
            displayName = "Sara Clips",
            bio = "4K nature, travel reels & scenic video collections.",
          )
        "creator_tech" ->
          UserProfile(
            id = "creator_tech",
            userId = "creator_tech",
            username = "tech_pulse",
            displayName = "Tech Pulse",
            bio = "Setup loops, ambient visuals & creator tips.",
          )
        else -> {
          val matching = postsFlow.value.firstOrNull { it.authorId == creatorId }
          if (matching != null) {
            UserProfile(
              id = creatorId,
              userId = creatorId,
              username =
                matching.authorUsername.ifBlank {
                  MetaTagValidator.buildUsernameCandidate(matching.authorName, creatorId)
                },
              displayName = matching.authorName,
              bio = "ClipNest Creator",
              photoUrl = matching.authorPhotoUrl,
            )
          } else {
            null
          }
        }
      }
    return Result.success(demo)
  }

  override fun observeAdSlots(): Flow<List<AdSlotConfig>> =
    sharedSync?.observeAdSlots() ?: adSlotsFlow

  override fun observeAdminAdScripts(): Flow<List<AdminAdScriptItem>> =
    sharedSync?.observeAdminAdScripts() ?: flowOf(emptyList())

  override fun observeVideoControlConfig(): Flow<VideoControlConfig> =
    sharedSync?.observeVideoControlConfig() ?: flowOf(VideoControlConfig())

  override fun observeUserAdControlConfig(): Flow<UserAdControlConfig> =
    sharedSync?.observeUserAdControlConfig() ?: flowOf(UserAdControlConfig())

  override fun observeCacheControlConfig(): Flow<CacheControlConfig> =
    sharedSync?.observeCacheControlConfig() ?: flowOf(CacheControlConfig())

  override fun observePromotedVideos(): Flow<List<PromotedVideoItem>> =
    sharedSync?.observePromotedVideos() ?: flowOf(emptyList())

  override fun observeMetaTagControlConfig(): Flow<MetaTagControlConfig> =
    sharedSync?.observeMetaTagControlConfig() ?: flowOf(MetaTagControlConfig())

  override fun observeCoinBoostControlConfig(): Flow<CoinBoostControlConfig> =
    sharedSync?.observeCoinBoostControlConfig() ?: flowOf(CoinBoostControlConfig())

  override fun observeRewardClaimControlConfig(): Flow<RewardClaimControlConfig> =
    sharedSync?.observeRewardClaimControlConfig() ?: flowOf(RewardClaimControlConfig())

  override fun observeRewardSchedules(): Flow<Map<String, RewardGroupSchedule>> =
    sharedSync?.observeRewardSchedules() ?: flowOf(emptyMap())

  override fun observeDirectLinks(): Flow<List<DirectLinkAdItem>> =
    sharedSync?.observeDirectLinks() ?: flowOf(emptyList())

  override fun observeBoostedVideos(): Flow<List<BoostedVideoRecord>> =
    sharedSync?.observeBoostedVideos() ?: flowOf(emptyList())

  override fun observeCoinWallet(userId: String): Flow<UserCoinWallet> {
    val bonusFlow = sharedSync?.observePromoBonusCoins(userId) ?: flowOf(0L)
    return kotlinx.coroutines.flow.combine(previewWalletFlow.asStateFlow(), bonusFlow) { w, bonus ->
      w.copy(coins = w.coins + bonus.coerceAtLeast(0L))
    }
  }

  override suspend fun claimPromoCodeBonusIfEligible(
    userId: String,
    referredPromoCode: String,
    myPromoCode: String,
  ): Long =
    sharedSync?.claimPromoCodeBonusIfEligible(
      userId = userId,
      referredPromoCode = referredPromoCode,
      myPromoCode = myPromoCode,
    ) ?: 0L

  override suspend fun claimEarnedCoin(userId: String): Result<Long> {
    var updated = 0L
    previewWalletFlow.update { w ->
      updated = w.coins + 1L
      w.copy(coins = updated, totalEarned = w.totalEarned + 1L, lastEarnedAt = Timestamp.now())
    }
    return Result.success(updated)
  }

  override fun observeModerationState(): Flow<AdminModerationState> =
    sharedSync?.observeModerationState() ?: flowOf(AdminModerationState())

  override suspend fun purgeModeratedAccountData(userId: String, username: String): Result<Unit> {
    postsFlow.update { current -> current.filterNot { it.authorId == userId } }
    return Result.success(Unit)
  }

  override suspend fun purgeModeratedUserAds(
    userId: String,
    username: String,
    postIds: Set<String>,
  ): Result<Unit> {
    postsFlow.update { current ->
      current.map { post ->
        if (post.authorId == userId && (postIds.isEmpty() || post.id in postIds)) {
          post.copy(userAdScript = "")
        } else {
          post
        }
      }
    }
    return Result.success(Unit)
  }

  override fun getTodayRecordedEmbedShares(userId: String): Int =
    sharedSync?.getTodayRecordedEmbedShares(userId) ?: 0

  override fun recordTodayEmbedShare(userId: String) {
    sharedSync?.recordTodayEmbedShare(userId)
  }

  private val previewMetaSavesByUser = mutableMapOf<String, Int>()

  override fun getTodayRecordedMetaSaves(userId: String): Int =
    sharedSync?.getTodayRecordedMetaSaves(userId) ?: (previewMetaSavesByUser[userId] ?: 0)

  override fun recordTodayMetaSave(userId: String) {
    if (sharedSync != null) {
      sharedSync.recordTodayMetaSave(userId)
    } else {
      previewMetaSavesByUser[userId] = (previewMetaSavesByUser[userId] ?: 0) + 1
    }
  }

  override suspend fun resolvePostAdScript(post: VideoPost): String? {
    val moderation = sharedSync?.currentModerationState()
    if (moderation != null && (
      moderation.findVideoDeletion(post) != null ||
        moderation.findUserDeletion(post.authorId, post.authorUsername) != null ||
        moderation.findUserAdDeletionForPost(post) != null
      )
    ) {
      return null
    }
    return sharedSync?.fetchVerifiedPostAdScript(post)
      ?: post.userAdScript.trim().takeIf { it.isNotBlank() }
  }

  private fun activeCacheTtlMs(): Long =
    sharedSync?.currentCacheTtlMs() ?: CacheTtlPolicy.FIVE_MINUTES_MS

  override suspend fun refreshAllCaches(userId: String): RefreshOutcome {
    val now = nowProvider()
    val ttlMs = activeCacheTtlMs()
    val configOutcome =
      sharedSync?.refreshConfigIfExpired()
        ?: RefreshOutcome.ServedFromCache((ttlMs / 1000L).coerceAtLeast(1L))
    if (CacheTtlPolicy.shouldUseCache(previewCacheTimestampMs, now, ttlMs)) {
      if (configOutcome !is RefreshOutcome.RefreshedFromServer) {
        val remSec =
          ((ttlMs - (now - previewCacheTimestampMs)).coerceAtLeast(1000L) / 1000L)
        return RefreshOutcome.ServedFromCache(remSec)
      }
    }
    previewCacheTimestampMs = now
    postsFlow.update { list ->
      list.map { post -> if (post.isPendingUpload()) post.copy(status = "published") else post }
    }
    return RefreshOutcome.RefreshedFromServer
  }

  override suspend fun refreshCommentsIfExpired(postId: String): RefreshOutcome {
    val now = nowProvider()
    val ttlMs = activeCacheTtlMs()
    val prev = commentCacheTimestamps[postId] ?: 0L
    if (CacheTtlPolicy.shouldUseCache(prev, now, ttlMs)) {
      val remSec = ((ttlMs - (now - prev)).coerceAtLeast(1000L) / 1000L)
      return RefreshOutcome.ServedFromCache(remSec)
    }
    commentCacheTimestamps[postId] = now
    return RefreshOutcome.RefreshedFromServer
  }

  override suspend fun updateAdSlot(slot: AdSlotConfig): Result<Unit> {
    adSlotsFlow.update { current ->
      current.map { existing ->
        if (existing.id == slot.id || existing.placement == slot.placement) slot else existing
      }
    }
    return Result.success(Unit)
  }
}
