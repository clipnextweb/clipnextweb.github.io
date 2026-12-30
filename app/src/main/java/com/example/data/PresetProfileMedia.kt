package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

data class PresetAvatarOption(
  val key: String,
  val label: String,
  @DrawableRes val drawableRes: Int,
)

data class PresetCoverOption(
  val key: String,
  val label: String,
  @DrawableRes val drawableRes: Int,
)

object PresetProfileMedia {
  const val AVATAR_DEFAULT_KEY = "preset://avatar_default"
  const val AVATAR_NEON_KEY = "preset://avatar_neon"
  const val AVATAR_CINEMA_KEY = "preset://avatar_cinema"
  const val AVATAR_AURORA_KEY = "preset://avatar_aurora"

  const val COVER_DEFAULT_KEY = "preset://cover_default"
  const val COVER_WAVES_KEY = "preset://cover_waves"
  const val COVER_AURORA_KEY = "preset://cover_aurora"

  val presetAvatars: List<PresetAvatarOption> =
    listOf(
      PresetAvatarOption(
        key = AVATAR_DEFAULT_KEY,
        label = "Studio",
        drawableRes = R.drawable.img_default_avatar,
      ),
      PresetAvatarOption(
        key = AVATAR_NEON_KEY,
        label = "Neon Creator",
        drawableRes = R.drawable.img_avatar_creator_neon,
      ),
      PresetAvatarOption(
        key = AVATAR_CINEMA_KEY,
        label = "Cinema Bot",
        drawableRes = R.drawable.img_avatar_cinema_bot,
      ),
      PresetAvatarOption(
        key = AVATAR_AURORA_KEY,
        label = "Aurora Wave",
        drawableRes = R.drawable.img_avatar_aurora_wave,
      ),
    )

  val presetCovers: List<PresetCoverOption> =
    listOf(
      PresetCoverOption(
        key = COVER_DEFAULT_KEY,
        label = "Classic Blue",
        drawableRes = R.drawable.img_profile_cover,
      ),
      PresetCoverOption(
        key = COVER_WAVES_KEY,
        label = "Studio Waves",
        drawableRes = R.drawable.img_cover_studio_waves,
      ),
      PresetCoverOption(
        key = COVER_AURORA_KEY,
        label = "Aurora Peaks",
        drawableRes = R.drawable.img_cover_aurora_peaks,
      ),
    )

  private val avatarKeySet: Set<String> = presetAvatars.map { it.key }.toSet()
  private val coverKeySet: Set<String> = presetCovers.map { it.key }.toSet()

  fun isPresetAvatarKey(raw: String?): Boolean = raw?.trim() in avatarKeySet

  fun isPresetCoverKey(raw: String?): Boolean = raw?.trim() in coverKeySet

  fun isBlockedLocalGalleryUri(raw: String?): Boolean {
    val normalized = raw?.trim()?.lowercase().orEmpty()
    if (normalized.isEmpty()) return false
    return normalized.startsWith("content://") ||
      normalized.startsWith("file://") ||
      normalized.startsWith("data:") ||
      normalized.startsWith("/storage/") ||
      normalized.startsWith("/sdcard/")
  }

  fun isValidCustomImageUrl(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.length > 500) return false
    if (isBlockedLocalGalleryUri(trimmed)) return false
    if (trimmed.any { it.isWhitespace() || it == '<' || it == '>' || it == '"' || it == '\'' }) return false
    if (!trimmed.startsWith("https://", ignoreCase = true)) return false
    val afterScheme = trimmed.substring(8)
    val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
    return host.contains('.') && host.length >= 4 && !host.startsWith('.') && !host.endsWith('.')
  }

  /**
   * Resolves a user's stored `photoUrl` into either a bundled `@DrawableRes Int` (for presets
   * and blocked/blank inputs) or an HTTPS image URL (for custom URLs & Google avatars).
   */
  fun resolveAvatarModel(photoUrl: String?): Any {
    val trimmed = photoUrl?.trim().orEmpty()
    if (trimmed.isEmpty() || isBlockedLocalGalleryUri(trimmed)) {
      return R.drawable.img_default_avatar
    }
    val preset = presetAvatars.firstOrNull { it.key == trimmed }
    if (preset != null) {
      return preset.drawableRes
    }
    if (trimmed.startsWith("https://", ignoreCase = true) ||
      trimmed.startsWith("http://", ignoreCase = true)
    ) {
      return trimmed
    }
    return R.drawable.img_default_avatar
  }

  /**
   * Resolves a user's stored `coverUrl` into either a bundled `@DrawableRes Int` (for presets
   * and blank/invalid inputs) or a valid custom HTTPS image URL.
   */
  fun resolveCoverModel(coverUrl: String?): Any {
    val trimmed = coverUrl?.trim().orEmpty()
    if (trimmed.isEmpty() || isBlockedLocalGalleryUri(trimmed)) {
      return R.drawable.img_profile_cover
    }
    val preset = presetCovers.firstOrNull { it.key == trimmed }
    if (preset != null) return preset.drawableRes
    if (isValidCustomImageUrl(trimmed)) return trimmed
    return R.drawable.img_profile_cover
  }

  @DrawableRes
  fun resolveCoverDrawable(coverUrl: String?): Int {
    val trimmed = coverUrl?.trim().orEmpty()
    return presetCovers.firstOrNull { it.key == trimmed }?.drawableRes ?: R.drawable.img_profile_cover
  }

  /**
   * Allows built-in presets or valid direct HTTPS image links (never local `content://` or `file://` URIs).
   */
  fun sanitizePresetPhotoUrl(
    candidate: String?,
    fallback: String? = null,
  ): String? {
    val trimmed = candidate?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return fallback?.takeIf { !isBlockedLocalGalleryUri(it) }?.take(500)
    }
    if (isBlockedLocalGalleryUri(trimmed)) {
      return fallback?.takeIf { !isBlockedLocalGalleryUri(it) }?.take(500) ?: AVATAR_DEFAULT_KEY
    }
    if (isPresetAvatarKey(trimmed)) {
      return trimmed
    }
    if (isValidCustomImageUrl(trimmed)) {
      return trimmed
    }
    if (trimmed.startsWith("http://", ignoreCase = true) && trimmed == fallback?.trim()) {
      return trimmed.take(500)
    }
    return fallback?.takeIf { !isBlockedLocalGalleryUri(it) }?.take(500) ?: AVATAR_DEFAULT_KEY
  }

  /**
   * Allows built-in ClipNest preset covers or valid direct HTTPS image links.
   */
  fun sanitizePresetCoverUrl(
    candidate: String?,
    fallback: String? = COVER_DEFAULT_KEY,
  ): String {
    val trimmed = candidate?.trim().orEmpty()
    if (isPresetCoverKey(trimmed)) return trimmed
    if (isValidCustomImageUrl(trimmed)) return trimmed
    val cleanFallback = fallback?.trim().orEmpty()
    if (isPresetCoverKey(cleanFallback) || isValidCustomImageUrl(cleanFallback)) return cleanFallback
    return COVER_DEFAULT_KEY
  }
}

/**
 * Tracks independent 30-day (1-month) cooldown locks for Profile Photo and Cover Photo changes.
 */
class ProfileMediaLockStore(context: android.content.Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)

  private fun photoKey(userId: String): String =
    "photo_updated_${userId.trim().ifBlank { "guest" }}"

  private fun coverKey(userId: String): String =
    "cover_updated_${userId.trim().ifBlank { "guest" }}"

  fun getPhotoUpdatedAtMs(userId: String): Long = prefs.getLong(photoKey(userId), 0L)

  fun getCoverUpdatedAtMs(userId: String): Long = prefs.getLong(coverKey(userId), 0L)

  fun getPhotoLockedUntilMs(userId: String): Long {
    val updated = getPhotoUpdatedAtMs(userId)
    return if (updated > 0L) updated + COOLDOWN_MS else 0L
  }

  fun getCoverLockedUntilMs(userId: String): Long {
    val updated = getCoverUpdatedAtMs(userId)
    return if (updated > 0L) updated + COOLDOWN_MS else 0L
  }

  fun isPhotoLocked(userId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
    nowMs < getPhotoLockedUntilMs(userId)

  fun isCoverLocked(userId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
    nowMs < getCoverLockedUntilMs(userId)

  fun markPhotoChanged(userId: String, nowMs: Long = System.currentTimeMillis()) {
    prefs.edit().putLong(photoKey(userId), nowMs).apply()
  }

  fun markCoverChanged(userId: String, nowMs: Long = System.currentTimeMillis()) {
    prefs.edit().putLong(coverKey(userId), nowMs).apply()
  }

  fun formatRemainingLock(lockedUntilMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val remainingMs = (lockedUntilMs - nowMs).coerceAtLeast(0L)
    if (remainingMs <= 0L) return ""
    val days = (remainingMs + DAY_MS - 1L) / DAY_MS
    val unlockDate =
      java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US)
        .format(java.util.Date(lockedUntilMs))
    return if (days <= 1L) {
      "Locked • Change again in 1 day ($unlockDate)"
    } else {
      "Locked • Change again in $days days ($unlockDate)"
    }
  }

  companion object {
    private const val PREFS_NAME = "clipnest_profile_media_lock"
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val COOLDOWN_MS = 30L * DAY_MS
  }
}
