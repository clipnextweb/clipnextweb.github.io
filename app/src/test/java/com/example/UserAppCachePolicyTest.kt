package com.example

import com.example.data.CacheControlConfig
import com.example.data.CacheTtlPolicy
import com.example.data.LocalPreviewClipNestRepository
import com.example.data.PostType
import com.example.data.RefreshOutcome
import com.example.data.TimedCacheEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAppCachePolicyTest {

  @Test
  fun cacheTtlPolicy_enforcesExactFiveMinuteBoundary() {
    assertEquals(300_000L, CacheTtlPolicy.FIVE_MINUTES_MS)

    val cacheTs = 1_000_000L
    assertTrue(CacheTtlPolicy.shouldUseCache(cacheTs, nowMs = cacheTs))
    assertTrue(CacheTtlPolicy.shouldUseCache(cacheTs, nowMs = cacheTs + 299_999L))
    assertFalse(CacheTtlPolicy.shouldUseCache(cacheTs, nowMs = cacheTs + 300_000L))
    assertFalse(CacheTtlPolicy.shouldUseCache(cacheTs, nowMs = cacheTs + 450_000L))
    assertFalse(CacheTtlPolicy.shouldUseCache(0L, nowMs = cacheTs))
  }

  @Test
  fun cacheControlConfig_clampsAndResolvesDynamicTtlAndReadLimit() {
    val low = CacheControlConfig(cacheIntervalMinutes = 0, maxReadPerCacheFetch = 2).sanitized()
    assertEquals(CacheControlConfig.MIN_CACHE_INTERVAL_MINUTES, low.cacheIntervalMinutes)
    assertEquals(CacheControlConfig.MIN_READ_LIMIT, low.effectiveReadLimit())
    assertEquals(60_000L, low.ttlMillis())

    val high = CacheControlConfig(cacheIntervalMinutes = 9999, maxReadPerCacheFetch = 9999).sanitized()
    assertEquals(CacheControlConfig.MAX_CACHE_INTERVAL_MINUTES, high.cacheIntervalMinutes)
    assertEquals(CacheControlConfig.MAX_READ_LIMIT, high.effectiveReadLimit())
    assertEquals(1440L * 60_000L, high.ttlMillis())

    val twoMinutes = CacheTtlPolicy.resolveTtlMillis(2)
    assertEquals(120_000L, twoMinutes)
    val start = 500_000L
    assertTrue(CacheTtlPolicy.shouldUseCache(start, nowMs = start + 119_999L, ttlMs = twoMinutes))
    assertFalse(CacheTtlPolicy.shouldUseCache(start, nowMs = start + 120_000L, ttlMs = twoMinutes))
  }

  @Test
  fun timedCacheEntry_tracksRemainingTimeAndConfigVersionUpdates() {
    val entry = TimedCacheEntry(data = listOf("a"), timestampMs = 5_000L, configVersion = 3L)
    assertTrue(entry.isFresh(nowMs = 155_000L))
    assertEquals(150_000L, entry.remainingMillis(nowMs = 155_000L))
    assertFalse(entry.isFresh(nowMs = 305_000L))
    assertEquals(0L, entry.remainingMillis(nowMs = 305_000L))

    assertTrue(
      CacheTtlPolicy.shouldUpdateConfigForVersion(
        localVersion = 3L,
        localUpdatedAtMs = 1000L,
        remoteVersion = 4L,
        remoteUpdatedAtMs = 1000L,
      )
    )
    assertTrue(
      CacheTtlPolicy.shouldUpdateConfigForVersion(
        localVersion = 3L,
        localUpdatedAtMs = 1000L,
        remoteVersion = 3L,
        remoteUpdatedAtMs = 2000L,
      )
    )
    assertFalse(
      CacheTtlPolicy.shouldUpdateConfigForVersion(
        localVersion = 3L,
        localUpdatedAtMs = 2000L,
        remoteVersion = 3L,
        remoteUpdatedAtMs = 2000L,
      )
    )
  }

  @Test
  fun pendingUpload_staysPendingWithinFiveMinutesAndPublishesAfterExpiry() = runBlocking {
    var fakeNow = 10_000_000L
    val repo = LocalPreviewClipNestRepository(nowProvider = { fakeNow })

    val result =
      repo.createPost(
        youtubeUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
        caption = "My cached pending upload",
        postType = PostType.VIDEO,
        authorName = "Tester",
        authorPhotoUrl = null,
      )
    assertTrue(result.isSuccess)
    val postId = result.getOrThrow()

    val immediatePost = repo.observeUserPosts("preview_user").first().first { it.id == postId }
    assertEquals("pending", immediatePost.status)
    assertTrue(immediatePost.isPendingUpload())

    // Refresh at +2 minutes -> served from cache, status stays pending
    fakeNow += 120_000L
    val earlyRefresh = repo.refreshAllCaches("preview_user")
    assertTrue(earlyRefresh is RefreshOutcome.ServedFromCache)
    val stillPending = repo.observeUserPosts("preview_user").first().first { it.id == postId }
    assertEquals("pending", stillPending.status)

    // Advance past 5 minutes -> refreshes from server & updates status to published
    fakeNow += 180_000L
    val expiredRefresh = repo.refreshAllCaches("preview_user")
    assertEquals(RefreshOutcome.RefreshedFromServer, expiredRefresh)
    val nowPublished = repo.observeUserPosts("preview_user").first().first { it.id == postId }
    assertEquals("published", nowPublished.status)
    assertFalse(nowPublished.isPendingUpload())
  }

  @Test
  fun commentsRefresh_respectsFiveMinuteCacheWindow() = runBlocking {
    var fakeNow = 5_000_000L
    val repo = LocalPreviewClipNestRepository(nowProvider = { fakeNow })

    val firstLoad = repo.refreshCommentsIfExpired("post_demo_1")
    assertEquals(RefreshOutcome.RefreshedFromServer, firstLoad)

    fakeNow += 100_000L
    val cachedLoad = repo.refreshCommentsIfExpired("post_demo_1")
    assertTrue(cachedLoad is RefreshOutcome.ServedFromCache)

    fakeNow += 200_000L
    val expiredLoad = repo.refreshCommentsIfExpired("post_demo_1")
    assertEquals(RefreshOutcome.RefreshedFromServer, expiredLoad)
  }
}
