package com.example.admin.data

import android.content.Context
import java.net.URI
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class DirectLinkAdItem(
  val id: String = "dl_${UUID.randomUUID().toString().take(8)}",
  val title: String = "",
  val url: String = "",
  val enabled: Boolean = true,
  val createdAtMs: Long = System.currentTimeMillis(),
)

object AdminDirectLinkValidator {
  private const val MAX_URL_LENGTH = 500
  private const val MAX_TITLE_LENGTH = 80
  private val unsafeSchemeRegex =
    Regex("""^\s*(javascript|vbscript|data|file|intent|content):""", RegexOption.IGNORE_CASE)

  fun isValidDirectLinkUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.length < 10 || trimmed.length > MAX_URL_LENGTH) return false
    if (unsafeSchemeRegex.containsMatchIn(trimmed)) return false
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
      !trimmed.startsWith("http://", ignoreCase = true)
    ) {
      return false
    }
    return runCatching {
      val uri = URI(trimmed)
      val scheme = uri.scheme?.lowercase().orEmpty()
      val host = uri.host.orEmpty()
      (scheme == "https" || scheme == "http") && host.contains('.') && host.length >= 4
    }.getOrDefault(false)
  }

  fun sanitize(items: List<DirectLinkAdItem>): List<DirectLinkAdItem> =
    items.mapIndexedNotNull { idx, raw ->
      val cleanUrl = raw.url.trim().take(MAX_URL_LENGTH)
      if (!isValidDirectLinkUrl(cleanUrl)) return@mapIndexedNotNull null
      raw.copy(
        id = raw.id.trim().ifBlank { "dl_${idx + 1}" },
        title = raw.title.trim().take(MAX_TITLE_LENGTH).ifBlank { "Direct Link #${idx + 1}" },
        url = cleanUrl,
        enabled = raw.enabled,
        createdAtMs = raw.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
      )
    }
}

class DirectLinkLocalCache(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _items = MutableStateFlow(readPersisted())
  val items: StateFlow<List<DirectLinkAdItem>> = _items.asStateFlow()

  private fun readPersisted(): List<DirectLinkAdItem> {
    val raw = prefs.getString(KEY_ITEMS_JSON, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.getJSONObject(i)
          val url = obj.optString("url").trim()
          if (!AdminDirectLinkValidator.isValidDirectLinkUrl(url)) continue
          add(
            DirectLinkAdItem(
              id = obj.optString("id").ifBlank { "dl_${i + 1}" },
              title = obj.optString("title").ifBlank { "Direct Link #${i + 1}" },
              url = url,
              enabled = obj.optBoolean("enabled", true),
              createdAtMs = obj.optLong("createdAtMs", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveLocal(list: List<DirectLinkAdItem>) {
    val clean = AdminDirectLinkValidator.sanitize(list)
    _items.value = clean
    val array = JSONArray()
    clean.forEach { item ->
      array.put(
        JSONObject().apply {
          put("id", item.id)
          put("title", item.title)
          put("url", item.url)
          put("enabled", item.enabled)
          put("createdAtMs", item.createdAtMs)
        }
      )
    }
    prefs.edit().putString(KEY_ITEMS_JSON, array.toString()).apply()
  }

  private companion object {
    const val PREFS_NAME = "clipnest_admin_direct_links"
    const val KEY_ITEMS_JSON = "direct_links_json"
  }
}
