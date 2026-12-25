package com.example

import com.example.data.AdminDeletedVideoRule
import com.example.data.AdminModerationState
import com.example.data.PostType
import com.example.data.SeedVideoCatalog
import com.example.data.VideoPost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedVideoCatalogTest {

  private val youtubeIdRegex = Regex("^[A-Za-z0-9_-]{11}$")

  @Test
  fun catalogContains180LongAnd180ShortValidVideos() {
    assertEquals(180, SeedVideoCatalog.longSeedPosts.size)
    assertEquals(180, SeedVideoCatalog.shortSeedPosts.size)
    assertEquals(360, SeedVideoCatalog.allSeedPosts.size)

    val ids = SeedVideoCatalog.allSeedPosts.map { it.id }
    assertEquals(360, ids.toSet().size)
    assertTrue(SeedVideoCatalog.allSeedPosts.all { SeedVideoCatalog.isSeedPost(it) })
    assertTrue(SeedVideoCatalog.allSeedPosts.all { youtubeIdRegex.matches(it.youtubeVideoId) })
    assertTrue(SeedVideoCatalog.longSeedPosts.all { it.resolvedType() == PostType.VIDEO })
    assertTrue(SeedVideoCatalog.shortSeedPosts.all { it.resolvedType() == PostType.SHORT })
  }

  @Test
  fun catalogEvenlyMixesBanglaHindiAndEnglish() {
    val longCounts =
      SeedVideoCatalog.longSeedPosts.groupingBy {
        SeedVideoCatalog.languageForCreatorId(it.authorId)
      }.eachCount()
    val shortCounts =
      SeedVideoCatalog.shortSeedPosts.groupingBy {
        SeedVideoCatalog.languageForCreatorId(it.authorId)
      }.eachCount()

    assertEquals(60, longCounts[SeedVideoCatalog.SeedLanguage.BANGLA])
    assertEquals(60, longCounts[SeedVideoCatalog.SeedLanguage.HINDI])
    assertEquals(60, longCounts[SeedVideoCatalog.SeedLanguage.ENGLISH])

    assertEquals(60, shortCounts[SeedVideoCatalog.SeedLanguage.BANGLA])
    assertEquals(60, shortCounts[SeedVideoCatalog.SeedLanguage.HINDI])
    assertEquals(60, shortCounts[SeedVideoCatalog.SeedLanguage.ENGLISH])

    // First 3 long posts should represent all 3 languages (no clumping).
    val firstThreeLongLangs =
      SeedVideoCatalog.longSeedPosts.take(3).map {
        SeedVideoCatalog.languageForCreatorId(it.authorId)
      }.toSet()
    assertEquals(3, firstThreeLongLangs.size)

    val firstThreeShortLangs =
      SeedVideoCatalog.shortSeedPosts.take(3).map {
        SeedVideoCatalog.languageForCreatorId(it.authorId)
      }.toSet()
    assertEquals(3, firstThreeShortLangs.size)
  }

  @Test
  fun realUploadsPhaseOutSeedsOneForOnePerFormat() {
    val realLong = List(10) { idx -> realPost("real_long_$idx", PostType.VIDEO) }
    val realShort = List(25) { idx -> realPost("real_short_$idx", PostType.SHORT) }

    val merged = SeedVideoCatalog.mergeWithSeedPosts(realLong + realShort)

    val seedLong = merged.filter { SeedVideoCatalog.isSeedPost(it) && it.resolvedType() != PostType.SHORT }
    val seedShort = merged.filter { SeedVideoCatalog.isSeedPost(it) && it.resolvedType() == PostType.SHORT }
    val realOnly = merged.filterNot { SeedVideoCatalog.isSeedPost(it) }

    assertEquals(35, realOnly.size)
    assertEquals(170, seedLong.size)
    assertEquals(155, seedShort.size)
    // Real posts always appear strictly before seed posts.
    assertEquals(realLong + realShort, merged.take(35))
  }

  @Test
  fun seedsCompletelyDisappearOnce180RealVideosPerFormatExist() {
    val realLong = List(185) { idx -> realPost("real_long_$idx", PostType.VIDEO) }
    val realShort = List(180) { idx -> realPost("real_short_$idx", PostType.SHORT) }

    val merged = SeedVideoCatalog.mergeWithSeedPosts(realLong + realShort)
    assertEquals(365, merged.size)
    assertTrue(merged.none { SeedVideoCatalog.isSeedPost(it) })
  }

  @Test
  fun hiddenAndModeratedSeedsAreExcluded() {
    val hiddenId = SeedVideoCatalog.longSeedPosts.first().id
    val moderatedId = SeedVideoCatalog.shortSeedPosts.first().id
    val modState =
      AdminModerationState(
        deletedVideos =
          listOf(
            AdminDeletedVideoRule(
              id = "mod_rule_1",
              postId = moderatedId,
              reason = "Removed in test",
            )
          )
      )

    val merged =
      SeedVideoCatalog.mergeWithSeedPosts(
        rankedRealPosts = emptyList(),
        moderationState = modState,
        hiddenSeedIds = setOf(hiddenId),
      )

    assertTrue(merged.none { it.id == hiddenId })
    assertTrue(merged.none { it.id == moderatedId })
  }

  private fun realPost(id: String, type: PostType): VideoPost =
    VideoPost(
      id = id,
      authorId = "user_$id",
      authorName = "Real Creator",
      authorUsername = "real_$id",
      caption = "Real user upload $id",
      youtubeUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
      youtubeVideoId = "aqz-KE-bpKQ",
      postType = type.name,
    )
}
