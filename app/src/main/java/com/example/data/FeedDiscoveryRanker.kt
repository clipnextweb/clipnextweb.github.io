package com.example.data

import kotlin.math.ln

/**
 * Balanced discovery ranking algorithm designed so BOTH brand-new/small creators
 * and established/big creators receive fair impressions and views in the feed.
 *
 * Strategy:
 * 1. Filter out hidden/reported clips.
 * 2. Compute each creator's cumulative channel views across active clips.
 * 3. Split clips into two discovery pools:
 *    - Rising / New Creators Pool: creator total views < 500 OR clip views < 100
 *      (receives a cold-start discovery boost + freshness weighting).
 *    - Popular / Big Creators Pool: established creators with >= 500 channel views & >= 100 clip views
 *      (scored with log-scaled view + engagement momentum so popular videos stay prominent without starving newcomers).
 * 4. Interleave both pools in a repeating 2 Rising : 2 Popular : 1 Top-Ranked cycle so every scroll
 *    exposes viewers to fresh creators AND high-momentum big creators.
 */
object FeedDiscoveryRanker {

  private const val NEW_CREATOR_TOTAL_VIEWS_THRESHOLD = 500L
  private const val NEW_VIDEO_VIEWS_THRESHOLD = 100L
  private const val CYCLE_SIZE = 5

  fun rankDiscoveryFeed(
    posts: List<VideoPost>,
    followingIds: Set<String> = emptySet(),
    friendIds: Set<String> = emptySet(),
    nowMillis: Long = System.currentTimeMillis(),
    promotedVideos: List<PromotedVideoItem> = emptyList(),
  ): List<VideoPost> {
    val visiblePosts = posts.filterNot { it.isHiddenByModeration() }
    if (visiblePosts.size <= 1) return visiblePosts

    val creatorTotalViews =
      visiblePosts
        .groupBy { it.authorId }
        .mapValues { (_, items) -> items.sumOf { it.viewCount.coerceAtLeast(0L) } }

    data class ScoredPost(
      val post: VideoPost,
      val score: Double,
      val isNewDiscovery: Boolean,
      val promotionIndex: Int,
      val isBoostedActive: Boolean,
    )

    val scored =
      visiblePosts.map { post ->
        val createdMs = post.createdAt?.toDate()?.time ?: nowMillis
        val ageHours = ((nowMillis - createdMs).coerceAtLeast(0L)) / 3_600_000.0
        val freshnessScore = 12.0 / (1.0 + ageHours / 12.0)

        val safeViews = post.viewCount.coerceAtLeast(0L)
        val rawLikes = post.likeCount.coerceAtLeast(0L)
        val rawComments = post.commentCount.coerceAtLeast(0L)
        val rawShares = post.shareCount.coerceAtLeast(0L)

        // Anti-farming dampening: cap effective engagement relative to verified views
        val maxReasonableLikes = maxOf(25L, safeViews * 2L)
        val maxReasonableComments = maxOf(15L, safeViews)
        val maxReasonableShares = maxOf(15L, safeViews)
        val effectiveEngagement =
          (minOf(rawLikes, maxReasonableLikes) * 2L +
            minOf(rawComments, maxReasonableComments) * 3L +
            minOf(rawShares, maxReasonableShares) * 4L).toDouble()

        val rawEngagementSum = rawLikes + rawComments + rawShares
        val isEngagementSpikeSuspicious = safeViews >= 10L && rawEngagementSum > safeViews * 3L
        val momentumMultiplier = if (isEngagementSpikeSuspicious) 0.25 else 1.0
        val momentumScore =
          (ln(1.0 + safeViews.toDouble()) * 1.65 + ln(1.0 + effectiveEngagement) * 2.1) *
            momentumMultiplier

        val creatorViews = creatorTotalViews[post.authorId] ?: 0L
        val isNewCreator = creatorViews < NEW_CREATOR_TOTAL_VIEWS_THRESHOLD
        val isUnderExposedClip = post.viewCount < NEW_VIDEO_VIEWS_THRESHOLD
        val isNewDiscovery = isNewCreator || isUnderExposedClip

        val coldStartBoost =
          when {
            isEngagementSpikeSuspicious -> 0.0
            isNewCreator && isUnderExposedClip -> 10.5
            isNewCreator -> 8.0
            isUnderExposedClip -> 4.5
            else -> 0.0
          }

        val socialAffinity =
          when {
            post.authorId in friendIds -> 5.0
            post.authorId in followingIds -> 3.0
            else -> 0.0
          }

        val promoIdx = PromotedVideoMatcher.promotionIndex(post, promotedVideos)
        val isBoostedActive = post.isActivelyBoosted(nowMillis)

        ScoredPost(
          post = post,
          score = freshnessScore + momentumScore + coldStartBoost + socialAffinity,
          isNewDiscovery = isNewDiscovery,
          promotionIndex = promoIdx,
          isBoostedActive = isBoostedActive,
        )
      }

    val promotedQueue =
      ArrayDeque(
        scored
          .filter { it.promotionIndex >= 0 || it.isBoostedActive }
          .sortedWith(
            compareBy<ScoredPost> { if (it.promotionIndex >= 0) 0 else 1 }
              .thenBy { if (it.promotionIndex >= 0) it.promotionIndex else Int.MAX_VALUE }
              .thenByDescending { it.post.boostExpiresAtMillis }
              .thenByDescending { it.score }
          )
          .map { it.post }
      )

    val organicScored = scored.filter { it.promotionIndex < 0 && !it.isBoostedActive }

    val risingQueue =
      ArrayDeque(
        organicScored
          .filter { it.isNewDiscovery }
          .sortedWith(
            compareByDescending<ScoredPost> { it.score }
              .thenByDescending { it.post.createdAt?.toDate()?.time ?: 0L }
          )
      )

    val popularQueue =
      ArrayDeque(
        organicScored
          .filterNot { it.isNewDiscovery }
          .sortedWith(
            compareByDescending<ScoredPost> { it.score }
              .thenByDescending { it.post.viewCount }
          )
      )

    val organicOrdered = ArrayList<VideoPost>(organicScored.size)
    if (risingQueue.isEmpty()) {
      popularQueue.forEach { organicOrdered.add(it.post) }
    } else if (popularQueue.isEmpty()) {
      risingQueue.forEach { organicOrdered.add(it.post) }
    } else {
      while (risingQueue.isNotEmpty() || popularQueue.isNotEmpty()) {
        for (slot in 0 until CYCLE_SIZE) {
          if (risingQueue.isEmpty() && popularQueue.isEmpty()) break
          val pickRising =
            when (slot) {
              0, 2 -> risingQueue.isNotEmpty()
              1, 3 -> popularQueue.isEmpty()
              else -> {
                val nextRisingScore = risingQueue.firstOrNull()?.score ?: Double.NEGATIVE_INFINITY
                val nextPopularScore = popularQueue.firstOrNull()?.score ?: Double.NEGATIVE_INFINITY
                nextRisingScore >= nextPopularScore
              }
            }
          val picked =
            if (pickRising && risingQueue.isNotEmpty()) {
              risingQueue.removeFirst()
            } else if (popularQueue.isNotEmpty()) {
              popularQueue.removeFirst()
            } else {
              risingQueue.removeFirstOrNull()
            }
          if (picked != null) {
            organicOrdered.add(picked.post)
          }
        }
      }
    }

    if (promotedQueue.isEmpty()) return organicOrdered

    val organicQueue = ArrayDeque(organicOrdered)
    val finalResult = ArrayList<VideoPost>(visiblePosts.size)
    // Interleave promoted videos organically at top feed slots (1 promoted : 1 organic) so
    // every viewer sees promoted videos promptly while remaining visually indistinguishable.
    while (promotedQueue.isNotEmpty()) {
      finalResult.add(promotedQueue.removeFirst())
      if (organicQueue.isNotEmpty()) {
        finalResult.add(organicQueue.removeFirst())
      }
    }
    while (organicQueue.isNotEmpty()) {
      finalResult.add(organicQueue.removeFirst())
    }
    return finalResult
  }
}
