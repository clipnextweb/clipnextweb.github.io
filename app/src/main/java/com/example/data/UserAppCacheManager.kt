package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class UserAppCacheManager(
  context: Context,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
  private val ttlMsProvider: (() -> Long)? = null,
) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  @Volatile private var overrideTtlMs: Long = CacheTtlPolicy.FIVE_MINUTES_MS

  fun updateCacheTtlMs(ttlMs: Long) {
    overrideTtlMs = ttlMs.coerceAtLeast(60_000L)
  }

  fun currentTtlMs(): Long = (ttlMsProvider?.invoke() ?: overrideTtlMs).coerceAtLeast(60_000L)

  private val _publicPosts = MutableStateFlow(readPostsEntry(KEY_PUBLIC_POSTS))
  val publicPosts: StateFlow<TimedCacheEntry<List<VideoPost>>?> = _publicPosts.asStateFlow()

  private val userPostsMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<List<VideoPost>>?>>()
  private val userProfileMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<UserProfile?>?>>()
  private val likedIdsMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<Set<String>>?>>()
  private val notificationsMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<List<AppNotification>>?>>()
  private val followsMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<List<FollowRelation>>?>>()
  private val commentsMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<List<PostComment>>?>>()
  private val creatorProfileMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<UserProfile?>?>>()
  private val postAdScriptMap =
    ConcurrentHashMap<String, MutableStateFlow<TimedCacheEntry<String>?>>()

  fun nowMs(): Long = nowProvider()

  fun userPostsFlow(userId: String): StateFlow<TimedCacheEntry<List<VideoPost>>?> =
    userPostsMutableFlow(userId).asStateFlow()

  private fun userPostsMutableFlow(
    userId: String
  ): MutableStateFlow<TimedCacheEntry<List<VideoPost>>?> =
    userPostsMap.getOrPut(userId) { MutableStateFlow(readPostsEntry(keyUserPosts(userId))) }

  fun userProfileFlow(userId: String): StateFlow<TimedCacheEntry<UserProfile?>?> =
    userProfileMutableFlow(userId).asStateFlow()

  private fun userProfileMutableFlow(
    userId: String
  ): MutableStateFlow<TimedCacheEntry<UserProfile?>?> =
    userProfileMap.getOrPut(userId) { MutableStateFlow(readUserProfileEntry(keyUserProfile(userId))) }

  fun likedIdsFlow(userId: String): StateFlow<TimedCacheEntry<Set<String>>?> =
    likedIdsMutableFlow(userId).asStateFlow()

  private fun likedIdsMutableFlow(
    userId: String
  ): MutableStateFlow<TimedCacheEntry<Set<String>>?> =
    likedIdsMap.getOrPut(userId) { MutableStateFlow(readStringSetEntry(keyLikedIds(userId))) }

  fun notificationsFlow(userId: String): StateFlow<TimedCacheEntry<List<AppNotification>>?> =
    notificationsMutableFlow(userId).asStateFlow()

  private fun notificationsMutableFlow(
    userId: String
  ): MutableStateFlow<TimedCacheEntry<List<AppNotification>>?> =
    notificationsMap.getOrPut(userId) {
      MutableStateFlow(readNotificationsEntry(keyNotifications(userId)))
    }

  fun followsFlow(userId: String): StateFlow<TimedCacheEntry<List<FollowRelation>>?> =
    followsMutableFlow(userId).asStateFlow()

  private fun followsMutableFlow(
    userId: String
  ): MutableStateFlow<TimedCacheEntry<List<FollowRelation>>?> =
    followsMap.getOrPut(userId) { MutableStateFlow(readFollowsEntry(keyFollows(userId))) }

  fun commentsFlow(postId: String): StateFlow<TimedCacheEntry<List<PostComment>>?> =
    commentsMutableFlow(postId).asStateFlow()

  private fun commentsMutableFlow(
    postId: String
  ): MutableStateFlow<TimedCacheEntry<List<PostComment>>?> =
    commentsMap.getOrPut(postId) { MutableStateFlow(readCommentsEntry(keyComments(postId))) }

  fun getFreshCreatorProfile(creatorId: String): TimedCacheEntry<UserProfile?>? =
    creatorProfileMap[creatorId]?.value
      ?: readUserProfileEntry(keyCreatorProfile(creatorId))?.also { entry ->
        creatorProfileMap.getOrPut(creatorId) { MutableStateFlow(entry) }
      }

  fun saveCreatorProfile(creatorId: String, profile: UserProfile?, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = profile, timestampMs = timestampMs)
    creatorProfileMap.getOrPut(creatorId) { MutableStateFlow(entry) }.value = entry
    writeUserProfileEntry(keyCreatorProfile(creatorId), entry)
  }

  fun getCachedPostAdScript(postId: String, currentConfigVersion: Long): TimedCacheEntry<String>? {
    val mem = postAdScriptMap[postId]?.value
    if (mem != null && (currentConfigVersion <= 0L || mem.configVersion >= currentConfigVersion)) {
      return mem
    }
    val raw = prefs.getString(keyPostAd(postId), null) ?: return null
    val parsed =
      runCatching {
        val obj = JSONObject(raw)
        val ts = obj.optLong("ts", 0L)
        val ver = obj.optLong("cfgVer", 0L)
        val script = obj.optString("script", "")
        if (ts > 0L && (currentConfigVersion <= 0L || ver >= currentConfigVersion)) {
          TimedCacheEntry(data = script, timestampMs = ts, configVersion = ver)
        } else {
          null
        }
      }.getOrNull()
    if (parsed != null) {
      postAdScriptMap.getOrPut(postId) { MutableStateFlow(parsed) }.value = parsed
    }
    return parsed
  }

  fun saveCachedPostAdScript(
    postId: String,
    script: String,
    configVersion: Long,
    timestampMs: Long = nowMs(),
  ) {
    val entry = TimedCacheEntry(data = script, timestampMs = timestampMs, configVersion = configVersion)
    postAdScriptMap.getOrPut(postId) { MutableStateFlow(entry) }.value = entry
    val json =
      JSONObject().apply {
        put("ts", timestampMs)
        put("cfgVer", configVersion)
        put("script", script)
      }
    prefs.edit().putString(keyPostAd(postId), json.toString()).apply()
  }

  fun savePublicPosts(posts: List<VideoPost>, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = posts, timestampMs = timestampMs)
    _publicPosts.value = entry
    writePostsEntry(KEY_PUBLIC_POSTS, entry)
  }

  fun saveUserPosts(userId: String, posts: List<VideoPost>, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = posts, timestampMs = timestampMs)
    userPostsMutableFlow(userId).value = entry
    writePostsEntry(keyUserPosts(userId), entry)
  }

  fun saveUserProfile(userId: String, profile: UserProfile?, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = profile, timestampMs = timestampMs)
    userProfileMutableFlow(userId).value = entry
    writeUserProfileEntry(keyUserProfile(userId), entry)
  }

  fun saveLikedIds(userId: String, ids: Set<String>, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = ids, timestampMs = timestampMs)
    likedIdsMutableFlow(userId).value = entry
    writeStringSetEntry(keyLikedIds(userId), entry)
  }

  fun saveNotifications(
    userId: String,
    notifications: List<AppNotification>,
    timestampMs: Long = nowMs(),
  ) {
    val entry = TimedCacheEntry(data = notifications, timestampMs = timestampMs)
    notificationsMutableFlow(userId).value = entry
    writeNotificationsEntry(keyNotifications(userId), entry)
  }

  fun saveFollows(userId: String, follows: List<FollowRelation>, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = follows, timestampMs = timestampMs)
    followsMutableFlow(userId).value = entry
    writeFollowsEntry(keyFollows(userId), entry)
  }

  fun saveComments(postId: String, comments: List<PostComment>, timestampMs: Long = nowMs()) {
    val entry = TimedCacheEntry(data = comments, timestampMs = timestampMs)
    commentsMutableFlow(postId).value = entry
    writeCommentsEntry(keyComments(postId), entry)
  }

  /**
   * Inserts a newly uploaded post into the local cache with status = "pending"
   * without triggering a remote database list read, preserving the existing cache timestamp
   * (so server state replaces "pending" after the 5-minute TTL expires).
   */
  fun prependPendingUpload(userId: String, post: VideoPost) {
    val pendingPost = post.copy(status = "pending")
    val existingPub = _publicPosts.value
    val pubTs = existingPub?.timestampMs?.takeIf { it > 0L } ?: nowMs()
    val updatedPubList = listOf(pendingPost) + existingPub?.data.orEmpty().filterNot { it.id == pendingPost.id }
    savePublicPosts(updatedPubList, timestampMs = pubTs)

    val userFlow = userPostsMutableFlow(userId)
    val existingUser = userFlow.value
    val userTs = existingUser?.timestampMs?.takeIf { it > 0L } ?: nowMs()
    val updatedUserList = listOf(pendingPost) + existingUser?.data.orEmpty().filterNot { it.id == pendingPost.id }
    saveUserPosts(userId, updatedUserList, timestampMs = userTs)
  }

  fun removePostOptimistic(userId: String, postId: String) {
    _publicPosts.value?.let { entry ->
      savePublicPosts(entry.data.filterNot { it.id == postId }, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value?.let { entry ->
      saveUserPosts(userId, entry.data.filterNot { it.id == postId }, timestampMs = entry.timestampMs)
    }
  }

  fun markPostHiddenOptimistic(userId: String, postId: String, hiddenReason: String) {
    _publicPosts.value?.let { entry ->
      savePublicPosts(entry.data.filterNot { it.id == postId }, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value?.let { entry ->
      val updated =
        entry.data.map { item ->
          if (item.id == postId) {
            item.copy(
              visibility = "hidden",
              hiddenReason = hiddenReason,
              reportCount = item.reportCount + 1L,
            )
          } else {
            item
          }
        }
      saveUserPosts(userId, updated, timestampMs = entry.timestampMs)
    }
  }

  fun updatePostInCaches(userId: String, postId: String, transform: (VideoPost) -> VideoPost) {
    _publicPosts.value?.let { entry ->
      val updated = entry.data.map { if (it.id == postId) transform(it) else it }
      savePublicPosts(updated, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value?.let { entry ->
      val updated = entry.data.map { if (it.id == postId) transform(it) else it }
      saveUserPosts(userId, updated, timestampMs = entry.timestampMs)
    }
  }

  fun updateLikedPostOptimistic(userId: String, postId: String, liked: Boolean) {
    val flow = likedIdsMutableFlow(userId)
    val existing = flow.value
    val ts = existing?.timestampMs?.takeIf { it > 0L } ?: nowMs()
    val nextSet = if (liked) existing?.data.orEmpty() + postId else existing?.data.orEmpty() - postId
    saveLikedIds(userId, nextSet, timestampMs = ts)
    updatePostInCaches(userId, postId) { post ->
      val nextLikes = if (liked) post.likeCount + 1L else (post.likeCount - 1L).coerceAtLeast(0L)
      post.copy(likeCount = nextLikes)
    }
  }

  fun appendCommentOptimistic(userId: String, postId: String, comment: PostComment) {
    val flow = commentsMutableFlow(postId)
    val existing = flow.value
    val ts = existing?.timestampMs?.takeIf { it > 0L } ?: nowMs()
    saveComments(postId, existing?.data.orEmpty() + comment, timestampMs = ts)
    updatePostInCaches(userId, postId) { it.copy(commentCount = it.commentCount + 1L) }
  }

  fun updateFollowOptimistic(userId: String, relation: FollowRelation?, edgeId: String) {
    val flow = followsMutableFlow(userId)
    val existing = flow.value
    val ts = existing?.timestampMs?.takeIf { it > 0L } ?: nowMs()
    val currentList = existing?.data.orEmpty()
    val nextList =
      if (relation == null) {
        currentList.filterNot { it.id == edgeId }
      } else {
        if (currentList.any { it.id == edgeId }) currentList else listOf(relation) + currentList
      }
    saveFollows(userId, nextList, timestampMs = ts)
  }

  fun markNotificationReadOptimistic(userId: String, notificationId: String) {
    val flow = notificationsMutableFlow(userId)
    val existing = flow.value ?: return
    val next =
      existing.data.map { if (it.id == notificationId) it.copy(hasBeenRead = true) else it }
    saveNotifications(userId, next, timestampMs = existing.timestampMs)
  }

  fun updateUserProfileOptimistic(userId: String, transform: (UserProfile) -> UserProfile) {
    val flow = userProfileMutableFlow(userId)
    val existing = flow.value ?: return
    val current = existing.data ?: return
    saveUserProfile(userId, transform(current), timestampMs = existing.timestampMs)
  }

  fun updateAuthorProfileInCaches(
    userId: String,
    displayName: String,
    photoUrl: String?,
  ) {
    _publicPosts.value?.let { entry ->
      val updated =
        entry.data.map { post ->
          if (post.authorId == userId) {
            post.copy(authorName = displayName, authorPhotoUrl = photoUrl)
          } else {
            post
          }
        }
      savePublicPosts(updated, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value?.let { entry ->
      val updated =
        entry.data.map { post ->
          if (post.authorId == userId) {
            post.copy(authorName = displayName, authorPhotoUrl = photoUrl)
          } else {
            post
          }
        }
      saveUserPosts(userId, updated, timestampMs = entry.timestampMs)
    }
  }

  fun clearUserAccountData(userId: String) {
    _publicPosts.value?.let { entry ->
      savePublicPosts(entry.data.filterNot { it.authorId == userId }, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value = null
    userProfileMutableFlow(userId).value = null
    prefs
      .edit()
      .remove(keyUserPosts(userId))
      .remove(keyUserProfile(userId))
      .remove(keyLikedIds(userId))
      .remove(keyNotifications(userId))
      .remove(keyFollows(userId))
      .apply()
  }

  fun purgeUserAdsInCaches(userId: String, postIds: Set<String>) {
    if (postIds.isEmpty()) {
      updateUserProfileOptimistic(userId) {
        it.copy(monetag_meta = "", adsterra_meta = "")
      }
    }
    _publicPosts.value?.let { entry ->
      val updated =
        entry.data.map { p ->
          if (p.authorId == userId && (postIds.isEmpty() || p.id in postIds)) {
            p.copy(userAdScript = "")
          } else {
            p
          }
        }
      savePublicPosts(updated, timestampMs = entry.timestampMs)
    }
    userPostsMutableFlow(userId).value?.let { entry ->
      val updated =
        entry.data.map { p ->
          if (p.authorId == userId && (postIds.isEmpty() || p.id in postIds)) {
            p.copy(userAdScript = "")
          } else {
            p
          }
        }
      saveUserPosts(userId, updated, timestampMs = entry.timestampMs)
    }
    prefs.all.keys
      .filter { it.startsWith("post_ad_") }
      .forEach { key -> prefs.edit().remove(key).apply() }
    postAdScriptMap.clear()
  }

  fun minRemainingCacheMillis(userId: String, nowMs: Long = nowMs()): Long {
    val ttl = currentTtlMs()
    val pub = _publicPosts.value ?: return 0L
    val usr = userPostsMutableFlow(userId).value ?: return 0L
    if (!pub.isFresh(nowMs, ttl) || !usr.isFresh(nowMs, ttl)) return 0L
    return minOf(pub.remainingMillis(nowMs, ttl), usr.remainingMillis(nowMs, ttl))
  }

  private fun readPostsEntry(key: String): TimedCacheEntry<List<VideoPost>>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val arr = root.optJSONArray("items") ?: JSONArray()
      val items =
        buildList {
          for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val createdMs = o.optLong("createdAtMs", 0L)
            val updatedMs = o.optLong("updatedAtMs", 0L)
            add(
              VideoPost(
                id = o.optString("id"),
                authorId = o.optString("authorId"),
                authorName = o.optString("authorName"),
                authorPhotoUrl = o.optString("authorPhotoUrl").takeIf { it.isNotBlank() },
                authorUsername = o.optString("authorUsername"),
                caption = o.optString("caption"),
                youtubeUrl = o.optString("youtubeUrl"),
                youtubeVideoId = o.optString("youtubeVideoId"),
                postType = o.optString("postType", PostType.VIDEO.name),
                userAdScript = o.optString("userAdScript"),
                visibility = o.optString("visibility", "public"),
                status = o.optString("status", "published"),
                hiddenReason = o.optString("hiddenReason"),
                reportCount = o.optLong("reportCount", 0L),
                viewCount = o.optLong("viewCount", 0L),
                likeCount = o.optLong("likeCount", 0L),
                commentCount = o.optLong("commentCount", 0L),
                shareCount = o.optLong("shareCount", 0L),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
                updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else null,
              )
            )
          }
        }
      TimedCacheEntry(data = items, timestampMs = ts)
    }.getOrNull()
  }

  private fun writePostsEntry(key: String, entry: TimedCacheEntry<List<VideoPost>>) {
    val arr = JSONArray()
    entry.data.forEach { p ->
      arr.put(
        JSONObject().apply {
          put("id", p.id)
          put("authorId", p.authorId)
          put("authorName", p.authorName)
          put("authorPhotoUrl", p.authorPhotoUrl.orEmpty())
          put("authorUsername", p.authorUsername)
          put("caption", p.caption)
          put("youtubeUrl", p.youtubeUrl)
          put("youtubeVideoId", p.youtubeVideoId)
          put("postType", p.postType)
          put("userAdScript", p.userAdScript)
          put("visibility", p.visibility)
          put("status", p.status)
          put("hiddenReason", p.hiddenReason)
          put("reportCount", p.reportCount)
          put("viewCount", p.viewCount)
          put("likeCount", p.likeCount)
          put("commentCount", p.commentCount)
          put("shareCount", p.shareCount)
          put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
          put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
        }
      )
    }
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        put("items", arr)
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private fun readUserProfileEntry(key: String): TimedCacheEntry<UserProfile?>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val o = root.optJSONObject("profile") ?: return TimedCacheEntry(data = null, timestampMs = ts)
      val createdMs = o.optLong("createdAtMs", 0L)
      val updatedMs = o.optLong("updatedAtMs", 0L)
      val profile: UserProfile? =
        UserProfile(
          id = o.optString("id"),
          userId = o.optString("userId"),
          username = o.optString("username"),
          displayName = o.optString("displayName"),
          bio = o.optString("bio"),
          photoUrl = o.optString("photoUrl").takeIf { it.isNotBlank() },
          coverUrl = o.optString("coverUrl").takeIf { it.isNotBlank() },
          monetag_meta = o.optString("monetag_meta"),
          adsterra_meta = o.optString("adsterra_meta"),
          createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
          updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else null,
        )
      TimedCacheEntry<UserProfile?>(data = profile, timestampMs = ts)
    }.getOrNull()
  }

  private fun writeUserProfileEntry(key: String, entry: TimedCacheEntry<UserProfile?>) {
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        entry.data?.let { p ->
          put(
            "profile",
            JSONObject().apply {
              put("id", p.id)
              put("userId", p.userId)
              put("username", p.username)
              put("displayName", p.displayName)
              put("bio", p.bio)
              put("photoUrl", p.photoUrl.orEmpty())
              put("coverUrl", p.coverUrl.orEmpty())
              put("monetag_meta", p.monetag_meta)
              put("adsterra_meta", p.adsterra_meta)
              put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
              put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
            },
          )
        }
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private fun readStringSetEntry(key: String): TimedCacheEntry<Set<String>>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val arr = root.optJSONArray("items") ?: JSONArray()
      val set =
        buildSet {
          for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) add(s)
          }
        }
      TimedCacheEntry(data = set, timestampMs = ts)
    }.getOrNull()
  }

  private fun writeStringSetEntry(key: String, entry: TimedCacheEntry<Set<String>>) {
    val arr = JSONArray()
    entry.data.forEach { arr.put(it) }
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        put("items", arr)
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private fun readNotificationsEntry(key: String): TimedCacheEntry<List<AppNotification>>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val arr = root.optJSONArray("items") ?: JSONArray()
      val items =
        buildList {
          for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val createdMs = o.optLong("createdAtMs", 0L)
            add(
              AppNotification(
                id = o.optString("id"),
                recipientId = o.optString("recipientId"),
                actorId = o.optString("actorId"),
                actorName = o.optString("actorName"),
                actorPhotoUrl = o.optString("actorPhotoUrl").takeIf { it.isNotBlank() },
                postId = o.optString("postId"),
                postCaption = o.optString("postCaption"),
                category = o.optString("category", NotificationCategory.COMMENT.name),
                message = o.optString("message"),
                hasBeenRead = o.optBoolean("hasBeenRead", false),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
              )
            )
          }
        }
      TimedCacheEntry(data = items, timestampMs = ts)
    }.getOrNull()
  }

  private fun writeNotificationsEntry(key: String, entry: TimedCacheEntry<List<AppNotification>>) {
    val arr = JSONArray()
    entry.data.forEach { n ->
      arr.put(
        JSONObject().apply {
          put("id", n.id)
          put("recipientId", n.recipientId)
          put("actorId", n.actorId)
          put("actorName", n.actorName)
          put("actorPhotoUrl", n.actorPhotoUrl.orEmpty())
          put("postId", n.postId)
          put("postCaption", n.postCaption)
          put("category", n.category)
          put("message", n.message)
          put("hasBeenRead", n.hasBeenRead)
          put("createdAtMs", n.createdAt?.toDate()?.time ?: 0L)
        }
      )
    }
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        put("items", arr)
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private fun readFollowsEntry(key: String): TimedCacheEntry<List<FollowRelation>>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val arr = root.optJSONArray("items") ?: JSONArray()
      val items =
        buildList {
          for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val createdMs = o.optLong("createdAtMs", 0L)
            add(
              FollowRelation(
                id = o.optString("id"),
                followerId = o.optString("followerId"),
                targetId = o.optString("targetId"),
                followerName = o.optString("followerName"),
                followerPhotoUrl = o.optString("followerPhotoUrl").takeIf { it.isNotBlank() },
                targetName = o.optString("targetName"),
                targetPhotoUrl = o.optString("targetPhotoUrl").takeIf { it.isNotBlank() },
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
              )
            )
          }
        }
      TimedCacheEntry(data = items, timestampMs = ts)
    }.getOrNull()
  }

  private fun writeFollowsEntry(key: String, entry: TimedCacheEntry<List<FollowRelation>>) {
    val arr = JSONArray()
    entry.data.forEach { f ->
      arr.put(
        JSONObject().apply {
          put("id", f.id)
          put("followerId", f.followerId)
          put("targetId", f.targetId)
          put("followerName", f.followerName)
          put("followerPhotoUrl", f.followerPhotoUrl.orEmpty())
          put("targetName", f.targetName)
          put("targetPhotoUrl", f.targetPhotoUrl.orEmpty())
          put("createdAtMs", f.createdAt?.toDate()?.time ?: 0L)
        }
      )
    }
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        put("items", arr)
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private fun readCommentsEntry(key: String): TimedCacheEntry<List<PostComment>>? {
    val raw = prefs.getString(key, null) ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val ts = root.optLong("ts", 0L)
      if (ts <= 0L) return null
      val arr = root.optJSONArray("items") ?: JSONArray()
      val items =
        buildList {
          for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val createdMs = o.optLong("createdAtMs", 0L)
            add(
              PostComment(
                id = o.optString("id"),
                postId = o.optString("postId"),
                authorId = o.optString("authorId"),
                authorName = o.optString("authorName"),
                authorPhotoUrl = o.optString("authorPhotoUrl").takeIf { it.isNotBlank() },
                text = o.optString("text"),
                postVisibility = o.optString("postVisibility", "public"),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
              )
            )
          }
        }
      TimedCacheEntry(data = items, timestampMs = ts)
    }.getOrNull()
  }

  private fun writeCommentsEntry(key: String, entry: TimedCacheEntry<List<PostComment>>) {
    val arr = JSONArray()
    entry.data.forEach { c ->
      arr.put(
        JSONObject().apply {
          put("id", c.id)
          put("postId", c.postId)
          put("authorId", c.authorId)
          put("authorName", c.authorName)
          put("authorPhotoUrl", c.authorPhotoUrl.orEmpty())
          put("text", c.text)
          put("postVisibility", c.postVisibility)
          put("createdAtMs", c.createdAt?.toDate()?.time ?: 0L)
        }
      )
    }
    val root =
      JSONObject().apply {
        put("ts", entry.timestampMs)
        put("items", arr)
      }
    prefs.edit().putString(key, root.toString()).apply()
  }

  private companion object {
    const val PREFS_NAME = "clipnest_user_5m_cache_v1"
    const val KEY_PUBLIC_POSTS = "public_posts"
    fun keyUserPosts(uid: String) = "user_posts_$uid"
    fun keyUserProfile(uid: String) = "user_profile_$uid"
    fun keyLikedIds(uid: String) = "liked_ids_$uid"
    fun keyNotifications(uid: String) = "notifications_$uid"
    fun keyFollows(uid: String) = "follows_$uid"
    fun keyComments(postId: String) = "comments_$postId"
    fun keyCreatorProfile(creatorId: String) = "creator_profile_$creatorId"
    fun keyPostAd(postId: String) = "post_ad_$postId"
  }
}
