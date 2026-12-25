package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CacheControlConfig(
  val cacheIntervalMinutes: Int = CacheControlLocalCache.DEFAULT_CACHE_INTERVAL_MINUTES,
  val maxReadPerCacheFetch: Int = CacheControlLocalCache.DEFAULT_MAX_READ_PER_CACHE_FETCH,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): CacheControlConfig =
    copy(
      cacheIntervalMinutes =
        cacheIntervalMinutes.coerceIn(
          CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES,
          CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES,
        ),
      maxReadPerCacheFetch =
        maxReadPerCacheFetch.coerceIn(
          CacheControlLocalCache.MIN_READ_LIMIT,
          CacheControlLocalCache.MAX_READ_LIMIT,
        ),
    )
}

fun formatCacheIntervalBangla(minutes: Int): String {
  val safe =
    minutes.coerceIn(
      CacheControlLocalCache.MIN_CACHE_INTERVAL_MINUTES,
      CacheControlLocalCache.MAX_CACHE_INTERVAL_MINUTES,
    )
  return when {
    safe >= 60 && safe % 60 == 0 -> "${safe / 60} ঘণ্টা (${safe} মি.)"
    safe > 60 -> "${safe / 60}ঘ ${safe % 60}মি"
    else -> "$safe মিনিট"
  }
}

class CacheControlLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _config = MutableStateFlow(readPersisted())
  val config: StateFlow<CacheControlConfig> = _config.asStateFlow()

  private fun readPersisted(): CacheControlConfig =
    CacheControlConfig(
      cacheIntervalMinutes =
        prefs.getInt(KEY_INTERVAL_MINUTES, DEFAULT_CACHE_INTERVAL_MINUTES),
      maxReadPerCacheFetch =
        prefs.getInt(KEY_MAX_READ_LIMIT, DEFAULT_MAX_READ_PER_CACHE_FETCH),
      updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
    ).sanitized()

  fun saveLocal(next: CacheControlConfig) {
    val safe = next.sanitized()
    _config.value = safe
    prefs
      .edit()
      .putInt(KEY_INTERVAL_MINUTES, safe.cacheIntervalMinutes)
      .putInt(KEY_MAX_READ_LIMIT, safe.maxReadPerCacheFetch)
      .putLong(KEY_UPDATED_AT, safe.updatedAt)
      .apply()
  }

  companion object {
    const val MIN_CACHE_INTERVAL_MINUTES = 1
    const val MAX_CACHE_INTERVAL_MINUTES = 1440
    const val DEFAULT_CACHE_INTERVAL_MINUTES = 5
    const val MIN_READ_LIMIT = 5
    const val MAX_READ_LIMIT = 500
    const val DEFAULT_MAX_READ_PER_CACHE_FETCH = 30
    private const val PREFS_NAME = "clipnest_admin_cache_control"
    private const val KEY_INTERVAL_MINUTES = "cache_interval_minutes"
    private const val KEY_MAX_READ_LIMIT = "max_read_per_cache_fetch"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
