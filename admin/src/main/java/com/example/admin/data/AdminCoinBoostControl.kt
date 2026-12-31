package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CoinBoostControlConfig(
  val enabled: Boolean = true,
  val secondsPerCoin: Int = CoinBoostControlLocalCache.DEFAULT_SECONDS_PER_COIN,
  val coinsPerBoostStep: Int = CoinBoostControlLocalCache.DEFAULT_COINS_PER_STEP,
  val boostMinutesPerStep: Int = CoinBoostControlLocalCache.DEFAULT_BOOST_MINUTES_PER_STEP,
  val directLinkBoostMinutes: Int = CoinBoostControlLocalCache.DEFAULT_DIRECT_LINK_BOOST_MINUTES,
  val maxBoostStepsPerPost: Int = CoinBoostControlLocalCache.DEFAULT_MAX_STEPS,
  val promoCodeBonusCoins: Int = CoinBoostControlLocalCache.DEFAULT_PROMO_CODE_BONUS_COINS,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): CoinBoostControlConfig =
    copy(
      secondsPerCoin =
        secondsPerCoin.coerceIn(
          CoinBoostControlLocalCache.MIN_SECONDS_PER_COIN,
          CoinBoostControlLocalCache.MAX_SECONDS_PER_COIN,
        ),
      coinsPerBoostStep =
        coinsPerBoostStep.coerceIn(
          CoinBoostControlLocalCache.MIN_COINS_PER_STEP,
          CoinBoostControlLocalCache.MAX_COINS_PER_STEP,
        ),
      boostMinutesPerStep =
        boostMinutesPerStep.coerceIn(
          CoinBoostControlLocalCache.MIN_BOOST_MINUTES_PER_STEP,
          CoinBoostControlLocalCache.MAX_BOOST_MINUTES_PER_STEP,
        ),
      directLinkBoostMinutes =
        directLinkBoostMinutes.coerceIn(
          CoinBoostControlLocalCache.MIN_DIRECT_LINK_BOOST_MINUTES,
          CoinBoostControlLocalCache.MAX_DIRECT_LINK_BOOST_MINUTES,
        ),
      maxBoostStepsPerPost =
        maxBoostStepsPerPost.coerceIn(
          CoinBoostControlLocalCache.MIN_MAX_STEPS,
          CoinBoostControlLocalCache.MAX_MAX_STEPS,
        ),
      promoCodeBonusCoins =
        promoCodeBonusCoins.coerceIn(
          CoinBoostControlLocalCache.MIN_PROMO_CODE_BONUS_COINS,
          CoinBoostControlLocalCache.MAX_PROMO_CODE_BONUS_COINS,
        ),
    )

  fun formatMinutesLabel(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hrs = safe / 60
    val mins = safe % 60
    return when {
      hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
      hrs > 0 -> "${hrs}h"
      else -> "${mins}m"
    }
  }
}

class CoinBoostControlLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _config = MutableStateFlow(readPersisted())
  val config: StateFlow<CoinBoostControlConfig> = _config.asStateFlow()

  private fun readPersisted(): CoinBoostControlConfig =
    CoinBoostControlConfig(
      enabled = prefs.getBoolean(KEY_ENABLED, true),
      secondsPerCoin = prefs.getInt(KEY_SECONDS_PER_COIN, DEFAULT_SECONDS_PER_COIN),
      coinsPerBoostStep = prefs.getInt(KEY_COINS_PER_STEP, DEFAULT_COINS_PER_STEP),
      boostMinutesPerStep = prefs.getInt(KEY_BOOST_MINUTES_PER_STEP, DEFAULT_BOOST_MINUTES_PER_STEP),
      directLinkBoostMinutes =
        prefs.getInt(KEY_DIRECT_LINK_BOOST_MINUTES, DEFAULT_DIRECT_LINK_BOOST_MINUTES),
      maxBoostStepsPerPost = prefs.getInt(KEY_MAX_STEPS, DEFAULT_MAX_STEPS),
      promoCodeBonusCoins =
        prefs.getInt(KEY_PROMO_CODE_BONUS_COINS, DEFAULT_PROMO_CODE_BONUS_COINS),
      updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
    ).sanitized()

  fun saveLocal(next: CoinBoostControlConfig) {
    val safe = next.sanitized()
    _config.value = safe
    prefs
      .edit()
      .putBoolean(KEY_ENABLED, safe.enabled)
      .putInt(KEY_SECONDS_PER_COIN, safe.secondsPerCoin)
      .putInt(KEY_COINS_PER_STEP, safe.coinsPerBoostStep)
      .putInt(KEY_BOOST_MINUTES_PER_STEP, safe.boostMinutesPerStep)
      .putInt(KEY_DIRECT_LINK_BOOST_MINUTES, safe.directLinkBoostMinutes)
      .putInt(KEY_MAX_STEPS, safe.maxBoostStepsPerPost)
      .putInt(KEY_PROMO_CODE_BONUS_COINS, safe.promoCodeBonusCoins)
      .putLong(KEY_UPDATED_AT, safe.updatedAt)
      .apply()
  }

  companion object {
    const val MIN_SECONDS_PER_COIN = 10
    const val MAX_SECONDS_PER_COIN = 600
    const val DEFAULT_SECONDS_PER_COIN = 60

    const val MIN_COINS_PER_STEP = 1
    const val MAX_COINS_PER_STEP = 500
    const val DEFAULT_COINS_PER_STEP = 30

    const val MIN_BOOST_MINUTES_PER_STEP = 5
    const val MAX_BOOST_MINUTES_PER_STEP = 1440
    const val DEFAULT_BOOST_MINUTES_PER_STEP = 60

    const val MIN_DIRECT_LINK_BOOST_MINUTES = 5
    const val MAX_DIRECT_LINK_BOOST_MINUTES = 720
    const val DEFAULT_DIRECT_LINK_BOOST_MINUTES = 30

    const val MIN_MAX_STEPS = 1
    const val MAX_MAX_STEPS = 72
    const val DEFAULT_MAX_STEPS = 24

    const val MIN_PROMO_CODE_BONUS_COINS = 0
    const val MAX_PROMO_CODE_BONUS_COINS = 10000
    const val DEFAULT_PROMO_CODE_BONUS_COINS = 100

    private const val PREFS_NAME = "clipnest_admin_coin_boost_control"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SECONDS_PER_COIN = "seconds_per_coin"
    private const val KEY_COINS_PER_STEP = "coins_per_step"
    private const val KEY_BOOST_MINUTES_PER_STEP = "boost_minutes_per_step"
    private const val KEY_DIRECT_LINK_BOOST_MINUTES = "direct_link_boost_minutes"
    private const val KEY_MAX_STEPS = "max_steps"
    private const val KEY_PROMO_CODE_BONUS_COINS = "promo_code_bonus_coins"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
