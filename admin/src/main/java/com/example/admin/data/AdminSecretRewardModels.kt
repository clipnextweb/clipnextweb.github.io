package com.example.admin.data

data class AdminSecretRewardEntry(
  val targetKey: String = "",
  val targetUserId: String = "",
  val videoLink: String = "",
  val rewardValue: String = "",
  val message: String = "",
  val updatedAtMs: Long = 0L,
) {
  fun sanitized(): AdminSecretRewardEntry {
    val cleanId = SecretRewardValidator.normalizeTargetId(targetUserId)
    val cleanKey =
      targetKey.trim().ifBlank { SecretRewardValidator.sanitizeFirebaseKey(cleanId) }
    return copy(
      targetKey = SecretRewardValidator.sanitizeFirebaseKey(cleanKey),
      targetUserId = cleanId.take(MAX_USER_ID_LEN),
      videoLink = videoLink.trim().take(MAX_REWARD_VALUE_LEN),
      rewardValue = rewardValue.trim().take(MAX_REWARD_VALUE_LEN),
      message = message.replace("\r\n", "\n").trim().take(MAX_MESSAGE_LEN),
      updatedAtMs = updatedAtMs.coerceAtLeast(0L),
    )
  }

  fun isValid(): Boolean = targetUserId.isNotBlank() && rewardValue.isNotBlank()

  companion object {
    const val MAX_USER_ID_LEN = 120
    const val MAX_REWARD_VALUE_LEN = 500
    const val MAX_MESSAGE_LEN = 1_000
  }
}

object SecretRewardValidator {
  fun normalizeTargetId(raw: String): String = raw.trim().removePrefix("@").trim()

  fun sanitizeFirebaseKey(raw: String): String {
    val clean = normalizeTargetId(raw)
    if (clean.isBlank()) return ""
    return clean.replace(Regex("[.#\\$\\[\\]/\\s]+"), "_").take(120)
  }

  fun isSafeHttpUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
      trimmed.startsWith("http://", ignoreCase = true)
  }
}
