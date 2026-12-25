package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class UserAdControlConfig(
  val longVideoDelaySeconds: Int = UserAdControlLocalCache.DEFAULT_LONG_VIDEO_DELAY_SECONDS,
  val reelDelaySeconds: Int = UserAdControlLocalCache.DEFAULT_REEL_DELAY_SECONDS,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): UserAdControlConfig =
    copy(
      longVideoDelaySeconds =
        longVideoDelaySeconds.coerceIn(
          UserAdControlLocalCache.MIN_AD_DELAY_SECONDS,
          UserAdControlLocalCache.MAX_AD_DELAY_SECONDS,
        ),
      reelDelaySeconds =
        reelDelaySeconds.coerceIn(
          UserAdControlLocalCache.MIN_AD_DELAY_SECONDS,
          UserAdControlLocalCache.MAX_AD_DELAY_SECONDS,
        ),
    )
}

fun formatAdDelayBangla(seconds: Int): String {
  val safe =
    seconds.coerceIn(
      UserAdControlLocalCache.MIN_AD_DELAY_SECONDS,
      UserAdControlLocalCache.MAX_AD_DELAY_SECONDS,
    )
  return when {
    safe >= 60 && safe % 60 == 0 -> "${safe / 60} মিনিট (${safe}s)"
    safe > 60 -> "${safe / 60}মি ${safe % 60}সে"
    else -> "$safe সেকেন্ড"
  }
}

class UserAdControlLocalCache(@Suppress("UNUSED_PARAMETER") context: Context) {
  private val _config = MutableStateFlow(UserAdControlConfig())
  val config: StateFlow<UserAdControlConfig> = _config.asStateFlow()

  fun saveLocal(next: UserAdControlConfig) {
    _config.value = next.sanitized()
  }

  companion object {
    const val MIN_AD_DELAY_SECONDS = 5
    const val MAX_AD_DELAY_SECONDS = 1800
    const val DEFAULT_LONG_VIDEO_DELAY_SECONDS = 60
    const val DEFAULT_REEL_DELAY_SECONDS = 30
  }
}
