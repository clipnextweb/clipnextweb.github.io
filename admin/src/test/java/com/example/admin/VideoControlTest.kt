package com.example.admin

import com.example.admin.data.VideoControlConfig
import com.example.admin.data.VideoControlLocalCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoControlTest {
  @Test
  fun videoControl_enforcesDailyEmbedLimitBounds() {
    val tooLow = VideoControlConfig(limitEnabled = true, dailyLimit = 0).sanitized()
    assertTrue(tooLow.limitEnabled)
    assertEquals(VideoControlLocalCache.MIN_DAILY_LIMIT, tooLow.dailyLimit)

    val tooHigh = VideoControlConfig(limitEnabled = true, dailyLimit = 999).sanitized()
    assertEquals(VideoControlLocalCache.MAX_DAILY_LIMIT, tooHigh.dailyLimit)

    listOf(1, 2, 3, 5, 10).forEach { limit ->
      val valid = VideoControlConfig(limitEnabled = true, dailyLimit = limit).sanitized()
      assertEquals(limit, valid.dailyLimit)
    }
  }
}
