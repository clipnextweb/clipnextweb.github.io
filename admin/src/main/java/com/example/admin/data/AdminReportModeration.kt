package com.example.admin.data

data class AdminReportedVideoItem(
  val reportId: String,
  val postId: String,
  val postAuthorId: String,
  val postAuthorName: String,
  val postAuthorUsername: String,
  val youtubeUrl: String,
  val youtubeVideoId: String,
  val caption: String,
  val postType: String,
  val hasUserAd: Boolean,
  val reporterId: String,
  val reporterName: String,
  val issueType: String,
  val reporterReason: String,
  val createdAtMs: Long,
) {
  fun resolvedDisplayLink(): String =
    youtubeUrl.trim().ifBlank {
      if (youtubeVideoId.isNotBlank()) "https://youtu.be/$youtubeVideoId" else postId
    }

  fun resolvedUserIdentifier(): String =
    postAuthorId.trim().ifBlank { postAuthorUsername.trim() }
}

data class AdminModerationTarget(
  val postId: String = "",
  val youtubeUrl: String = "",
  val targetUserId: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val deleteVideo: Boolean = false,
  val deleteUserId: Boolean = false,
  val deleteUserAd: Boolean = false,
)

data class AdminModerationHistoryItem(
  val id: String,
  val category: String,
  val postId: String = "",
  val youtubeUrl: String = "",
  val youtubeVideoId: String = "",
  val targetUserId: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val createdAtMs: Long = 0L,
)

data class AdminModerationActionState(
  val deletedVideos: List<AdminModerationHistoryItem> = emptyList(),
  val deletedUsers: List<AdminModerationHistoryItem> = emptyList(),
  val deletedUserAds: List<AdminModerationHistoryItem> = emptyList(),
) {
  val totalCount: Int
    get() = deletedVideos.size + deletedUsers.size + deletedUserAds.size

  fun allSortedDesc(): List<AdminModerationHistoryItem> =
    (deletedVideos + deletedUsers + deletedUserAds).sortedByDescending { it.createdAtMs }
}

object AdminModerationValidator {
  private val youtubeIdRegex = Regex("^[a-zA-Z0-9_-]{6,20}$")
  private val youtubeUrlPatterns =
    listOf(
      Regex("""(?:(?:m|www|music)\.)?youtube(?:-nocookie)?\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/|live/|v/)([a-zA-Z0-9_-]{6,20})"""),
      Regex("""youtu\.be/([a-zA-Z0-9_-]{6,20})"""),
    )
  private val profileUrlRegex = Regex("""/u/([a-z0-9_]{3,30})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
  private val usernameOnlyRegex = Regex("""^@?([a-z0-9_]{3,30})$""")

  fun extractYouTubeVideoId(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    if (youtubeIdRegex.matches(trimmed)) return trimmed
    for (pattern in youtubeUrlPatterns) {
      val id = pattern.find(trimmed)?.groupValues?.getOrNull(1).orEmpty()
      if (id.isNotBlank() && youtubeIdRegex.matches(id)) return id
    }
    return ""
  }

  fun parseUserInput(rawInput: String): Pair<String, String> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return "" to ""
    val urlMatch = profileUrlRegex.find(trimmed)
    if (urlMatch != null) {
      return "" to urlMatch.groupValues[1].lowercase()
    }
    if (trimmed.startsWith("@")) {
      return "" to trimmed.removePrefix("@").lowercase()
    }
    if (usernameOnlyRegex.matches(trimmed) && trimmed.contains("_")) {
      return "" to trimmed.lowercase()
    }
    return trimmed to ""
  }

  fun sanitizeFirebaseKey(raw: String): String {
    val clean = raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)
    return clean.ifBlank { "item_${System.currentTimeMillis()}" }
  }

  fun validate(target: AdminModerationTarget): String? {
    if (!target.deleteVideo && !target.deleteUserId && !target.deleteUserAd) {
      return "ভিডিও ডিলিট, আইডি ডিলিট অথবা এড ডিলিট বক্স সিলেক্ট করুন।"
    }
    if (target.reason.trim().length < 2) {
      return "কি কারণে ডিলিট করা হবে তা কারণ বক্সে লিখুন।"
    }
    val hasVideoTarget =
      target.postId.isNotBlank() ||
        target.youtubeUrl.isNotBlank() ||
        extractYouTubeVideoId(target.youtubeUrl).isNotBlank()
    val hasUserTarget = target.targetUserId.isNotBlank() || target.targetUsername.isNotBlank()

    if (target.deleteVideo && !hasVideoTarget) {
      return "ভিডিও ডিলিট করতে ভিডিও লিংক বা রিপোর্ট করা ভিডিও দিন।"
    }
    if (target.deleteUserId && !hasUserTarget) {
      return "ইউজার আইডি ডিলিট করতে ইউজার আইডি বা @username দিন।"
    }
    if (target.deleteUserAd && !hasVideoTarget && !hasUserTarget) {
      return "ইউজার এড ডিলিট করতে ভিডিও লিংক অথবা ইউজার আইডি দিন।"
    }
    return null
  }
}
