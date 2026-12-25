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

  /**
   * Resolves a user's stored `photoUrl` into either a bundled `@DrawableRes Int` (for presets
   * and blocked/blank inputs) or an HTTPS image URL (for signed-in Google account avatars).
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

  @DrawableRes
  fun resolveCoverDrawable(coverUrl: String?): Int {
    val trimmed = coverUrl?.trim().orEmpty()
    return presetCovers.firstOrNull { it.key == trimmed }?.drawableRes ?: R.drawable.img_profile_cover
  }

  /**
   * Strictly enforces that user profile avatar updates only come from built-in presets
   * or existing valid HTTPS URLs (never device gallery `content://` or `file://` URIs).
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
    if ((trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)) &&
      trimmed == fallback?.trim()
    ) {
      return trimmed.take(500)
    }
    return fallback?.takeIf { !isBlockedLocalGalleryUri(it) }?.take(500) ?: AVATAR_DEFAULT_KEY
  }

  /**
   * Strictly enforces that cover banner updates only save built-in ClipNest preset covers.
   */
  fun sanitizePresetCoverUrl(
    candidate: String?,
    fallback: String? = COVER_DEFAULT_KEY,
  ): String {
    val trimmed = candidate?.trim().orEmpty()
    if (isPresetCoverKey(trimmed)) return trimmed
    val cleanFallback = fallback?.trim().orEmpty()
    return if (isPresetCoverKey(cleanFallback)) cleanFallback else COVER_DEFAULT_KEY
  }
}
