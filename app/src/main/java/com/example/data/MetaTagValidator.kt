package com.example.data

import java.util.Locale
import kotlin.math.abs

object MetaTagValidator {
  private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,30}$")
  private val SINGLE_META_TAG_REGEX = Regex("""^\s*<meta\s+[^<>]+/?>\s*$""", RegexOption.IGNORE_CASE)
  private val ATTR_REGEX = Regex("""([a-zA-Z][a-zA-Z0-9_-]*)\s*=\s*(?:"([^"<>]*)"|'([^'<>]*)')""")
  private val DANGEROUS_META_PATTERN =
    Regex(
      """<\s*script|</\s*script|javascript:|vbscript:|data:|\bon[a-z]+\s*=|<\s*iframe|<\s*object|<\s*embed|<\s*svg|srcdoc\s*=""",
      RegexOption.IGNORE_CASE,
    )
  private val ALLOWED_META_ATTRIBUTES =
    setOf("name", "property", "http-equiv", "content", "charset")

  const val MAX_META_TAG_LENGTH = 512

  fun isValidUsername(username: String): Boolean = USERNAME_REGEX.matches(username)

  fun buildUsernameCandidate(
    displayName: String,
    userId: String,
    attempt: Int = 0,
  ): String {
    val cleanBase =
      displayName
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(14)
        .ifBlank { "user" }
    val hashNum = (abs(userId.hashCode()) % 9000) + 1000
    val raw =
      if (attempt <= 0) {
        "${cleanBase}_$hashNum"
      } else {
        "${cleanBase}_${hashNum}_$attempt"
      }
    val sanitized = raw.lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "").take(30)
    return if (sanitized.length >= 3) sanitized else "user_$hashNum"
  }

  fun buildPublicProfileUrl(baseUrl: String, username: String): String {
    val cleanBase = baseUrl.trim().trimEnd('/')
    val cleanHandle = username.trim().lowercase(Locale.US)
    return if (cleanHandle.isBlank()) cleanBase else "$cleanBase/u/$cleanHandle"
  }

  fun validateMetaTag(
    rawInput: String,
    networkLabel: String,
  ): Result<String> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return Result.success("")
    }
    if (trimmed.length > MAX_META_TAG_LENGTH) {
      return Result.failure(
        IllegalArgumentException("$networkLabel meta tag must be 512 characters or fewer.")
      )
    }
    if (DANGEROUS_META_PATTERN.containsMatchIn(trimmed)) {
      return Result.failure(
        IllegalArgumentException(
          "$networkLabel: Scripts, event handlers, or unsafe URLs are not allowed. Paste only the <meta ...> tag."
        )
      )
    }
    if (!SINGLE_META_TAG_REGEX.matches(trimmed)) {
      return Result.failure(
        IllegalArgumentException(
          "$networkLabel: Must be a single valid <meta name=\"...\" content=\"...\"> HTML tag."
        )
      )
    }
    val inner =
      trimmed
        .replace(Regex("""^\s*<meta\s+""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""/?>$"""), "")
        .trim()
    val parsedAttrs = mutableMapOf<String, String>()
    var consumedLength = 0
    for (match in ATTR_REGEX.findAll(inner)) {
      val attrName = match.groupValues[1].lowercase(Locale.US)
      val attrValue =
        (match.groupValues[2].ifEmpty { match.groupValues[3] }).trim()
      if (attrName !in ALLOWED_META_ATTRIBUTES) {
        return Result.failure(
          IllegalArgumentException(
            "$networkLabel: Unsupported attribute '$attrName'. Only name/content attributes are allowed."
          )
        )
      }
      if (DANGEROUS_META_PATTERN.containsMatchIn(attrValue)) {
        return Result.failure(
          IllegalArgumentException("$networkLabel: Unsafe code detected inside meta tag attribute.")
        )
      }
      parsedAttrs[attrName] = attrValue
      consumedLength += match.value.length
    }

    val strippedLeftover = ATTR_REGEX.replace(inner, "").trim()
    if (strippedLeftover.isNotEmpty() || consumedLength == 0) {
      return Result.failure(
        IllegalArgumentException(
          "$networkLabel: Invalid meta tag syntax. Example: <meta name=\"monetag\" content=\"your_code\">"
        )
      )
    }

    val keyAttr = parsedAttrs["name"] ?: parsedAttrs["property"] ?: parsedAttrs["http-equiv"]
    val contentAttr = parsedAttrs["content"]
    if (keyAttr.isNullOrBlank() || contentAttr.isNullOrBlank()) {
      return Result.failure(
        IllegalArgumentException(
          "$networkLabel: Meta tag must include non-empty name and content attributes."
        )
      )
    }

    return Result.success(trimmed)
  }
}
