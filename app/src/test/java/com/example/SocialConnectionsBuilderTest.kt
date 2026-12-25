package com.example

import com.example.data.FollowRelation
import com.example.ui.screens.buildSocialConnections
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialConnectionsBuilderTest {
  private val me = "user_me"

  @Test
  fun separatesFollowersFollowBackFriendsAndFollowingAccurately() {
    val relations =
      listOf(
        // Alice follows me, and I follow Alice -> Mutual Friend
        FollowRelation(
          id = "alice_$me",
          followerId = "alice",
          targetId = me,
          followerName = "Alice",
          targetName = "Me",
          createdAt = Timestamp(Date(1000L)),
        ),
        FollowRelation(
          id = "${me}_alice",
          followerId = me,
          targetId = "alice",
          followerName = "Me",
          targetName = "Alice",
          createdAt = Timestamp(Date(2000L)),
        ),
        // Bob follows me, I do NOT follow Bob -> Follow Back candidate
        FollowRelation(
          id = "bob_$me",
          followerId = "bob",
          targetId = me,
          followerName = "Bob",
          targetName = "Me",
          createdAt = Timestamp(Date(3000L)),
        ),
        // I follow Charlie, Charlie does NOT follow me -> Following only
        FollowRelation(
          id = "${me}_charlie",
          followerId = me,
          targetId = "charlie",
          followerName = "Me",
          targetName = "Charlie",
          createdAt = Timestamp(Date(4000L)),
        ),
      )

    val snapshot = buildSocialConnections(currentUserId = me, followRelations = relations)

    assertEquals(listOf("bob", "alice"), snapshot.followers.map { it.userId })
    assertEquals(listOf("bob"), snapshot.followBackCandidates.map { it.userId })
    assertEquals(listOf("alice"), snapshot.friends.map { it.userId })
    assertEquals(listOf("charlie", "alice"), snapshot.following.map { it.userId })

    val bob = snapshot.followBackCandidates.single()
    assertTrue(bob.followsYou)
    assertFalse(bob.youFollow)

    val alice = snapshot.friends.single()
    assertTrue(alice.followsYou)
    assertTrue(alice.youFollow)
  }

  @Test
  fun unfollowingFriendRemovesThemFromFriendsAndMovesThemToFollowBack() {
    val afterUnfriend =
      listOf(
        FollowRelation(
          id = "alice_$me",
          followerId = "alice",
          targetId = me,
          followerName = "Alice",
          targetName = "Me",
          createdAt = Timestamp(Date(1000L)),
        ),
      )

    val snapshot = buildSocialConnections(currentUserId = me, followRelations = afterUnfriend)

    assertTrue(snapshot.friends.isEmpty())
    assertTrue(snapshot.following.isEmpty())
    assertEquals(listOf("alice"), snapshot.followers.map { it.userId })
    assertEquals(listOf("alice"), snapshot.followBackCandidates.map { it.userId })
  }
}
