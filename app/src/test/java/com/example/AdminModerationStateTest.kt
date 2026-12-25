package com.example

import com.example.data.AdminDeletedUserAdRule
import com.example.data.AdminDeletedUserRule
import com.example.data.AdminDeletedVideoRule
import com.example.data.AdminModerationState
import com.example.data.VideoPost
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AdminModerationStateTest {
  private val samplePost =
    VideoPost(
      id = "post_101",
      authorId = "uid_user_55",
      authorUsername = "creator_bd",
      youtubeUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      youtubeVideoId = "dQw4w9WgXcQ",
      userAdScript = "<script>ad()</script>",
    )

  @Test
  fun matchesDeletedVideoByPostIdOrYouTubeId() {
    val stateByVideoId =
      AdminModerationState(
        deletedVideos =
          listOf(
            AdminDeletedVideoRule(
              id = "rule_v1",
              youtubeVideoId = "dQw4w9WgXcQ",
              reason = "Copyright violation",
            ),
          ),
      )
    assertNotNull(stateByVideoId.findVideoDeletion(samplePost))

    val otherPost = samplePost.copy(id = "post_999", youtubeVideoId = "otherVideoId1", youtubeUrl = "https://youtu.be/otherVideoId1")
    assertNull(stateByVideoId.findVideoDeletion(otherPost))
  }

  @Test
  fun matchesDeletedUserByUidOrCaseInsensitiveUsername() {
    val state =
      AdminModerationState(
        deletedUsers =
          listOf(
            AdminDeletedUserRule(
              id = "rule_u1",
              targetUserId = "uid_user_55",
              targetUsername = "@CREATOR_BD",
              reason = "Spam account",
            ),
          ),
      )
    assertNotNull(state.findUserDeletion("uid_user_55", ""))
    assertNotNull(state.findUserDeletion("different_uid", "creator_bd"))
    assertNull(state.findUserDeletion("uid_safe", "safe_user"))
  }

  @Test
  fun matchesDeletedUserAdByPostOrUserHandle() {
    val state =
      AdminModerationState(
        deletedUserAds =
          listOf(
            AdminDeletedUserAdRule(
              id = "rule_a1",
              targetUsername = "creator_bd",
              reason = "Ad policy violation",
            ),
          ),
      )
    assertNotNull(state.findUserAdDeletionForPost(samplePost))
    assertNotNull(state.findUserAdDeletionForUser("", "@Creator_BD"))
    assertNull(state.findUserAdDeletionForUser("uid_other", "other_creator"))
  }
}
