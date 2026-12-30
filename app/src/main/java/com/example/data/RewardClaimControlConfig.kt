package com.example.data

data class RewardClaimControlConfig(
  val minFollowersToJoin: Long = DEFAULT_MIN_FOLLOWERS_TO_JOIN,
  val editProfileTermsText: String = ProfileOnboardingDefaults.TERMS_TEXT_BN,
  val updatedAt: Long = 0L,
) {
  fun effectiveTermsText(): String =
    editProfileTermsText.trim().ifBlank { ProfileOnboardingDefaults.TERMS_TEXT_BN }

  fun sanitized(): RewardClaimControlConfig =
    copy(
      minFollowersToJoin = minFollowersToJoin.coerceIn(0L, MAX_MIN_FOLLOWERS_TO_JOIN),
      editProfileTermsText =
        editProfileTermsText
          .replace("\r\n", "\n")
          .trim()
          .take(MAX_TERMS_LENGTH)
          .ifBlank { ProfileOnboardingDefaults.TERMS_TEXT_BN },
      updatedAt = updatedAt.coerceAtLeast(0L),
    )

  companion object {
    const val DEFAULT_MIN_FOLLOWERS_TO_JOIN = 1_000L
    const val MAX_MIN_FOLLOWERS_TO_JOIN = 100_000_000L
    const val MAX_TERMS_LENGTH = 4_000
  }
}
