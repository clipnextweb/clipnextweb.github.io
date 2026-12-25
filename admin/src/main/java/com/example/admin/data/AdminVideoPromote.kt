package com.example.admin.data

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class PromotedVideoItem(
  val id: String = "promo_${UUID.randomUUID().toString().take(8)}",
  val videoLink: String = "",
  val youtubeVideoId: String = "",
  val postId: String = "",
  val createdAtMs: Long = System.currentTimeMillis(),
)

object AdminVideoPromoteValidator {
  private val postIdParamRegex = Regex("""[?&]postId=([a-zA-Z0-9_-]{3,80})""")
  private val postPathRegex = Regex("""/post/([a-zA-Z0-9_-]{3,80})(?:[/?#]|$)""")
  private val urlSchemeRegex = Regex("""^https?://.+""", RegexOption.IGNORE_CASE)

  fun extractYouTubeVideoId(input: String): String =
    AdminModerationValidator.extractYouTubeVideoId(input)

  fun extractPostId(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return ""
    postIdParamRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    postPathRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    return ""
  }

  fun isValidVideoLink(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return false
    return extractYouTubeVideoId(trimmed).isNotBlank() ||
      extractPostId(trimmed).isNotBlank() ||
      urlSchemeRegex.matches(trimmed)
  }

  fun sanitize(items: List<PromotedVideoItem>): List<PromotedVideoItem> =
    items.mapNotNull { raw ->
      val cleanLink = raw.videoLink.trim().take(400)
      if (cleanLink.isBlank()) return@mapNotNull null
      val resolvedYoutubeId =
        extractYouTubeVideoId(cleanLink).ifBlank { raw.youtubeVideoId.trim() }
      val resolvedPostId =
        extractPostId(cleanLink).ifBlank { raw.postId.trim() }
      raw.copy(
        id = raw.id.trim().ifBlank { "promo_${UUID.randomUUID().toString().take(8)}" },
        videoLink = cleanLink,
        youtubeVideoId = resolvedYoutubeId,
        postId = resolvedPostId,
        createdAtMs = raw.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
      )
    }
}

class VideoPromoteLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _items = MutableStateFlow(readPersisted())
  val items: StateFlow<List<PromotedVideoItem>> = _items.asStateFlow()

  private fun readPersisted(): List<PromotedVideoItem> {
    val raw = prefs.getString(KEY_ITEMS_JSON, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val link = obj.optString("videoLink").trim()
          if (link.isBlank()) continue
          add(
            PromotedVideoItem(
              id = obj.optString("id").ifBlank { "promo_${i + 1}" },
              videoLink = link,
              youtubeVideoId = obj.optString("youtubeVideoId"),
              postId = obj.optString("postId"),
              createdAtMs = obj.optLong("createdAtMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveLocal(list: List<PromotedVideoItem>) {
    val clean = AdminVideoPromoteValidator.sanitize(list)
    _items.value = clean
    val array = JSONArray()
    clean.forEach { item ->
      array.put(
        JSONObject().apply {
          put("id", item.id)
          put("videoLink", item.videoLink)
          put("youtubeVideoId", item.youtubeVideoId)
          put("postId", item.postId)
          put("createdAtMs", item.createdAtMs)
        }
      )
    }
    prefs.edit().putString(KEY_ITEMS_JSON, array.toString()).apply()
  }

  private companion object {
    const val PREFS_NAME = "clipnest_admin_video_promote"
    const val KEY_ITEMS_JSON = "promoted_videos_json"
  }
}
