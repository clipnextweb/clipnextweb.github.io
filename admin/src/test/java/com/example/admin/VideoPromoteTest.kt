package com.example.admin

import com.example.admin.data.AdminVideoPromoteValidator
import com.example.admin.data.PromotedVideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPromoteTest {
  @Test
  fun videoPromoteValidator_validatesAndExtractsLinks() {
    assertFalse(AdminVideoPromoteValidator.isValidVideoLink(""))
    assertFalse(AdminVideoPromoteValidator.isValidVideoLink("   "))
    assertFalse(AdminVideoPromoteValidator.isValidVideoLink("not a link"))

    val ytWatch = "https://www.youtube.com/watch?v=aqz-KE-bpKQ"
    assertTrue(AdminVideoPromoteValidator.isValidVideoLink(ytWatch))
    assertEquals("aqz-KE-bpKQ", AdminVideoPromoteValidator.extractYouTubeVideoId(ytWatch))

    val ytShorts = "https://youtube.com/shorts/LXb3EKWsInQ"
    assertTrue(AdminVideoPromoteValidator.isValidVideoLink(ytShorts))
    assertEquals("LXb3EKWsInQ", AdminVideoPromoteValidator.extractYouTubeVideoId(ytShorts))

    val clipnestPost = "https://clipnest.app/post/post_demo_42"
    assertTrue(AdminVideoPromoteValidator.isValidVideoLink(clipnestPost))
    assertEquals("post_demo_42", AdminVideoPromoteValidator.extractPostId(clipnestPost))
  }

  @Test
  fun videoPromoteValidator_sanitizesAndDropsBlankBoxes() {
    val sanitized =
      AdminVideoPromoteValidator.sanitize(
        listOf(
          PromotedVideoItem(id = "p1", videoLink = "  https://youtu.be/M7lc1UVf-VE  "),
          PromotedVideoItem(id = "p2", videoLink = "   "),
          PromotedVideoItem(id = "p3", videoLink = "https://clipnest.app/?postId=abc_99"),
        )
      )
    assertEquals(2, sanitized.size)
    assertEquals("M7lc1UVf-VE", sanitized[0].youtubeVideoId)
    assertEquals("abc_99", sanitized[1].postId)
  }
}
