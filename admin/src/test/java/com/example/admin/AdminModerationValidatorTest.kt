package com.example.admin

import com.example.admin.data.AdminModerationTarget
import com.example.admin.data.AdminModerationValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AdminModerationValidatorTest {
  @Test
  fun extractYouTubeVideoId_handlesShortsWatchAndShareLinks() {
    assertEquals(
      "dQw4w9WgXcQ",
      AdminModerationValidator.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
    )
    assertEquals(
      "abcDEF12345",
      AdminModerationValidator.extractYouTubeVideoId("https://youtube.com/shorts/abcDEF12345?feature=share"),
    )
    assertEquals(
      "xyz78901234",
      AdminModerationValidator.extractYouTubeVideoId("https://youtu.be/xyz78901234"),
    )
  }

  @Test
  fun parseUserInput_extractsUidAndHandleCorrectly() {
    assertEquals("" to "creator_one", AdminModerationValidator.parseUserInput("@Creator_One"))
    assertEquals(
      "" to "rahim_clips",
      AdminModerationValidator.parseUserInput("https://clipnest.web.app/u/rahim_clips"),
    )
    assertEquals("uid_Abc123XYZ" to "", AdminModerationValidator.parseUserInput("uid_Abc123XYZ"))
  }

  @Test
  fun validate_requiresReasonAndMatchingTargetsForSelectedBoxes() {
    val missingBox =
      AdminModerationValidator.validate(
        AdminModerationTarget(youtubeUrl = "https://youtu.be/abcDEF12345", reason = "Policy violation"),
      )
    assertNotNull(missingBox)

    val missingReason =
      AdminModerationValidator.validate(
        AdminModerationTarget(
          youtubeUrl = "https://youtu.be/abcDEF12345",
          reason = "",
          deleteVideo = true,
        ),
      )
    assertNotNull(missingReason)

    val validVideoOnly =
      AdminModerationValidator.validate(
        AdminModerationTarget(
          youtubeUrl = "https://youtu.be/abcDEF12345",
          reason = "Copyright claim",
          deleteVideo = true,
        ),
      )
    assertNull(validVideoOnly)

    val validUserAndAd =
      AdminModerationValidator.validate(
        AdminModerationTarget(
          targetUsername = "spammer_99",
          reason = "Malicious ad script",
          deleteUserId = true,
          deleteUserAd = true,
        ),
      )
    assertNull(validUserAndAd)
  }
}
