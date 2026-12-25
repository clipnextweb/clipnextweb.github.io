package com.example

import com.example.data.MetaTagControlConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaTagControlPolicyTest {
  @Test
  fun metaTagControl_allowsUnlimitedSavesWhenLimitDisabled() {
    val config = MetaTagControlConfig(dailySaveLimitEnabled = false, dailySaveLimit = 1)
    assertTrue(config.canSaveToday(0))
    assertTrue(config.canSaveToday(50))
    assertNull(config.remainingSavesToday(10))
  }

  @Test
  fun metaTagControl_enforcesDailySaveQuotaWhenEnabled() {
    val config = MetaTagControlConfig(dailySaveLimitEnabled = true, dailySaveLimit = 2)
    assertTrue(config.canSaveToday(0))
    assertEquals(2, config.remainingSavesToday(0))
    assertTrue(config.canSaveToday(1))
    assertEquals(1, config.remainingSavesToday(1))
    assertFalse(config.canSaveToday(2))
    assertEquals(0, config.remainingSavesToday(2))
    assertFalse(config.canSaveToday(5))
  }

  @Test
  fun metaTagControl_sanitizesLimitsAndChecksBoxAvailability() {
    val low = MetaTagControlConfig(dailySaveLimit = -3).sanitized()
    assertEquals(MetaTagControlConfig.MIN_DAILY_SAVE_LIMIT, low.dailySaveLimit)

    val high = MetaTagControlConfig(dailySaveLimit = 500).sanitized()
    assertEquals(MetaTagControlConfig.MAX_DAILY_SAVE_LIMIT, high.dailySaveLimit)

    assertFalse(
      MetaTagControlConfig(monetagBoxEnabled = false, adsterraBoxEnabled = false).areAnyBoxesEnabled()
    )
    assertTrue(
      MetaTagControlConfig(monetagBoxEnabled = true, adsterraBoxEnabled = false).areAnyBoxesEnabled()
    )
  }
}
