package com.example

import com.example.data.FeedDiscoveryRanker
import com.example.data.PostType
import com.example.data.PromotedVideoItem
import com.example.data.PromotedVideoMatcher
import com.example.data.VideoPost
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedDiscoveryRankerTest {

  private fun post(
    id: String,
    authorId: String,
    views: Long,
    likes: Long = 0L,
    minutesAgo: Long = 10L,
    visibility: String = "public",
    youtubeVideoId: String = "dQw4w9WgXcQ",
    youtubeUrl: String = "https://youtu.be/$youtubeVideoId",
  ): VideoPost {
    val now = 1_750_000_000_000L
    return VideoPost(
      id = id,
      authorId = authorId,
      authorName = "Creator_$authorId",
      caption = "Video $id",
      youtubeUrl = youtubeUrl,
      youtubeVideoId = youtubeVideoId,
      visibility = visibility,
      viewCount = views,
      likeCount = likes,
      createdAt = Timestamp(Date(now - minutesAgo * 60_000L)),
    )
  }

  @Test
  fun balancedInterleaving_givesExposureToBothNewAndBigCreators() {
    val now = 1_750_000_000_000L
    val big1 = post("big1", "big_creator_1", views = 25_000L, likes = 900L, minutesAgo = 60L)
    val big2 = post("big2", "big_creator_2", views = 18_000L, likes = 650L, minutesAgo = 90L)
    val big3 = post("big3", "big_creator_1", views = 12_000L, likes = 420L, minutesAgo = 120L)
    val new1 = post("new1", "new_creator_1", views = 3L, likes = 1L, minutesAgo = 5L)
    val new2 = post("new2", "new_creator_2", views = 12L, likes = 2L, minutesAgo = 8L)
    val new3 = post("new3", "new_creator_3", views = 0L, likes = 0L, minutesAgo = 2L)

    val ranked = FeedDiscoveryRanker.rankDiscoveryFeed(
      posts = listOf(big1, big2, big3, new1, new2, new3),
      nowMillis = now,
    )

    assertEquals(6, ranked.size)
    val topFourAuthors = ranked.take(4).map { it.authorId }
    assertTrue("Expected at least one new creator in top 4", topFourAuthors.any { it.startsWith("new_") })
    assertTrue("Expected at least one big creator in top 4", topFourAuthors.any { it.startsWith("big_") })
  }

  @Test
  fun hiddenPosts_areExcludedFromDiscoveryFeed() {
    val now = 1_750_000_000_000L
    val visible = post("vis", "u1", views = 10L)
    val hidden = post("hid", "u2", views = 50_000L, visibility = "hidden")

    val ranked = FeedDiscoveryRanker.rankDiscoveryFeed(
      posts = listOf(visible, hidden),
      nowMillis = now,
    )

    assertEquals(1, ranked.size)
    assertFalse(ranked.any { it.id == "hid" })
  }

  @Test
  fun suspiciousEngagementSpike_isDampenedBelowOrganicClip() {
    val now = 1_750_000_000_000L
    val farmedSpam = VideoPost(
      id = "farmed",
      authorId = "spammer",
      authorName = "Spammer",
      caption = "Bot-boosted clip",
      youtubeUrl = "https://youtu.be/dQw4w9WgXcQ",
      youtubeVideoId = "dQw4w9WgXcQ",
      visibility = "public",
      viewCount = 15L,
      likeCount = 900L,
      commentCount = 400L,
      shareCount = 300L,
      createdAt = Timestamp(Date(now - 10 * 60_000L)),
    )
    val organicClip = VideoPost(
      id = "organic",
      authorId = "real_creator",
      authorName = "Real Creator",
      caption = "Genuine popular clip",
      youtubeUrl = "https://youtu.be/oHg5SJYRHA0",
      youtubeVideoId = "oHg5SJYRHA0",
      visibility = "public",
      viewCount = 90L,
      likeCount = 24L,
      commentCount = 6L,
      shareCount = 4L,
      createdAt = Timestamp(Date(now - 10 * 60_000L)),
    )

    val ranked = FeedDiscoveryRanker.rankDiscoveryFeed(
      posts = listOf(farmedSpam, organicClip),
      nowMillis = now,
    )

    assertEquals("organic", ranked.first().id)
  }

  @Test
  fun promotedVideos_rankAtTopInterleavedOrganicallyForAllFeeds() {
    val now = 1_750_000_000_000L
    val org1 = post("org1", "big_1", views = 10_000L, likes = 500L, youtubeVideoId = "vidOrg111")
    val org2 = post("org2", "new_1", views = 5L, likes = 1L, youtubeVideoId = "vidOrg222")
    val org3 = post("org3", "new_2", views = 12L, likes = 3L, youtubeVideoId = "vidOrg333")
    val promoTarget1 = post("p_old", "small_creator", views = 1L, likes = 0L, minutesAgo = 5000L, youtubeVideoId = "aqz-KE-bpKQ")
    val promoTarget2 = post("p_second", "other_creator", views = 2L, likes = 0L, minutesAgo = 4000L, youtubeVideoId = "LXb3EKWsInQ")

    val promoted =
      listOf(
        PromotedVideoItem(id = "vp1", videoLink = "https://www.youtube.com/watch?v=aqz-KE-bpKQ"),
        PromotedVideoItem(id = "vp2", videoLink = "https://youtube.com/shorts/LXb3EKWsInQ"),
      )

    val ranked =
      FeedDiscoveryRanker.rankDiscoveryFeed(
        posts = listOf(org1, org2, org3, promoTarget1, promoTarget2),
        nowMillis = now,
        promotedVideos = promoted,
      )

    assertEquals(5, ranked.size)
    assertEquals("p_old", ranked[0].id)
    assertEquals("p_second", ranked[2].id)
  }

  @Test
  fun promotedMatcher_synthesizesFallbackNormalPostOnlyWhenMissing() {
    val existing = post("post_1", "u1", views = 50L, youtubeVideoId = "M7lc1UVf-VE")
    val promoted =
      listOf(
        PromotedVideoItem(id = "vp1", videoLink = "https://youtu.be/M7lc1UVf-VE"),
        PromotedVideoItem(id = "vp2", videoLink = "https://youtube.com/shorts/YE7VzlLtp-4"),
      )
    val resolved =
      PromotedVideoMatcher.resolveFeedPostsWithPromotions(
        posts = listOf(existing),
        promotedVideos = promoted,
      )
    assertEquals(2, resolved.size)
    assertEquals("post_1", resolved[0].id)
    assertEquals("YE7VzlLtp-4", resolved[1].youtubeVideoId)
    assertEquals(PostType.SHORT.name, resolved[1].postType)
  }
}
