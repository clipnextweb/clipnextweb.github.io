package com.example.admin

import com.example.admin.data.CacheControlConfig
import com.example.admin.data.CacheControlLocalCache
import com.example.admin.data.formatCacheIntervalBangla
import org.junit.Assert.assertEquals
import org.junit.Test

class CacheControlTest {
  @Test
  fun cacheControl_enforcesIntervalAndReadLimitBounds() {
    val tooLow = CacheControlConfig(cacheIntervalMinutes = 0, maxReadPerCacheFetch = 1).sanitized()
    assertEquals(CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES, tooLow.cacheIntervalMinutes)
    assertEquals(CacheControlLocalCache.MIN_READ_LIMIT, tooLow.maxReadPerCacheFetch)

    val tooHigh =
      CacheControlConfig(cacheIntervalMinutes = 5000, maxReadPerCacheFetch = 2000).sanitized()
    assertEquals(CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES, tooHigh.cacheIntervalMinutes)
    assertEquals(CacheControlLocalCache.MAX_READ_LIMIT, tooHigh.maxReadPerCacheFetch)

    val valid = CacheControlConfig(cacheIntervalMinutes = 12, maxReadPerCacheFetch = 45).sanitized()
    assertEquals(12, valid.cacheIntervalMinutes)
    assertEquals(45, valid.maxReadPerCacheFetch)
  }

  @Test
  fun cacheControl_formatsBanglaIntervalsAccurately() {
    assertEquals("1 মিনিট", formatCacheIntervalBangla(1))
    assertEquals("5 মিনিট", formatCacheIntervalBangla(5))
    assertEquals("1 ঘণ্টা (60 মি.)", formatCacheIntervalBangla(60))
    assertEquals("1ঘ 30মি", formatCacheIntervalBangla(90))
  }
}
