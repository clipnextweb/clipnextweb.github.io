package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.concurrent.TimeUnit

enum class MainTab {
  HOME,
  NOTIFICATIONS,
  PROFILE,
}

enum class PostType {
  VIDEO,
  SHORT,
  THUMBNAIL;

  companion object {
    fun safeValueOf(raw: String): PostType =
      entries.firstOrNull { it.name == raw } ?: VIDEO
  }
}

enum class NotificationCategory {
  COMMENT,
  MENTION,
  LIKE,
  SHARE,
  FOLLOW;

  companion object {
    fun safeValueOf(raw: String): NotificationCategory =
      entries.firstOrNull { it.name == raw } ?: COMMENT
  }
}

enum class NotificationFilter {
  ALL,
  COMMENTS,
  MENTIONS,
}

enum class ProfileSubTab {
  ALL,
  THUMBNAILS,
  REELS,
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val username: String = "",
  val displayName: String = "",
  val bio: String = "",
  val photoUrl: String? = null,
  val coverUrl: String? = null,
  val monetag_meta: String = "",
  val adsterra_meta: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedUsername(): String =
    username.takeIf { MetaTagValidator.isValidUsername(it) }
      ?: MetaTagValidator.buildUsernameCandidate(displayName, userId.ifBlank { id.ifBlank { "user" } })

  fun combinedMetaTags(): String =
    listOf(monetag_meta.trim(), adsterra_meta.trim())
      .filter { it.isNotBlank() }
      .joinToString("\n")
}

@Keep
@IgnoreExtraProperties
data class VideoPost(
  @DocumentId val id: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val authorPhotoUrl: String? = null,
  val authorUsername: String = "",
  val caption: String = "",
  val youtubeUrl: String = "",
  val youtubeVideoId: String = "",
  val postType: String = PostType.VIDEO.name,
  val userAdScript: String = "",
  val visibility: String = "public",
  val status: String = "published",
  val hiddenReason: String = "",
  val reportCount: Long = 0L,
  val viewCount: Long = 0L,
  val likeCount: Long = 0L,
  val commentCount: Long = 0L,
  val shareCount: Long = 0L,
  val boostExpiresAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedType(): PostType = PostType.safeValueOf(postType)

  fun isHiddenByModeration(): Boolean = visibility == "hidden"

  fun isPendingUpload(): Boolean = status.equals("pending", ignoreCase = true)

  fun isActivelyBoosted(nowMillis: Long = System.currentTimeMillis()): Boolean =
    boostExpiresAtMillis > nowMillis

  fun remainingBoostMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
    val diffMs = boostExpiresAtMillis - nowMillis
    if (diffMs <= 0L) return 0
    return kotlin.math.ceil(diffMs / 60_000.0).toInt().coerceAtLeast(1)
  }

  fun safeEmbedUrl(): String = "https://www.youtube.com/embed/$youtubeVideoId"

  fun thumbnailUrl(): String = "https://img.youtube.com/vi/$youtubeVideoId/hqdefault.jpg"
}

@Keep
@IgnoreExtraProperties
data class PostComment(
  @DocumentId val id: String = "",
  val postId: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val authorPhotoUrl: String? = null,
  val text: String = "",
  val postVisibility: String = "public",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
  @DocumentId val id: String = "",
  val recipientId: String = "",
  val actorId: String = "",
  val actorName: String = "",
  val actorPhotoUrl: String? = null,
  val postId: String = "",
  val postCaption: String = "",
  val category: String = NotificationCategory.COMMENT.name,
  val message: String = "",
  val hasBeenRead: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun resolvedCategory(): NotificationCategory = NotificationCategory.safeValueOf(category)
}

enum class ContentIssueType {
  COPYRIGHT,
  REPORT,
}

@Keep
@IgnoreExtraProperties
data class ContentReport(
  @DocumentId val id: String = "",
  val postId: String = "",
  val postAuthorId: String = "",
  val reporterId: String = "",
  val reporterName: String = "",
  val issueType: String = ContentIssueType.REPORT.name,
  val reason: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
  @DocumentId val id: String = "",
  val followerId: String = "",
  val targetId: String = "",
  val followerName: String = "",
  val followerPhotoUrl: String? = null,
  val targetName: String = "",
  val targetPhotoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class VideoControlConfig(
  val limitEnabled: Boolean = false,
  val dailyLimit: Int = 5,
  val updatedAt: Long = 0L,
)

data class MetaTagControlConfig(
  val monetagBoxEnabled: Boolean = true,
  val adsterraBoxEnabled: Boolean = true,
  val dailySaveLimitEnabled: Boolean = false,
  val dailySaveLimit: Int = DEFAULT_DAILY_SAVE_LIMIT,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): MetaTagControlConfig =
    copy(
      dailySaveLimit = dailySaveLimit.coerceIn(MIN_DAILY_SAVE_LIMIT, MAX_DAILY_SAVE_LIMIT)
    )

  fun areAnyBoxesEnabled(): Boolean = monetagBoxEnabled || adsterraBoxEnabled

  fun canSaveToday(todaySavesUsed: Int): Boolean =
    !dailySaveLimitEnabled || todaySavesUsed < sanitized().dailySaveLimit

  fun remainingSavesToday(todaySavesUsed: Int): Int? =
    if (!dailySaveLimitEnabled) null else (sanitized().dailySaveLimit - todaySavesUsed).coerceAtLeast(0)

  companion object {
    const val MIN_DAILY_SAVE_LIMIT = 1
    const val MAX_DAILY_SAVE_LIMIT = 100
    const val DEFAULT_DAILY_SAVE_LIMIT = 3
  }
}

data class UserAdControlConfig(
  val longVideoDelaySeconds: Int = DEFAULT_LONG_VIDEO_DELAY_SECONDS,
  val reelDelaySeconds: Int = DEFAULT_REEL_DELAY_SECONDS,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): UserAdControlConfig =
    copy(
      longVideoDelaySeconds = longVideoDelaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS),
      reelDelaySeconds = reelDelaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS),
    )

  fun longVideoRequiredMillis(): Long =
    longVideoDelaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS) * 1_000L

  fun reelRequiredMillis(): Long =
    reelDelaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS) * 1_000L

  companion object {
    const val MIN_DELAY_SECONDS = 5
    const val MAX_DELAY_SECONDS = 1800
    const val DEFAULT_LONG_VIDEO_DELAY_SECONDS = 60
    const val DEFAULT_REEL_DELAY_SECONDS = 30

    fun formatDelayLabel(seconds: Int): String {
      val safe = seconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS)
      return when {
        safe >= 60 && safe % 60 == 0 -> "${safe / 60} min"
        safe > 60 -> "${safe / 60}m ${safe % 60}s"
        else -> "${safe}s"
      }
    }
  }
}

data class CacheControlConfig(
  val cacheIntervalMinutes: Int = DEFAULT_CACHE_INTERVAL_MINUTES,
  val maxReadPerCacheFetch: Int = DEFAULT_MAX_READ_PER_CACHE_FETCH,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): CacheControlConfig =
    copy(
      cacheIntervalMinutes =
        cacheIntervalMinutes.coerceIn(MIN_CACHE_INTERVAL_MINUTES, MAX_CACHE_INTERVAL_MINUTES),
      maxReadPerCacheFetch = maxReadPerCacheFetch.coerceIn(MIN_READ_LIMIT, MAX_READ_LIMIT),
    )

  fun ttlMillis(): Long =
    cacheIntervalMinutes.coerceIn(MIN_CACHE_INTERVAL_MINUTES, MAX_CACHE_INTERVAL_MINUTES) * 60_000L

  fun effectiveReadLimit(): Int =
    maxReadPerCacheFetch.coerceIn(MIN_READ_LIMIT, MAX_READ_LIMIT)

  companion object {
    const val MIN_CACHE_INTERVAL_MINUTES = 1
    const val MAX_CACHE_INTERVAL_MINUTES = 1440
    const val DEFAULT_CACHE_INTERVAL_MINUTES = 5
    const val MIN_READ_LIMIT = 5
    const val MAX_READ_LIMIT = 500
    const val DEFAULT_MAX_READ_PER_CACHE_FETCH = 30
  }
}

data class CoinBoostControlConfig(
  val enabled: Boolean = true,
  val secondsPerCoin: Int = DEFAULT_SECONDS_PER_COIN,
  val coinsPerBoostStep: Int = DEFAULT_COINS_PER_STEP,
  val boostMinutesPerStep: Int = DEFAULT_BOOST_MINUTES_PER_STEP,
  val directLinkBoostMinutes: Int = DEFAULT_DIRECT_LINK_BOOST_MINUTES,
  val maxBoostStepsPerPost: Int = DEFAULT_MAX_STEPS,
  val promoCodeBonusCoins: Int = DEFAULT_PROMO_CODE_BONUS_COINS,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): CoinBoostControlConfig =
    copy(
      secondsPerCoin = secondsPerCoin.coerceIn(10, 600),
      coinsPerBoostStep = coinsPerBoostStep.coerceIn(1, 500),
      boostMinutesPerStep = boostMinutesPerStep.coerceIn(5, 1440),
      directLinkBoostMinutes = directLinkBoostMinutes.coerceIn(5, 720),
      maxBoostStepsPerPost = maxBoostStepsPerPost.coerceIn(1, 72),
      promoCodeBonusCoins = promoCodeBonusCoins.coerceIn(0, 10000),
    )

  fun maxAffordableSteps(coinBalance: Long): Int {
    val safe = sanitized()
    if (!safe.enabled || coinBalance < safe.coinsPerBoostStep) return 0
    return (coinBalance / safe.coinsPerBoostStep.toLong()).toInt().coerceIn(0, safe.maxBoostStepsPerPost)
  }

  fun computeCoinCost(coinSteps: Int): Long {
    val safe = sanitized()
    return coinSteps.coerceIn(0, safe.maxBoostStepsPerPost).toLong() * safe.coinsPerBoostStep.toLong()
  }

  fun computeTotalBoostMinutes(coinSteps: Int, usedDirectLink: Boolean): Int {
    val safe = sanitized()
    if (!safe.enabled) return 0
    val clampedSteps = coinSteps.coerceIn(0, safe.maxBoostStepsPerPost)
    val coinMinutes = clampedSteps * safe.boostMinutesPerStep
    val adMinutes = if (usedDirectLink) safe.directLinkBoostMinutes else 0
    return coinMinutes + adMinutes
  }

  fun formatBoostDuration(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hrs = safe / 60
    val mins = safe % 60
    return when {
      hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
      hrs > 0 -> "${hrs}h"
      else -> "${mins}m"
    }
  }

  companion object {
    const val DEFAULT_SECONDS_PER_COIN = 60
    const val DEFAULT_COINS_PER_STEP = 30
    const val DEFAULT_BOOST_MINUTES_PER_STEP = 60
    const val DEFAULT_DIRECT_LINK_BOOST_MINUTES = 30
    const val DEFAULT_MAX_STEPS = 24
    const val DEFAULT_PROMO_CODE_BONUS_COINS = 100
  }
}

data class RewardGroupSchedule(
  val groupCode: String = "",
  val enabled: Boolean = false,
  val dateText: String = "",
  val dayName: String = "",
  val timeText: String = "",
  val targetTimeMs: Long = 0L,
  val savedAtMs: Long = 0L,
  val entryLockUntilMs: Long = 0L,
  val englishNote: String = "",
  val banglaNote: String = "",
  val rewardLinkOrCode: String = "",
  val updatedAt: Long = 0L,
) {
  fun sanitized(): RewardGroupSchedule {
    val safeCode = groupCode.trim().uppercase(java.util.Locale.US).takeIf { it in VALID_CODES }.orEmpty()
    val safeTarget = targetTimeMs.coerceAtLeast(0L)
    val safeSaved = savedAtMs.coerceAtLeast(0L)
    val safeLock =
      if (entryLockUntilMs > 0L) {
        entryLockUntilMs
      } else if (safeTarget > 0L) {
        safeTarget + NEW_USER_LOCK_DURATION_MS
      } else {
        0L
      }
    return copy(
      groupCode = safeCode,
      dateText = dateText.trim().take(20),
      dayName = dayName.trim().take(24),
      timeText = timeText.trim().take(16),
      targetTimeMs = safeTarget,
      savedAtMs = safeSaved,
      entryLockUntilMs = safeLock.coerceAtLeast(0L),
      englishNote = englishNote.trim().take(1000),
      banglaNote = banglaNote.trim().take(1000),
      rewardLinkOrCode = rewardLinkOrCode.trim().take(1000),
      updatedAt = updatedAt.coerceAtLeast(0L),
    )
  }

  fun isActive(): Boolean = enabled && groupCode in VALID_CODES && targetTimeMs > 0L

  fun isRewardUnlocked(nowMs: Long): Boolean = isActive() && nowMs >= targetTimeMs

  fun isEntryLockedForUser(joinedAtMs: Long, nowMs: Long): Boolean {
    if (!isActive()) return false
    if (nowMs >= entryLockUntilMs) return false
    // Existing members who joined before or at schedule save time keep access.
    if (savedAtMs <= 0L) return false
    return joinedAtMs <= 0L || joinedAtMs > savedAtMs
  }

  fun isSafeHttpLink(): Boolean {
    val trimmed = rewardLinkOrCode.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
      trimmed.startsWith("http://", ignoreCase = true)
  }

  companion object {
    const val NEW_USER_LOCK_DURATION_MS: Long = 5L * 60L * 60L * 1000L
    val VALID_CODES: Set<String> = setOf("A", "B", "C", "D")

    fun formatCountdown(remainingMs: Long): String {
      val totalSec = (remainingMs.coerceAtLeast(0L)) / 1000L
      val days = totalSec / 86_400L
      val hours = (totalSec % 86_400L) / 3_600L
      val minutes = (totalSec % 3_600L) / 60L
      val seconds = totalSec % 60L
      return if (days > 0L) {
        String.format(java.util.Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
      } else {
        String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
      }
    }
  }
}

data class DirectLinkAdItem(
  val id: String = "",
  val title: String = "",
  val url: String = "",
  val enabled: Boolean = true,
  val createdAtMs: Long = 0L,
)

object DirectLinkValidator {
  private val unsafeSchemeRegex =
    Regex("""^\s*(javascript|vbscript|data|file|intent|content):""", RegexOption.IGNORE_CASE)

  fun isSafeHttpUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.length < 10 || trimmed.length > 500) return false
    if (unsafeSchemeRegex.containsMatchIn(trimmed)) return false
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
      !trimmed.startsWith("http://", ignoreCase = true)
    ) {
      return false
    }
    return runCatching {
      val uri = java.net.URI(trimmed)
      val scheme = uri.scheme?.lowercase().orEmpty()
      val host = uri.host.orEmpty()
      (scheme == "https" || scheme == "http") && host.contains('.') && host.length >= 4
    }.getOrDefault(false)
  }
}

data class BoostedVideoRecord(
  val id: String = "",
  val postId: String = "",
  val youtubeVideoId: String = "",
  val authorId: String = "",
  val boostExpiresAtMs: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class UserCoinWallet(
  val coins: Long = 0L,
  val totalEarned: Long = 0L,
  val totalSpent: Long = 0L,
  @ServerTimestamp val lastEarnedAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class PromotedVideoItem(
  val id: String = "",
  val videoLink: String = "",
  val youtubeVideoId: String = "",
  val postId: String = "",
  val createdAtMs: Long = 0L,
) {
  fun resolvedYoutubeId(): String =
    youtubeVideoId.trim().ifBlank { extractYouTubeVideoId(videoLink).orEmpty() }

  fun resolvedPostId(): String =
    postId.trim().ifBlank { PromotedVideoMatcher.extractPostIdFromLink(videoLink) }
}

object PromotedVideoMatcher {
  private val postIdParamRegex = Regex("""[?&]postId=([a-zA-Z0-9_-]{3,80})""")
  private val postPathRegex = Regex("""/post/([a-zA-Z0-9_-]{3,80})(?:[/?#]|$)""")

  fun extractPostIdFromLink(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    postIdParamRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    postPathRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    return ""
  }

  private fun normalizeUrl(raw: String): String = raw.trim().lowercase().trimEnd('/')

  fun matchesPost(post: VideoPost, item: PromotedVideoItem): Boolean {
    val targetPostId = item.resolvedPostId()
    if (targetPostId.isNotBlank() && post.id == targetPostId) return true
    val targetYtId = item.resolvedYoutubeId()
    if (targetYtId.isNotBlank() && post.youtubeVideoId.equals(targetYtId, ignoreCase = true)) {
      return true
    }
    val cleanLink = normalizeUrl(item.videoLink)
    if (cleanLink.isNotBlank()) {
      val postUrl = normalizeUrl(post.youtubeUrl)
      if (postUrl.isNotBlank() && postUrl == cleanLink) return true
      val embedUrl = normalizeUrl(post.safeEmbedUrl())
      if (embedUrl == cleanLink) return true
    }
    return false
  }

  fun promotionIndex(post: VideoPost, items: List<PromotedVideoItem>): Int {
    if (items.isEmpty()) return -1
    return items.indexOfFirst { matchesPost(post, it) }
  }

  fun resolveFeedPostsWithPromotions(
    posts: List<VideoPost>,
    promotedVideos: List<PromotedVideoItem>,
    moderationState: AdminModerationState? = null,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<VideoPost> {
    if (promotedVideos.isEmpty()) return posts
    val combined = ArrayList<VideoPost>(posts.size + promotedVideos.size)
    combined.addAll(posts)
    promotedVideos.forEachIndexed { idx, item ->
      val alreadyPresent = combined.any { matchesPost(it, item) }
      if (!alreadyPresent) {
        val ytId = item.resolvedYoutubeId()
        if (ytId.isNotBlank()) {
          val tsMillis = item.createdAtMs.takeIf { it > 0L } ?: (nowMillis - idx * 1_000L)
          val resolvedLink = item.videoLink.trim().ifBlank { buildAutoEmbedUrl(ytId) }
          val fallbackPost =
            VideoPost(
              id = item.resolvedPostId().ifBlank { "promo_${ytId}" },
              authorId = "creator_${ytId.take(6)}",
              authorName = "ClipNest Creator",
              caption = "",
              youtubeUrl = resolvedLink,
              youtubeVideoId = ytId,
              postType = if (isShortsUrl(resolvedLink)) PostType.SHORT.name else PostType.VIDEO.name,
              visibility = "public",
              status = "published",
              createdAt = Timestamp(java.util.Date(tsMillis)),
              updatedAt = Timestamp(java.util.Date(tsMillis)),
            )
          if (moderationState?.findVideoDeletion(fallbackPost) == null) {
            combined.add(fallbackPost)
          }
        }
      }
    }
    return combined
  }
}

data class AdminDeletedVideoRule(
  val id: String = "",
  val postId: String = "",
  val youtubeUrl: String = "",
  val youtubeVideoId: String = "",
  val targetUserId: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val createdAtMs: Long = 0L,
) {
  fun matchesPost(post: VideoPost): Boolean {
    if (postId.isNotBlank() && post.id == postId) return true
    if (youtubeVideoId.isNotBlank() && post.youtubeVideoId.equals(youtubeVideoId, ignoreCase = true)) {
      return true
    }
    if (youtubeUrl.isNotBlank() && post.youtubeUrl.trim().equals(youtubeUrl.trim(), ignoreCase = true)) {
      return true
    }
    return false
  }
}

data class AdminDeletedUserRule(
  val id: String = "",
  val targetUserId: String = "",
  val targetUsername: String = "",
  val youtubeUrl: String = "",
  val reason: String = "",
  val createdAtMs: Long = 0L,
) {
  fun matchesUser(userId: String, username: String = ""): Boolean {
    if (targetUserId.isNotBlank() && userId.isNotBlank() && targetUserId == userId) return true
    val cleanTarget = targetUsername.trim().removePrefix("@")
    val cleanCandidate = username.trim().removePrefix("@")
    if (
      cleanTarget.isNotBlank() &&
        cleanCandidate.isNotBlank() &&
        cleanTarget.equals(cleanCandidate, ignoreCase = true)
    ) {
      return true
    }
    return false
  }
}

data class AdminDeletedUserAdRule(
  val id: String = "",
  val postId: String = "",
  val youtubeUrl: String = "",
  val youtubeVideoId: String = "",
  val targetUserId: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val createdAtMs: Long = 0L,
) {
  fun matchesPost(post: VideoPost): Boolean {
    if (postId.isNotBlank() && post.id == postId) return true
    if (youtubeVideoId.isNotBlank() && post.youtubeVideoId.equals(youtubeVideoId, ignoreCase = true)) {
      return true
    }
    if (youtubeUrl.isNotBlank() && post.youtubeUrl.trim().equals(youtubeUrl.trim(), ignoreCase = true)) {
      return true
    }
    if (targetUserId.isNotBlank() && post.authorId == targetUserId) return true
    val cleanTarget = targetUsername.trim().removePrefix("@")
    val cleanAuthor = post.authorUsername.trim().removePrefix("@")
    if (
      cleanTarget.isNotBlank() &&
        cleanAuthor.isNotBlank() &&
        cleanTarget.equals(cleanAuthor, ignoreCase = true)
    ) {
      return true
    }
    return false
  }

  fun matchesUser(userId: String, username: String = ""): Boolean {
    if (targetUserId.isNotBlank() && userId.isNotBlank() && targetUserId == userId) return true
    val cleanTarget = targetUsername.trim().removePrefix("@")
    val cleanCandidate = username.trim().removePrefix("@")
    if (
      cleanTarget.isNotBlank() &&
        cleanCandidate.isNotBlank() &&
        cleanTarget.equals(cleanCandidate, ignoreCase = true)
    ) {
      return true
    }
    return false
  }
}

data class AdminModerationState(
  val deletedVideos: List<AdminDeletedVideoRule> = emptyList(),
  val deletedUsers: List<AdminDeletedUserRule> = emptyList(),
  val deletedUserAds: List<AdminDeletedUserAdRule> = emptyList(),
) {
  fun findVideoDeletion(post: VideoPost): AdminDeletedVideoRule? =
    deletedVideos.firstOrNull { it.matchesPost(post) }

  fun findUserDeletion(userId: String, username: String = ""): AdminDeletedUserRule? =
    deletedUsers.firstOrNull { it.matchesUser(userId, username) }

  fun findUserAdDeletionForPost(post: VideoPost): AdminDeletedUserAdRule? =
    deletedUserAds.firstOrNull { it.matchesPost(post) }

  fun findUserAdDeletionForUser(userId: String, username: String = ""): AdminDeletedUserAdRule? =
    deletedUserAds.firstOrNull { it.matchesUser(userId, username) }
}

private val YOUTUBE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{6,20}$")
private val YOUTUBE_URL_PATTERNS =
  listOf(
    Regex("""(?:(?:m|www|music)\.)?youtube(?:-nocookie)?\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/|live/|v/)([a-zA-Z0-9_-]{6,20})"""),
    Regex("""youtu\.be/([a-zA-Z0-9_-]{6,20})"""),
  )

fun extractYouTubeVideoId(input: String): String? {
  val trimmed = input.trim()
  if (trimmed.isEmpty()) return null
  if (YOUTUBE_ID_REGEX.matches(trimmed)) return trimmed
  for (pattern in YOUTUBE_URL_PATTERNS) {
    val match = pattern.find(trimmed)
    val id = match?.groupValues?.getOrNull(1)
    if (id != null && YOUTUBE_ID_REGEX.matches(id)) {
      return id
    }
  }
  return null
}

fun buildAutoEmbedUrl(videoId: String): String = "https://www.youtube.com/embed/$videoId"

fun isShortsUrl(url: String): Boolean =
  url.contains("/shorts/", ignoreCase = true)

fun formatCompactCount(count: Long): String =
  when {
    count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
  }

fun formatRelativeTime(timestamp: Timestamp?): String {
  val ts = timestamp ?: return "Just now"
  val diffMs = (System.currentTimeMillis() - ts.toDate().time).coerceAtLeast(0L)
  val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
  val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
  val days = TimeUnit.MILLISECONDS.toDays(diffMs)
  return when {
    minutes < 1 -> "Just now"
    minutes < 60 -> "${minutes}m ago"
    hours < 24 -> "${hours}h ago"
    days < 7 -> "${days}d ago"
    else -> "${days / 7}w ago"
  }
}

enum class AdSlotPlacement(
  val slotId: String,
  val displayName: String,
  val cadenceLabel: String,
  val recommendedSize: String,
  val slotCode: String,
) {
  HOME_FEED(
    slotId = "home_feed_6_videos",
    displayName = "Home Feed Ad Slot",
    cadenceLabel = "After every 6 long videos",
    recommendedSize = "Banner / Card (320×140)",
    slotCode = "CN-HOME-6V",
  ),
  REELS_PLAYER(
    slotId = "reels_player_6_reels",
    displayName = "Reels Player Ad Slot",
    cadenceLabel = "After every 6 reel videos",
    recommendedSize = "Full-Screen Reel (9:16)",
    slotCode = "CN-REEL-6R",
  ),
  STORY_BAR(
    slotId = "story_bar_single_slot",
    displayName = "Story Bar Ad Slot",
    cadenceLabel = "1 slot in Story bar",
    recommendedSize = "Vertical Card (126×210)",
    slotCode = "CN-STORY-1",
  ),
  REELS_FOUR_CARD_GRID(
    slotId = "reels_4_card_grid_slot",
    displayName = "Reels 4-Card Grid Ad Slot",
    cadenceLabel = "1 of 4 cards in Reels block",
    recommendedSize = "Grid Card (3:4)",
    slotCode = "CN-GRID4-1",
  ),
  WATCH_UP_NEXT(
    slotId = "watch_up_next_slot",
    displayName = "Watch Up Next Ad Slot",
    cadenceLabel = "After 2nd video in Up Next",
    recommendedSize = "Banner / Card (320×110)",
    slotCode = "CN-WATCH-UPNEXT",
  ),
}

enum class AdSlotType(val label: String) {
  WEBVIEW_ADSTERRA("WebView / Adsterra"),
  ADMOB_NATIVE("Google AdMob Native");

  companion object {
    fun safeValueOf(raw: String?): AdSlotType {
      val clean = raw?.trim().orEmpty()
      return entries.firstOrNull { it.name.equals(clean, ignoreCase = true) } ?: WEBVIEW_ADSTERRA
    }
  }
}

@Keep
@IgnoreExtraProperties
data class AdSlotConfig(
  @DocumentId val id: String = "",
  val placement: String = AdSlotPlacement.HOME_FEED.name,
  val title: String = "",
  val enabled: Boolean = true,
  val adType: String = AdSlotType.WEBVIEW_ADSTERRA.name,
  val admobNativeUnitId: String = "",
  val adUrl: String = "",
  val adHtml: String = "",
  val slotCode: String = "",
) {
  fun resolvedPlacement(): AdSlotPlacement =
    AdSlotPlacement.entries.firstOrNull { it.name == placement || it.slotId == id }
      ?: AdSlotPlacement.HOME_FEED

  fun resolvedAdType(): AdSlotType = AdSlotType.safeValueOf(adType)
}

fun defaultAdSlots(): List<AdSlotConfig> =
  AdSlotPlacement.entries.map { p ->
    AdSlotConfig(
      id = p.slotId,
      placement = p.name,
      title = p.displayName,
      enabled = true,
      adType = AdSlotType.WEBVIEW_ADSTERRA.name,
      admobNativeUnitId = "",
      adUrl = "",
      adHtml = "",
      slotCode = p.slotCode,
    )
  }

data class AdminAdScriptItem(
  val id: String = "",
  val title: String = "",
  val enabled: Boolean = true,
  val scriptCode: String = "",
)

fun pickAdminAdScriptForSlot(
  scripts: List<AdminAdScriptItem>,
  slotOrdinal: Int,
): String? {
  val active = scripts.filter { it.enabled && it.scriptCode.isNotBlank() }
  if (active.isEmpty()) return null
  val safeIndex = ((slotOrdinal % active.size) + active.size) % active.size
  return active[safeIndex].scriptCode
}

data class TimedCacheEntry<T>(
  val data: T,
  val timestampMs: Long,
  val configVersion: Long = 0L,
  val serverUpdatedAtMs: Long = 0L,
) {
  fun isFresh(nowMs: Long = System.currentTimeMillis(), ttlMs: Long = CacheTtlPolicy.FIVE_MINUTES_MS): Boolean =
    timestampMs > 0L && (nowMs - timestampMs) in 0L until ttlMs

  fun remainingMillis(nowMs: Long = System.currentTimeMillis(), ttlMs: Long = CacheTtlPolicy.FIVE_MINUTES_MS): Long =
    (ttlMs - (nowMs - timestampMs)).coerceAtLeast(0L)
}

data class ConfigVersionMeta(
  val configVersion: Long = 0L,
  val updatedAtMs: Long = 0L,
)

sealed interface RefreshOutcome {
  data class ServedFromCache(val remainingSeconds: Long) : RefreshOutcome

  data object RefreshedFromServer : RefreshOutcome

  data class OfflineFallback(val reason: String) : RefreshOutcome
}

object CacheTtlPolicy {
  const val FIVE_MINUTES_MS = 300_000L

  fun resolveTtlMillis(intervalMinutes: Int): Long =
    intervalMinutes.coerceIn(
      CacheControlConfig.MIN_CACHE_INTERVAL_MINUTES,
      CacheControlConfig.MAX_CACHE_INTERVAL_MINUTES,
    ) * 60_000L

  fun shouldUseCache(
    cacheTimestampMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    ttlMs: Long = FIVE_MINUTES_MS,
  ): Boolean = cacheTimestampMs > 0L && (nowMs - cacheTimestampMs) in 0L until ttlMs

  fun shouldUpdateConfigForVersion(
    localVersion: Long,
    localUpdatedAtMs: Long,
    remoteVersion: Long,
    remoteUpdatedAtMs: Long,
  ): Boolean =
    remoteVersion > localVersion || remoteUpdatedAtMs > localUpdatedAtMs
}
