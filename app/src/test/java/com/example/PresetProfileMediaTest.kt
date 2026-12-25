package com.example

import com.example.data.PresetProfileMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetProfileMediaTest {

  @Test
  fun resolveAvatarModel_mapsKnownPresetsToBundledDrawables() {
    assertEquals(
      R.drawable.img_default_avatar,
      PresetProfileMedia.resolveAvatarModel(PresetProfileMedia.AVATAR_DEFAULT_KEY),
    )
    assertEquals(
      R.drawable.img_avatar_creator_neon,
      PresetProfileMedia.resolveAvatarModel(PresetProfileMedia.AVATAR_NEON_KEY),
    )
    assertEquals(
      R.drawable.img_avatar_cinema_bot,
      PresetProfileMedia.resolveAvatarModel(PresetProfileMedia.AVATAR_CINEMA_KEY),
    )
    assertEquals(
      R.drawable.img_avatar_aurora_wave,
      PresetProfileMedia.resolveAvatarModel(PresetProfileMedia.AVATAR_AURORA_KEY),
    )
  }

  @Test
  fun resolveAvatarModel_blocksLocalGalleryAndFileUris() {
    assertEquals(
      R.drawable.img_default_avatar,
      PresetProfileMedia.resolveAvatarModel("content://media/external/images/media/42"),
    )
    assertEquals(
      R.drawable.img_default_avatar,
      PresetProfileMedia.resolveAvatarModel("file:///storage/emulated/0/DCIM/photo.jpg"),
    )
    assertEquals(
      R.drawable.img_default_avatar,
      PresetProfileMedia.resolveAvatarModel("/sdcard/Pictures/avatar.png"),
    )
    assertTrue(PresetProfileMedia.isBlockedLocalGalleryUri("content://com.android.providers.media/1"))
    assertFalse(PresetProfileMedia.isBlockedLocalGalleryUri(PresetProfileMedia.AVATAR_NEON_KEY))
  }

  @Test
  fun sanitizePresetPhotoUrl_rejectsGalleryAndArbitraryUrls() {
    val googleUrl = "https://lh3.googleusercontent.com/a/avatar123"
    assertEquals(
      PresetProfileMedia.AVATAR_CINEMA_KEY,
      PresetProfileMedia.sanitizePresetPhotoUrl(PresetProfileMedia.AVATAR_CINEMA_KEY, googleUrl),
    )
    assertEquals(
      googleUrl,
      PresetProfileMedia.sanitizePresetPhotoUrl("content://media/external/images/media/1", googleUrl),
    )
    assertEquals(
      PresetProfileMedia.AVATAR_DEFAULT_KEY,
      PresetProfileMedia.sanitizePresetPhotoUrl("file:///sdcard/photo.jpg", null),
    )
    assertEquals(
      googleUrl,
      PresetProfileMedia.sanitizePresetPhotoUrl("https://evil.example.com/upload.png", googleUrl),
    )
  }

  @Test
  fun resolveAndSanitizeCover_alwaysUsesBuiltInPresetCovers() {
    assertEquals(
      R.drawable.img_profile_cover,
      PresetProfileMedia.resolveCoverDrawable(null),
    )
    assertEquals(
      R.drawable.img_cover_studio_waves,
      PresetProfileMedia.resolveCoverDrawable(PresetProfileMedia.COVER_WAVES_KEY),
    )
    assertEquals(
      R.drawable.img_cover_aurora_peaks,
      PresetProfileMedia.resolveCoverDrawable(PresetProfileMedia.COVER_AURORA_KEY),
    )
    assertEquals(
      PresetProfileMedia.COVER_DEFAULT_KEY,
      PresetProfileMedia.sanitizePresetCoverUrl("content://media/external/images/99"),
    )
  }
}
