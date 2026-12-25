package com.example.admin

import com.example.admin.data.MetaTagControlConfig
import com.example.admin.data.MetaTagControlLocalCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaTagControlTest {
  @Test
  fun metaTagControl_enforcesDailySaveLimitBounds() {
    val tooLow =
      MetaTagControlConfig(
        monetagBoxEnabled = true,
        adsterraBoxEnabled = false,
        dailySaveLimitEnabled = true,
        dailySaveLimit = 0,
      ).sanitized()
    assertTrue(tooLow.dailySaveLimitEnabled)
    assertEquals(MetaTagControlLocalCache.MIN_DAILY_SAVE_LIMIT, tooLow.dailySaveLimit)

    val tooHigh =
      MetaTagControlConfig(
        dailySaveLimitEnabled = true,
        dailySaveLimit = 999,
      ).sanitized()
    assertEquals(MetaTagControlLocalCache.MAX_DAILY_SAVE_LIMIT, tooHigh.dailySaveLimit)

    listOf(1, 2, 3, 5, 10).forEach { limit ->
      val valid = MetaTagControlConfig(dailySaveLimitEnabled = true, dailySaveLimit = limit).sanitized()
      assertEquals(limit, valid.dailySaveLimit)
    }
  }

  @Test
  fun metaTagControl_boxTogglesReportAnyBoxesEnabledCorrectly() {
    assertTrue(MetaTagControlConfig(monetagBoxEnabled = true, adsterraBoxEnabled = true).areAnyBoxesEnabled())
    assertTrue(MetaTagControlConfig(monetagBoxEnabled = true, adsterraBoxEnabled = false).areAnyBoxesEnabled())
    assertTrue(MetaTagControlConfig(monetagBoxEnabled = false, adsterraBoxEnabled = true).areAnyBoxesEnabled())
    assertFalse(MetaTagControlConfig(monetagBoxEnabled = false, adsterraBoxEnabled = false).areAnyBoxesEnabled())
  }
}
