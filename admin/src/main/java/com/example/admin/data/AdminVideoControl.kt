package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VideoControlConfig(
  val limitEnabled: Boolean = false,
  val dailyLimit: Int = 5,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): VideoControlConfig =
    copy(
      dailyLimit =
        dailyLimit.coerceIn(
          VideoControlLocalCache.MIN_DAILY_LIMIT,
          VideoControlLocalCache.MAX_DAILY_LIMIT,
        )
    )
}

class VideoControlLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _config = MutableStateFlow(readPersisted())
  val config: StateFlow<VideoControlConfig> = _config.asStateFlow()

  private fun readPersisted(): VideoControlConfig =
    VideoControlConfig(
      limitEnabled = prefs.getBoolean(KEY_LIMIT_ENABLED, false),
      dailyLimit =
        prefs.getInt(KEY_DAILY_LIMIT, DEFAULT_DAILY_LIMIT).coerceIn(
          MIN_DAILY_LIMIT,
          MAX_DAILY_LIMIT,
        ),
      updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
    )

  fun saveLocal(next: VideoControlConfig) {
    val safe = next.sanitized()
    _config.value = safe
    prefs
      .edit()
      .putBoolean(KEY_LIMIT_ENABLED, safe.limitEnabled)
      .putInt(KEY_DAILY_LIMIT, safe.dailyLimit)
      .putLong(KEY_UPDATED_AT, safe.updatedAt)
      .apply()
  }

  companion object {
    const val MIN_DAILY_LIMIT = 1
    const val MAX_DAILY_LIMIT = 100
    const val DEFAULT_DAILY_LIMIT = 5
    private const val PREFS_NAME = "clipnest_admin_video_control"
    private const val KEY_LIMIT_ENABLED = "limit_enabled"
    private const val KEY_DAILY_LIMIT = "daily_limit"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
