package com.example.admin.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RewardClaimControlConfig(
  val minFollowersToJoin: Long = RewardClaimControlLocalCache.DEFAULT_MIN_FOLLOWERS_TO_JOIN,
  val editProfileTermsText: String = RewardClaimControlLocalCache.DEFAULT_TERMS_TEXT,
  val updatedAt: Long = 0L,
) {
  fun sanitized(): RewardClaimControlConfig =
    copy(
      minFollowersToJoin =
        minFollowersToJoin.coerceIn(
          RewardClaimControlLocalCache.MIN_FOLLOWERS_TO_JOIN,
          RewardClaimControlLocalCache.MAX_FOLLOWERS_TO_JOIN,
        ),
      editProfileTermsText =
        editProfileTermsText
          .replace("\r\n", "\n")
          .trim()
          .take(RewardClaimControlLocalCache.MAX_TERMS_LENGTH)
          .ifBlank { RewardClaimControlLocalCache.DEFAULT_TERMS_TEXT },
      updatedAt = updatedAt.coerceAtLeast(0L),
    )
}

class RewardClaimControlLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _config = MutableStateFlow(readPersisted())
  val config: StateFlow<RewardClaimControlConfig> = _config.asStateFlow()

  private fun readPersisted(): RewardClaimControlConfig =
    RewardClaimControlConfig(
      minFollowersToJoin =
        prefs.getLong(KEY_MIN_FOLLOWERS_TO_JOIN, DEFAULT_MIN_FOLLOWERS_TO_JOIN)
          .coerceIn(MIN_FOLLOWERS_TO_JOIN, MAX_FOLLOWERS_TO_JOIN),
      editProfileTermsText =
        prefs.getString(KEY_EDIT_PROFILE_TERMS, null)
          ?.takeIf { it.isNotBlank() }
          ?: DEFAULT_TERMS_TEXT,
      updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
    ).sanitized()

  fun saveLocal(next: RewardClaimControlConfig) {
    val safe = next.sanitized()
    _config.value = safe
    prefs
      .edit()
      .putLong(KEY_MIN_FOLLOWERS_TO_JOIN, safe.minFollowersToJoin)
      .putString(KEY_EDIT_PROFILE_TERMS, safe.editProfileTermsText)
      .putLong(KEY_UPDATED_AT, safe.updatedAt)
      .apply()
  }

  companion object {
    const val MIN_FOLLOWERS_TO_JOIN = 0L
    const val MAX_FOLLOWERS_TO_JOIN = 100_000_000L
    const val DEFAULT_MIN_FOLLOWERS_TO_JOIN = 1_000L
    const val MAX_TERMS_LENGTH = 4_000

    const val DEFAULT_TERMS_TEXT =
      "On ClipNest, you can earn rewards through daily activity — watching videos, uploading videos, and spending time in the app. " +
        "ClipNest does not offer monthly or yearly rewards. " +
        "Reward groups are assigned based on your activity, video views, uploads, and time spent on ClipNest, and rewards are distributed per group. " +
        "Smaller creators receive smaller rewards and larger creators receive larger rewards. " +
        "The same rule applies to promoters — smaller promoters receive smaller rewards and larger promoters receive larger rewards."

    private const val PREFS_NAME = "clipnest_admin_reward_claim_control"
    private const val KEY_MIN_FOLLOWERS_TO_JOIN = "min_followers_to_join"
    private const val KEY_EDIT_PROFILE_TERMS = "edit_profile_terms_text"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
