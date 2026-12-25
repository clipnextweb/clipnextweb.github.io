package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MetaTagControlConfig(
  val monetagBoxEnabled: Boolean = true,
  val adsterraBoxEnabled: Boolean = true,
  val dailySaveLimitEnabled: Boolean = false,
  val dailySaveLimit: Int = MetaTagControlLocalCache.DEFAULT_DAILY_SAVE_LIMIT,
  val updatedAt: Long = 0L,
) {
  fun areAnyBoxesEnabled(): Boolean = monetagBoxEnabled || adsterraBoxEnabled

  fun sanitized(): MetaTagControlConfig =
    copy(
      dailySaveLimit =
        dailySaveLimit.coerceIn(
          MetaTagControlLocalCache.MIN_DAILY_SAVE_LIMIT,
          MetaTagControlLocalCache.MAX_DAILY_SAVE_LIMIT,
        )
    )
}

class MetaTagControlLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _config = MutableStateFlow(readPersisted())
  val config: StateFlow<MetaTagControlConfig> = _config.asStateFlow()

  private fun readPersisted(): MetaTagControlConfig =
    MetaTagControlConfig(
      monetagBoxEnabled = prefs.getBoolean(KEY_MONETAG_BOX_ENABLED, true),
      adsterraBoxEnabled = prefs.getBoolean(KEY_ADSTERRA_BOX_ENABLED, true),
      dailySaveLimitEnabled = prefs.getBoolean(KEY_DAILY_SAVE_LIMIT_ENABLED, false),
      dailySaveLimit =
        prefs.getInt(KEY_DAILY_SAVE_LIMIT, DEFAULT_DAILY_SAVE_LIMIT).coerceIn(
          MIN_DAILY_SAVE_LIMIT,
          MAX_DAILY_SAVE_LIMIT,
        ),
      updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
    )

  fun saveLocal(next: MetaTagControlConfig) {
    val safe = next.sanitized()
    _config.value = safe
    prefs
      .edit()
      .putBoolean(KEY_MONETAG_BOX_ENABLED, safe.monetagBoxEnabled)
      .putBoolean(KEY_ADSTERRA_BOX_ENABLED, safe.adsterraBoxEnabled)
      .putBoolean(KEY_DAILY_SAVE_LIMIT_ENABLED, safe.dailySaveLimitEnabled)
      .putInt(KEY_DAILY_SAVE_LIMIT, safe.dailySaveLimit)
      .putLong(KEY_UPDATED_AT, safe.updatedAt)
      .apply()
  }

  companion object {
    const val MIN_DAILY_SAVE_LIMIT = 1
    const val MAX_DAILY_SAVE_LIMIT = 100
    const val DEFAULT_DAILY_SAVE_LIMIT = 3
    private const val PREFS_NAME = "clipnest_admin_meta_tag_control"
    private const val KEY_MONETAG_BOX_ENABLED = "monetag_box_enabled"
    private const val KEY_ADSTERRA_BOX_ENABLED = "adsterra_box_enabled"
    private const val KEY_DAILY_SAVE_LIMIT_ENABLED = "daily_save_limit_enabled"
    private const val KEY_DAILY_SAVE_LIMIT = "daily_save_limit"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
