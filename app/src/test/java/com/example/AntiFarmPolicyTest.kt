package com.example

import com.example.data.AntiFarmCheckResult
import com.example.data.AntiFarmPolicy
import com.example.data.InMemoryAntiFarmPersistence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiFarmPolicyTest {
  @Test
  fun viewRequiresMinimumFiveSecondsAndDeduplicatesPost() {
    val policy = AntiFarmPolicy(InMemoryAntiFarmPersistence())
    val tooShort = policy.checkAndRecordView("u1", "p1", watchDurationMs = 4_999L, nowMs = 10_000L)
    assertTrue(tooShort is AntiFarmCheckResult.Blocked)

    val valid = policy.checkAndRecordView("u1", "p1", watchDurationMs = 5_000L, nowMs = 10_000L)
    assertEquals(AntiFarmCheckResult.Allowed, valid)
    policy.markViewRecorded("u1", "p1", nowMs = 10_000L)

    // Duplicate view on same post blocked even after cooldown
    val duplicate = policy.checkAndRecordView("u1", "p1", watchDurationMs = 10_000L, nowMs = 30_000L)
    assertTrue(duplicate is AntiFarmCheckResult.Blocked)

    // Rapid view on second post within 4s cooldown blocked
    val tooFast = policy.checkAndRecordView("u1", "p2", watchDurationMs = 6_000L, nowMs = 12_000L)
    assertTrue(tooFast is AntiFarmCheckResult.Blocked)

    // Second post after cooldown succeeds
    val secondValid = policy.checkAndRecordView("u1", "p2", watchDurationMs = 6_000L, nowMs = 14_500L)
    assertEquals(AntiFarmCheckResult.Allowed, secondValid)
  }

  @Test
  fun commentEnforcesCooldownMinLengthAndDuplicateSpam() {
    val policy = AntiFarmPolicy(InMemoryAntiFarmPersistence())
    assertTrue(policy.checkComment("u1", "p1", "a", nowMs = 10_000L) is AntiFarmCheckResult.Blocked)

    assertEquals(
      AntiFarmCheckResult.Allowed,
      policy.checkComment("u1", "p1", "  Nice   video! ", nowMs = 10_000L),
    )
    policy.markCommentRecorded("u1", "p1", "  Nice   video! ", nowMs = 10_000L)

    // Within 12s cooldown blocked
    assertTrue(policy.checkComment("u1", "p2", "Another comment", nowMs = 18_000L) is AntiFarmCheckResult.Blocked)

    // Duplicate normalized text on same post blocked even after cooldown
    assertTrue(policy.checkComment("u1", "p1", "nice video!", nowMs = 30_000L) is AntiFarmCheckResult.Blocked)

    // Different comment after cooldown succeeds
    assertEquals(
      AntiFarmCheckResult.Allowed,
      policy.checkComment("u1", "p1", "Second thoughtful comment", nowMs = 30_000L),
    )
  }

  @Test
  fun rapidBurstTriggersThirtySecondSecurityLockout() {
    val policy = AntiFarmPolicy(InMemoryAntiFarmPersistence())
    // Use irregular intervals within 3.5s so cadence variance (>35ms) passes until the 6th burst tap
    val offsets = listOf(0L, 120L, 950L, 1100L, 1900L, 2150L)
    val base = 100_000L
    for (i in 0 until 5) {
      val res = policy.checkLike("u1", "post_$i", currentlyLiked = false, nowMs = base + offsets[i])
      assertEquals(AntiFarmCheckResult.Allowed, res)
    }
    // 6th tap within 3.5s window triggers 30s lockout
    val burstBlocked = policy.checkLike("u1", "post_5", currentlyLiked = false, nowMs = base + offsets[5])
    assertTrue(burstBlocked is AntiFarmCheckResult.Blocked)

    // Still locked at +10s
    val lockedLater = policy.checkLike("u1", "post_6", currentlyLiked = false, nowMs = base + offsets[5] + 10_000L)
    assertTrue(lockedLater is AntiFarmCheckResult.Blocked)

    // Unliking stays unblocked
    assertEquals(
      AntiFarmCheckResult.Allowed,
      policy.checkLike("u1", "post_0", currentlyLiked = true, nowMs = base + offsets[5] + 10_500L),
    )
  }

  @Test
  fun zeroVarianceRoboticTapCadenceBlocked() {
    val policy = AntiFarmPolicy(InMemoryAntiFarmPersistence())
    // Space taps cleanly at exact 1000ms intervals (beyond 3.5s burst window for 5 taps = 4000ms)
    // so only the robotic zero-variance cadence detector triggers on the 5th tap!
    val times = listOf(10_000L, 11_000L, 12_000L, 13_000L, 14_000L)
    for (i in 0 until 4) {
      assertEquals(
        AntiFarmCheckResult.Allowed,
        policy.checkLike("u1", "p_$i", currentlyLiked = false, nowMs = times[i]),
      )
    }
    val robotic = policy.checkLike("u1", "p_4", currentlyLiked = false, nowMs = times[4])
    assertTrue(robotic is AntiFarmCheckResult.Blocked)
  }

  @Test
  fun shareAndLikeNotificationDeduplication() {
    val policy = AntiFarmPolicy(InMemoryAntiFarmPersistence())
    assertEquals(AntiFarmCheckResult.Allowed, policy.checkShare("u1", "p1", nowMs = 5_000L))
    policy.markShareRecorded("u1", "p1", nowMs = 5_000L)
    assertTrue(policy.checkShare("u1", "p1", nowMs = 20_000L) is AntiFarmCheckResult.Blocked)

    assertTrue(policy.shouldNotifyLike("u1", "p1"))
    assertFalse(policy.shouldNotifyLike("u1", "p1"))
  }

  @Test
  fun automationDetectorBlocksEngagement() {
    val policy = AntiFarmPolicy(
      store = InMemoryAntiFarmPersistence(),
      automationDetector = { "auto_clicker_service" },
    )
    assertTrue(policy.checkLike("u1", "p1", currentlyLiked = false, nowMs = 5_000L) is AntiFarmCheckResult.Blocked)
    assertTrue(policy.checkShare("u1", "p1", nowMs = 10_000L) is AntiFarmCheckResult.Blocked)
  }
}
