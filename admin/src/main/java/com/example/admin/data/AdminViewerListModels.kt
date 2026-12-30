package com.example.admin.data

data class AdminViewerVideoItem(
  val postId: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val authorUsername: String = "",
  val caption: String = "",
  val youtubeUrl: String = "",
  val youtubeVideoId: String = "",
  val viewCount: Long = 0L,
  val createdAtMs: Long = 0L,
) {
  fun bestUploaderId(): String =
    authorId.trim().ifBlank { authorUsername.trim().removePrefix("@") }

  fun bestLink(): String =
    youtubeUrl.trim().ifBlank {
      if (youtubeVideoId.isNotBlank()) "https://youtu.be/${youtubeVideoId.trim()}" else ""
    }
}

object ViewerVideoMatcher {
  fun findByVideoLink(
    videos: List<AdminViewerVideoItem>,
    rawLink: String,
  ): AdminViewerVideoItem? {
    val clean = rawLink.trim()
    if (clean.isBlank() || videos.isEmpty()) return null
    val normLink = normalizeUrl(clean)
    val extractedId = AdminModerationValidator.extractYouTubeVideoId(clean)

    val byId =
      if (extractedId.isNotBlank()) {
        videos
          .filter { v ->
            val vId =
              v.youtubeVideoId.trim().ifBlank {
                AdminModerationValidator.extractYouTubeVideoId(v.youtubeUrl)
              }
            vId.equals(extractedId, ignoreCase = false)
          }
          .maxByOrNull { it.viewCount }
      } else null
    if (byId != null) return byId

    return videos
      .filter { v ->
        val vUrl = normalizeUrl(v.bestLink())
        vUrl.isNotBlank() && (vUrl == normLink || v.youtubeUrl.trim().equals(clean, ignoreCase = true))
      }
      .maxByOrNull { it.viewCount }
  }

  private fun normalizeUrl(raw: String): String =
    raw.trim()
      .removeSuffix("/")
      .lowercase()
}
